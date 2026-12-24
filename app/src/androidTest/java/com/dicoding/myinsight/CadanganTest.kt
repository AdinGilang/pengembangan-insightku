package com.dicoding.myinsight

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dicoding.myinsight.data.Cadangan
import com.dicoding.myinsight.data.Skema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Memakai basis data di memori, jadi catatan di ponsel uji tidak tersentuh. */
@RunWith(AndroidJUnit4::class)
class CadanganTest {
    private fun kosong(): SQLiteDatabase = SQLiteDatabase.create(null).apply {
        setForeignKeyConstraintsEnabled(true)
        Skema.BUAT.forEach { execSQL(it) }
    }

    private val kopi = Cadangan.Catatan(18_000, "Kopi \"susu\"; enak\n☕", true, "2026-12-24 09:12:00", "", 2)
    private val gaji = Cadangan.Catatan(5_000_000, "Gaji", false, "2026-12-01 08:00:00", "Desember", 15)
    private val lama = Cadangan.Catatan(25, "Dari versi 1", true, "2024-05-02 10:00:00", "", 1, true, 25.4)
    private val contoh = Cadangan(
        "2026-12-24 16:00:00", listOf(gaji, kopi, kopi, lama),
        listOf(Cadangan.Batas(null, "2026-12", 3_000_000), Cadangan.Batas(2, "2026-12", 900_000)), "2026-12"
    )

    private fun isi(db: SQLiteDatabase) = Cadangan.ambil(db, "2026-12").copy(dibuat = contoh.dibuat)

    @Test
    fun pulangPergiTidakMengubahApaPun() {
        val dibaca = Cadangan.dariTeks(contoh.keTeks())
        assertEquals(contoh, dibaca)
        val db = kosong()
        dibaca.pulihkan(db, ganti = true)
        assertEquals(contoh, isi(db))
    }

    @Test
    fun gabungHanyaMenambahYangBelumAda() {
        val db = kosong()
        val baru = kopi.copy(nama = "Teh", nominal = 5_000)
        Cadangan("", listOf(kopi, baru), listOf(Cadangan.Batas(null, "2026-12", 2_000_000)), "").pulihkan(db, ganti = true)
        val hasil = contoh.pulihkan(db, ganti = false)
        // Satu kopi sudah ada, jadi hanya kembarannya yang ditambah. Batas total di ponsel tidak ditimpa.
        assertEquals(3, hasil.transaksi)
        assertEquals(1, hasil.batas)
        assertEquals(listOf(kopi, baru, gaji, kopi, lama), isi(db).transaksi)
        assertEquals(2_000_000L, isi(db).batas.single { it.kategori == null }.nominal)
        val lagi = contoh.pulihkan(db, ganti = false)
        assertEquals(0, lagi.transaksi + lagi.batas)
    }

    @Test
    fun gantiLaluDiurungkan() {
        val db = kosong()
        contoh.pulihkan(db, ganti = true)
        val sebelum = isi(db)
        Cadangan("", listOf(kopi), emptyList(), "").pulihkan(db, ganti = true)
        assertEquals(listOf(kopi), isi(db).transaksi)
        assertTrue(isi(db).batas.isEmpty())
        sebelum.pulihkan(db, ganti = true)
        assertEquals(contoh, isi(db))
    }

    @Test
    fun gagalTidakMengubahCatatan() {
        val db = kosong()
        contoh.pulihkan(db, ganti = true)
        assertThrows(IllegalArgumentException::class.java) {
            contoh.copy(transaksi = listOf(gaji, kopi.copy(kategori = 99))).pulihkan(db, ganti = true)
        }
        // Gagal di tengah, setelah catatan lama dihapus dan sebagian sudah masuk.
        assertThrows(android.database.SQLException::class.java) {
            contoh.copy(transaksi = listOf(gaji, kopi.copy(nominal = -1))).pulihkan(db, ganti = true)
        }
        assertEquals(contoh, isi(db))
    }

    @Test
    fun berkasLainDitolak() {
        val teks = contoh.keTeks()
        val rusak = listOf(
            "", "Tanggal;Jenis;Kategori", "{}", "[1,2]", teks.dropLast(40), teks.replace("InsightKu", "Lain"),
            teks.replace("18000", "-18000"), teks.replace("2026-12\",", "Desember\",")
        )
        for (r in rusak) assertThrows(r.take(30), Exception::class.java) { Cadangan.dariTeks(r) }
        assertThrows(Cadangan.TerlaluBaru::class.java) { Cadangan.dariTeks(teks.replace("\"versi\": 1", "\"versi\": 2")) }
        assertEquals(contoh, Cadangan.dariTeks("\uFEFF" + teks))
    }
}
