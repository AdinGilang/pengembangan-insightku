package com.dicoding.myinsight.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DBOpenHelper private constructor(context: Context) :
    SQLiteOpenHelper(context, "finances.db", null, Skema.VERSI) {

    companion object {
        @Volatile
        private var satu: DBOpenHelper? = null

        /** Satu sambungan untuk seluruh aplikasi. */
        fun ambil(context: Context): DBOpenHelper = satu ?: synchronized(this) {
            satu ?: DBOpenHelper(context.applicationContext).also { satu = it }
        }
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        Skema.BUAT.forEach { db.execSQL(it) }
    }

    /** SQLiteOpenHelper menjalankan ini dalam satu transaksi: bila gagal di tengah, data lama tetap utuh. */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) Skema.DARI_1_KE_2.forEach { db.execSQL(it) }
    }

    fun daftarKategori(pengeluaran: Boolean): List<Kategori> = readableDatabase.rawQuery(
        "SELECT _id, name, kind FROM categories WHERE kind = ? AND is_archived = 0 ORDER BY _id",
        arrayOf(bit(pengeluaran))
    ).semua { bacaKategori(it) }

    fun kategori(id: Int): Kategori? = readableDatabase.rawQuery(
        "SELECT _id, name, kind FROM categories WHERE _id = ?", arrayOf(id.toString())
    ).semua { bacaKategori(it) }.firstOrNull()

    /** @return nomor transaksi, atau -1 bila gagal disimpan. */
    fun insertTransaction(transaksi: Transaction): Long =
        writableDatabase.insert("transactions", null, isi(transaksi).apply {
            put("needs_review", if (transaksi.perluDiperiksa) 1 else 0)
            put("legacy_value", transaksi.nilaiLama)
        })

    fun updateTransaction(transaksi: Transaction): Boolean = writableDatabase.update(
        "transactions", isi(transaksi).apply { put("needs_review", 0) }, "_id = ?", arrayOf(transaksi.id.toString())
    ) == 1

    fun deleteTransaction(id: Int): Boolean =
        writableDatabase.delete("transactions", "_id = ?", arrayOf(id.toString())) == 1

    fun getTransaction(id: Int): Transaction? = readableDatabase.rawQuery(
        "SELECT _id, amount, title, expense, date, description, category, needs_review, legacy_value FROM transactions WHERE _id = ?",
        arrayOf(id.toString())
    ).semua {
        Transaction(
            id = it.getInt(0),
            value = it.getLong(1),
            title = it.getString(2),
            isExpense = it.getInt(3) == 1,
            date = Waktu.dariTeks(it.getString(4)) ?: java.util.Date(),
            desc = it.getString(5),
            category = it.getInt(6),
            perluDiperiksa = it.getInt(7) == 1,
            nilaiLama = if (it.isNull(8)) null else it.getDouble(8)
        )
    }.firstOrNull()

    /** Terbaru lebih dulu. */
    fun daftarTransaksi(batas: Int = -1): List<BarisTransaksi> = readableDatabase.rawQuery(
        """SELECT t._id, t.title, t.amount, t.expense, c._id, c.name, t.date, t.needs_review
        FROM transactions t JOIN categories c ON c._id = t.category
        ORDER BY t.date DESC, t._id DESC LIMIT $batas""", null
    ).semua {
        BarisTransaksi(
            id = it.getInt(0),
            title = it.getString(1),
            value = it.getLong(2),
            isExpense = it.getInt(3) == 1,
            idKategori = it.getInt(4),
            category = it.getString(5),
            date = it.getString(6),
            perluDiperiksa = it.getInt(7) == 1
        )
    }

    /** @param rentang null berarti sepanjang waktu. */
    fun jumlah(pengeluaran: Boolean, rentang: Rentang? = null): Long = readableDatabase.rawQuery(
        "SELECT COALESCE(SUM(t.amount), 0) FROM transactions t WHERE t.expense = ?" + saring(rentang),
        arrayOf(bit(pengeluaran)) + argumen(rentang)
    ).semua { it.getLong(0) }.first()

    /** Terbesar lebih dulu. Jumlahnya selalu sama dengan [jumlah] untuk rentang yang sama. */
    fun jumlahPerKategori(pengeluaran: Boolean, rentang: Rentang? = null): List<JumlahKategori> =
        readableDatabase.rawQuery(
            "SELECT c._id, c.name, SUM(t.amount) AS total FROM transactions t " +
                "JOIN categories c ON c._id = t.category WHERE t.expense = ?" + saring(rentang) +
                " GROUP BY c._id HAVING total > 0 ORDER BY total DESC, c._id",
            arrayOf(bit(pengeluaran)) + argumen(rentang)
        ).semua { JumlahKategori(it.getInt(0), it.getString(1), it.getLong(2)) }

    fun nominalPengeluaran(rentang: Rentang): List<Long> = readableDatabase.rawQuery(
        "SELECT t.amount FROM transactions t WHERE t.expense = ?" + saring(rentang), arrayOf("1") + argumen(rentang)
    ).semua { it.getLong(0) }

    /** Banyaknya pengeluaran dan banyaknya hari berbeda yang punya pengeluaran. */
    fun kepadatan(rentang: Rentang): Pair<Int, Int> = readableDatabase.rawQuery(
        "SELECT COUNT(*), COUNT(DISTINCT substr(t.date, 1, 10)) FROM transactions t WHERE t.expense = ?" + saring(rentang),
        arrayOf("1") + argumen(rentang)
    ).semua { it.getInt(0) to it.getInt(1) }.first()

    /** Pengeluaran terkecil dan terbesar tiap hari dalam sebulan, dari tanggal 1. Hari tanpa pengeluaran bernilai 0. */
    fun ujungPerHari(bulan: Rentang, jumlahHari: Int): List<Pair<Long, Long>> {
        val hasil = Array(jumlahHari) { 0L to 0L }
        readableDatabase.rawQuery(
            "SELECT CAST(substr(t.date, 9, 2) AS INTEGER), MIN(t.amount), MAX(t.amount) FROM transactions t WHERE t.expense = ?" +
                saring(bulan) + " GROUP BY 1",
            arrayOf("1") + argumen(bulan)
        ).semua { Triple(it.getInt(0), it.getLong(1), it.getLong(2)) }.forEach { (hari, kecil, besar) ->
            if (hari in 1..jumlahHari) hasil[hari - 1] = kecil to besar
        }
        return hasil.toList()
    }

    /** Bulan yang punya transaksi (2026-12) dan jumlah pengeluarannya, terbaru lebih dulu. */
    fun bulanBerisi(): List<Pair<String, Long>> = readableDatabase.rawQuery(
        "SELECT substr(date, 1, 7), SUM(CASE WHEN expense = 1 THEN amount ELSE 0 END) FROM transactions GROUP BY 1 ORDER BY 1 DESC", null
    ).semua { it.getString(0) to it.getLong(1) }

    /** Tanggal, jenis, kategori, nama, nominal, catatan. Terlama lebih dulu. */
    fun untukEkspor(): List<List<String>> = readableDatabase.rawQuery(
        """SELECT t.date, t.expense, c.name, t.title, t.amount, t.description
        FROM transactions t JOIN categories c ON c._id = t.category ORDER BY t.date, t._id""", null
    ).semua {
        listOf(
            it.getString(0), if (it.getInt(1) == 1) "Pengeluaran" else "Pemasukan", it.getString(2),
            it.getString(3), it.getLong(4).toString(), it.getString(5)
        )
    }

    /** Transaksi terkecil dan terbesar dalam rentang, atau null bila belum ada pengeluaran. */
    fun ujung(rentang: Rentang): Pair<JumlahKategori, JumlahKategori>? {
        fun satu(arah: String) = readableDatabase.rawQuery(
            "SELECT t._id, t.title, t.amount FROM transactions t WHERE t.expense = ? AND t.amount > 0" +
                saring(rentang) + " ORDER BY t.amount $arah, t._id LIMIT 1",
            arrayOf("1") + argumen(rentang)
        ).semua { JumlahKategori(it.getInt(0), it.getString(1), it.getLong(2)) }.firstOrNull()
        return (satu("ASC") ?: return null) to (satu("DESC") ?: return null)
    }

    /** Batas bulan ini beserta pemakaiannya. Batas total selalu di urutan pertama. */
    fun daftarAnggaran(bulan: Rentang): List<Posisi> = readableDatabase.rawQuery(
        """SELECT b._id, b.category, c.name, b.limit_amount,
            (SELECT COALESCE(SUM(t.amount), 0) FROM transactions t
                WHERE t.expense = 1 AND t.date >= ? AND t.date < ?
                AND (b.category IS NULL OR t.category = b.category))
        FROM budgets b LEFT JOIN categories c ON c._id = b.category
        WHERE b.month = ? ORDER BY b.category IS NOT NULL, b.limit_amount DESC, b._id""",
        arrayOf(bulan.awal, bulan.akhir, bulan.kunci)
    ).semua {
        Posisi(
            idBatas = it.getInt(0),
            kategori = if (it.isNull(1)) null else it.getInt(1),
            nama = if (it.isNull(2)) null else it.getString(2),
            batas = it.getLong(3),
            terpakai = it.getLong(4)
        )
    }

    /** @param kategori null untuk batas total */
    fun aturBatas(bulan: Rentang, kategori: Int?, batas: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val nilai = ContentValues().apply { put("limit_amount", batas) }
            val ubah = if (kategori == null) {
                db.update("budgets", nilai, "month = ? AND category IS NULL", arrayOf(bulan.kunci))
            } else {
                db.update("budgets", nilai, "month = ? AND category = ?", arrayOf(bulan.kunci, kategori.toString()))
            }
            if (ubah == 0) {
                nilai.put("month", bulan.kunci)
                if (kategori != null) nilai.put("category", kategori)
                db.insertOrThrow("budgets", null, nilai)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun hapusBatas(idBatas: Int) {
        writableDatabase.delete("budgets", "_id = ?", arrayOf(idBatas.toString()))
    }

    /**
     * Bulan baru memakai batas bulan sebelumnya, supaya pengguna tidak perlu mengisi ulang.
     * @param palingLama batas yang lebih lama dari bulan ini tidak disalin
     */
    fun salinBatasSebelumnya(bulan: Rentang, palingLama: String) {
        writableDatabase.execSQL(
            """INSERT INTO budgets (category, month, limit_amount)
            SELECT category, ?, limit_amount FROM budgets
            WHERE month = (SELECT MAX(month) FROM budgets WHERE month < ?) AND month >= ?
            AND NOT EXISTS (SELECT 1 FROM budgets WHERE month = ?)""",
            arrayOf(bulan.kunci, bulan.kunci, palingLama, bulan.kunci)
        )
    }

    fun ambangTercatat(idBatas: Int): Set<Int> = readableDatabase.rawQuery(
        "SELECT level FROM budget_alerts WHERE budget_id = ?", arrayOf(idBatas.toString())
    ).semua { it.getInt(0) }.toSet()

    fun catatAmbang(idBatas: Int, ambang: Set<Int>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("budget_alerts", "budget_id = ?", arrayOf(idBatas.toString()))
            for (tingkat in ambang) {
                db.insertOrThrow("budget_alerts", null, ContentValues().apply {
                    put("budget_id", idBatas)
                    put("level", tingkat)
                    put("notified_at", Waktu.keTeks(java.util.Date()))
                })
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun isi(t: Transaction) = ContentValues().apply {
        put("amount", t.value)
        put("title", t.title)
        put("expense", if (t.isExpense) 1 else 0)
        put("date", Waktu.keTeks(t.date))
        put("description", t.desc)
        put("category", t.category)
    }

    private fun bacaKategori(c: Cursor) = Kategori(c.getInt(0), c.getString(1), c.getInt(2) == 1)
    private fun bit(nilai: Boolean) = if (nilai) "1" else "0"
    private fun saring(r: Rentang?) = if (r == null) "" else " AND t.date >= ? AND t.date < ?"
    private fun argumen(r: Rentang?): Array<String> = if (r == null) emptyArray() else arrayOf(r.awal, r.akhir)

    private inline fun <T> Cursor.semua(baca: (Cursor) -> T): List<T> = use {
        val hasil = ArrayList<T>()
        while (it.moveToNext()) hasil.add(baca(it))
        hasil
    }
}
