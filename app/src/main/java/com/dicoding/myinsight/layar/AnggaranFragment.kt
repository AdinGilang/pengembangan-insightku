package com.dicoding.myinsight.layar

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.dicoding.myinsight.R
import com.dicoding.myinsight.data.BatasBulanan
import com.dicoding.myinsight.data.Kategori
import com.dicoding.myinsight.data.Pengaturan
import com.dicoding.myinsight.data.Posisi
import com.dicoding.myinsight.data.Rentang
import com.dicoding.myinsight.databinding.DialogBatasBinding
import com.dicoding.myinsight.databinding.FragmentAnggaranBinding
import com.dicoding.myinsight.databinding.ItemAnggaranBinding
import com.dicoding.myinsight.databinding.JudulDialogBinding
import com.dicoding.myinsight.inti.Anggaran
import com.dicoding.myinsight.inti.Rupiah
import com.dicoding.myinsight.inti.Saran
import com.dicoding.myinsight.inti.StatusAnggaran
import com.dicoding.myinsight.pengingat.Pengingat
import com.dicoding.myinsight.pengingat.PengingatHarian
import com.dicoding.myinsight.tampilan.PemisahRibuan
import com.dicoding.myinsight.tampilan.Pilihan
import com.dicoding.myinsight.tampilan.barisTimbul
import com.dicoding.myinsight.tampilan.barisTumpuk
import com.dicoding.myinsight.tampilan.dp
import com.dicoding.myinsight.tampilan.hindariSistem
import com.dicoding.myinsight.tampilan.lencana
import com.dicoding.myinsight.tampilan.lepasBayanganTombol
import com.dicoding.myinsight.tampilan.sebagaiSakelar
import com.dicoding.myinsight.tampilan.tanyaPilihan
import com.dicoding.myinsight.tampilan.timbul
import com.dicoding.myinsight.tampilan.warna
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Calendar

class AnggaranFragment : LayarFragment() {
    private var _binding: FragmentAnggaranBinding? = null
    private val binding get() = _binding!!
    private lateinit var pengaturan: Pengaturan

    /** Yang sedang tampil, supaya tidak disusun ulang bila tidak ada yang berubah. */
    private var tampak: Pair<Data, String>? = null

    /** Diisi saat dibuka dari kartu "Atur batas" di Beranda. */
    var langsungAtur = false

    private data class Data(val posisi: List<Posisi>, val kategori: List<Kategori>, val usulan: Long?)

