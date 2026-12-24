package com.dicoding.myinsight

import com.dicoding.myinsight.inti.PembacaStruk
import com.dicoding.myinsight.inti.PembacaStruk.Kata
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kata yang benar-benar dibaca ML Kit dari foto struk yang miring, berbayang, dan melengkung. Dibuat oleh FotoKameraTest.rekam. */
class LuruskanTest {
    private class Rekaman(val nama: String, val total: Long, val kata: List<Kata>)

    private val rekaman = javaClass.getResource("/kata-kamera.txt")!!.readText().split(Regex("(?m)^# ")).drop(1).map { b ->
        val baris = b.trim().lines()
        val (nama, total, skala) = baris[0].split(" ")
        Rekaman("$nama@$skala", total.toLong(), baris.drop(1).map { l ->
            val p = l.split(" ", limit = 5)
            Kata(p[4], p[0].toInt(), p[1].toInt(), p[3].toInt(), p[2].toInt())
        })
    }

    @Test
    fun totalDipasangkanDenganAngkaSebaris() {
        val salah = rekaman.mapNotNull { r ->
            val baris = PembacaStruk.susunBaris(PembacaStruk.luruskan(r.kata))
            val total = PembacaStruk.baca(baris, PembacaStruk.Tanggal(2026, 12, 24)).total
            if (total == r.total) null else "${r.nama}: $total\n  " + baris.joinToString("\n  ")
        }
        // Tiga sisanya angkanya sendiri salah baca. PembacaFoto menutupinya dengan membaca dua kali.
        assertTrue("salah ${salah.size} dari ${rekaman.size}\n" + salah.joinToString("\n"), salah.size <= 3)
    }
}
