package com.dicoding.myinsight.layar

import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import com.dicoding.myinsight.R
import com.dicoding.myinsight.data.DBOpenHelper
import com.dicoding.myinsight.data.Pengaturan
import com.dicoding.myinsight.databinding.ActivityPengaturanBinding
import com.dicoding.myinsight.inti.Csv
import com.dicoding.myinsight.tampilan.barisTimbul
import com.dicoding.myinsight.tampilan.hindariSistem
import com.dicoding.myinsight.tampilan.lepasBayangan
import com.dicoding.myinsight.tampilan.sebagaiSakelar
import com.dicoding.myinsight.tampilan.timbul
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class PengaturanActivity : AppCompatActivity() {
    private lateinit var binding: ActivityPengaturanBinding
    private lateinit var pengaturan: Pengaturan

    private val simpanBerkas = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { tujuan ->
        if (tujuan != null) ekspor(tujuan)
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

        binding.barisEkspor.barisTimbul(0, 1)
        binding.barisEkspor.setOnClickListener { simpanBerkas.launch("InsightKu.csv") }
    }

    private fun tampilkanKaca(bisa: Boolean) {
        binding.kaca.isChecked = bisa && pengaturan.kaca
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
            val pesan = if (jumlah == null) getString(R.string.export_failed) else getString(R.string.export_done, jumlah)
            Snackbar.make(binding.root, pesan, Snackbar.LENGTH_LONG).show()
        }
    }
}
