package com.dicoding.myinsight.layar

import android.database.SQLException
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import com.dicoding.myinsight.R
import com.dicoding.myinsight.data.BatasBulanan
import com.dicoding.myinsight.data.Cadangan
import com.dicoding.myinsight.data.DBOpenHelper
import com.dicoding.myinsight.data.Pengaturan
import com.dicoding.myinsight.data.Waktu
import com.dicoding.myinsight.databinding.ActivityPengaturanBinding
import com.dicoding.myinsight.inti.Csv
import com.dicoding.myinsight.pengingat.Pengingat
import com.dicoding.myinsight.tampilan.Pilihan
import com.dicoding.myinsight.tampilan.barisTimbul
import com.dicoding.myinsight.tampilan.hindariSistem
import com.dicoding.myinsight.tampilan.lepasBayangan
import com.dicoding.myinsight.tampilan.sebagaiSakelar
import com.dicoding.myinsight.tampilan.tanyaPilihan
import com.dicoding.myinsight.tampilan.timbul
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Date

class PengaturanActivity : AppCompatActivity() {
    private lateinit var binding: ActivityPengaturanBinding
    private lateinit var pengaturan: Pengaturan

    private val simpanBerkas = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { tujuan ->
        if (tujuan != null) ekspor(tujuan)
    }

    private val simpanCadangan = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { tujuan ->
        if (tujuan != null) cadangkan(tujuan)
    }

    private val bukaCadangan = registerForActivityResult(ActivityResultContracts.OpenDocument()) { asal ->
        if (asal != null) bacaCadangan(asal)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        pengaturan = Pengaturan(this)
        setTheme(pengaturan.tema)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityPengaturanBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.akar.hindariSistem(bawah = false)
        binding.kolom.hindariSistem(atas = false, samping = false)
        binding.akar.lepasBayangan()
        binding.kembali.timbul()
        binding.kembali.setOnClickListener { finish() }

        // Urutannya sama dengan Pengaturan.TERANG, GELAP, dan IKUT_PONSEL.
        binding.mode.atur(listOf(getString(R.string.light), getString(R.string.dark), getString(R.string.follow_phone)), pengaturan.mode) {
            pengaturan.mode = it
            AppCompatDelegate.setDefaultNightMode(pengaturan.modeMalam)
        }

        binding.warna.atur(listOf(getString(R.string.green), getString(R.string.purple)), if (pengaturan.hijau) 0 else 1) {
            pengaturan.hijau = it == 0
            recreate()
        }

        val bisaKaca = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        binding.barisKaca.barisTimbul(0, 1)
        binding.barisKaca.sebagaiSakelar(binding.kaca)
        binding.barisKaca.isEnabled = bisaKaca
        binding.kacaKet.setText(if (bisaKaca) R.string.glass_detail else R.string.glass_unsupported)
        binding.kaca.isEnabled = bisaKaca
        tampilkanKaca(bisaKaca)
        binding.barisKaca.setOnClickListener {
            pengaturan.kaca = !pengaturan.kaca
            tampilkanKaca(bisaKaca)
        }

        binding.barisCadang.barisTimbul(0, 3)
        binding.barisCadang.setOnClickListener { mulaiCadangkan() }
        tampilkanCadangan()
        binding.barisPulih.barisTimbul(1, 3)
        // Aplikasi lain sering mengubah jenis berkasnya saat dikirim, jadi semua jenis boleh dipilih dan isinya yang diperiksa.
        binding.barisPulih.setOnClickListener { bukaCadangan.launch(arrayOf("*/*")) }

        binding.barisEkspor.barisTimbul(2, 3)
        binding.barisEkspor.setOnClickListener { simpanBerkas.launch("InsightKu.csv") }
    }

    private fun tampilkanKaca(bisa: Boolean) {
        binding.kaca.isChecked = bisa && pengaturan.kaca
    }

    private fun tampilkanCadangan() {
        val terakhir = Waktu.dariTeks(pengaturan.cadanganTerakhir)
        binding.cadangKet.text =
            if (terakhir == null) getString(R.string.backup_detail) else getString(R.string.backup_last, Waktu.pendek(terakhir))
    }

    private fun catatanSekarang() = Cadangan.ambil(DBOpenHelper.ambil(this).readableDatabase, pengaturan.bulanDisalin)

    private fun mulaiCadangkan() {
        lifecycleScope.launch {
            val kosong = withContext(Dispatchers.IO) { catatanSekarang().kosong }
            if (kosong) kabari(getString(R.string.backup_empty))
            else simpanCadangan.launch("InsightKu-cadangan-" + Waktu.keTeks(Date()).take(10) + ".json")
        }
    }

    private fun cadangkan(tujuan: Uri) {
        lifecycleScope.launch {
            val cadangan = withContext(Dispatchers.IO) {
                try {
                    val isi = catatanSekarang()
                    contentResolver.openOutputStream(tujuan, "wt")?.use { it.write(isi.keTeks().toByteArray()) } ?: return@withContext null
                    pengaturan.cadanganTerakhir = isi.dibuat
                    isi
                } catch (e: IOException) {
                    null
                } catch (e: SecurityException) {
                    null
                }
            }
            tampilkanCadangan()
            kabari(
                if (cadangan == null) getString(R.string.backup_failed)
                else getString(R.string.backup_done, cadangan.transaksi.size, cadangan.batas.size)
            )
        }
    }