    private val mintaIzin = registerForActivityResult(ActivityResultContracts.RequestPermission()) { nyalakan() }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAnggaranBinding.inflate(inflater, container, false)
        pengaturan = Pengaturan(requireContext())
        binding.root.hindariSistem(bawah = false)
        binding.kolom.hindariSistem(atas = false, samping = false)
        binding.ubah.timbul()
        binding.kartuTotal.timbul(28f)
        binding.tambahBatas.barisTimbul(0, 1)
        binding.barisIngat.barisTimbul(0, 1)
        binding.barisIngat.sebagaiSakelar(binding.ingatkan)
        binding.barisIngat.setOnClickListener { ubahIngatkan() }
        return binding.root
    }

    override fun muat() {
        val kini = Calendar.getInstance()
        val bulan = Rentang.bulan(kini)
        val konteks = requireContext().applicationContext
        muat({ db ->
            BatasBulanan.siapkan(konteks, db, bulan)
            val posisi = db.daftarAnggaran(bulan)
            val usulan = if (posisi.any { it.kategori == null }) null
            else Saran.usulanBatas(Rentang.sebelumnya(kini, 3).map { db.jumlah(pengeluaran = true, rentang = it) })
            Data(posisi, db.daftarKategori(pengeluaran = true), usulan)
        }) { tampil(it, kini) }
    }

    private fun tampil(data: Data, kini: Calendar) {
        val akhir = Pengingat.akhirBulan(kini)
        val total = data.posisi.firstOrNull { it.kategori == null }
        if (tampak != data to akhir) {
            tampak = data to akhir
            tampilkanBatas(data, total, akhir)
        }
        if (langsungAtur) {
            langsungAtur = false
            utama.setelahPindah { if (_binding != null) tanyaBatas(getString(R.string.total_limit), null, total) }
        }
        tampilkanIngatkan()
    }

    private fun tampilkanBatas(data: Data, total: Posisi?, akhir: String) {
        if (total == null) {
            binding.totalNilai.setText(R.string.set_limit)
            binding.totalKet.setText(R.string.total_none)
        } else {
            binding.totalNilai.text = if (total.sisa >= 0) Rupiah.format(total.sisa) else getString(R.string.over, Rupiah.format(-total.sisa))
            binding.totalKet.text = if (total.sisa >= 0) getString(R.string.total_left, Rupiah.format(total.batas), akhir)
            else getString(R.string.total_over, Rupiah.format(total.batas), akhir)
        }
        val lewat = total != null && total.sisa < 0
        val isi = binding.root.warna(if (lewat) com.google.android.material.R.attr.colorErrorContainer else com.google.android.material.R.attr.colorSurfaceInverse)
        val tulisan = binding.root.warna(if (lewat) com.google.android.material.R.attr.colorOnErrorContainer else com.google.android.material.R.attr.colorOnSurfaceInverse)
        binding.kartuTotal.timbul(28f, isi = isi)
        binding.totalNilai.setTextColor(tulisan)
        binding.totalKet.setTextColor(tulisan)
        binding.totalMaju.imageTintList = android.content.res.ColorStateList.valueOf(tulisan)
        binding.kartuTotal.setOnClickListener { tanyaBatas(getString(R.string.total_limit), null, total) }

        binding.kartuUsulan.isVisible = data.usulan != null
        data.usulan?.let { usulan ->
            binding.usulan.text = getString(R.string.suggest_limit, Rupiah.format(usulan))
            binding.pakaiUsulan.setOnClickListener { simpanBatas(null, usulan) }
        }

        val perKategori = data.posisi.filter { it.kategori != null }
        binding.daftar.removeAllViews()
        perKategori.forEachIndexed { i, p -> isiBaris(p, i, perKategori.size) }
        binding.daftar.isVisible = perKategori.isNotEmpty()

        binding.tambahBatas.isVisible = perKategori.isEmpty()
        binding.tambahBatas.setOnClickListener { pilihBatas(data.kategori, perKategori) }
        binding.ubah.setOnClickListener { pilihBatas(data.kategori, perKategori, total, denganTotal = true) }
    }

    private fun isiBaris(p: Posisi, posisi: Int, jumlah: Int) {
        val b = ItemAnggaranBinding.inflate(layoutInflater, binding.daftar, true)
        val nama = p.nama.orEmpty()
        val status = Anggaran.status(p.terpakai, p.batas)
        b.root.barisTumpuk(posisi, jumlah)
        p.kategori?.let { b.ikon.lencana(it) }
        b.nama.text = nama
        b.jumlah.text = getString(R.string.of_limit, Rupiah.format(p.terpakai), Rupiah.format(p.batas))
        b.pakai.atur(
            (p.terpakai.toDouble() / p.batas).toFloat(),
            when (status) {
                StatusAnggaran.LEWAT, StatusAnggaran.TERCAPAI -> ContextCompat.getColor(requireContext(), R.color.bilah_lewat)
                StatusAnggaran.MENDEKATI -> ContextCompat.getColor(requireContext(), R.color.bilah_dekat)
                else -> b.root.warna(androidx.appcompat.R.attr.colorPrimary)
            }
        )
        b.keterangan.text = when (status) {
            StatusAnggaran.LEWAT -> getString(R.string.over, Rupiah.format(-p.sisa))
            StatusAnggaran.TERCAPAI -> getString(R.string.spent_all)
            StatusAnggaran.MENDEKATI -> getString(R.string.almost, Rupiah.format(p.sisa))
            else -> getString(R.string.left, Rupiah.format(p.sisa))
        }
        if (status == StatusAnggaran.LEWAT) {
            b.keterangan.setBackgroundResource(R.drawable.b_6)
            b.keterangan.typeface = androidx.core.content.res.ResourcesCompat.getFont(requireContext(), R.font.rapat_tebal)
            b.keterangan.backgroundTintList =
                android.content.res.ColorStateList.valueOf(b.root.warna(com.google.android.material.R.attr.colorErrorContainer))
            b.keterangan.setTextColor(b.root.warna(com.google.android.material.R.attr.colorOnErrorContainer))
            val x = dp(8f)
            val y = dp(2f)
            b.keterangan.setPadding(x, y, x, y)
        }
        b.root.setOnClickListener { tanyaBatas(nama, p.kategori, p) }
    }

    private fun dp(nilai: Float) = binding.root.dp(nilai).toInt()

    /** Memilih batas mana yang diubah. Yang sudah diatur ditampilkan bersama nilainya, di urutan atas. */
    private fun pilihBatas(kategori: List<Kategori>, ada: List<Posisi>, total: Posisi? = null, denganTotal: Boolean = false) {
        class Batas(val nama: String, val kategori: Int?, val batas: Posisi?)
        val pilihan = buildList {
            if (denganTotal) add(Batas(getString(R.string.total_limit), null, total))
            ada.forEach { add(Batas(it.nama.orEmpty(), it.kategori, it)) }
            kategori.filter { k -> ada.none { it.kategori == k.id } }.forEach { add(Batas(it.nama, it.id, null)) }
        }
        requireContext().tanyaPilihan(
            getString(if (denganTotal) R.string.edit_limits else R.string.add_category_limit),
            pilihan.map { p -> Pilihan(p.nama, p.batas?.let { Rupiah.format(it.batas) }, p.kategori ?: Pilihan.TOTAL) }
        ) { i -> tanyaBatas(pilihan[i].nama, pilihan[i].kategori, pilihan[i].batas) }
    }

    private fun tanyaBatas(judul: String, kategori: Int?, lama: Posisi?) {
        val isi = DialogBatasBinding.inflate(layoutInflater)
        isi.isian.addTextChangedListener(PemisahRibuan(isi.isian))
        if (lama != null) {
            isi.isian.setText(Rupiah.angka(lama.batas))
            isi.isian.setSelection(isi.isian.text?.length ?: 0)
        }
        val kepala = JudulDialogBinding.inflate(layoutInflater)
        kepala.judul.text = judul
        kepala.ikon.lencana(kategori ?: Pilihan.TOTAL)
        val pembuat = MaterialAlertDialogBuilder(requireContext())
            .setCustomTitle(kepala.root)
            .setView(isi.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
        if (lama != null) {
            pembuat.setNeutralButton(R.string.remove_limit) { _, _ -> hapusBatas(lama) }
        }
        val dialog = pembuat.create()
        // Dipasang setelah tampil, supaya dialog tidak tertutup saat isiannya salah.
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val batas = Rupiah.urai(isi.isian.text.toString())
                if (batas == null || batas <= 0) {
                    isi.kolom.error = getString(R.string.limit_required)
                } else {
                    simpanBatas(kategori, batas)
                    dialog.dismiss()
                }
            }
            isi.isian.requestFocus()
            dialog.window?.let { WindowCompat.getInsetsController(it, isi.isian).show(WindowInsetsCompat.Type.ime()) }
        }
        dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
        dialog.lepasBayanganTombol()
    }

    private fun hapusBatas(lama: Posisi) {
        ubah { it.hapusBatas(lama.idBatas) }
        utama.kabari(lama.nama?.let { getString(R.string.limit_removed, it) } ?: getString(R.string.limit_removed_total), R.string.undo) {
            if (_binding != null) simpanBatas(lama.kategori, lama.batas)
        }
    }

    private fun simpanBatas(kategori: Int?, batas: Long) = ubah { it.aturBatas(Rentang.bulan(), kategori, batas) }

    private fun ubah(kerja: (com.dicoding.myinsight.data.DBOpenHelper) -> Unit) {
        val konteks = requireContext().applicationContext
        muat({ db ->
            kerja(db)
            Pengingat.periksa(konteks, batasBerubah = true)
        }) { muat() }
    }

    private fun ubahIngatkan() {
        if (pengaturan.ingatkan && Pengingat.diizinkan(requireContext())) {
            pengaturan.ingatkan = false
            PengingatHarian.hentikan(requireContext())
            tampilkanIngatkan()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Pengingat.diizinkan(requireContext())) {
            mintaIzin.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            nyalakan()
        }
    }

    /** Bila izinnya ditolak, pengguna diberi jalan ke setelan ponsel. */
    private fun nyalakan() {
        val konteks = requireContext().applicationContext
        if (Pengingat.diizinkan(konteks)) {
            pengaturan.ingatkan = true
            PengingatHarian.jadwalkan(konteks)
            muat({ Pengingat.periksa(konteks) }) { muat() }
        } else {
            utama.kabari(getString(R.string.remind_blocked), R.string.open_settings) {
                val tujuan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, konteks.packageName)
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + konteks.packageName))
                }
                startActivity(tujuan)
            }
        }
        tampilkanIngatkan()
    }

    private fun tampilkanIngatkan() {
        val b = _binding ?: return
        val terhalang = pengaturan.ingatkan && !Pengingat.diizinkan(requireContext())
        b.ingatkan.isChecked = pengaturan.ingatkan && !terhalang
        b.ingatKet.setText(if (terhalang) R.string.remind_blocked else R.string.remind_detail)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        tampak = null
    }
}
