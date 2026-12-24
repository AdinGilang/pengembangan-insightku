package com.dicoding.myinsight

import com.dicoding.myinsight.inti.PembacaStruk.Kata
import com.dicoding.myinsight.inti.PemotongAngka
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** Semua nota di sini digambar oleh kode, tidak ada foto asli. */
class PemotongAngkaTest {
    private val biru = 0x2A4FA0
    private val hitam = 0x1C1A1C

    /** Nota kosong bergaris. Kolom harga ada di x 560..760, baris barang mulai y 260 setiap 62 piksel. */
    private inner class Nota(val miring: Float = 0f, val warnaGaris: Int = biru) {
        val w = 900
        val h = 1100
        val px = IntArray(w * h) { val x = it % w; val y = it / w; val t = 225 - x / 40 - y / 50 + (x * 7 + y * 13) % 5; (255 shl 24) or (t shl 16) or (t shl 8) or (t - 6) }
        val kata = mutableListOf<Kata>()

        private fun y(x: Float, y: Float) = y + (x - 560) * miring
        private fun x(x: Float, y: Float) = x - (y - 200) * miring

        fun goresan(warna: Int, tebal: Float, vararg titik: Float) {
            for (i in 0 until titik.size / 2 - 1) {
                val ax = x(titik[2 * i], titik[2 * i + 1]); val ay = y(titik[2 * i], titik[2 * i + 1])
                val bx = x(titik[2 * i + 2], titik[2 * i + 3]); val by = y(titik[2 * i + 2], titik[2 * i + 3])
                val n = max(1, hypot(bx - ax, by - ay).roundToInt() * 2)
                for (k in 0..n) {
                    val cx = ax + (bx - ax) * k / n; val cy = ay + (by - ay) * k / n
                    for (yy in (cy - tebal).toInt()..(cy + tebal).toInt() + 1) for (xx in (cx - tebal).toInt()..(cx + tebal).toInt() + 1) {
                        if (xx in 0 until w && yy in 0 until h && hypot(xx - cx, yy - cy) <= tebal / 2) px[yy * w + xx] = (255 shl 24) or warna
                    }
                }
            }
        }

        fun cetak(teks: String, kiri: Int, tengah: Int, lebar: Int) {
            val a = x(kiri.toFloat(), tengah.toFloat()).toInt(); val b = y(kiri.toFloat(), tengah.toFloat()).toInt()
            kata += Kata(teks, a, b - 14, b + 14, a + lebar)
        }

        private val bentuk = mapOf(
            '0' to floatArrayOf(.5f, 0f, .1f, .3f, .1f, .7f, .5f, 1f, .9f, .7f, .9f, .3f, .5f, 0f),
            '1' to floatArrayOf(.5f, 0f, .5f, 1f),
            '2' to floatArrayOf(.1f, .2f, .5f, 0f, .9f, .3f, .1f, 1f, .9f, 1f),
            '3' to floatArrayOf(.1f, .1f, .8f, .1f, .5f, .45f, .9f, .75f, .5f, 1f, .1f, .9f),
            '5' to floatArrayOf(.9f, 0f, .2f, 0f, .2f, .45f, .8f, .5f, .8f, .9f, .1f, 1f),
            '7' to floatArrayOf(.1f, 0f, .9f, 0f, .4f, 1f),
            '.' to floatArrayOf(.4f, .95f, .5f, 1f),
            '-' to floatArrayOf(0f, .5f, .9f, .5f)
        )

        fun tulis(teks: String, kiri: Float, atas: Float) {
            var a = kiri
            for (c in teks) {
                val t = bentuk.getValue(c)
                goresan(hitam, 4.5f, *FloatArray(t.size) { if (it % 2 == 0) a + t[it] * 19 else atas + t[it] * 38 })
                a += 24
            }
        }

        fun atasBaris(i: Int) = 260f + 62 * i + 13

        init {
            for (i in 0..9) goresan(warnaGaris, 3f, 60f, 260f + 62 * i, 760f, 260f + 62 * i)
            goresan(warnaGaris, 3f, 560f, 200f, 560f, 818f)
            goresan(warnaGaris, 3f, 760f, 200f, 760f, 818f)
            cetak("Banyaknya", 70, 230, 130)
            cetak("Barang", 300, 230, 100)
            cetak("Jumlah", 600, 230, 110)
            cetak("Total", 440, 787, 70)
            cetak("Rp.", 516, 787, 38)
        }

        fun potong() = PemotongAngka.potong(px, w, h, kata)
    }

    private fun periksaGambar(s: PemotongAngka.Sel) {
        assertEquals(PemotongAngka.TINGGI * PemotongAngka.LEBAR, s.gambar.size)
        assertTrue(s.gambar.all { it in 0f..1f })
        assertTrue(s.gambar.sum() > 100f)
        for (y in 0 until PemotongAngka.TINGGI) for (x in 0 until PemotongAngka.LEBAR) {
            if (x < 4 || y < 3 || y >= PemotongAngka.TINGGI - 3) assertEquals(0f, s.gambar[y * PemotongAngka.LEBAR + x])
        }
    }

    @Test
    fun barisKosongDilewatiDanUrutDariAtas() {
        val n = Nota()
        n.tulis("30.000", 580f, n.atasBaris(0)); n.tulis("25.000", 580f, n.atasBaris(1)); n.tulis("7.500", 580f, n.atasBaris(4))
        n.tulis("52.500", 580f, n.atasBaris(8))
        val hasil = n.potong()
        assertEquals(3, hasil.barang.size)
        hasil.barang.zip(listOf(0, 1, 4)).forEach { (s, i) ->
            assertTrue(abs(s.atas - n.atasBaris(i)) < 8 && abs(s.kiri - 580) < 10)
            assertFalse(s.minus)
            periksaGambar(s)
        }
        assertTrue(abs(hasil.total.first().atas - n.atasBaris(8)) < 8)
        periksaGambar(hasil.total.first())
    }