    private fun bacaCadangan(asal: Uri) {
        val menunggu = kabari(getString(R.string.restore_reading), Snackbar.LENGTH_INDEFINITE)
        lifecycleScope.launch {
            var galat = 0
            val (cadangan, sekarang) = withContext(Dispatchers.IO) {
                val isi = try {
                    contentResolver.openInputStream(asal)?.use { Cadangan.dariTeks(bacaTerbatas(it)) }
                        .also { if (it == null) galat = R.string.restore_unreadable }
                } catch (e: IOException) {
                    galat = R.string.restore_unreadable
                    null
                } catch (e: SecurityException) {
                    galat = R.string.restore_unreadable
                    null
                } catch (e: Cadangan.TerlaluBaru) {
                    galat = R.string.restore_newer
                    null
                } catch (e: JSONException) {
                    galat = R.string.restore_wrong_file
                    null
                } catch (e: IllegalArgumentException) {
                    galat = R.string.restore_wrong_file
                    null
                }
                isi to catatanSekarang()
            }
            menunggu.dismiss()
            when {
                cadangan == null -> kabari(getString(galat))
                // Tidak ada yang bisa tertimpa, jadi tidak perlu ditanya.
                sekarang.kosong -> pulihkan(cadangan, ganti = true)
                else -> tanyaPilihan(
                    getString(R.string.restore_title, Waktu.dariTeks(cadangan.dibuat)?.let(Waktu::pendek).orEmpty(), cadangan.transaksi.size),
                    listOf(
                        Pilihan(getString(R.string.restore_merge), getString(R.string.restore_merge_detail)),
                        Pilihan(getString(R.string.restore_replace), getString(R.string.restore_replace_detail, sekarang.transaksi.size))
                    )
                ) { pulihkan(cadangan, ganti = it == 1) }
            }
        }
    }

    /** Cadangan puluhan ribu transaksi hanya beberapa MB. Yang jauh lebih besar pasti salah pilih, misalnya video. */
    private fun bacaTerbatas(asal: InputStream): String {
        val isi = ByteArrayOutputStream()
        val wadah = ByteArray(64 * 1024)
        while (true) {
            val n = asal.read(wadah)
            if (n < 0) return isi.toString("UTF-8")
            isi.write(wadah, 0, n)
            require(isi.size() <= UKURAN_TERBESAR)
        }
    }

    /** @param urungkan true saat mengembalikan keadaan sebelum pemulihan */
    private fun pulihkan(cadangan: Cadangan, ganti: Boolean, urungkan: Boolean = false) {
        lifecycleScope.launch {
            val (sebelum, hasil) = withContext(Dispatchers.IO) {
                // Pengingat harian juga bisa menyalin batas, jadi keduanya bergantian.
                synchronized(BatasBulanan) {
                    val sebelum = catatanSekarang()
                    val hasil = try {
                        cadangan.pulihkan(DBOpenHelper.ambil(this@PengaturanActivity).writableDatabase, ganti)
                    } catch (e: SQLException) {
                        null
                    } catch (e: IllegalArgumentException) {
                        null
                    }
                    if (hasil != null && (ganti || sebelum.batas.isEmpty())) pengaturan.bulanDisalin = cadangan.bulanDisalin
                    sebelum to hasil
                }.also {
                    if (it.second != null) {
                        // Nomor batas berubah, jadi peringatan yang masih tampil tidak lagi menunjuk batas yang benar.
                        if (ganti) NotificationManagerCompat.from(applicationContext).cancelAll()
                        Pengingat.periksa(applicationContext, batasBerubah = true)
                    }
                }
            }
            when {
                hasil == null -> kabari(getString(R.string.restore_failed))
                urungkan -> kabari(getString(R.string.restore_undone))
                !ganti && hasil.transaksi == 0 && hasil.batas == 0 -> kabari(getString(R.string.restore_none))
                else -> kabari(getString(R.string.restore_done, hasil.transaksi, hasil.batas), LAMA_URUNGKAN) {
                    pulihkan(sebelum, ganti = true, urungkan = true)
                }
            }
        }
    }

    private fun kabari(pesan: String, lama: Int = Snackbar.LENGTH_LONG, urungkan: (() -> Unit)? = null): Snackbar =
        Snackbar.make(binding.root, pesan, lama).setTextMaxLines(4).apply {
            if (urungkan != null) setAction(R.string.undo) { urungkan() }
            show()
        }

    private fun ekspor(tujuan: Uri) {
        val db = DBOpenHelper.ambil(this)
        lifecycleScope.launch {
            val jumlah = withContext(Dispatchers.IO) {
                try {
                    val baris = db.untukEkspor()
                    val isi = Csv.susun(listOf("Tanggal", "Jenis", "Kategori", "Nama", "Nominal", "Catatan"), baris)
                    contentResolver.openOutputStream(tujuan, "wt")?.use { it.write(isi.toByteArray()) } ?: return@withContext null
                    baris.size
                } catch (e: IOException) {
                    null
                }
            }
            kabari(if (jumlah == null) getString(R.string.export_failed) else getString(R.string.export_done, jumlah))
        }
    }

    private companion object {
        const val UKURAN_TERBESAR = 50 * 1024 * 1024

        /** Mengganti semua catatan itu berat akibatnya, jadi waktu untuk mengurungkannya lebih panjang. */
        const val LAMA_URUNGKAN = 10_000
    }
}
