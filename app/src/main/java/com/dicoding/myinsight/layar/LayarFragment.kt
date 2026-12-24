package com.dicoding.myinsight.layar

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.dicoding.myinsight.MainActivity
import com.dicoding.myinsight.data.BarisTransaksi
import com.dicoding.myinsight.data.DBOpenHelper
import com.dicoding.myinsight.data.Waktu
import com.dicoding.myinsight.R
import com.dicoding.myinsight.databinding.ItemTransaksiBinding
import com.dicoding.myinsight.inti.Rupiah
import com.dicoding.myinsight.tampilan.barisTumpuk
import com.dicoding.myinsight.tampilan.lencana
import com.dicoding.myinsight.tampilan.lepasBayangan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Dasar keempat layar utama: data dimuat di latar belakang setiap kali layar tampil. */
abstract class LayarFragment : Fragment() {
    private var pemuat: Job? = null
    protected val utama get() = requireActivity() as MainActivity

    abstract fun muat()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.lepasBayangan()
    }

    override fun onResume() {
        super.onResume()
        muat()
    }

    /** Hanya permintaan terakhir yang ditampilkan, jadi hasil lama tidak menimpa yang baru. */
    protected fun <T> muat(ambil: (DBOpenHelper) -> T, tampil: (T) -> Unit) {
        val db = DBOpenHelper.ambil(requireContext())
        pemuat?.cancel()
        pemuat = viewLifecycleOwner.lifecycleScope.launch {
            tampil(withContext(Dispatchers.IO) { ambil(db) })
        }
    }
}

/** Angka yang terlalu lebar untuk berbagi baris (huruf besar, nilai panjang) turun ke bawah tulisannya. */
fun LinearLayout.sejajarAtauTumpuk(tulisan: View, angka: TextView) {
    val lebarAngka = angka.paint.measureText(angka.text.toString())
    val tumpuk = lebarAngka > resources.displayMetrics.widthPixels * 0.36f
    orientation = if (tumpuk) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
    tulisan.layoutParams = (tulisan.layoutParams as LinearLayout.LayoutParams).apply {
        width = if (tumpuk) LinearLayout.LayoutParams.MATCH_PARENT else 0
        weight = if (tumpuk) 0f else 1f
    }
}

/** Mengisi satu baris transaksi. Dipakai di Beranda dan di daftar Transaksi. */
fun ItemTransaksiBinding.isi(t: BarisTransaksi, posisi: Int, jumlah: Int, denganTanggal: Boolean, saatKetuk: (Int) -> Unit) {
    val waktu = Waktu.dariTeks(t.date)
    val kapan = waktu?.let { if (denganTanggal && !Waktu.hariIni(it)) Waktu.hariBulan(it) else Waktu.jam(it) }
    val rincian = listOfNotNull(t.category, kapan).joinToString(", ")
    ikon.lencana(t.idKategori)
    nama.text = t.title
    keterangan.text = if (t.perluDiperiksa) root.context.getString(R.string.check_amount, rincian) else rincian
    nilai.text = Rupiah.bertanda(t.value, t.isExpense)
    badan.sejajarAtauTumpuk(tulisan, nilai)
    root.barisTumpuk(posisi, jumlah)
    root.setOnClickListener { saatKetuk(t.id) }
}
