package com.dicoding.myinsight

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dicoding.myinsight.inti.PembacaStruk
import com.dicoding.myinsight.layar.PembacaFoto
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Foto sungguhan dibaca ML Kit di perangkat. */
@RunWith(AndroidJUnit4::class)
class PembacaFotoTest {
    private val angka = PembacaFoto.pengenalAngka(InstrumentationRegistry.getInstrumentation().targetContext)
    private val kini = PembacaStruk.Tanggal(2026, 12, 24)
    /** Foto aslinya tidak ikut di repositori. Tanpa foto, pengujian notanya dilewati. */
    private val nota: Bitmap by lazy {
        val aset = InstrumentationRegistry.getInstrumentation().context.assets
        assumeTrue(FOTO_NOTA in aset.list("").orEmpty())
        aset.open(FOTO_NOTA).use { BitmapFactory.decodeStream(it) }
    }

    private fun baca(b: Bitmap) = PembacaFoto.baca(b, kini, angka).also { Log.i("OCR", it.toString()) }
    private fun ubah(m: Matrix) = Bitmap.createBitmap(nota, 0, 0, nota.width, nota.height, m, true)

    private fun periksaNota(b: Bitmap) {
        val h = baca(b)
        assertEquals(60_000L, h.total)
        assertEquals(listOf(30_000L, 30_000L), h.barang)
        assertEquals(5, h.kategori)
    }

    @Test fun notaTulisTangan() = periksaNota(nota)
    @Test fun notaDipotongSepertiPemindai() = periksaNota(Bitmap.createBitmap(nota, 30, 250, 2100, 2950))
    @Test fun notaDiperkecil() = periksaNota(ubah(Matrix().apply { postScale(.6f, .6f) }))
    @Test fun notaMenyamping() = periksaNota(ubah(Matrix().apply { postRotate(90f) }))

    private fun cetak(vararg baris: Pair<String, String>): Bitmap {
        val b = Bitmap.createBitmap(900, 160 + baris.size * 70, Bitmap.Config.ARGB_8888)
        val cat = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 40f; typeface = Typeface.MONOSPACE; color = Color.DKGRAY }
        val c = Canvas(b).apply { drawColor(Color.WHITE) }
        baris.forEachIndexed { i, (kiri, kanan) ->
            c.drawText(kiri, 50f, 100f + i * 70, cat)
            c.drawText(kanan, 850f - cat.measureText(kanan), 100f + i * 70, cat)
        }
        return b
    }

    private val struk = arrayOf(
        "INDOMARET" to "", "23.12.26-19:05" to "", "ROTI TAWAR" to "18.500", "SUSU UHT" to "29.000",
        "TOTAL" to "47.500", "TUNAI" to "50.000", "KEMBALI" to "2.500"
    )

    @Test fun strukCetak() {
        val h = baca(cetak(*struk))
        assertEquals(47_500L, h.total)
        assertEquals("Indomaret", h.toko)
        assertEquals(PembacaStruk.Tanggal(2026, 12, 23), h.tanggal)
    }

    @Test fun strukCetakMiring() {
        val b = cetak(*struk)
        val m = Bitmap.createBitmap(1100, 900, Bitmap.Config.ARGB_8888)
        Canvas(m).apply { drawColor(Color.WHITE); rotate(5f, 550f, 450f); drawBitmap(b, 100f, 100f, null) }
        assertEquals(47_500L, baca(m).total)
    }

    private companion object {
        const val FOTO_NOTA = "nota-tulis-tangan.jpeg"
    }
}
