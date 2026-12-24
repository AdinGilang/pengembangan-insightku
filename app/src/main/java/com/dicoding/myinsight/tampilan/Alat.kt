package com.dicoding.myinsight.tampilan

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.updatePadding
import com.dicoding.myinsight.R
import com.dicoding.myinsight.inti.Rupiah
import com.google.android.material.color.MaterialColors

fun Context.dp(nilai: Float): Float = nilai * resources.displayMetrics.density
fun View.dp(nilai: Float): Float = context.dp(nilai)

/** Warna dari tema yang sedang dipakai. */
fun View.warna(atribut: Int): Int = MaterialColors.getColor(this, atribut)

/** Memberi jarak dari bilah status, bilah navigasi, dan takik kamera. */
fun View.hindariSistem(atas: Boolean = true, bawah: Boolean = true, samping: Boolean = true) {
    val asal = intArrayOf(paddingLeft, paddingTop, paddingRight, paddingBottom)
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, sisipan ->
        val s = sisipan.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        v.updatePadding(
            left = asal[0] + if (samping) s.left else 0,
            top = asal[1] + if (atas) s.top else 0,
            right = asal[2] + if (samping) s.right else 0,
            bottom = asal[3] + if (bawah) s.bottom else 0
        )
        sisipan
    }
    // Layar yang dibuka belakangan tidak otomatis mendapat jarak ini, jadi diminta sendiri.
    doOnAttach { ViewCompat.requestApplyInsets(it) }
}

/** Ikon dan warna tiap kategori, sesuai nomornya di Skema. */
object Rupa {
    private val IKON = intArrayOf(
        R.drawable.i_k1, R.drawable.i_k2, R.drawable.i_k3, R.drawable.i_k4, R.drawable.i_k5, R.drawable.i_k6,
        R.drawable.i_k7, R.drawable.i_k8, R.drawable.i_k9, R.drawable.i_k10, R.drawable.i_k11, R.drawable.i_k12,
        R.drawable.i_k13, R.drawable.i_k14, R.drawable.i_k15, R.drawable.i_k16, R.drawable.i_k17
    )
    private val WARNA = longArrayOf(
        0xFFC9C3B4, 0xFFF2839A, 0xFFD58BE0, 0xFFE8CF5A, 0xFF8E9BF5, 0xFF5CC2D2, 0xFFB79C86, 0xFF86CF6E, 0xFF6FB1F0,
        0xFFF29BC4, 0xFFF0C08A, 0xFF9DB4C0, 0xFF56C7A4, 0xFFF0A35A, 0xFF86CF6E, 0xFFA8D86E, 0xFF7CC8B0
    )

    fun ikon(kategori: Int): Int = IKON.getOrElse(kategori - 1) { IKON[0] }
    fun warna(kategori: Int): Int = WARNA.getOrElse(kategori - 1) { WARNA[0] }.toInt()

    /** Lencana bulat ukuran kecil, untuk ditaruh di sebelah tulisan. */
    fun lencana(context: Context, kategori: Int, ukuran: Float): Drawable {
        val ikon = AppCompatResources.getDrawable(context, ikon(kategori))!!.mutate()
        ikon.setTint(ContextCompat.getColor(context, R.color.ikon_kategori))
        val sisi = context.dp(ukuran).toInt()
        val isi = (sisi * 0.6f).toInt()
        return LayerDrawable(arrayOf(GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(warna(kategori)) }, ikon)).apply {
            setLayerSize(0, sisi, sisi)
            setLayerSize(1, isi, isi)
            setLayerGravity(1, Gravity.CENTER)
            setBounds(0, 0, sisi, sisi)
        }
    }
}

/** Lencana kategori seperti di daftar transaksi. [Pilihan.TOTAL] memakai ikon menu Anggaran. */
fun ImageView.lencana(kategori: Int) {
    val total = kategori == Pilihan.TOTAL
    setImageResource(if (total) R.drawable.i_anggaran else Rupa.ikon(kategori))
    backgroundTintList = ColorStateList.valueOf(
        if (total) warna(com.google.android.material.R.attr.colorPrimaryContainer) else Rupa.warna(kategori)
    )
    imageTintList = ColorStateList.valueOf(
        if (total) warna(com.google.android.material.R.attr.colorOnPrimaryContainer) else ContextCompat.getColor(context, R.color.ikon_kategori)
    )
}

/** Menulis titik ribuan saat pengguna mengetik: 25000 langsung menjadi 25.000. */
class PemisahRibuan(private val kolom: EditText) : TextWatcher {
    private var sibuk = false

    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

    override fun afterTextChanged(s: Editable?) {
        if (sibuk || s == null) return
        val teks = s.toString()
        val digit = teks.filter { it in '0'..'9' }.trimStart('0').take(12)
        val rapi = if (digit.isEmpty()) "" else Rupiah.angka(digit.toLong())
        if (rapi == teks) return
        // Kursor dihitung dari kanan supaya tetap di tempatnya walau titik bertambah.
        val dariKanan = teks.length - kolom.selectionEnd.coerceAtLeast(0)
        sibuk = true
        // setText memutus sambungan papan ketik, sehingga angka yang diketik cepat bisa hilang.
        s.replace(0, s.length, rapi)
        kolom.setSelection((s.length - dariKanan).coerceIn(0, s.length))
        sibuk = false
    }
}
