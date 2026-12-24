package com.dicoding.myinsight

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.PathInterpolator
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.get
import androidx.core.view.isVisible
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.dicoding.myinsight.data.DBOpenHelper
import com.dicoding.myinsight.data.Pengaturan
import com.dicoding.myinsight.databinding.ActivityMainBinding
import com.dicoding.myinsight.databinding.ItemMenuBinding
import com.dicoding.myinsight.layar.AnggaranFragment
import com.dicoding.myinsight.layar.BerandaFragment
import com.dicoding.myinsight.layar.CatatActivity
import com.dicoding.myinsight.layar.LaporanFragment
import com.dicoding.myinsight.layar.LayarFragment
import com.dicoding.myinsight.layar.TransaksiFragment
import com.dicoding.myinsight.pengingat.Pengingat
import com.dicoding.myinsight.pengingat.PengingatHarian
import com.dicoding.myinsight.tampilan.bidang
import com.dicoding.myinsight.tampilan.dp
import com.dicoding.myinsight.tampilan.hindariSistem
import com.dicoding.myinsight.tampilan.sebagaiTombol
import com.dicoding.myinsight.tampilan.timbul
import com.dicoding.myinsight.tampilan.warna
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

class MainActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TUJUAN = "tujuan"
        const val BERANDA = 0
        const val TRANSAKSI = 1
        const val ANGGARAN = 2
        const val LAPORAN = 3

        private const val TANDA_LAYAR = "layar"
        private const val LAMA_PINDAH = 280L
    }

    private data class Menu(val nama: Int, val ikon: Int)

    private val menu = listOf(
        Menu(R.string.home, R.drawable.i_beranda),
        Menu(R.string.transactions, R.drawable.i_transaksi),
        Menu(R.string.budget, R.drawable.i_anggaran),
        Menu(R.string.report, R.drawable.i_laporan)
    )

    private lateinit var binding: ActivityMainBinding
    private lateinit var pengaturan: Pengaturan
    private var tema = 0
    private var kaca = true
    private var saatPindah: (Int) -> Unit = {}
    private var terbuka = -1

    /** Perpindahan layar yang sedang berjalan. */
    private var gerak: ValueAnimator? = null
    private val setelahPindah = mutableListOf<() -> Unit>()

    /** Seberapa menyala tiap menu, 0 sampai 1. */
    private val nyala = FloatArray(menu.size)

    private val peluncur = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { hasil ->
        val data = hasil.data
        if (hasil.resultCode == Activity.RESULT_OK && data != null) tampilkanHasil(data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        pengaturan = Pengaturan(this)
        tema = pengaturan.tema
        kaca = pengaturan.kaca
        setTheme(tema)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.bilah.hindariSistem(atas = false)
        binding.kaca.pasang(binding.isi, kaca)
        binding.tambah.timbul(tinggi = 8f)
        binding.tambah.setOnClickListener { catat(null) }

        menu.forEachIndexed { i, m ->
            val item = ItemMenuBinding.inflate(layoutInflater, binding.menu, true)
            item.nama.setText(m.nama)
            item.ikon.setImageResource(m.ikon)
            item.root.background = item.root.bidang(android.graphics.Color.TRANSPARENT, 28f)
            item.root.sebagaiTombol()
            item.root.setOnClickListener { buka(i) }
        }
        binding.menu.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> if (gerak == null) letakkanTanda() }
        val kembali = onBackPressedDispatcher.addCallback(this, enabled = false) { buka(BERANDA) }
        saatPindah = { kembali.isEnabled = it != BERANDA }
        // Jadwal tidak ikut pulih dari cadangan, sedangkan pilihannya ikut.
        if (Pengingat.aktif(this)) PengingatHarian.jadwalkan(this, ulang = false)
        if (savedInstanceState == null) {
            buka(intent.getIntExtra(EXTRA_TUJUAN, BERANDA))
        } else {
            terbuka = savedInstanceState.getInt(EXTRA_TUJUAN)
            saatPindah(terbuka)
            rapikan()
        }
    }

    override fun onStart() {
        super.onStart()
        // Setelah aktivitas dibuat ulang, semua layar yang pernah dibuka ikut pulih dalam keadaan terlihat.
        if (gerak == null) rapikan()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasExtra(EXTRA_TUJUAN)) buka(intent.getIntExtra(EXTRA_TUJUAN, BERANDA))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(EXTRA_TUJUAN, terbuka)
    }

    override fun onResume() {
        super.onResume()
        // Warna atau kaca baru diubah di Pengaturan.
        if (tema != pengaturan.tema || kaca != pengaturan.kaca) recreate()
    }

    private fun layar(posisi: Int) = supportFragmentManager.findFragmentByTag(TANDA_LAYAR + posisi) as? LayarFragment

    /**
     * Layar yang pernah dibuka disimpan, jadi posisi gulir, pencarian, dan bulan yang dipilih tetap ada saat kembali.
     * Hanya layar yang tampil yang berstatus RESUMED, supaya datanya dimuat ulang tiap kali dibuka.
     *
     * @param aturBatas langsung menanyakan batas total begitu layar Anggaran terbuka
     */
    fun buka(tujuan: Int, aturBatas: Boolean = false) {
        if (tujuan == terbuka) return
        val asal = terbuka
        val lama = layar(asal)
        val dikenal = layar(tujuan)
        val baru = dikenal ?: when (tujuan) {
            TRANSAKSI -> TransaksiFragment()
            ANGGARAN -> AnggaranFragment()
            LAPORAN -> LaporanFragment()
            else -> BerandaFragment()
        }
        if (baru is AnggaranFragment) baru.langsungAtur = aturBatas
        currentFocus?.clearFocus()
        WindowCompat.getInsetsController(window, binding.root).hide(WindowInsetsCompat.Type.ime())
        supportFragmentManager.commitNow {
            setReorderingAllowed(true)
            if (dikenal == null) add(R.id.wadah, baru, TANDA_LAYAR + tujuan)
            if (lama != null) setMaxLifecycle(lama, Lifecycle.State.STARTED)
            setMaxLifecycle(baru, Lifecycle.State.RESUMED)
        }
        terbuka = tujuan
        saatPindah(tujuan)
        val masuk = baru.view
        if (masuk == null || lama?.view == null) rapikan() else pindahkan(masuk, if (tujuan > asal) 1 else -1, baru = dikenal == null)
    }

    /**
     * Isi bergeser pendek ke arah menu yang diketuk sambil berganti pudar, dan penandanya meluncur ke menu itu.
     * Bila menu lain diketuk sebelum selesai, gerak berikutnya mulai dari keadaan saat itu, jadi tidak melompat.
     */
    private fun pindahkan(masuk: View, arah: Int, baru: Boolean) {
        gerak?.run { removeAllListeners(); removeAllUpdateListeners(); cancel() }
        setelahPindah.clear()
        // Saat ketukannya beruntun, yang memudar adalah layar yang masih paling jelas, supaya tidak ada kedipan kosong.
        val terlihat = menu.indices.mapNotNull { layar(it)?.view }.filter { it !== masuk && it.isVisible }
        val keluar = terlihat.maxBy { it.alpha }
        terlihat.forEach { if (it !== keluar) sembunyikan(it) }

        val jarak = dp(56f) * if (binding.root.layoutDirection == View.LAYOUT_DIRECTION_RTL) -arah else arah
        if (baru || !masuk.isVisible) {
            masuk.alpha = 0f
            masuk.translationX = jarak
        }
        masuk.isVisible = true
        // Selama bergerak isinya diam, jadi cukup digambar sekali.
        masuk.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        keluar.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        // Sentuhan selama pergantian jatuh ke layar yang datang.
        masuk.translationZ = 1f
        keluar.translationZ = 0f
        val xMasuk = masuk.translationX
        val aMasuk = masuk.alpha
        val xKeluar = keluar.translationX
        val aKeluar = keluar.alpha
        val xTanda = binding.tanda.translationX
        val nyalaAwal = nyala.copyOf()
        val lengkung = PathInterpolator(0.3f, 0f, 0.1f, 1f)
        val ini = ValueAnimator.ofFloat(0f, 1f)
        ini.duration = LAMA_PINDAH
        ini.interpolator = null
        ini.addUpdateListener {
            val f = it.animatedFraction
            val g = lengkung.getInterpolation(f)
            masuk.translationX = xMasuk * (1 - g)
            masuk.alpha = aMasuk + (1 - aMasuk) * ((f - 0.15f) / 0.5f).coerceIn(0f, 1f)
            keluar.translationX = xKeluar + (-jarak - xKeluar) * g
            keluar.alpha = aKeluar * (1 - f / 0.4f).coerceIn(0f, 1f)
            binding.tanda.translationX = xTanda + (letakTanda() - xTanda) * g
            for (i in nyala.indices) nyala[i] = nyalaAwal[i] + ((if (i == terbuka) 1f else 0f) - nyalaAwal[i]) * g
            warnaiMenu(denyut = sin(f * PI).toFloat())
            // Kaca merekam ulang isi di baliknya hanya bila diminta.
            binding.kaca.invalidate()
            if (f >= 1f) selesaiPindah()
        }
        gerak = ini
        // Layar yang baru dibuat ditata dulu, supaya beratnya tidak memakan waktu animasi.
        if (baru) masuk.doOnPreDraw { if (gerak === ini) ini.start() } else ini.start()
    }

    private fun selesaiPindah() {
        gerak = null
        rapikan()
        val antrean = setelahPindah.toList()
        setelahPindah.clear()
        antrean.forEach { it() }
    }

    /** Menjalankan [kerja] sekarang, atau begitu perpindahan layar selesai. */
    fun setelahPindah(kerja: () -> Unit) {
        if (gerak == null) kerja() else setelahPindah += kerja
    }

    /** Keadaan diam: hanya layar yang terbuka yang terlihat. */
    private fun rapikan() {
        for (i in menu.indices) {
            nyala[i] = if (i == terbuka) 1f else 0f
            binding.menu[i].isSelected = i == terbuka
            val v = layar(i)?.view ?: continue
            if (i == terbuka) {
                v.isVisible = true
                v.alpha = 1f
                v.translationX = 0f
                v.translationZ = 0f
                v.setLayerType(View.LAYER_TYPE_NONE, null)
            } else {
                sembunyikan(v)
            }
        }
        letakkanTanda()
        warnaiMenu(denyut = 0f)
        binding.kaca.invalidate()
    }

    private fun sembunyikan(v: View) {
        v.isVisible = false
        v.alpha = 1f
        v.translationX = 0f
        v.translationZ = 0f
        v.setLayerType(View.LAYER_TYPE_NONE, null)
    }

    private fun letakTanda() = (binding.menu[terbuka].left - binding.menu[0].left).toFloat()

    private fun letakkanTanda() {
        if (terbuka >= 0) binding.tanda.translationX = letakTanda()
    }

    private fun warnaiMenu(denyut: Float) {
        val mati = binding.menu.warna(com.google.android.material.R.attr.colorOnSurface)
        val hidup = binding.menu.warna(com.google.android.material.R.attr.colorOnPrimaryContainer)
        for (i in menu.indices) {
            val b = ItemMenuBinding.bind(binding.menu[i])
            val warna = ColorUtils.blendARGB(mati, hidup, nyala[i].coerceIn(0f, 1f))
            b.ikon.setColorFilter(warna)
            b.nama.setTextColor(warna)
            val besar = if (i == terbuka) 1f + 0.14f * denyut else 1f
            b.ikon.scaleX = besar
            b.ikon.scaleY = besar
        }
    }

    /** @param id transaksi yang diubah, atau null untuk mencatat yang baru */
    fun catat(id: Int?) {
        val tujuan = Intent(this, CatatActivity::class.java)
        if (id != null) tujuan.putExtra(CatatActivity.EXTRA_ID, id)
        peluncur.launch(tujuan)
    }

    private fun tampilkanHasil(data: Intent) {
        val pesan = data.getStringExtra(CatatActivity.EXTRA_PESAN) ?: return
        val baru = data.getIntExtra(CatatActivity.EXTRA_ID, -1)
        val terhapus = CatatActivity.terhapus.also { CatatActivity.terhapus = null }
        val diubah = CatatActivity.diubah.also { CatatActivity.diubah = null }
        when {
            terhapus != null -> kabari(pesan, R.string.undo) {
                ubahData {
                    it.insertTransaction(terhapus.transaksi)
                    Pengingat.pulihkan(applicationContext, terhapus.ambang)
                }
            }
            diubah != null -> kabari(pesan, R.string.undo) {
                ubahData {
                    it.updateTransaction(diubah.transaksi)
                    Pengingat.pulihkan(applicationContext, diubah.ambang)
                }
            }
            baru != -1 -> kabari(pesan, R.string.undo) { ubahData { it.deleteTransaction(baru) } }
            else -> kabari(pesan)
        }
    }

    private fun ubahData(kerja: (DBOpenHelper) -> Unit) {
        val db = DBOpenHelper.ambil(this)
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                kerja(db)
                Pengingat.periksa(applicationContext)
            }
            layar(terbuka)?.muat()
        }
    }

    fun kabari(teks: String, tombol: Int? = null, kerja: () -> Unit = {}) {
        val kabar = Snackbar.make(binding.root, teks, Snackbar.LENGTH_LONG).setAnchorView(binding.bilah as View)
        if (tombol != null) kabar.setAction(tombol) { kerja() }
        kabar.show()
    }
}
