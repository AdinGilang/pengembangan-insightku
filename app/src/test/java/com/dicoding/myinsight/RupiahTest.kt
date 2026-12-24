package com.dicoding.myinsight

import com.dicoding.myinsight.inti.Persen
import com.dicoding.myinsight.inti.Rupiah
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RupiahTest {
    @Test
    fun titikAdalahPemisahRibuan() {
        assertEquals(25_000L, Rupiah.urai("25.000"))
        assertEquals(1_500_000L, Rupiah.urai("1.500.000"))
        assertEquals(1_500_000L, Rupiah.urai("Rp 1.500.000"))
        assertEquals(50_000L, Rupiah.urai("50000"))
        assertEquals(0L, Rupiah.urai("0"))
    }

    @Test
    fun tulisanMeragukanDitolakBukanMembuatAplikasiTertutup() {
        listOf("", ".", "1.2.3", "12.50", "1.2500", "-5", "abc", "0.0050000", "9".repeat(39)).forEach {
            assertNull(it, Rupiah.urai(it))
        }
    }

    @Test
    fun angkaBesarTidakBerubah() {
        assertEquals("Rp16.777.217", Rupiah.format(16_777_217))
        assertEquals("Rp10.000.000", Rupiah.format(10_000_000))
        assertEquals("Rp123.456.789", Rupiah.format(Rupiah.urai("123.456.789")!!))
        assertEquals("Rp0", Rupiah.format(0))
        assertEquals("Rp999", Rupiah.format(999))
        assertEquals("-Rp40.000", Rupiah.format(-40_000))
        assertEquals("−Rp18.000", Rupiah.bertanda(18_000, pengeluaran = true))
        assertEquals("Rp3,04 juta", Rupiah.singkat(3_041_000))
        assertEquals("Rp3 juta", Rupiah.singkat(3_000_000))
        assertEquals("Rp1,5 miliar", Rupiah.singkat(1_500_000_000))
        assertEquals("Rp999.000", Rupiah.singkat(999_000))
        assertEquals("+Rp1.500.000", Rupiah.bertanda(1_500_000, pengeluaran = false))
    }

    @Test
    fun persenSelaluSeratus() {
        val nilai = listOf(1_020_000L, 386_000, 450_000, 340_000, 160_000, 100_000)
        assertEquals(listOf(42, 16, 18, 14, 6, 4), Persen.bagi(nilai))
        assertEquals(100, Persen.bagi(listOf(1L, 1, 1)).sum())
        assertEquals(listOf(0, 0), Persen.bagi(listOf(0L, 0)))
    }
}
