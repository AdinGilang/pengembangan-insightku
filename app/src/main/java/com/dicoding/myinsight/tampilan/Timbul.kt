package com.dicoding.myinsight.tampilan

import android.animation.AnimatorInflater
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.Switch
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.RecyclerView
import com.dicoding.myinsight.R

/** Tinggi bayangan tombol dan kartu yang bisa diketuk, dalam dp. */
const val TINGGI_TOMBOL = 3f

/** Untuk benda yang banyak dan rapat, seperti baris daftar dan papan angka. */
const val TINGGI_BARIS = 1.5f

/**
 * Satu-satunya rupa untuk benda yang bisa diketuk: permukaan yang lebih terang, tepi tipis, bayangan, riak,
 * lalu tenggelam saat ditekan. Benda yang tidak bisa diketuk tidak memakainya, supaya bedanya terlihat.
 *
 * @param sudut satu nilai untuk semua sudut, atau empat: kiri atas, kanan atas, kanan bawah, kiri bawah
 * @param isi warna permukaan. Bila tidak diisi, dipakai backgroundTint dari layout.
 */
fun View.timbul(vararg sudut: Float, isi: Int? = null, tinggi: Float = TINGGI_TOMBOL) {
    val warna = isi ?: backgroundTintList?.defaultColor ?: warna(R.attr.permukaanTimbul)
    backgroundTintList = null
    background = bidangTimbul(warna, *(if (sudut.isEmpty()) floatArrayOf(PENUH) else sudut))
    elevation = dp(tinggi)
    stateListAnimator = AnimatorInflater.loadStateListAnimator(context, R.animator.timbul)
    sebagaiTombol()
}

/** Baris daftar bertumpuk gaya Minus: ujungnya bersudut 16, sambungannya 4. */
fun View.barisTimbul(posisi: Int, jumlah: Int) {
    val atas = if (posisi == 0) 16f else 4f
    val bawah = if (posisi == jumlah - 1) 16f else 4f
    timbul(atas, atas, bawah, bawah, isi = warna(R.attr.permukaanTimbul), tinggi = TINGGI_BARIS)
}

/** [barisTimbul] ditambah sela antarbaris. */
fun View.barisTumpuk(posisi: Int, jumlah: Int) {
    barisTimbul(posisi, jumlah)
    val jarak = layoutParams
    if (jarak is ViewGroup.MarginLayoutParams) jarak.topMargin = if (posisi == 0) 0 else dp(3f).toInt()
}

/** Kartu dan baris dibacakan TalkBack sebagai tombol. */
fun View.sebagaiTombol() {
    if (this is Button || this is ImageButton) return
    ViewCompat.setAccessibilityDelegate(this, object : AccessibilityDelegateCompat() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.className = Button::class.java.name
        }
    })
}

/** Baris yang seluruhnya mengubah [sakelar] di dalamnya. */
fun View.sebagaiSakelar(sakelar: CompoundButton) = ViewCompat.setAccessibilityDelegate(this, object : AccessibilityDelegateCompat() {
    override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
        super.onInitializeAccessibilityNodeInfo(host, info)
        info.className = Switch::class.java.name
        info.isCheckable = true
        info.isChecked = sakelar.isChecked
    }
})

/** Cincin tebal saat benda dipilih dengan keyboard. Tidak muncul saat disentuh. */
fun View.cincinFokus(bentuk: GradientDrawable): Drawable = StateListDrawable().apply {
    bentuk.setColor(Color.TRANSPARENT)
    bentuk.setStroke(dp(3f).toInt(), warna(com.google.android.material.R.attr.colorOnSurface))
    addState(intArrayOf(android.R.attr.state_focused), bentuk)
}

/** Bidang bersudut bulat yang beriak saat disentuh. */
fun View.bidang(isi: Int, vararg sudut: Float): Drawable = beriak(bentuk(sudut).apply { setColor(isi) }, sudut)

private fun View.bidangTimbul(isi: Int, vararg sudut: Float): Drawable =
    beriak(LayerDrawable(arrayOf(bentuk(sudut).apply { setColor(isi) }, bentuk(sudut).apply { bertepi(this@bidangTimbul) })), sudut)

/** Tepi tipis: gelap samar di mode terang, terang samar di mode gelap, tempat bayangan hampir tidak terlihat. */
fun GradientDrawable.bertepi(v: View) {
    setColor(Color.TRANSPARENT)
    setStroke(v.dp(1f).toInt().coerceAtLeast(1), ContextCompat.getColor(v.context, R.color.tepi_timbul))
}

private fun View.beriak(isi: Drawable, sudut: FloatArray): Drawable {
    val riak = ColorUtils.setAlphaComponent(warna(com.google.android.material.R.attr.colorOnSurface), 36)
    return RippleDrawable(ColorStateList.valueOf(riak), LayerDrawable(arrayOf(isi, cincinFokus(bentuk(sudut)))), bentuk(sudut).apply { setColor(Color.WHITE) })
}

private fun View.bentuk(sudut: FloatArray) = GradientDrawable().apply {
    if (sudut.size == 1) cornerRadius = dp(sudut[0]) else cornerRadii = FloatArray(8) { dp(sudut[it / 2]) }
}

/** Induk biasanya memotong bayangan anaknya. Dilepas di semua tingkat, kecuali yang memang harus memotong isi yang digulir. */
fun View.lepasBayangan() {
    if (this !is ViewGroup || this is RecyclerView || this is KacaLayout) return
    clipChildren = false
    if (this !is NestedScrollView && this !is HorizontalScrollView) clipToPadding = false
    for (i in 0 until childCount) getChildAt(i).lepasBayangan()
}

private const val PENUH = 100f
