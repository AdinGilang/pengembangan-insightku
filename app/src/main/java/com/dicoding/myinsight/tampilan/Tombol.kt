package com.dicoding.myinsight.tampilan

import android.animation.AnimatorInflater
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.widget.TextViewCompat
import com.dicoding.myinsight.R

/** Tombol papan angka. Bulat penuh, lalu mengotak sebentar saat ditekan, seperti di Minus. */
class TombolAngka @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : AppCompatButton(context, attrs) {
    private val bentuk = GradientDrawable()
    private val tepi = GradientDrawable()
    private val cincin = GradientDrawable()
    private var gerak: ValueAnimator? = null
    private var radius = dp(PENUH)

    init {
        bentuk.setColor(backgroundTintList?.defaultColor ?: warna(R.attr.permukaanTimbul))
        tepi.bertepi(this)
        bentuk.cornerRadius = radius
        tepi.cornerRadius = radius
        cincin.cornerRadius = radius
        backgroundTintList = null
        val riak = ColorUtils.setAlphaComponent(currentTextColor, 31)
        background = RippleDrawable(ColorStateList.valueOf(riak), LayerDrawable(arrayOf(bentuk, tepi, cincinFokus(cincin))), null)
        clipToOutline = true
        elevation = dp(TINGGI_BARIS)
        stateListAnimator = AnimatorInflater.loadStateListAnimator(context, R.animator.timbul)
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        isAllCaps = false
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, 0)
    }

    override fun setPressed(pressed: Boolean) {
        val berubah = pressed != isPressed
        super.setPressed(pressed)
        if (berubah) menuju(if (pressed) dp(18f) else minOf(dp(PENUH), height / 2f), if (pressed) 60L else 420L)
    }

    private fun menuju(tujuan: Float, lama: Long) {
        gerak?.cancel()
        radius = minOf(radius, height / 2f)
        // Bila animasi dimatikan di setelan ponsel, ValueAnimator langsung melompat ke nilai akhir.
        gerak = ValueAnimator.ofFloat(radius, tujuan).apply {
            duration = lama
            addUpdateListener {
                radius = it.animatedValue as Float
                bentuk.cornerRadius = radius
                tepi.cornerRadius = radius
                cincin.cornerRadius = radius
                invalidateOutline()
            }
            start()
        }
    }

    private companion object {
        const val PENUH = 100f
    }
}

/** Pilihan berdampingan. Yang terpilih menjadi pil penuh. */
class Segmen @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : LinearLayout(context, attrs) {
    private var saatPilih: (Int) -> Unit = {}

    init {
        clipChildren = false
        clipToPadding = false
    }

    var terpilih = 0
        private set

    fun atur(label: List<String>, awal: Int, saatPilih: (Int) -> Unit) {
        this.saatPilih = saatPilih
        removeAllViews()
        label.forEachIndexed { i, teks ->
            val tombol = AppCompatButton(context).apply {
                text = teks
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                setPadding(dp(8f).toInt(), 0, dp(8f).toInt(), 0)
                typeface = ResourcesCompat.getFont(context, R.font.rapat_tebal)
                maxLines = 1
                val besar = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, resources.displayMetrics).toInt()
                TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this, dp(10f).toInt(), besar, 1, TypedValue.COMPLEX_UNIT_PX)
                setOnClickListener { if (i != terpilih) { pilih(i); this@Segmen.saatPilih(i) } }
            }
            addView(tombol, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { if (i > 0) marginStart = dp(3f).toInt() })
        }
        pilih(awal)
    }

    fun pilih(posisi: Int) {
        terpilih = posisi
        for (i in 0 until childCount) {
            val tombol = getChildAt(i) as AppCompatButton
            val aktif = i == posisi
            val kiri = if (aktif || i == 0) 24f else 8f
            val kanan = if (aktif || i == childCount - 1) 24f else 8f
            tombol.isSelected = aktif
            tombol.timbul(
                kiri, kanan, kanan, kiri,
                isi = warna(if (aktif) androidx.appcompat.R.attr.colorPrimary else R.attr.permukaanTimbul)
            )
            tombol.setTextColor(
                warna(if (aktif) com.google.android.material.R.attr.colorOnPrimary else com.google.android.material.R.attr.colorOnSurface)
            )
        }
    }
}
