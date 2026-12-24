package com.dicoding.myinsight.tampilan

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import androidx.core.graphics.ColorUtils
import com.dicoding.myinsight.R
import kotlin.math.exp

private fun sudutBulat(radiusDp: Float) = object : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) =
        outline.setRoundRect(0, 0, view.width, view.height, minOf(view.dp(radiusDp), view.height / 2f))
}

/** Latar kartu pemakaian: bagian yang terpakai berakhir dengan tepi bergelombang, seperti di Minus. */
class GelombangView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val cat = Paint(Paint.ANTI_ALIAS_FLAG)
    private val jalur = Path()
    private var bagian = 0f
    private var isi = 0
    private var dasar = 0

    init {
        outlineProvider = sudutBulat(28f)
        clipToOutline = true
    }

    fun atur(bagian: Float, isi: Int, dasar: Int) {
        this.bagian = bagian.coerceIn(0f, 1f)
        this.isi = isi
        this.dasar = dasar
        susun()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = susun()

    private fun susun() {
        jalur.reset()
        val x = width * bagian
        jalur.moveTo(0f, 0f)
        jalur.lineTo(x, 0f)
        val setengah = dp(27f)
        val ayun = if (bagian <= 0f || bagian >= 1f) 0f else dp(8f)
        var y = 0f
        var arah = 1
        while (y < height) {
            jalur.cubicTo(x + ayun * arah, y + setengah / 3, x + ayun * arah, y + setengah * 2 / 3, x, y + setengah)
            y += setengah
            arah = -arah
        }
        jalur.lineTo(0f, y)
        jalur.close()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(dasar)
        cat.color = isi
        canvas.drawPath(jalur, cat)
    }
}

class CincinView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val cat = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = dp(7f)
    }
    private val kotak = RectF()
    private var bagian = 0f

    fun atur(bagian: Float) {
        this.bagian = bagian.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val sisi = minOf(width, height).toFloat()
        val sela = cat.strokeWidth / 2 + dp(3f)
        val x = (width - sisi) / 2
        val y = (height - sisi) / 2
        kotak.set(x + sela, y + sela, x + sisi - sela, y + sisi - sela)
        cat.color = warna(com.google.android.material.R.attr.colorSurfaceContainerHighest)
        canvas.drawOval(kotak, cat)
        cat.color = warna(androidx.appcompat.R.attr.colorPrimary)
        if (bagian > 0f) canvas.drawArc(kotak, -90f, 360f * bagian, false, cat)
    }
}

class DonatView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val cat = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val kotak = RectF()
    private var irisan: List<Pair<Long, Int>> = emptyList()

    /** @param irisan pasangan jumlah dan warna */
    fun atur(irisan: List<Pair<Long, Int>>) {
        this.irisan = irisan
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val total = irisan.sumOf { it.first }
        if (total <= 0) return
        val sisi = minOf(width, height).toFloat()
        cat.strokeWidth = sisi * 0.27f
        val sela = cat.strokeWidth / 2
        val x = (width - sisi) / 2
        val y = (height - sisi) / 2
        kotak.set(x + sela, y + sela, x + sisi - sela, y + sisi - sela)
        val jeda = if (irisan.size > 1) 1.2f else 0f
        var sudut = -90f
        for ((jumlah, warna) in irisan) {
            val sapu = 360f * (jumlah.toDouble() / total).toFloat()
            cat.color = warna
            canvas.drawArc(kotak, sudut, maxOf(sapu - jeda, 0.4f), false, cat)
            sudut += sapu
        }
    }
}

class BilahView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val cat = Paint(Paint.ANTI_ALIAS_FLAG)
    private var bagian = 0f
    private var isi = 0

    fun atur(bagian: Float, isi: Int) {
        this.bagian = bagian.coerceIn(0f, 1f)
        this.isi = isi
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val r = height / 2f
        cat.color = ColorUtils.blendARGB(warna(R.attr.permukaanTimbul), warna(com.google.android.material.R.attr.colorOnSurface), 0.1f)
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, cat)
        if (bagian <= 0f) return
        cat.color = isi
        canvas.drawRoundRect(0f, 0f, maxOf(width * bagian, height.toFloat()), height.toFloat(), r, r, cat)
    }
}

/** Pengeluaran per hari sebagai bukit halus di latar kartu. Nilainya diratakan dengan hari di sekitarnya. */
class BukitView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val cat = Paint(Paint.ANTI_ALIAS_FLAG)
    private val jalur = Path()
    private var nilai: List<Double> = emptyList()
    private var dasar = 0

    init {
        outlineProvider = sudutBulat(28f)
        clipToOutline = true
    }

    fun atur(nilai: List<Long>, isi: Int, dasar: Int) {
        // Dihitung lebih rapat dari jumlah harinya, supaya lengkungnya mulus.
        this.nilai = if (nilai.size < 2) emptyList() else (0..TITIK).map { t ->
            val x = t * (nilai.size - 1).toDouble() / TITIK
            nilai.withIndex().sumOf { (hari, n) -> n * exp(-(x - hari) * (x - hari) / 10) }
        }
        this.dasar = dasar
        cat.color = isi
        susun()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = susun()

    private fun susun() {
        jalur.reset()
        val puncak = nilai.maxOrNull() ?: 0.0
        if (nilai.size < 2 || puncak <= 0 || width == 0) return
        val langkah = width.toFloat() / (nilai.size - 1)
        fun y(i: Int) = height - height * (0.10f + 0.20f * (nilai[i] / puncak).toFloat())
        jalur.moveTo(0f, height.toFloat())
        jalur.lineTo(0f, y(0))
        for (i in 1 until nilai.size) jalur.lineTo(i * langkah, y(i))
        jalur.lineTo(width.toFloat(), height.toFloat())
        jalur.close()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(dasar)
        canvas.drawPath(jalur, cat)
    }

    private companion object {
        const val TITIK = 90
    }
}
