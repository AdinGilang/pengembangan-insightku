package com.dicoding.myinsight.layar

import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.dicoding.myinsight.R
import com.dicoding.myinsight.data.BatasBulanan
import com.dicoding.myinsight.data.DBOpenHelper
import com.dicoding.myinsight.data.Kategori
import com.dicoding.myinsight.data.Pengaturan
import com.dicoding.myinsight.data.Rentang
import com.dicoding.myinsight.data.Transaction
import com.dicoding.myinsight.data.Waktu
import com.dicoding.myinsight.databinding.ActivityCatatBinding
import com.dicoding.myinsight.inti.Anggaran
import com.dicoding.myinsight.inti.Kalkulator
import com.dicoding.myinsight.inti.PembacaStruk
import com.dicoding.myinsight.inti.Rupiah
import com.dicoding.myinsight.pengingat.Pengingat
import com.dicoding.myinsight.tampilan.Pilihan
import com.dicoding.myinsight.tampilan.Rupa
import com.dicoding.myinsight.tampilan.TINGGI_BARIS
import com.dicoding.myinsight.tampilan.dp
import com.dicoding.myinsight.tampilan.hindariSistem
import com.dicoding.myinsight.tampilan.lepasBayangan
import com.dicoding.myinsight.tampilan.tanyaPilihan
import com.dicoding.myinsight.tampilan.timbul
import com.dicoding.myinsight.tampilan.warna
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

