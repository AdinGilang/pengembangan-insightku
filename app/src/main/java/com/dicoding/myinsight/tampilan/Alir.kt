package com.dicoding.myinsight.tampilan

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup

/** Deretan yang turun ke baris berikutnya bila tidak muat. Tiap barisnya di tengah. */
class Alir @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : ViewGroup(context, attrs) {
    private val sela = dp(8f).toInt()

    private fun baris(lebar: Int): List<List<View>> {
        val hasil = mutableListOf<MutableList<View>>()
        var terisi = 0
        for (i in 0 until childCount) {
            val anak = getChildAt(i)
            if (hasil.isEmpty() || terisi + sela + anak.measuredWidth > lebar) {
                hasil.add(mutableListOf(anak))
                terisi = anak.measuredWidth
            } else {
                hasil.last().add(anak)
                terisi += sela + anak.measuredWidth
            }
        }
        return hasil
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val lebar = MeasureSpec.getSize(widthMeasureSpec)
        val anak = MeasureSpec.makeMeasureSpec(lebar, MeasureSpec.AT_MOST)
        for (i in 0 until childCount) getChildAt(i).measure(anak, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val b = baris(lebar)
        setMeasuredDimension(lebar, b.sumOf { x -> x.maxOf { it.measuredHeight } } + sela * maxOf(b.size - 1, 0))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        var y = 0
        for (isi in baris(width)) {
            var x = (width - isi.sumOf { it.measuredWidth } - sela * (isi.size - 1)) / 2
            for (anak in isi) {
                anak.layout(x, y, x + anak.measuredWidth, y + anak.measuredHeight)
                x += anak.measuredWidth + sela
            }
            y += isi.maxOf { it.measuredHeight } + sela
        }
    }
}
