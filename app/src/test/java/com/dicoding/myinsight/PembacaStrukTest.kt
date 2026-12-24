package com.dicoding.myinsight

import com.dicoding.myinsight.inti.PembacaStruk
import com.dicoding.myinsight.inti.PembacaStruk.Kata
import com.dicoding.myinsight.inti.PembacaStruk.Keyakinan
import com.dicoding.myinsight.inti.PembacaStruk.Tanggal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Struk di sini buatan. Ketepatan di struk asli baru bisa dinilai dari foto sungguhan. */
class PembacaStrukTest {
    private val kini = Tanggal(2026, 12, 24)
    private fun baca(vararg baris: String) = PembacaStruk.baca(baris.toList(), kini)

    @Test
    fun menulisUangDenganBanyakCara() {
        listOf("12.500", "12,500", "12.500,00", "12,500.00", "Rp 12.500", "12. 500", "12500", "12.5OO").forEach {
            assertEquals(it, 12_500L, PembacaStruk.uang(it))
        }
        assertEquals(1_250_000L, PembacaStruk.uang("1.25O.OOO"))
        listOf("12.50", "1.2500", "OOO", "", "1.2.3").forEach { assertNull(it, PembacaStruk.uang(it)) }
    }

    @Test
    fun totalCocokDenganKembalian() {
        val a = baca("INDOMARET", "TOTAL 47.500", "TUNAI 50.000", "KEMBALI 2.500")
        assertEquals(47_500L, a.total)
        assertEquals(Keyakinan.TINGGI, a.keyakinan)
        assertEquals("Indomaret", a.toko)
        assertEquals(14, a.kategori)
        val b = baca("HARGA JUAL : 47,500", "TOTAL : 47,500", "TUNAI : 100,000", "KEMBALI : 52,500", "PPN 4,707")
        assertEquals(47_500L, b.total)
        assertEquals(Keyakinan.TINGGI, b.keyakinan)
    }

    @Test
    fun totalItemDanDiskonDiabaikan() {
        val a = baca("TOTAL ITEM 5", "TOTAL DISKON 3.000", "GRAND TOTAL 82.300", "DEBIT 82.300")
        assertEquals(82_300L, a.total)
        assertEquals(Keyakinan.SEDANG, a.keyakinan)
        assertEquals(82_300L, baca("SUBTOTAL 85.300", "DISKON 3.000", "TOTAL 82.300").total)
        assertEquals(47_500L, baca("T0TAL 47.500").total)
        assertEquals(47_500L, baca("TOTAL", "47.500").total)
    }

    @Test
    fun barisTotalYangMenjebak() {
        assertEquals(47_500L, baca("TOTAL 47.500", "TOTAL POTONGAN 3.000").total)
        assertEquals(47_500L, baca("TOTAL 47.500", "TOTAL PAX 4").total)
        assertEquals(96_800L, baca("SUBTOTAL 88.000", "TOTAL TAX 8.800", "TOTAL 96.800").total)
        assertEquals(100_000L, baca("TOTAL LITER : 10,000", "TOTAL HARGA : RP 100.000").total)
        assertEquals(96_800L, baca("SUBTOTAL 80.000", "GRAND TOTAL (INCL. PPN) 96.800").total)
        assertEquals(96_800L, baca("SUB-TOTAL 80.000", "JUMLAH BAYAR 96.800").total)
        assertEquals(45_000L, baca("NASI GORENG 25.000", "ES TEH 20.000", "JUMLAH 45.000").total)
        val a = baca("TOTAL BELANJA 50.500", "DISKON 3.000", "TOTAL 47.500", "DEBIT 47.500")
        assertEquals(47_500L, a.total)
        assertEquals(50_500L, a.pilihanLain)
        val b = baca("TOTAL 47.500", "TOTAL BAYAR 50.000", "KEMBALI 2.500")
        assertEquals(47_500L, b.total)
        assertEquals(Keyakinan.TINGGI, b.keyakinan)
        assertEquals(47_500L, baca("TOTAL 47.500", "TUNAI 50.000", "KEMBALI 2.500", "BARANG BISA DIKEMBALIKAN DALAM 7 HARI", "SILAKAN DATANG KEMBALI").total)
    }

    @Test
    fun caraMenulisTotal() {
        listOf("TOTAL:47.500", "TOTAL :47,500", "TOTAL.......47.500", "TOTAL IDR47.500", "TOTAL Rp47.500", "TOTAL 3 ITEM 47.500", "TOTAL 47 500", "TOTAL 47 .500")
            .forEach { assertEquals(it, 47_500L, baca(it).total) }
        assertEquals(47_500L, baca("TOTAL", "Rp 47.500").total)
    }

    @Test
    fun angkaTidakCocokMenawarkanPilihan() {
        assertEquals(47_500L, baca("TUNAI 50.000", "KEMBALI 2.500").total)
        val a = baca("TOTAL 41.500", "TUNAI 50.000", "KEMBALI 2.500")
        assertEquals(41_500L, a.total)
        assertEquals(47_500L, a.pilihanLain)
        assertEquals(Keyakinan.RENDAH, a.keyakinan)
        assertNull(baca("SABUN 12.000", "ROTI 8.000").total)
    }