/** Mencatat atau mengubah satu transaksi. */
class CatatActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_PESAN = "pesan"
        private const val BARU = -1

        /** Nomor kategori di Skema, yang paling sering dipakai lebih dulu. */
        private val URUTAN = listOf(2, 5, 6, 14, 3, 8, 10, 11, 12, 9, 4, 7, 13, 1)

        /** Transaksi yang baru dihapus, supaya bisa diurungkan dari layar utama. */
        var terhapus: Terhapus? = null

        /** Isi transaksi sebelum diubah, juga untuk diurungkan. */
        var diubah: Terhapus? = null

        private const val TANDA_TANGGAL = "tanggal"
    }

    /** @param ambang peringatan yang sudah dikirim sebelum dihapus atau diubah, supaya tidak dikirim dua kali setelah diurungkan */
    class Terhapus(val transaksi: Transaction, val ambang: Map<Int, Set<Int>>)

    private lateinit var binding: ActivityCatatBinding
    private lateinit var db: DBOpenHelper
    private val waktu = Calendar.getInstance()
    private var id = BARU
    private var lama: Transaction? = null
    private var rumus = ""
    private var pengeluaran = true
    private var kategori = 0
    private var pilihan: List<Kategori> = emptyList()
    private var tanggalDipilih = false
    private var kabar: Snackbar? = null

    /** Jatah hari ini setelah dikurangi yang sudah dibelanjakan. Negatif bila sudah lewat. */
    private var jatahHariIni: Long? = null

    private val pemindai = PemindaiStruk(this, ::tandaiMembaca, ::isiDariStruk) { kabari(getString(R.string.scan_failed)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(Pengaturan(this).tema)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityCatatBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.atas.hindariSistem(bawah = false)
        binding.papan.hindariSistem(atas = false)
        db = DBOpenHelper.ambil(this)
        id = intent.getIntExtra(EXTRA_ID, BARU)
        setTitle(if (id == BARU) R.string.add_transaction else R.string.edit_transaction)

        binding.akar.lepasBayangan()
        listOf(binding.kembali, binding.hapus, binding.pindai, binding.tanggal, binding.tHapus, binding.simpan).forEach { it.timbul() }
        binding.kotakNama.timbul(tinggi = TINGGI_BARIS)
        binding.kotakNama.setOnClickListener {
            binding.nama.requestFocus()
            WindowCompat.getInsetsController(window, binding.nama).show(WindowInsetsCompat.Type.ime())
        }
        binding.kembali.setOnClickListener { finish() }
        binding.hapus.isVisible = id != BARU
        binding.pindai.isVisible = id == BARU
        binding.hapus.setOnClickListener { hapus() }
        binding.pindai.setOnClickListener { pemindai.mulai() }
        binding.tanggal.setOnClickListener { pilihTanggal() }
        binding.simpan.setOnClickListener { simpan() }
        binding.nama.setOnEditorActionListener { v, aksi, _ ->
            if (aksi == EditorInfo.IME_ACTION_DONE) v.clearFocus()
            false
        }
        pasangPapan()
        // Dialog tanggal pulih sendiri setelah layar dibuat ulang, tetapi pendengarnya tidak.
        @Suppress("UNCHECKED_CAST")
        (supportFragmentManager.findFragmentByTag(TANDA_TANGGAL) as? MaterialDatePicker<Long>)?.let(::dengarkanTanggal)

        val tersimpan = savedInstanceState
        lifecycleScope.launch {
            val kini = Calendar.getInstance()
            val (transaksi, jatah, namaKategori) = withContext(Dispatchers.IO) {
                val bulan = Rentang.bulan(kini)
                BatasBulanan.siapkan(applicationContext, db, bulan)
                val total = db.daftarAnggaran(bulan).firstOrNull { it.kategori == null }
                val hariIni = db.jumlah(pengeluaran = true, rentang = Rentang.hari(kini))
                val jatah = total?.let {
                    Anggaran.sisaPerHari(
                        it.batas, it.terpakai - hariIni, 0,
                        kini.get(Calendar.DAY_OF_MONTH), kini.getActualMaximum(Calendar.DAY_OF_MONTH)
                    )
                }?.minus(hariIni)
                val transaksi = if (id == BARU) null else db.getTransaction(id)
                Triple(transaksi, jatah, transaksi?.let { db.kategori(it.category)?.nama })
            }
            if (id != BARU && transaksi == null) {
                finish()
                return@launch
            }
            lama = transaksi
            jatahHariIni = if (id == BARU) jatah else null
            if (tersimpan != null) {
                rumus = tersimpan.getString("rumus").orEmpty()
                pengeluaran = tersimpan.getBoolean("pengeluaran")
                kategori = tersimpan.getInt("kategori")
                waktu.timeInMillis = tersimpan.getLong("waktu")
                tanggalDipilih = tersimpan.getBoolean("tanggal_dipilih")
            } else if (transaksi != null) {
                rumus = if (transaksi.value > 0) transaksi.value.toString() else ""
                pengeluaran = transaksi.isExpense
                kategori = transaksi.category
                waktu.time = transaksi.date
                // Nama yang sama dengan kategorinya berarti dulu dikosongkan. Dibiarkan kosong supaya ikut bila kategorinya diganti.
                if (transaksi.title != namaKategori) binding.nama.setText(transaksi.title)
            }
            binding.jenis.atur(listOf(getString(R.string.expense), getString(R.string.income)), if (pengeluaran) 0 else 1) {
                pengeluaran = it == 0
                kategori = 0
                muatKategori()
                tampilkanNominal()
            }
            muatKategori()
            tampilkanTanggal()
            tampilkanNominal()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("rumus", rumus)
        outState.putBoolean("pengeluaran", pengeluaran)
        outState.putInt("kategori", kategori)
        outState.putLong("waktu", waktu.timeInMillis)
        outState.putBoolean("tanggal_dipilih", tanggalDipilih)
    }

    override fun onResume() {
        super.onResume()
        ikutiHariIni()
    }

    /** Selama tanggalnya tidak dipilih sendiri, transaksi baru selalu bertanggal saat ini, juga setelah lewat tengah malam. */
    private fun ikutiHariIni() {
        if (id != BARU || tanggalDipilih) return
        waktu.timeInMillis = System.currentTimeMillis()
        tampilkanTanggal()
    }

    private fun bertanggalHariIni() = Waktu.pendek(waktu.time) == Waktu.pendek(Calendar.getInstance().time)

    private fun pasangPapan() {
        val tombol = listOf(
            binding.t0 to "0", binding.t000 to "000", binding.t1 to "1", binding.t2 to "2", binding.t3 to "3",
            binding.t4 to "4", binding.t5 to "5", binding.t6 to "6", binding.t7 to "7", binding.t8 to "8", binding.t9 to "9",
            binding.tTambah to "+", binding.tKurang to "−", binding.tKali to "×", binding.tBagi to "÷"
        )
        for ((t, isi) in tombol) t.setOnClickListener {
            rumus = Kalkulator.tekan(rumus, isi)
            tampilkanNominal()
        }
        binding.tHapus.setOnClickListener {
            rumus = Kalkulator.hapus(rumus)
            tampilkanNominal()
        }
        binding.tHapus.setOnLongClickListener {
            rumus = ""
            tampilkanNominal()
            true
        }
    }

    private fun tampilkanNominal() {
        binding.nominal.text = getString(R.string.amount_shown, Kalkulator.tampil(rumus))
        val nilai = Kalkulator.hitung(rumus)
        val jatah = jatahHariIni
        binding.bantuan.text = when {
            nilai == null -> getString(R.string.cannot_calculate)
            Kalkulator.adaOperator(rumus) -> getString(R.string.result, Rupiah.format(nilai))
            !pengeluaran || jatah == null || !bertanggalHariIni() -> ""
            nilai <= jatah -> getString(R.string.left_today, Rupiah.format(jatah - nilai))
            else -> getString(R.string.over_today, Rupiah.format(nilai - jatah))
        }
    }

    private fun muatKategori() {
        val jenis = pengeluaran
        lifecycleScope.launch {
            val daftar = withContext(Dispatchers.IO) {
                val d = db.daftarKategori(jenis).sortedBy { k -> URUTAN.indexOf(k.id).let { if (it < 0) URUTAN.size else it } }
                // Data lama bisa memakai kategori dari jenis lain. Tetap ditampilkan supaya tidak hilang diam-diam.
                if (kategori == 0 || d.any { it.id == kategori }) d else listOfNotNull(db.kategori(kategori)) + d
            }
            if (jenis != pengeluaran) return@launch
            pilihan = daftar
            if (pilihan.none { it.id == kategori }) kategori = pilihan.firstOrNull()?.id ?: 0
            susunKategori()
        }
    }

    private fun susunKategori() {
        binding.kategori.removeAllViews()
        pilihan.forEachIndexed { i, k ->
            val tombol = AppCompatButton(this).apply {
                text = k.nama
                isAllCaps = false
                minWidth = dp(48f).toInt()
                minimumWidth = minWidth
                typeface = ResourcesCompat.getFont(context, R.font.rapat_tebal)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setPaddingRelative(dp(10f).toInt(), 0, dp(16f).toInt(), 0)
                setCompoundDrawablesRelative(Rupa.lencana(context, k.id, 28f), null, null, null)
                compoundDrawablePadding = dp(8f).toInt()
                setOnClickListener {
                    kategori = k.id
                    tandaiKategori()
                }
            }
            binding.kategori.addView(tombol, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT
            ).apply { if (i > 0) marginStart = dp(6f).toInt() })
        }
        tandaiKategori()
    }

    /** Menandai kategori yang dipilih dan menggulirnya sampai terlihat, misalnya saat dipilihkan dari struk. */
    private fun tandaiKategori() {
        pilihan.forEachIndexed { i, k ->
            val tombol = binding.kategori.getChildAt(i) as? AppCompatButton ?: return@forEachIndexed
            val aktif = k.id == kategori
            tombol.isSelected = aktif
            tombol.timbul(
                if (aktif) 24f else 12f,
                isi = tombol.warna(if (aktif) androidx.appcompat.R.attr.colorPrimary else R.attr.permukaanTimbul)
            )
            tombol.setTextColor(
                tombol.warna(if (aktif) com.google.android.material.R.attr.colorOnPrimary else com.google.android.material.R.attr.colorOnSurface)
            )
        }
        binding.gulirKategori.post {
            val aktif = binding.kategori.getChildAt(pilihan.indexOfFirst { it.id == kategori }) ?: return@post
            val gulir = binding.gulirKategori
            val terlihat = aktif.left >= gulir.scrollX && aktif.right <= gulir.scrollX + gulir.width - gulir.paddingLeft - gulir.paddingRight
            if (!terlihat) gulir.smoothScrollTo(aktif.left, 0)
        }
    }

    private fun pilihTanggal() {
        if (supportFragmentManager.findFragmentByTag(TANDA_TANGGAL) != null) return
        // Pemilih tanggal Material bekerja dalam UTC, jadi yang dikirim dan dibaca hanya tahun, bulan, dan harinya.
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(waktu.get(Calendar.YEAR), waktu.get(Calendar.MONTH), waktu.get(Calendar.DAY_OF_MONTH))
        }
        val kini = Calendar.getInstance()
        val hariIni = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(kini.get(Calendar.YEAR), kini.get(Calendar.MONTH), kini.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
        val dialog = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.choose_date)
            .setPositiveButtonText(R.string.choose)
            .setNegativeButtonText(R.string.cancel)
            .setSelection(utc.timeInMillis)
            .setCalendarConstraints(
                CalendarConstraints.Builder().setEnd(hariIni).setOpenAt(utc.timeInMillis)
                    .setValidator(DateValidatorPointBackward.before(hariIni)).build()
            )
            .build()
        dengarkanTanggal(dialog)
        dialog.show(supportFragmentManager, TANDA_TANGGAL)
    }

    private fun dengarkanTanggal(dialog: MaterialDatePicker<Long>) {
        dialog.addOnPositiveButtonClickListener { pilih ->
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = pilih }
            waktu.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
            tanggalDipilih = true
            tampilkanTanggal()
            tampilkanNominal()
        }
    }

    private fun tampilkanTanggal() {
        binding.tanggal.text = if (bertanggalHariIni()) getString(R.string.today) else Waktu.pendek(waktu.time)
        binding.tanggal.contentDescription = getString(R.string.date_is, binding.tanggal.text)
    }

    private fun tandaiMembaca(ke: Int, dari: Int) {
        val teks = if (dari == 1) getString(R.string.scan_reading) else getString(R.string.scan_reading_many, ke, dari)
        val tampil = kabar?.takeIf { ke > 1 && it.isShown }
        if (tampil != null) tampil.setText(teks)
        else kabar = Snackbar.make(binding.root, teks, Snackbar.LENGTH_INDEFINITE).setAnchorView(binding.gulirKategori).also { it.show() }
    }

    /** Struk yang dipindai belakangan ditambahkan ke nominal yang sudah ada, bukan menggantikannya. */
    private fun isiDariStruk(hasil: List<PembacaStruk.Hasil>) {
        kabar?.dismiss()
        if (!pengeluaran) {
            pengeluaran = true
            kategori = 0
            rumus = ""
            binding.jenis.pilih(0)
        }
        val sebelum = rumus
        val harga = mutableListOf<Long>()
        // Satu per satu, karena sebagian mungkin perlu ditanyakan dulu ke pengguna.
        fun lanjut(ke: Int) {
            val h = hasil.getOrNull(ke)
            if (h == null) {
                if (harga.isNotEmpty()) kabariStruk(hasil, harga, sebelum)
                else if (hasil.any { it.angka.isEmpty() }) kabari(getString(R.string.scan_no_total))
                return
            }
            tanyaNominal(h, if (hasil.size > 1) ke + 1 else 0) { nominal ->
                if (nominal.isNotEmpty()) {
                    if (Kalkulator.hitung(rumus) == 0L) isiKeterangan(h)
                    harga += nominal.sum()
                    rumus = Kalkulator.tambah(rumus, nominal)
                    tampilkanNominal()
                }
                lanjut(ke + 1)
            }
        }
        lanjut(0)
    }

    /** Toko, tanggal, dan kategori diambil dari struk pertama. */
    private fun isiKeterangan(hasil: PembacaStruk.Hasil) {
        hasil.toko?.let { binding.nama.setText(it) }
        hasil.tanggal?.let {
            waktu.set(it.tahun, it.bulan - 1, it.hari)
            tanggalDipilih = true
            tampilkanTanggal()
        }
        if (hasil.kategori != null) kategori = hasil.kategori
        muatKategori()
    }

    /**
     * @param nomor urutan struk untuk ditulis di judul, 0 bila hanya satu
     * @param lalu menerima harga tiap barang atau totalnya saja, kosong bila pengguna melewatinya
     */
    private fun tanyaNominal(hasil: PembacaStruk.Hasil, nomor: Int, lalu: (List<Long>) -> Unit) {
        val total = hasil.total
        val pilihan = if (total == null) hasil.angka else listOfNotNull(total, hasil.pilihanLain)
        if (pilihan.isEmpty()) return lalu(emptyList())
        if (total != null && pilihan.size == 1) return lalu(hasil.barang.ifEmpty { listOf(total) })
        val judul = getString(if (total == null) R.string.scan_pick else R.string.scan_choose)
        var dipilih = emptyList<Long>()
        tanyaPilihan(
            if (nomor == 0) judul else getString(R.string.scan_title_numbered, nomor, judul),
            pilihan.map { Pilihan(Rupiah.format(it)) },
            batal = R.string.skip,
            saatTutup = { if (!isFinishing && !isChangingConfigurations) lalu(dipilih) }
        ) { i -> dipilih = listOf(pilihan[i]) }
    }

    private fun kabariStruk(hasil: List<PembacaStruk.Hasil>, harga: List<Long>, sebelum: String) {
        val satu = hasil.singleOrNull()
        val gagal = hasil.size - harga.size
        val bertambah = Kalkulator.hitung(sebelum) != 0L
        val teks = when {
            gagal > 0 -> getString(R.string.scan_partial, harga.size, hasil.size)
            bertambah -> getString(R.string.scan_added, Rupiah.format(harga.sum()))
            satu == null -> getString(R.string.scan_many_done, harga.size)
            satu.barang.isNotEmpty() && satu.keyakinan == PembacaStruk.Keyakinan.RENDAH -> getString(R.string.scan_summed, satu.barang.size)
            satu.keyakinan != PembacaStruk.Keyakinan.TINGGI -> getString(if (satu.tanggal == null) R.string.scan_check_all else R.string.scan_check)
            satu.tanggal == null -> getString(R.string.scan_no_date)
            else -> getString(R.string.scan_done)
        }
        kabari(teks)
        // Untuk yang memotret ulang struk yang sama.
        if (bertambah) kabar?.setDuration(8000)?.setAction(R.string.scan_replace) {
            rumus = Kalkulator.tambah("", harga)
            isiKeterangan(hasil.first())
            tampilkanNominal()
        }?.show()
    }

    private fun simpan() {
        val nilai = Kalkulator.hitung(rumus)
        if (nilai == null || nilai <= 0 || nilai > Rupiah.MAKS) {
            kabari(getString(if (nilai == null) R.string.cannot_calculate else R.string.amount_required))
            return
        }
        val pilih = pilihan.firstOrNull { it.id == kategori } ?: return
        binding.simpan.isEnabled = false
        ikutiHariIni()
        val transaksi = Transaction(
            id = id, value = nilai, title = binding.nama.text.toString().trim().ifEmpty { pilih.nama },
            isExpense = pengeluaran, date = waktu.time, desc = lama?.desc.orEmpty(), category = pilih.id
        )
        lifecycleScope.launch {
            val nomor = withContext(Dispatchers.IO) {
                val sebelum = lama?.let { Terhapus(it, Pengingat.catatan(applicationContext)) }
                val n = if (id == BARU) db.insertTransaction(transaksi).toInt() else if (db.updateTransaction(transaksi)) id else BARU
                if (n != BARU) {
                    if (id != BARU) diubah = sebelum
                    Pengingat.periksa(applicationContext)
                }
                n
            }
            if (nomor == BARU) {
                binding.simpan.isEnabled = true
                kabari(getString(R.string.save_failed))
                return@launch
            }
            val pesan = if (id != BARU) getString(R.string.changed)
            else getString(if (pengeluaran) R.string.saved else R.string.saved_income, Rupiah.format(nilai), pilih.nama)
            val hasil = Intent().putExtra(EXTRA_PESAN, pesan)
            if (id == BARU) hasil.putExtra(EXTRA_ID, nomor)
            setResult(RESULT_OK, hasil)
            finish()
        }
    }

    /** Tanpa pertanyaan, karena bisa diurungkan dari layar berikutnya. */
    private fun hapus() {
        val transaksi = lama ?: return
        lifecycleScope.launch {
            val ambang = withContext(Dispatchers.IO) {
                val sebelum = Pengingat.catatan(applicationContext)
                db.deleteTransaction(transaksi.id)
                Pengingat.periksa(applicationContext)
                sebelum
            }
            terhapus = Terhapus(transaksi, ambang)
            setResult(RESULT_OK, Intent().putExtra(EXTRA_PESAN, getString(R.string.deleted, transaksi.title)))
            finish()
        }
    }

    private fun kabari(teks: String) {
        kabar = Snackbar.make(binding.root, teks, Snackbar.LENGTH_LONG).setAnchorView(binding.gulirKategori).also { it.show() }
    }
}
