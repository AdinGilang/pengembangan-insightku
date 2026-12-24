package com.dicoding.myinsight

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dicoding.myinsight.inti.PembacaStruk
import com.dicoding.myinsight.layar.PembacaFoto
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.sin
import kotlin.random.Random

/** Struk buatan yang dirusak seperti hasil potret kamera ponsel: miring, berbayang, pudar, buram, melengkung. */
@RunWith(AndroidJUnit4::class)
class FotoKameraTest {
    private val angka = PembacaFoto.pengenalAngka(InstrumentationRegistry.getInstrumentation().targetContext)
    private class Contoh(val nama: String, val total: Long, val huruf: Typeface, val baris: List<Pair<String, String>>)

    private val contoh = listOf(
        Contoh("minimarket", 87_300, Typeface.MONOSPACE, listOf(
            "INDOMARET" to "", "JL. RAYA BEKASI NO 12" to "", "22.12.26-18:41" to "2.1.40",
            "INDOMIE GORENG 5 3.100" to "15.500", "MINYAK 2L 1 38.900" to "38.900", "TEH BOTOL 2 4.700" to "9.400",
            "ROTI SOBEK 1 23.500" to "23.500", "HARGA JUAL :" to "87.300", "TOTAL :" to "87.300",
            "TUNAI :" to "100.000", "KEMBALI :" to "12.700", "PPN DPP=78.649" to "8.651", "LAYANAN KONSUMEN 1500280" to "")),
        Contoh("warung", 64_000, Typeface.SANS_SERIF, listOf(
            "Warung Bu Sri" to "", "Telp 0812 3456 7890" to "", "20/12/2026" to "", "Nasi Ayam x2" to "44.000",
            "Es Teh x2" to "10.000", "Kerupuk" to "10.000", "Total" to "Rp 64.000", "Terima kasih" to ""))
    )