    @Test
    fun angkaTulisanTangan() {
        listOf("30000", "30.000", "30 000", "30-000", "30 rOO", "30 roO", "30 OO", "30 0oO", "T30000", "30.000,-", "30").forEach {
            assertEquals(it, 30_000L, PembacaStruk.angkaTangan(it)?.first)
        }
        listOf("Handle", "", "JUMLAH", "0", "S123A").forEach { assertNull(it, PembacaStruk.angkaTangan(it)) }
        assertEquals(60_000L, baca("TOTAL Rp. 60-000").total)
    }

    /** Letak dan tulisannya meniru hasil baca ML Kit pada nota bengkel bertabel. Nama dan nomornya karangan. Angka totalnya tidak terbaca. */
    @Test
    fun notaBertabelDijumlahkanDariKolom() {
        val kata = listOf(
            Kata("CONTOH", 300, 348, 463, 600), Kata("MOTOR5", 610, 348, 463, 949),
            Kata("Telp.0812", 150, 688, 750, 350), Kata("3456", 360, 688, 750, 460), Kata("7890", 470, 688, 750, 560),
            Kata("JUMLAH", 1499, 831, 895, 1745), Kata("Banyak", 172, 841, 895, 351), Kata("Harga", 1237, 846, 889, 1381),
            Kata("BARANG", 800, 872, 929, 1022), Kata("Satuan", 1229, 893, 930, 1398), Kata("nya", 220, 900, 941, 304),
            Kata("30000", 1477, 942, 1026, 1787), Kata("30", 1494, 1054, 1132, 1645), Kata("IHorcle", 402, 1055, 1166, 636),
            Kata("TOTAL", 1300, 2544, 2611, 1490), Kata("Rp.", 1500, 2544, 2611, 1605), Kata("Hormat", 1643, 2634, 2715, 1850)
        )
        val lagi = listOf(Kata("30000", 1478, 940, 1026, 1786), Kata("30", 1494, 1054, 1132, 1645), Kata("rOO", 1660, 1040, 1120, 1840))
        val kolom = PembacaStruk.cariKolom(kata)!!
        val barang = PembacaStruk.isiKolom(listOf(kata, lagi), kolom)
        assertEquals(listOf(30_000L, 30_000L), barang)
        val a = PembacaStruk.baca(PembacaStruk.susunBaris(kata), kini, barang)
        assertEquals(60_000L, a.total)
        assertEquals(barang, a.barang)
        assertEquals(Keyakinan.RENDAH, a.keyakinan)
        assertEquals("Contoh Motor5", a.toko)
        assertEquals(5, a.kategori)
        val b = PembacaStruk.baca(listOf("TOTAL 60.000"), kini, barang)
        assertEquals(Keyakinan.TINGGI, b.keyakinan)
        assertEquals(emptyList<Long>(), b.barang)
        assertNull(PembacaStruk.cariKolom(listOf(Kata("JUMLAH", 10, 100, 120, 90), Kata("45.000", 300, 100, 120, 380))))
    }

    @Test
    fun tanpaTotalMenawarkanAngkaYangAda() {
        val a = baca("SABUN 12.000", "ROTI 8.000", "TELP 0812 3456 7890")
        assertNull(a.total)
        assertEquals(listOf(12_000L, 8_000L), a.angka)
    }

    @Test
    fun tanggalSelaluHariLebihDulu() {
        fun t(s: String) = PembacaStruk.cariTanggal(s, kini)
        assertEquals(Tanggal(2026, 12, 23), t("23.12.26-19:05/3.1.20"))
        assertEquals(Tanggal(2026, 12, 23), t("23.12. 26-19:05"))
        assertEquals(Tanggal(2026, 4, 3), t("03/04/2026 10:11"))
        assertEquals(Tanggal(2026, 12, 24), t("TGL 24-12-2026"))
        listOf("2026-12-23 08:11", "23 DES 2026", "23-Des-26", "23 Desember 2026").forEach { assertEquals(it, Tanggal(2026, 12, 23), t(it)) }
        assertNull(t("POS V 2.1.26"))
        listOf("31.02.26", "25.12.26", "23.12.24", "NPWP 01.337.994.6-092.000", "3.1.20").forEach { assertNull(it, t(it)) }
    }

    @Test
    fun labelDanAngkaDigabungSebaris() {
        val kata = listOf(
            Kata("47.500", 300, 102, 122), Kata("TOTAL", 10, 100, 120),
            Kata("TUNAI", 10, 130, 150), Kata("50.000", 300, 133, 153), Kata("WARUNG", 90, 20, 44)
        )
        assertEquals(listOf("WARUNG", "TOTAL 47.500", "TUNAI 50.000"), PembacaStruk.susunBaris(kata))
        assertEquals("Warung Bu Sri", baca("WARUNG BU SRI", "JL. MAWAR 5", "TOTAL 20.000").toko)
        assertEquals(emptyList<String>(), PembacaStruk.susunBaris(emptyList()))
    }
}
