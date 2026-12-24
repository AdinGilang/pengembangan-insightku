package com.dicoding.myinsight.layar

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.dicoding.myinsight.MainActivity
import com.dicoding.myinsight.R
import com.dicoding.myinsight.data.BarisTransaksi
import com.dicoding.myinsight.data.BatasBulanan
import com.dicoding.myinsight.data.Pengaturan
import com.dicoding.myinsight.data.Posisi
import com.dicoding.myinsight.data.Rentang
import com.dicoding.myinsight.data.Waktu
import com.dicoding.myinsight.databinding.FragmentBerandaBinding
import com.dicoding.myinsight.databinding.ItemPeringatanBinding
import com.dicoding.myinsight.databinding.ItemTransaksiBinding
import com.dicoding.myinsight.inti.Anggaran
import com.dicoding.myinsight.inti.Pesan
import com.dicoding.myinsight.inti.Rupiah
import com.dicoding.myinsight.inti.StatusAnggaran
import com.dicoding.myinsight.pengingat.Pengingat
import com.dicoding.myinsight.tampilan.Rupa
import com.dicoding.myinsight.tampilan.hindariSistem
import com.dicoding.myinsight.tampilan.timbul
import com.dicoding.myinsight.tampilan.warna
import java.util.Calendar
import kotlin.math.abs

class BerandaFragment : LayarFragment() {
    private var _binding: FragmentBerandaBinding? = null
    private val binding get() = _binding!!

    /** Yang sedang tampil, supaya tidak disusun ulang bila tidak ada yang berubah. */
    private var tampak: Pair<Data, Int>? = null