    @Test
    fun kertasMiringDanGarisHitamTetapTerbaca() {
        for (miring in listOf(-0.05f, 0.05f)) for (warna in listOf(biru, 0x383638, 0xB03038)) {
            val n = Nota(miring, warna)
            n.tulis("30.000", 580f, n.atasBaris(0)); n.tulis("52.000", 580f, n.atasBaris(2)); n.tulis("32.000", 580f, n.atasBaris(8))
            val hasil = n.potong()
            assertEquals("miring $miring warna ${warna.toString(16)}", 2, hasil.barang.size)
            assertEquals(1, hasil.total.size)
        }
    }

    @Test
    fun garisTabelTidakIkutTerbawa() {
        for (warna in listOf(biru, 0x383638)) {
            val n = Nota(warnaGaris = warna)
            // Angkanya turun sampai menyentuh garis di bawahnya.
            n.tulis("35.000", 580f, n.atasBaris(0) + 11); n.tulis("35.000", 580f, n.atasBaris(8))
            val s = n.potong().barang.single()
            assertTrue("kotak ${s.kiri}..${s.kanan}", s.kiri > 575 && s.kanan < 730)
            for (y in 0 until PemotongAngka.TINGGI) {
                val isi = (0 until PemotongAngka.LEBAR).count { s.gambar[y * PemotongAngka.LEBAR + it] > 0.5f }
                assertTrue("baris $y berisi $isi", isi < 70)
            }
        }
    }

    @Test
    fun tandaKurangDitandaiDanTidakMasukGambar() {
        val n = Nota()
        n.tulis("35.000", 590f, n.atasBaris(0)); n.tulis("-", 572f, n.atasBaris(1)); n.tulis("10.000", 600f, n.atasBaris(1))
        n.tulis("25.000", 580f, n.atasBaris(8))
        val hasil = n.potong()
        assertEquals(listOf(false, true), hasil.barang.map { it.minus })
        assertTrue(hasil.barang[1].kiri > 595)
    }

    @Test
    fun coretanDanGoresanPanjangBukanBarang() {
        val n = Nota()
        n.tulis("35.000", 580f, n.atasBaris(0)); n.tulis("52.000", 580f, n.atasBaris(1))
        val y = n.atasBaris(1)
        for (k in 0..1) n.goresan(hitam, 5f, 575f, y + 13 + k * 9, 725f, y + 15 + k * 9)
        n.goresan(hitam, 4f, 600f, n.atasBaris(3), 720f, n.atasBaris(6))
        n.tulis("35.000", 580f, n.atasBaris(8))
        val hasil = n.potong()
        assertEquals(1, hasil.barang.size)
        assertTrue(hasil.barang[0].atas < n.atasBaris(1) - 20)
    }

    @Test
    fun totalYangDitulisUlangDiBawahnyaDipakai() {
        val n = Nota()
        n.tulis("35.000", 580f, n.atasBaris(0)); n.tulis("52.000", 580f, n.atasBaris(8))
        val y = n.atasBaris(8)
        for (k in 0..1) n.goresan(hitam, 5f, 575f, y + 13 + k * 9, 725f, y + 15 + k * 9)
        n.tulis("35.000", 580f, y + 66)
        val hasil = n.potong()
        assertTrue(abs(hasil.total.first().atas - (y + 66)) < 8)
    }

    @Test
    fun fotoBesarMenghasilkanLetakDalamUkuranAsli() {
        val n = Nota()
        n.tulis("30.000", 580f, n.atasBaris(0)); n.tulis("30.000", 580f, n.atasBaris(8))
        val besar = IntArray(n.w * n.h * 4) { n.px[it / (n.w * 2) / 2 * n.w + it % (n.w * 2) / 2] }
        val hasil = PemotongAngka.potong(besar, n.w * 2, n.h * 2, n.kata.map { Kata(it.teks, it.kiri * 2, it.atas * 2, it.bawah * 2, it.kanan * 2) })
        assertEquals(1, hasil.barang.size)
        assertTrue(abs(hasil.barang[0].kiri - 1160) < 20 && abs(hasil.barang[0].atas - n.atasBaris(0) * 2) < 16)
    }

    @Test
    fun rpTanpaTabelMenjadiCalonTotal() {
        val n = Nota()
        n.px.fill(0xFFE0DFDC.toInt()); n.kata.clear()
        n.tulis("35.000", 400f, 500f)
        n.kata += Kata("Pp", 340, 498, 540, 385); n.kata += Kata("35.OD0", 402, 498, 540, 530)
        val hasil = n.potong()
        assertTrue(hasil.barang.isEmpty())
        assertTrue(abs(hasil.total.single().kiri - 400) < 10)
        periksaGambar(hasil.total.single())
    }

    @Test
    fun tanpaJudulKolomHasilnyaKosong() {
        val hasil = PemotongAngka.potong(IntArray(100 * 100) { -1 }, 100, 100, listOf(Kata("Indomaret", 5, 5, 20, 90)))
        assertTrue(hasil.barang.isEmpty() && hasil.total.isEmpty())
        assertTrue(PemotongAngka.potong(IntArray(100) { -1 }, 10, 10, emptyList()).total.isEmpty())
    }
}