    private fun cetak(c: Contoh, tinta: Int = 60): Bitmap {
        val b = Bitmap.createBitmap(860, 150 + c.baris.size * 64, Bitmap.Config.ARGB_8888)
        val cat = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 36f; typeface = c.huruf; color = Color.rgb(tinta, tinta, tinta + 8) }
        val k = Canvas(b).apply { drawColor(Color.rgb(236, 234, 228)) }
        c.baris.forEachIndexed { i, (kiri, kanan) ->
            k.drawText(kiri, 40f, 100f + i * 64, cat)
            k.drawText(kanan, 820f - cat.measureText(kanan), 100f + i * 64, cat)
        }
        return b
    }

    /** @param sudut letak keempat sudut struk di foto 3000x4000, dari kiri atas searah jarum jam */
    private fun potret(s: Bitmap, vararg sudut: Float, lengkung: Float = 0f): Bitmap {
        val foto = Bitmap.createBitmap(3000, 4000, Bitmap.Config.ARGB_8888)
        val k = Canvas(foto).apply { drawColor(Color.rgb(96, 70, 52)) }
        val garis = Paint().apply { color = Color.rgb(82, 58, 42); strokeWidth = 9f }
        for (y in 0..4000 step 130) k.drawLine(0f, y.toFloat(), 3000f, y + 40f, garis)
        val m = Matrix()
        m.setPolyToPoly(floatArrayOf(0f, 0f, s.width + 0f, 0f, s.width + 0f, s.height + 0f, 0f, s.height + 0f), 0, sudut, 0, 4)
        val kisi = 24
        val titik = FloatArray((kisi + 1) * (kisi + 1) * 2)
        var i = 0
        for (y in 0..kisi) for (x in 0..kisi) {
            titik[i++] = s.width * x / kisi.toFloat()
            titik[i++] = s.height * y / kisi.toFloat() + lengkung * sin(Math.PI * x / kisi).toFloat()
        }
        m.mapPoints(titik)
        k.drawBitmapMesh(s, kisi, kisi, titik, 0, null, 0, Paint(Paint.FILTER_BITMAP_FLAG))
        return foto
    }

    private fun lurus(s: Bitmap) = potret(s, 400f, 300f, 2600f, 300f, 2600f, 3700f, 400f, 3700f)
    private fun kecil(s: Bitmap) = potret(s, 950f, 1200f, 2050f, 1200f, 2050f, 2800f, 950f, 2800f)

    private fun bayangan(f: Bitmap) = f.also {
        val p = Paint().apply { shader = LinearGradient(300f, 400f, 2500f, 3500f, intArrayOf(0x00000000, 0x00000000, 0xB0000000.toInt(), 0xB0000000.toInt()), floatArrayOf(0f, .4f, .52f, 1f), Shader.TileMode.CLAMP) }
        Canvas(it).drawRect(0f, 0f, 3000f, 4000f, p)
    }

    private fun buram(f: Bitmap, kali: Int): Bitmap =
        Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(f, f.width / kali, f.height / kali, true), f.width, f.height, true)

    private fun bintik(f: Bitmap, kuat: Int): Bitmap {
        val acak = Random(7)
        val p = IntArray(f.width * f.height)
        f.getPixels(p, 0, f.width, 0, 0, f.width, f.height)
        for (i in p.indices) {
            val d = acak.nextInt(-kuat, kuat + 1)
            val c = p[i]
            p[i] = Color.rgb((Color.red(c) + d).coerceIn(0, 255), (Color.green(c) + d).coerceIn(0, 255), (Color.blue(c) + d).coerceIn(0, 255))
        }
        return Bitmap.createBitmap(p, f.width, f.height, Bitmap.Config.ARGB_8888)
    }

    private val miring = floatArrayOf(700f, 500f, 2350f, 900f, 2750f, 3500f, 250f, 3100f)
    private val condong = floatArrayOf(900f, 700f, 2100f, 700f, 2800f, 3600f, 200f, 3600f)

    private val kondisi: List<Pair<String, (Contoh) -> Bitmap>> = listOf(
        "lurus" to { c -> lurus(cetak(c)) },
        "kecil" to { c -> kecil(cetak(c)) },
        "condong" to { c -> potret(cetak(c), *condong) },
        "miring" to { c -> potret(cetak(c), *miring) },
        "lengkung" to { c -> potret(cetak(c), 400f, 300f, 2600f, 300f, 2600f, 3700f, 400f, 3700f, lengkung = 45f) },
        "bayangan" to { c -> bayangan(lurus(cetak(c))) },
        "pudar" to { c -> lurus(cetak(c, 185)) },
        "pudar+bayangan" to { c -> bintik(bayangan(lurus(cetak(c, 170))), 12) },
        "buram" to { c -> buram(lurus(cetak(c)), 7) },
        "gelap+bintik" to { c -> bintik(lurus(cetak(c)).also { Canvas(it).drawColor(0xB8000000.toInt()) }, 22) },
        "miring+bayangan+lengkung" to { c -> bintik(bayangan(potret(cetak(c, 90), *miring, lengkung = 30f)), 10) }
    )

    @Test fun rekam() {
        val ke = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.filesDir.resolve("kata.txt")
        ke.printWriter().use { w ->
            for ((nama, buat) in kondisi) for (c in contoh) {
                val b = buat(c)
                for (skala in listOf(1f, .5f)) {
                    w.println("# $nama/${c.nama} ${c.total} $skala")
                    for (k in PembacaFoto.kataMentah(b, skala)) w.println("${k.kiri} ${k.atas} ${k.kanan} ${k.bawah} ${k.teks}")
                }
            }
        }
    }

    @Test fun totalTerbacaDiBerbagaiKondisi() {
        var benar = 0
        var semua = 0
        val gagal = mutableListOf<String>()
        for ((nama, buat) in kondisi) for (c in contoh) {
            val h = PembacaFoto.baca(buat(c), PembacaStruk.Tanggal(2026, 12, 24), angka)
            semua++
            assertTrue("$nama/${c.nama}: angka yang benar tidak ditawarkan, $h", c.total in listOf(h.total, h.pilihanLain))
            if (h.total == c.total) benar++
            else gagal += "$nama/${c.nama}: ${h.total} lain=${h.pilihanLain} angka=${h.angka}"
        }
        gagal.forEach { Log.i("KAMERA", it) }
        Log.i("KAMERA", "benar $benar dari $semua")
        assertTrue("benar $benar dari $semua: $gagal", benar >= semua * 9 / 10)
    }
}
