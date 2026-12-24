package com.dicoding.myinsight

import com.dicoding.myinsight.inti.Csv
import com.dicoding.myinsight.inti.Pesan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PesanTest {
    @Test
    fun kalimatSesuaiKeadaan() {
        assertNull(Pesan.anggaran("Makan", 1_000_000, 799_999, "31 Des"))
        assertNull(Pesan.anggaran("Makan", 0, 50_000, "31 Des"))
        assertEquals(
            Pesan.Isi("Makan sudah terpakai 85%", "Sisa Rp180.000 sampai 31 Des."),
            Pesan.anggaran("Makan", 1_200_000, 1_020_000, "31 Des")
        )
        assertEquals("Rumah sudah mencapai batas", Pesan.anggaran("Rumah", 450_000, 450_000, "31 Des")!!.judul)
        assertEquals("Belanja lewat Rp40.000 dari batas", Pesan.anggaran("Belanja", 300_000, 340_000, "31 Des")!!.judul)
        assertEquals("Batas bulan ini sudah terpakai 80%", Pesan.anggaran(null, 3_000_000, 2_400_000, "31 Des")!!.judul)
    }

    @Test
    fun csvAmanDibukaDiExcel() {
        val hasil = Csv.susun(listOf("Nama", "Nominal"), listOf(listOf("Kopi; \"susu\"", "18000"), listOf("=1+1", "5")))
        assertEquals("\uFEFFNama;Nominal\r\n\"Kopi; \"\"susu\"\"\";18000\r\n'=1+1;5\r\n", hasil)
    }
}
