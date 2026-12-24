package com.dicoding.myinsight.layar

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.dicoding.myinsight.R
import com.dicoding.myinsight.data.BarisTransaksi
import com.dicoding.myinsight.data.Waktu
import com.dicoding.myinsight.databinding.FragmentTransaksiBinding
import com.dicoding.myinsight.databinding.ItemHariBinding
import com.dicoding.myinsight.databinding.ItemTransaksiBinding
import com.dicoding.myinsight.inti.Rupiah
import com.dicoding.myinsight.tampilan.TINGGI_BARIS
import com.dicoding.myinsight.tampilan.hindariSistem
import com.dicoding.myinsight.tampilan.timbul
import java.util.Calendar

class TransaksiFragment : LayarFragment() {
    private var _binding: FragmentTransaksiBinding? = null
    private val binding get() = _binding!!
    private var semua: List<BarisTransaksi>? = null
    private var hari = 0
    private val adapter = Adapter { utama.catat(it) }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTransaksiBinding.inflate(inflater, container, false)
        binding.kolom.hindariSistem(bawah = false)
        binding.daftar.hindariSistem(atas = false, samping = false)
        binding.daftar.layoutManager = LinearLayoutManager(requireContext())
        binding.daftar.adapter = adapter
        binding.saring.atur(listOf(getString(R.string.all), getString(R.string.out), getString(R.string.in_)), savedInstanceState?.getInt(SIMPAN_SARING) ?: 0) {
            saring()
        }
        binding.kotakCari.timbul(tinggi = TINGGI_BARIS)
        binding.bersihkan.timbul(tinggi = TINGGI_BARIS)
        binding.kotakCari.setOnClickListener {
            binding.cari.requestFocus()
            jendela()?.show(WindowInsetsCompat.Type.ime())
        }
        binding.bersihkan.setOnClickListener { binding.cari.text = null }
        binding.cari.doAfterTextChanged {
            binding.bersihkan.isVisible = !it.isNullOrEmpty()
            saring()
        }
        binding.cari.setOnEditorActionListener { v, aksi, _ ->
            if (aksi == EditorInfo.IME_ACTION_SEARCH) {
                v.clearFocus()
                jendela()?.hide(WindowInsetsCompat.Type.ime())
            }
            aksi == EditorInfo.IME_ACTION_SEARCH
        }
        return binding.root
    }

    private fun jendela() = activity?.window?.let { WindowCompat.getInsetsController(it, binding.cari) }

    override fun muat() = muat({ db -> db.daftarTransaksi() }) {
        // Tidak disusun ulang bila tidak ada yang berubah. Hari ikut diperiksa karena judulnya memakai "Hari ini".
        val kini = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        if (it != semua || kini != hari) {
            semua = it
            hari = kini
            saring()
        }
    }

    private fun saring() {
        val b = _binding ?: return
        val semua = semua ?: return
        val kata = b.cari.text.toString().trim()
        val hasil = semua.filter {
            (b.saring.terpilih == 0 || it.isExpense == (b.saring.terpilih == 1)) &&
                (kata.isEmpty() || it.title.contains(kata, ignoreCase = true) || it.category.contains(kata, ignoreCase = true))
        }
        adapter.ganti(hasil)
        b.kosong.isVisible = hasil.isEmpty()
        b.kosong.setText(
            when {
                semua.isEmpty() -> R.string.list_empty
                kata.isNotEmpty() -> if (b.saring.terpilih == 0) R.string.search_empty_all else R.string.search_empty
                b.saring.terpilih == 1 -> R.string.out_empty
                else -> R.string.in_empty
            }
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        _binding?.let { outState.putInt(SIMPAN_SARING, it.saring.terpilih) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        semua = null
    }

    private companion object {
        const val SIMPAN_SARING = "saring"
    }

    private sealed class Baris {
        class Hari(val nama: String, val keluar: Long) : Baris()
        class Isi(val transaksi: BarisTransaksi, val posisi: Int, val jumlah: Int) : Baris()
    }

    private class Adapter(private val saatKetuk: (Int) -> Unit) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private var baris: List<Baris> = emptyList()

        fun ganti(data: List<BarisTransaksi>) {
            baris = data.groupBy { it.date.take(10) }.flatMap { (_, isi) ->
                val waktu = Waktu.dariTeks(isi[0].date)
                val judul = Baris.Hari(
                    waktu?.let { Waktu.hari(it) } ?: isi[0].date, isi.filter { it.isExpense }.sumOf { it.value }
                )
                listOf(judul) + isi.mapIndexed { i, t -> Baris.Isi(t, i, isi.size) }
            }
            notifyDataSetChanged()
        }

        override fun getItemCount() = baris.size
        override fun getItemViewType(position: Int) = if (baris[position] is Baris.Hari) 0 else 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val alat = LayoutInflater.from(parent.context)
            return if (viewType == 0) PemegangHari(ItemHariBinding.inflate(alat, parent, false))
            else PemegangIsi(ItemTransaksiBinding.inflate(alat, parent, false))
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val b = baris[position]) {
                is Baris.Hari -> (holder as PemegangHari).binding.apply {
                    hari.text = b.nama
                    total.text = if (b.keluar > 0) root.context.getString(R.string.out_total, Rupiah.format(b.keluar)) else ""
                    root.sejajarAtauTumpuk(hari, total)
                }
                is Baris.Isi -> (holder as PemegangIsi).binding.isi(b.transaksi, b.posisi, b.jumlah, denganTanggal = false, saatKetuk)
            }
        }

        private class PemegangHari(val binding: ItemHariBinding) : RecyclerView.ViewHolder(binding.root)
        private class PemegangIsi(val binding: ItemTransaksiBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
