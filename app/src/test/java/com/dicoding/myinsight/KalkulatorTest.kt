package com.dicoding.myinsight

import com.dicoding.myinsight.inti.Kalkulator
import com.dicoding.myinsight.inti.Saran
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KalkulatorTest {
    private fun ketik(vararg tombol: String) = tombol.fold("") { rumus, t -> Kalkulator.tekan(rumus, t) }

    @Test
    fun kaliDanBagiDidahulukan() {
        assertEquals(35_500L, Kalkulator.hitung("28000+2500×3"))
        assertEquals(10_000L, Kalkulator.hitung("20000−30000÷3"))
        assertEquals(33_333L, Kalkulator.hitung("100000÷3"))
        assertEquals(10_000L, Kalkulator.hitung("10000÷3×3"))
        assertEquals(1L, Kalkulator.hitung("1÷2×2"))
        assertEquals(24L, Kalkulator.hitung("2×3×4"))
        assertEquals(-5L, Kalkulator.hitung("5−10"))
    }

    @Test
    fun rumusBelumSelesaiTetapAman() {
        assertEquals(0L, Kalkulator.hitung(""))
        assertEquals(28_000L, Kalkulator.hitung("28000+"))
        assertNull(Kalkulator.hitung("5000÷0"))
        assertNull(Kalkulator.hitung("999999999999×999999999999"))
    }

    @Test
    fun tombolMenjagaRumusTetapBenar() {
        assertEquals("28000", ketik("0", "2", "8", "000"))
        assertEquals("0", ketik("0", "000"))
        assertEquals("28×", ketik("2", "8", "+", "×"))
        assertEquals("", ketik("+"))
        assertEquals("5+7", ketik("5", "+", "0", "7"))
        assertEquals(12, ketik(*Array(20) { "9" }).length)
        assertEquals("2", Kalkulator.hapus("28"))
        assertEquals("", Kalkulator.hapus(""))
    }

    @Test
    fun tampilanMemakaiTitikRibuan() {
        assertEquals("28.000 + 3.500", Kalkulator.tampil("28000+3500"))
        assertEquals("0", Kalkulator.tampil(""))
        assertEquals(false, Kalkulator.adaOperator("28000+"))
        assertEquals(true, Kalkulator.adaOperator("28000+1"))
    }

    @Test
    fun saranHanyaBilaDataCukup() {
        assertEquals(Saran.Kenaikan(170_000, 30), Saran.kenaikan(720_000, listOf(600_000, 500_000, 550_000)))
        assertNull(Saran.kenaikan(720_000, listOf(600_000, 500_000)))
        assertNull(Saran.kenaikan(720_000, listOf(600_000, 0, 550_000)))
        assertNull(Saran.kenaikan(65_000, listOf(20_000, 20_000, 20_000)))
        assertEquals(3_050_000L, Saran.usulanBatas(listOf(2_900_000, 3_400_000, 3_020_000)))
        assertEquals(50_000L, Saran.usulanBatas(listOf(50_000, 50_000, 50_000)))
        assertNull(Saran.usulanBatas(listOf(1_000_000, 0, 0)))
    }

    @Test
    fun strukDitambahkanKeNominalYangAda() {
        assertEquals("30000+30000", Kalkulator.tambah("", listOf(30_000, 30_000)))
        assertEquals("47500", Kalkulator.tambah("0", listOf(47_500)))
        assertEquals("47500+12000", Kalkulator.tambah("47500", listOf(12_000)))
        assertEquals("47500+12000", Kalkulator.tambah("47500+", listOf(12_000)))
        assertEquals("100000−12000", Kalkulator.tambah("100000−", listOf(5_000, 7_000)))
        assertEquals("30000+30000+12000", Kalkulator.tambah("30000+30000", listOf(12_000)))
    }

    @Test
    fun strukYangTidakMuatDiringkasTanpaMengubahJumlah() {
        var rumus = ""
        for (i in 1..10) rumus = Kalkulator.tambah(rumus, listOf(47_500, 12_300))
        assertEquals(598_000L, Kalkulator.hitung(rumus))
        assertTrue(rumus.length <= Kalkulator.PANJANG_MAKS)
    }
}
