package com.dicoding.myinsight

import com.dicoding.myinsight.inti.PenaksirNota
import com.dicoding.myinsight.inti.PenaksirNota.Calon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ln

class PenaksirNotaTest {
    /** @param langkah peluang tiap huruf, sisanya untuk kosong */
    private fun keluaran(vararg langkah: Map<Char, Double>) = Array(langkah.size) { t ->
        FloatArray(12) { h ->
            val p = if (h == 11) 1 - langkah[t].values.sum() else langkah[t]["0123456789K"[h]] ?: 0.0
            ln(maxOf(p, 1e-9)).toFloat()
        }
    }

    @Test
    fun keluaranModelMenjadiRupiah() {
        val c = PenaksirNota.calon(keluaran(mapOf('5' to .9), mapOf(), mapOf('5' to .7, '6' to .2), mapOf('K' to .95), mapOf('K' to .9)))
        assertEquals(55_000L, c[0].nilai)
        assertEquals(56_000L, c[1].nilai)
    }

    @Test
    fun hurufKembarTanpaJedaDihitungSatu() =
        assertEquals(5_000L, PenaksirNota.calon(keluaran(mapOf('5' to .9), mapOf('5' to .9), mapOf('K' to .9)))[0].nilai)

    @Test
    fun hargaTanpaRibuan() {
        assertEquals(2_500L, PenaksirNota.nilaiDari("2500")!!.first)
        assertEquals(55_000L, PenaksirNota.nilaiDari("55")!!.first)
        assertNull(PenaksirNota.nilaiDari("K"))
        assertNull(PenaksirNota.nilaiDari("05K"))
    }

    @Test
    fun angkaMeragukanDibetulkanOlehJumlahnya() {
        val h = PenaksirNota.taksir(
            barang = listOf(listOf(Calon(30_000, -.1)), listOf(Calon(26_000, -.6), Calon(25_000, -.9))),
            total = listOf(listOf(Calon(55_000, -.2), Calon(56_000, -3.0)))
        )!!
        assertEquals(55_000L, h.total)
        assertEquals(listOf(30_000L, 25_000L), h.barang)
        assertTrue(h.cocok)
    }

    @Test
    fun potonganDikurangkan() {
        val h = PenaksirNota.taksir(
            barang = listOf(listOf(Calon(245_000, -.1)), listOf(Calon(10_000, -.1))), potongan = setOf(1),
            total = listOf(listOf(Calon(135_000, -.5)), listOf(Calon(235_000, -.2)))
        )!!
        assertEquals(235_000L, h.total)
        assertEquals(listOf(245_000L, -10_000L), h.barang)
    }

    @Test
    fun tidakCocokDitawarkanKeduanya() {
        val h = PenaksirNota.taksir(listOf(listOf(Calon(30_000, -.1))), total = listOf(listOf(Calon(90_000, -.1))))!!
        assertEquals(90_000L, h.total)
        assertEquals(30_000L, h.lain)
        assertFalse(h.cocok)
    }

    @Test
    fun tanpaTotalDijumlahkan() {
        val h = PenaksirNota.taksir(listOf(listOf(Calon(30_000, -.1)), listOf(Calon(25_000, -.1))), total = emptyList())!!
        assertEquals(55_000L, h.total)
        assertFalse(h.yakin)
        assertNull(PenaksirNota.taksir(emptyList(), total = emptyList()))
    }
}
