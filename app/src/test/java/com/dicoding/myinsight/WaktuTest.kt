package com.dicoding.myinsight

import com.dicoding.myinsight.data.Rentang
import com.dicoding.myinsight.data.Waktu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class WaktuTest {
    private fun kalender(teks: String): Calendar = Calendar.getInstance().apply { time = Waktu.dariTeks(teks)!! }

    @Test
    fun bulanMencakupSeluruhHari() {
        assertEquals(Rentang("2026-12-01 00:00:00", "2027-01-01 00:00:00"), Rentang.bulan(kalender("2026-12-31 23:59:59")))
        assertEquals("2026-12", Rentang.bulan(kalender("2026-12-24 12:00:00")).kunci)
    }

    @Test
    fun bulanSebelumnyaAmanDiTanggal31() {
        val r = Rentang.sebelumnya(kalender("2027-03-31 10:00:00"), 3)
        assertEquals(listOf("2027-02", "2027-01", "2026-12"), r.map { it.kunci })
        val sampai = Rentang.sebelumnya(kalender("2027-03-30 10:00:00"), 2, sampaiTanggal = 30)
        assertEquals("2027-03-01 00:00:00", sampai[0].akhir)
        assertEquals("2027-01-31 00:00:00", sampai[1].akhir)
    }

    @Test
    fun namaHari() {
        val kini = kalender("2026-12-24 12:00:00")
        assertEquals("Hari ini, 24 Desember", Waktu.hari(Waktu.dariTeks("2026-12-24 00:00:00")!!, kini))
        assertEquals("Kemarin, 23 Desember", Waktu.hari(Waktu.dariTeks("2026-12-23 23:59:00")!!, kini))
        assertEquals("Selasa, 22 Desember", Waktu.hari(Waktu.dariTeks("2026-12-22 08:00:00")!!, kini))
        assertEquals("Senin, 22 Desember 2025", Waktu.hari(Waktu.dariTeks("2025-12-22 08:00:00")!!, kini))
        assertEquals(Rentang("2026-12-31 00:00:00", "2027-01-01 00:00:00"), Rentang.hari(kalender("2026-12-31 20:00:00")))
        assertEquals("Desember 2026", Waktu.bulanTahun(kini.time))
        assertNull(Waktu.dariTeks("rusak"))
    }
}
