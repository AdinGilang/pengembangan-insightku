package com.dicoding.myinsight.tampilan

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import androidx.annotation.RequiresApi
import androidx.core.graphics.ColorUtils

/**
 * Isi layar yang juga direkam, supaya bisa digambar ulang di balik [KacaLayout].
 * Bila kaca tidak dipakai, ini FrameLayout biasa.
 */
class LapisanIsi @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    private var rekaman: Any? = null

    fun mulaiMerekam() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) rekaman = Rekaman()
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        val r = rekaman
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && r is Rekaman && canvas.isHardwareAccelerated) {
            r.rekam(this, canvas) { super.dispatchDraw(it) }
        } else {
            super.dispatchDraw(canvas)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    internal fun node(): RenderNode? = (rekaman as? Rekaman)?.node?.takeIf { it.hasDisplayList() }

    @RequiresApi(Build.VERSION_CODES.S)
    private class Rekaman {
        val node = RenderNode("isi")

        inline fun rekam(v: View, canvas: Canvas, gambar: (Canvas) -> Unit) {
            node.setPosition(0, 0, v.width, v.height)
            val kanvas = node.beginRecording()
            try {
                gambar(kanvas)
            } finally {
                node.endRecording()
            }
            canvas.drawRenderNode(node)
        }
    }
}

/**
 * Bilah kaca. Android 13 ke atas: buram dan membiaskan isi di tepinya. Android 12: buram saja.
 * Selain itu, atau bila pengguna mematikannya: warna padat.
 */
class KacaLayout @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    private var sumber: LapisanIsi? = null
    private var pembias: Any? = null
    private val cat = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tepi = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pinggir = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val padat = warna(com.google.android.material.R.attr.colorSurfaceContainer)
    private val lapis = warna(com.dicoding.myinsight.R.attr.kacaLapis)
    private val gelap = ColorUtils.calculateLuminance(padat) < 0.5
    private val segarkan = ViewTreeObserver.OnScrollChangedListener { invalidate() }
    private val tataUlang = ViewTreeObserver.OnGlobalLayoutListener { invalidate() }

    init {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) =
                outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
        }
        clipToOutline = true
        setWillNotDraw(false)
    }

    fun pasang(isi: LapisanIsi, kaca: Boolean) {
        if (!kaca || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        isi.mulaiMerekam()
        sumber = isi
        pembias = Pembias()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnScrollChangedListener(segarkan)
        viewTreeObserver.addOnGlobalLayoutListener(tataUlang)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnScrollChangedListener(segarkan)
        viewTreeObserver.removeOnGlobalLayoutListener(tataUlang)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val terang = if (gelap) 82 else 230
        tepi.strokeWidth = dp(1.5f)
        pinggir.strokeWidth = dp(6f)
        pinggir.color = putih(if (gelap) 16 else 170)
        tepi.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(putih(terang), putih(terang / 5), putih(terang / 2)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
    }

    private fun putih(alfa: Int) = ColorUtils.setAlphaComponent(Color.WHITE, alfa)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = height / 2f
        val kaca = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && canvas.isHardwareAccelerated && gambarKaca(canvas)
        cat.color = if (kaca) lapis else padat
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, cat)
        if (kaca) {
            val p = pinggir.strokeWidth / 2
            canvas.drawRoundRect(p, p, width - p, height - p, radius - p, radius - p, pinggir)
            val s = tepi.strokeWidth / 2
            canvas.drawRoundRect(s, s, width - s, height - s, radius - s, radius - s, tepi)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun gambarKaca(canvas: Canvas): Boolean {
        val isi = sumber ?: return false
        val node = isi.node() ?: return false
        (pembias as? Pembias ?: return false).gambar(this, isi, node, canvas)
        return true
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private class Pembias {
        private val node = RenderNode("kaca")
        private val sini = IntArray(2)
        private val sana = IntArray(2)
        private var lebar = 0
        private var tinggi = 0

        fun gambar(v: View, isi: View, latar: RenderNode, canvas: Canvas) {
            if (v.width != lebar || v.height != tinggi) {
                lebar = v.width
                tinggi = v.height
                node.setPosition(0, 0, lebar, tinggi)
                node.setRenderEffect(efek(v))
            }
            v.getLocationInWindow(sini)
            isi.getLocationInWindow(sana)
            val kanvas = node.beginRecording()
            try {
                kanvas.drawColor(v.warna(com.google.android.material.R.attr.colorSurface))
                kanvas.translate((sana[0] - sini[0]).toFloat(), (sana[1] - sini[1]).toFloat())
                kanvas.drawRenderNode(latar)
            } finally {
                node.endRecording()
            }
            canvas.drawRenderNode(node)
        }

        private fun efek(v: View): RenderEffect {
            val pekat = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.8f) })
            val buram = RenderEffect.createColorFilterEffect(pekat, RenderEffect.createBlurEffect(v.dp(9f), v.dp(9f), Shader.TileMode.CLAMP))
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return buram
            val lensa = RuntimeShader(LENSA).apply {
                setFloatUniform("ukuran", v.width.toFloat(), v.height.toFloat())
                setFloatUniform("radius", v.height / 2f)
                setFloatUniform("tepi", v.dp(16f))
                setFloatUniform("kuat", v.dp(22f))
            }
            return RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(lensa, "isi"), buram)
        }
    }

    companion object {
        /** Membelokkan isi di dekat tepi seperti lensa cembung, dengan sedikit pemisahan warna. */
        private const val LENSA = """
uniform shader isi;
uniform float2 ukuran;
uniform float radius;
uniform float tepi;
uniform float kuat;

float jarak(float2 p) {
    float2 q = abs(p) - ukuran * 0.5 + radius;
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - radius;
}

half4 main(float2 xy) {
    float2 p = xy - ukuran * 0.5;
    float t = clamp(1.0 + jarak(p) / tepi, 0.0, 1.0);
    float lengkung = 1.0 - sqrt(1.0 - t * t);
    float2 arah = float2(jarak(p + float2(1.0, 0.0)) - jarak(p - float2(1.0, 0.0)),
                         jarak(p + float2(0.0, 1.0)) - jarak(p - float2(0.0, 1.0)));
    float2 geser = -arah / max(length(arah), 0.001) * lengkung * kuat;
    half4 warna = isi.eval(xy + geser);
    warna.r = isi.eval(xy + geser * 1.08).r;
    warna.b = isi.eval(xy + geser * 0.92).b;
    return warna;
}
"""
    }
}