    private data class Data(val anggaran: List<Posisi>, val terpakai: Long, val hariIni: Long, val terakhir: List<BarisTransaksi>)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBerandaBinding.inflate(inflater, container, false)
        binding.root.hindariSistem(bawah = false)
        binding.kolom.hindariSistem(atas = false, samping = false)
        binding.pil.timbul()
        binding.lonceng.timbul()
        binding.mode.timbul()
        binding.setelan.timbul()
        binding.kartuBatas.timbul(28f)
        siapkanMode()
        binding.pil.setOnClickListener { utama.buka(MainActivity.ANGGARAN) }
        binding.lonceng.setOnClickListener { utama.buka(MainActivity.ANGGARAN) }
        binding.setelan.setOnClickListener { startActivity(android.content.Intent(requireContext(), PengaturanActivity::class.java)) }
        return binding.root
    }

    /** Satu ketukan untuk pindah antara terang dan gelap. Pilihan "Ikut HP" ada di Pengaturan. */
    private fun siapkanMode() {
        val gelap = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        binding.mode.setImageResource(if (gelap) R.drawable.i_terang else R.drawable.i_gelap)
        binding.mode.contentDescription = getString(if (gelap) R.string.to_light else R.string.to_dark)
        binding.mode.setOnClickListener {
            val pengaturan = Pengaturan(requireContext())
            pengaturan.mode = if (gelap) Pengaturan.TERANG else Pengaturan.GELAP
            AppCompatDelegate.setDefaultNightMode(pengaturan.modeMalam)
        }
    }

    override fun muat() {
        val kini = Calendar.getInstance()
        val bulan = Rentang.bulan(kini)
        val konteks = requireContext().applicationContext
        muat({ db ->
            BatasBulanan.siapkan(konteks, db, bulan)
            Data(
                db.daftarAnggaran(bulan), db.jumlah(pengeluaran = true, rentang = bulan),
                db.jumlah(pengeluaran = true, rentang = Rentang.hari(kini)), db.daftarTransaksi(batas = 5)
            )
        }) { tampil(it, kini) }
    }

    private fun tampil(data: Data, kini: Calendar) {
        val isi = data to kini.get(Calendar.DAY_OF_YEAR)
        if (isi == tampak) return
        tampak = isi
        val tanggal = kini.get(Calendar.DAY_OF_MONTH)
        val jumlahHari = kini.getActualMaximum(Calendar.DAY_OF_MONTH)
        val akhir = Pengingat.akhirBulan(kini)
        val total = data.anggaran.firstOrNull { it.kategori == null }

        binding.bulan.text = Waktu.bulan(kini.time)
        val jatah = total?.takeIf { it.sisa > 0 }?.let { Anggaran.sisaHariIni(it.batas, it.terpakai, data.hariIni, tanggal, jumlahHari) }
        binding.pilLabel.setText(
            when {
                total == null -> R.string.average_this_month
                jatah == null -> R.string.budget_used_up
                jatah < 0 -> R.string.today_over
                else -> R.string.today_left
            }
        )
        binding.pilNilai.text = when {
            total == null -> Rupiah.format(Anggaran.rataPerHari(data.terpakai, tanggal))
            jatah == null -> ""
            else -> Rupiah.format(abs(jatah))
        }

        tampilkanPemakaian(data.terpakai, total)
        val sisaHari = jumlahHari - tanggal + 1
        binding.batasNilai.text = total?.let { Rupiah.format(it.batas) } ?: getString(R.string.set_limit)
        binding.kartuBatas.setOnClickListener { utama.buka(MainActivity.ANGGARAN, aturBatas = total == null) }
        binding.tanggalAwal.text = Waktu.hariBulan((kini.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }.time)
        binding.tanggalAkhir.text = akhir
        binding.sisaHari.text = sisaHari.toString()
        binding.cincin.atur(sisaHari.toFloat() / jumlahHari)
        tampilkanPeringatan(data.anggaran, akhir)

        binding.daftar.removeAllViews()
        data.terakhir.forEachIndexed { i, t ->
            ItemTransaksiBinding.inflate(layoutInflater, binding.daftar, true)
                .isi(t, i, data.terakhir.size, denganTanggal = true) { utama.catat(it) }
        }
        binding.kosong.isVisible = data.terakhir.isEmpty()
        binding.judulTerakhir.isVisible = data.terakhir.isNotEmpty()
    }

    private fun tampilkanPemakaian(terpakai: Long, total: Posisi?) {
        val (isi, dasar) = when (total?.let { Anggaran.status(it.terpakai, it.batas) }) {
            StatusAnggaran.LEWAT, StatusAnggaran.TERCAPAI -> R.color.pakai_lewat to R.color.pakai_lewat_dasar
            StatusAnggaran.MENDEKATI -> R.color.pakai_dekat to R.color.pakai_dekat_dasar
            else -> R.color.pakai_aman to R.color.pakai_aman_dasar
        }
        binding.gelombang.atur(
            total?.let { (it.terpakai.toDouble() / it.batas).toFloat() } ?: 0f,
            ContextCompat.getColor(requireContext(), isi), ContextCompat.getColor(requireContext(), dasar)
        )
        binding.pakaiNilai.text = Rupiah.format(terpakai)
        binding.pakaiSisa.text = if (total == null) {
            getString(R.string.used_no_limit)
        } else if (total.sisa >= 0) {
            getString(R.string.used_left, Rupiah.format(total.sisa), (total.sisa * 100 / total.batas).toInt())
        } else {
            getString(R.string.used_over, Rupiah.format(-total.sisa))
        }
    }

    private fun tampilkanPeringatan(anggaran: List<Posisi>, akhir: String) {
        // Yang paling parah lebih dulu.
        val urut = anggaran.sortedByDescending { it.terpakai.toDouble() / it.batas }.sortedByDescending { Anggaran.status(it.terpakai, it.batas) }
        val pesan = urut.mapNotNull { p -> Pesan.anggaran(p.nama, p.batas, p.terpakai, akhir)?.let { p to it } }
        binding.titik.isVisible = pesan.isNotEmpty()
        binding.lonceng.contentDescription =
            if (pesan.isEmpty()) getString(R.string.alerts_none) else getString(R.string.alerts_some, pesan.size)
        binding.peringatan.removeAllViews()
        // Yang terparah saja. Selebihnya cukup disebut jumlahnya.
        for ((posisi, p) in pesan.take(1)) {
            val kartu = ItemPeringatanBinding.inflate(layoutInflater, binding.peringatan, true)
            kartu.judul.text = p.judul
            kartu.isi.text = if (pesan.size == 1) p.rincian else p.rincian + "\n" + getString(R.string.alerts_more, pesan.size - 1)
            // Baru mendekati batas belum semerah yang sudah habis atau lewat.
            val dekat = Anggaran.status(posisi.terpakai, posisi.batas) == StatusAnggaran.MENDEKATI
            val tulisan =
                if (dekat) ContextCompat.getColor(requireContext(), R.color.dekat_teks)
                else kartu.root.warna(com.google.android.material.R.attr.colorOnErrorContainer)
            kartu.judul.setTextColor(tulisan)
            kartu.isi.setTextColor(tulisan)
            kartu.maju.imageTintList = ColorStateList.valueOf(tulisan)
            if (posisi.kategori == null) {
                kartu.ikon.imageTintList = ColorStateList.valueOf(tulisan)
            } else {
                kartu.ikon.setImageDrawable(Rupa.lencana(requireContext(), posisi.kategori, 40f))
                kartu.ikon.imageTintList = null
            }
            kartu.root.timbul(
                28f,
                isi = if (dekat) ContextCompat.getColor(requireContext(), R.color.dekat_kartu)
                else kartu.root.warna(com.google.android.material.R.attr.colorErrorContainer)
            )
            kartu.root.setOnClickListener { utama.buka(MainActivity.ANGGARAN) }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        tampak = null
    }
}
