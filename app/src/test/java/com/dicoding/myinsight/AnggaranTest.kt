package com.dicoding.myinsight

import com.dicoding.myinsight.inti.Anggaran
import com.dicoding.myinsight.inti.StatusAnggaran
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnggaranTest {
    private val batas = 3_000_000L

    /** Menjalankan urutan total pengeluaran dan mencatat ambang yang dikirim. */
    private fun jalankan(vararg total: Long, batas: Long = this.batas): List<Int?> {
        var tercatat = emptySet<Int>()
        return total.map { Anggaran.putuskan(it, batas, tercatat).also { k -> tercatat = k.tercatat }.kirim }
    }

    @Test
    fun statusTepatDiBatas() {
        assertEquals(StatusAnggaran.AMAN, Anggaran.status(2_399_999, batas))
        assertEquals(StatusAnggaran.MENDEKATI, Anggaran.status(2_400_000, batas))
        assertEquals(StatusAnggaran.TERCAPAI, Anggaran.status(3_000_000, batas))
        assertEquals(StatusAnggaran.LEWAT, Anggaran.status(3_000_001, batas))
        assertNull(Anggaran.status(50_000, 0))
    }

    @Test
    fun tiapAmbangDikirimSekali() {
        assertEquals(listOf(null, 80, null, 100, null), jalankan(2_399_999, 2_400_000, 2_700_000, 3_000_000, 3_100_000))
    }

    @Test
    fun lompatDuaAmbangCukupSatuPeringatan() {
        assertEquals(listOf(null, 100, null), jalankan(2_000_000, 3_200_000, 3_300_000))
    }

    @Test
    fun turunSedikitTidakMengirimUlang() {
        assertEquals(listOf(80, null, null), jalankan(2_400_000, 2_300_000, 2_410_000))
    }

    @Test
    fun turunJauhLaluNaikMengirimLagi() {
        assertEquals(listOf(80, null, 80), jalankan(2_400_000, 1_275_000, 2_450_000))
    }

    @Test
    fun turunDariSeratusTidakMengulangDelapanPuluh() {
        assertEquals(listOf(100, null, 100), jalankan(3_000_000, 2_500_000, 3_050_000))
    }

    @Test
    fun batasDiturunkanTidakMengirimNotifikasi() {
        val k = Anggaran.putuskan(2_000_000, 2_000_000, emptySet(), batasBerubah = true)
        assertNull(k.kirim)
        assertNull(Anggaran.putuskan(2_050_000, 2_000_000, k.tercatat).kirim)
    }

    @Test
    fun batasDinaikkanMembukaPeringatanLagi() {
        val awal = Anggaran.putuskan(2_500_000, batas, emptySet())
        val naik = Anggaran.putuskan(2_500_000, 4_000_000, awal.tercatat, batasBerubah = true)
        assertEquals(80, Anggaran.putuskan(3_200_000, 4_000_000, naik.tercatat).kirim)
    }

    @Test
    fun sisaPerHari() {
        assertEquals(68_000L, Anggaran.sisaPerHari(batas, 2_456_000, 0, 24, 31))
        assertEquals(20_000L, Anggaran.sisaPerHari(batas, 2_400_000, 350_000, 20, 31))
        assertEquals(544_000L, Anggaran.sisaPerHari(batas, 2_456_000, 0, 31, 31))
        assertNull(Anggaran.sisaPerHari(batas, 3_000_000, 0, 24, 31))
        assertNull(Anggaran.sisaPerHari(0, 0, 0, 1, 31))
    }

    @Test
    fun sisaHariIni() {
        // Jatah hari ini 74.000 karena sebelum hari ini baru terpakai 2.403.000, lalu sudah dipakai 53.000.
        assertEquals(21_000L, Anggaran.sisaHariIni(batas, 2_456_000, 53_000, 24, 31))
        assertEquals(-26_000L, Anggaran.sisaHariIni(batas, 2_503_000, 100_000, 24, 31))
        assertEquals(68_000L, Anggaran.sisaHariIni(batas, 2_456_000, 0, 24, 31))
        assertNull(Anggaran.sisaHariIni(batas, 3_050_000, 50_000, 24, 31))
    }

    @Test
    fun rataPerHari() {
        assertEquals(102_000L, Anggaran.rataPerHari(2_456_000, 24))
        assertEquals(9_333L, Anggaran.rataPerHari(28_000, 3))
        assertEquals(0L, Anggaran.rataPerHari(0, 1))
    }

    @Test
    fun perkiraanTidakMengulangKos() {
        assertEquals(3_875_000L, Anggaran.perkiraan(1_500_000, 0, 0, 12, 31))
        assertEquals(3_700_000L, Anggaran.perkiraan(900_000, 1_000_000, 0, 10, 30))
        val harian = List(7) { 50_000L }
        assertEquals(3_050_000L, Anggaran.perkiraan(harian + 1_500_000L, 7, 31))
        assertEquals(0L, Anggaran.sekaliBayar(harian + 200_000L))
        assertEquals(0L, Anggaran.sekaliBayar(emptyList()))
        assertTrue(Anggaran.lajuBerlebih(3_303_000, batas))
        assertFalse(Anggaran.lajuBerlebih(3_300_000, batas))
        assertFalse(Anggaran.cukupData(4, 9, 4))
        assertTrue(Anggaran.cukupData(7, 5, 4))
    }
}
