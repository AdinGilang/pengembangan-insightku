package com.dicoding.myinsight.layar

import android.content.res.ColorStateList
import android.os.Bundle
import android.text.TextPaint
import android.text.style.MetricAffectingSpan
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.text.buildSpannedString
import androidx.core.text.inSpans
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.lifecycle.lifecycleScope
import com.dicoding.myinsight.R
import com.dicoding.myinsight.data.DBOpenHelper
import com.dicoding.myinsight.data.JumlahKategori
import com.dicoding.myinsight.data.Posisi
import com.dicoding.myinsight.data.Rentang
import com.dicoding.myinsight.data.Waktu
import com.dicoding.myinsight.databinding.FragmentLaporanBinding
import com.dicoding.myinsight.databinding.ItemSaranBinding
import com.dicoding.myinsight.inti.Anggaran
import com.dicoding.myinsight.inti.Persen
import com.dicoding.myinsight.inti.Rupiah
import com.dicoding.myinsight.inti.Saran
import com.dicoding.myinsight.tampilan.Pilihan
import com.dicoding.myinsight.tampilan.Rupa
import com.dicoding.myinsight.tampilan.dp
import com.dicoding.myinsight.tampilan.hindariSistem
import com.dicoding.myinsight.tampilan.lencana
import com.dicoding.myinsight.tampilan.tanyaPilihan
import com.dicoding.myinsight.tampilan.timbul
import com.dicoding.myinsight.tampilan.warna
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class LaporanFragment : LayarFragment() {
    private var _binding: FragmentLaporanBinding? = null
    private val binding get() = _binding!!

    /** 0 untuk bulan ini, -1 untuk bulan lalu, dan seterusnya. */
    private var geser = 0

    /** Yang sedang tampil, supaya tidak disusun ulang bila tidak ada yang berubah. */
    private var tampak: Triple<Data, Int, Int>? = null

    private data class Data(
        val perKategori: List<JumlahKategori>,
        val perHari: List<Pair<Long, Long>>,
        val ujung: Pair<JumlahKategori, JumlahKategori>?,
        val nominal: List<Long>,
        val kepadatan: Pair<Int, Int>,
        val batas: Posisi?,
        val naik: List<Pair<JumlahKategori, Saran.Kenaikan>>
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        geser = savedInstanceState?.getInt(SIMPAN_GESER) ?: 0
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SIMPAN_GESER, geser)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLaporanBinding.inflate(inflater, container, false)
        binding.root.hindariSistem(bawah = false)
        binding.kolom.hindariSistem(atas = false, samping = false)
        binding.bulan.timbul()
        binding.bulan.setOnClickListener { pilihBulan() }
        return binding.root
    }

    override fun muat() {
        val kini = Calendar.getInstance()
        // Mulai dari tanggal 1, supaya mundur sebulan dari tanggal 31 tidak melompati bulan.
        val acuan = (kini.clone() as Calendar).apply {
            if (geser != 0) {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, geser)
            }
        }
        val bulan = Rentang.bulan(acuan)
        val jumlahHari = acuan.getActualMaximum(Calendar.DAY_OF_MONTH)
        val hariBerjalan = if (geser == 0) kini.get(Calendar.DAY_OF_MONTH) else jumlahHari
        binding.bulan.text = Waktu.bulanTahun(acuan.time)
        binding.bulan.contentDescription = getString(R.string.month_is, binding.bulan.text)

        muat({ db ->
            val perKategori = db.jumlahPerKategori(pengeluaran = true, rentang = bulan)
            val dulu = if (geser != 0) emptyList()
            else Rentang.sebelumnya(kini, 3, sampaiTanggal = hariBerjalan).map { r ->
                db.jumlahPerKategori(pengeluaran = true, rentang = r).associate { it.id to it.jumlah }
            }
            val naik = perKategori.mapNotNull { k ->
                Saran.kenaikan(k.jumlah, dulu.map { it[k.id] ?: 0L })?.let { k to it }
            }
            Data(
                perKategori, db.ujungPerHari(bulan, jumlahHari), db.ujung(bulan),
                db.nominalPengeluaran(bulan), db.kepadatan(bulan),
                db.daftarAnggaran(bulan).firstOrNull { it.kategori == null },
                naik.sortedByDescending { it.second.selisih }.take(2)
            )
        }) { tampil(it, hariBerjalan, jumlahHari) }
    }

    /** Bulan ini dan semua bulan yang punya catatan, lengkap dengan jumlah pengeluarannya. */
    private fun pilihBulan() {
        val konteks = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val kini = Calendar.getInstance()
            val isi = withContext(Dispatchers.IO) { DBOpenHelper.ambil(konteks).bulanBerisi() }.toMap()
            val bulanIni = Rentang.bulan(kini).kunci
            val pilihan = (isi.keys + bulanIni).filter { it <= bulanIni }.sortedDescending()
                .mapNotNull { kunci -> Waktu.dariTeks("$kunci-01 00:00:00")?.let { kunci to it } }
            requireContext().tanyaPilihan(getString(R.string.choose_month), pilihan.map { (kunci, awal) ->
                Pilihan(Waktu.bulanTahun(awal), getString(R.string.out_total, Rupiah.format(isi[kunci] ?: 0)))
            }) { i ->
                val awal = Calendar.getInstance().apply { time = pilihan[i].second }
                geser = (awal.get(Calendar.YEAR) - kini.get(Calendar.YEAR)) * 12 + awal.get(Calendar.MONTH) - kini.get(Calendar.MONTH)
                muat()
            }
        }
    }

    private fun tampil(d: Data, hariBerjalan: Int, jumlahHari: Int) {
        val tanda = Triple(d, hariBerjalan, geser)
        if (tanda == tampak) return
        tampak = tanda
        val total = d.perKategori.sumOf { it.jumlah }
        binding.kosong.isVisible = total == 0L
        binding.isi.isVisible = total > 0
        if (total == 0L) return

        fun warna(id: Int) = ContextCompat.getColor(requireContext(), id)
        d.ujung?.let { (kecil, besar) ->
            binding.kecilGrafik.atur(d.perHari.map { it.first }, warna(R.color.kecil), warna(R.color.kecil_dasar))
            binding.besarGrafik.atur(d.perHari.map { it.second }, warna(R.color.besar), warna(R.color.besar_dasar))
            binding.kecilNilai.text = Rupiah.format(kecil.jumlah)
            binding.kecilNama.text = kecil.nama
            binding.besarNilai.text = Rupiah.format(besar.jumlah)
            binding.besarNama.text = besar.nama
        }
        binding.banyak.text = Rupiah.angka(d.kepadatan.first.toLong())
        binding.rata.text = Rupiah.format(Anggaran.rataPerHari(total, hariBerjalan))
        binding.total.text = Rupiah.format(total)
        binding.donat.atur(d.perKategori.map { it.jumlah to Rupa.warna(it.id) })

        val persen = Persen.bagi(d.perKategori.map { it.jumlah })
        binding.cip.removeAllViews()
        d.perKategori.forEachIndexed { i, k -> binding.cip.addView(cip(k.nama, "${persen[i]}%", k.id)) }

        binding.kartuPerkiraan.isVisible = geser == 0
        if (geser == 0) tampilkanPerkiraan(d, hariBerjalan, jumlahHari)

        binding.saran.removeAllViews()
        for ((kategori, naik) in d.naik) {
            val kartu = ItemSaranBinding.inflate(layoutInflater, binding.saran, true)
            kartu.ikon.lencana(kategori.id)
            kartu.judul.text = getString(R.string.rise, kategori.nama, naik.persen)
            kartu.isi.text = getString(R.string.rise_detail, Rupiah.format(naik.selisih))
        }
    }

    private fun tampilkanPerkiraan(d: Data, hari: Int, jumlahHari: Int) {
        if (!Anggaran.cukupData(hari, d.kepadatan.first, d.kepadatan.second)) {
            binding.perkiraan.setText(R.string.estimate_wait)
            binding.perkiraanKet.setText(R.string.estimate_need)
            warnaiPerkiraan(tema(com.google.android.material.R.attr.colorSurfaceContainer), tema(com.google.android.material.R.attr.colorOnSurface))
            return
        }
        val perkiraan = Anggaran.perkiraan(d.nominal, hari, jumlahHari) / 1000 * 1000
        val lebih = d.batas?.let { perkiraan - it.batas } ?: 0
        binding.perkiraan.text = getString(R.string.estimate, Rupiah.singkat(perkiraan))
        binding.perkiraanKet.text = if (lebih > 0) getString(R.string.estimate_over, Rupiah.format(lebih), hari)
        else getString(R.string.estimate_basis, hari)
        if (lebih > 0) warnaiPerkiraan(
            ContextCompat.getColor(requireContext(), R.color.dekat_kartu), ContextCompat.getColor(requireContext(), R.color.dekat_teks)
        ) else warnaiPerkiraan(tema(com.google.android.material.R.attr.colorTertiaryContainer), tema(com.google.android.material.R.attr.colorOnTertiaryContainer))
    }

    private fun tema(atribut: Int) = binding.root.warna(atribut)

    private fun warnaiPerkiraan(kartu: Int, teks: Int) {
        binding.kartuPerkiraan.backgroundTintList = ColorStateList.valueOf(kartu)
        binding.perkiraan.setTextColor(teks)
        binding.perkiraanKet.setTextColor(teks)
    }

    /** Keterangan donat. Sengaja tanpa bidang dan bayangan, karena tidak bisa diketuk. */
    private fun cip(nama: String, persen: String, kategori: Int) = AppCompatTextView(requireContext()).apply {
        TextViewCompat.setTextAppearance(this, R.style.T_Kecil)
        textSize = 14f
        val tebal = ResourcesCompat.getFont(context, R.font.rapat_tebal)
        text = buildSpannedString {
            append(nama).append("  ")
            inSpans(object : MetricAffectingSpan() {
                override fun updateDrawState(tp: TextPaint) { tp.typeface = tebal }
                override fun updateMeasureState(tp: TextPaint) { tp.typeface = tebal }
            }) { append(persen) }
        }
        gravity = Gravity.CENTER
        minHeight = dp(30f).toInt()
        setTextColor(warna(com.google.android.material.R.attr.colorOnSurface))
        setCompoundDrawablesRelative(Rupa.lencana(context, kategori, 26f), null, null, null)
        compoundDrawablePadding = dp(6f).toInt()
        val x = dp(4f).toInt()
        setPadding(x, 0, x, 0)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        tampak = null
    }

    private companion object {
        const val SIMPAN_GESER = "geser"
    }
}
