package com.dicoding.myinsight.data

/**
 * Bentuk basis data dan cara memindahkan data versi lama.
 * Berisi teks SQL saja, jadi bisa diuji tanpa perangkat Android.
 */
object Skema {
    const val VERSI = 2

    /** Nama lama (versi 1) dan nama baru. Urutannya menentukan nomor kategori, jadi jangan diubah. */
    private val KATEGORI_LAMA = listOf(
        "General" to "Umum", "Food" to "Makan", "Entertainment" to "Hiburan", "Sports" to "Olahraga",
        "Public Transport" to "Transportasi", "Home" to "Rumah", "Work" to "Pekerjaan", "Health" to "Kesehatan",
        "Electronics" to "Elektronik", "Clothing" to "Pakaian", "Family" to "Keluarga", "Services" to "Layanan",
        "Holidays" to "Liburan"
    )

    private val KATEGORI_BARU = listOf("Belanja" to 1, "Gaji" to 0, "Uang saku" to 0, "Pemasukan lain" to 0)

    const val KATEGORI_UMUM = 1

    private const val KOLOM_TRANSAKSI = """(
        _id INTEGER PRIMARY KEY AUTOINCREMENT,
        amount INTEGER NOT NULL CHECK (amount >= 0),
        title TEXT NOT NULL,
        expense INTEGER NOT NULL DEFAULT 1 CHECK (expense IN (0, 1)),
        date TEXT NOT NULL,
        description TEXT NOT NULL DEFAULT '',
        category INTEGER NOT NULL REFERENCES categories (_id) ON DELETE RESTRICT,
        needs_review INTEGER NOT NULL DEFAULT 0,
        legacy_value REAL
    )"""

    private val TABEL_ANGGARAN = listOf(
        """CREATE TABLE budgets (
        _id INTEGER PRIMARY KEY AUTOINCREMENT,
        category INTEGER REFERENCES categories (_id) ON DELETE CASCADE,
        month TEXT NOT NULL,
        limit_amount INTEGER NOT NULL CHECK (limit_amount > 0)
    )""",
        // category kosong berarti batas total. UNIQUE biasa menganggap dua nilai kosong berbeda, jadi dipisah.
        "CREATE UNIQUE INDEX idx_budget_category ON budgets (category, month) WHERE category IS NOT NULL",
        "CREATE UNIQUE INDEX idx_budget_total ON budgets (month) WHERE category IS NULL",
        """CREATE TABLE budget_alerts (
        budget_id INTEGER NOT NULL REFERENCES budgets (_id) ON DELETE CASCADE,
        level INTEGER NOT NULL,
        notified_at TEXT NOT NULL,
        PRIMARY KEY (budget_id, level)
    )"""
    )

    private val INDEKS_TRANSAKSI = listOf(
        "CREATE INDEX idx_transaction_date ON transactions (expense, date)",
        "CREATE INDEX idx_transaction_category ON transactions (category, date)"
    )

    private fun tambahKategoriBaru() = KATEGORI_BARU.mapIndexed { i, (nama, jenis) ->
        "INSERT INTO categories (_id, name, kind) VALUES (${KATEGORI_LAMA.size + 1 + i}, '$nama', $jenis)"
    }

    /** Pemasangan baru. */
    val BUAT: List<String> = listOf(
        """CREATE TABLE categories (
        _id INTEGER PRIMARY KEY,
        name TEXT NOT NULL,
        parent INTEGER,
        kind INTEGER NOT NULL DEFAULT 1,
        is_archived INTEGER NOT NULL DEFAULT 0
    )""",
        "CREATE TABLE transactions $KOLOM_TRANSAKSI"
    ) + KATEGORI_LAMA.mapIndexed { i, (_, nama) ->
        "INSERT INTO categories (_id, name, kind) VALUES (${i + 1}, '$nama', 1)"
    } + tambahKategoriBaru() + INDEKS_TRANSAKSI + TABEL_ANGGARAN

    /**
     * Dari versi 1. Transaksi lama dipertahankan:
     * - kategori digeser satu, karena versi 1 menyimpan urutan pilihan (mulai 0), bukan nomornya (mulai 1);
     * - nilai dibulatkan ke rupiah, dan nilai aslinya disimpan di legacy_value;
     * - nilai yang mencurigakan hanya ditandai, tidak ditebak. Rp25 bisa berarti salah ketik 25.000.
     */
    val DARI_1_KE_2: List<String> = listOf(
        "ALTER TABLE categories ADD COLUMN kind INTEGER NOT NULL DEFAULT 1",
        "ALTER TABLE categories ADD COLUMN is_archived INTEGER NOT NULL DEFAULT 0"
    ) + KATEGORI_LAMA.mapIndexed { i, (lama, baru) ->
        "UPDATE categories SET name = '$baru' WHERE _id = ${i + 1} AND name = '$lama'"
    } + tambahKategoriBaru() + listOf(
        "CREATE TABLE transactions_v2 $KOLOM_TRANSAKSI",
        """INSERT INTO transactions_v2 (_id, amount, title, expense, date, description, category, needs_review, legacy_value)
        SELECT _id,
            CASE WHEN value IS NULL OR value < 0 OR value > 9e14 THEN 0 ELSE CAST(ROUND(value) AS INTEGER) END,
            COALESCE(NULLIF(TRIM(title), ''), 'Tanpa judul'),
            CASE WHEN expense = 0 THEN 0 ELSE 1 END,
            COALESCE(NULLIF(date, ''), datetime('now', 'localtime')),
            COALESCE(description, ''),
            CASE WHEN category BETWEEN 0 AND 12 THEN category + 1 ELSE $KATEGORI_UMUM END,
            CASE WHEN value IS NULL OR value < 1000 OR value > 9e14 OR value <> ROUND(value)
                OR category NOT BETWEEN 0 AND 12 OR COALESCE(date, '') = '' THEN 1 ELSE 0 END,
            value
        FROM transactions""",
        "DROP TABLE transactions",
        "ALTER TABLE transactions_v2 RENAME TO transactions"
    ) + INDEKS_TRANSAKSI + TABEL_ANGGARAN
}
