package com.dicoding.myinsight.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject

/**
 * Salinan seluruh catatan dalam satu berkas, untuk dipindah ke ponsel lain atau dipulihkan.
 *
 * @param bulanDisalin lihat [Pengaturan.bulanDisalin]. Ikut dicadangkan supaya batas bulan lalu tetap diteruskan setelah dipulihkan.
 */
data class Cadangan(val dibuat: String, val transaksi: List<Catatan>, val batas: List<Batas>, val bulanDisalin: String) {

    data class Catatan(
        val nominal: Long, val nama: String, val pengeluaran: Boolean, val tanggal: String,
        val keterangan: String, val kategori: Int, val perluDiperiksa: Boolean = false, val nilaiLama: Double? = null
    ) {
        /** Catatan yang isinya sama dianggap catatan yang sama. */
        val isi get() = copy(perluDiperiksa = false, nilaiLama = null)
    }

    /** @param kategori null untuk batas total */
    data class Batas(val kategori: Int?, val bulan: String, val nominal: Long)

    /** Berkasnya dibuat aplikasi yang lebih baru, jadi isinya belum tentu dikenali. */
    class TerlaluBaru : Exception()

    class Hasil(val transaksi: Int, val batas: Int)

    val kosong get() = transaksi.isEmpty() && batas.isEmpty()

    fun keTeks(): String = JSONObject()
        .put("aplikasi", APLIKASI)
        .put("versi", VERSI)
        .put("dibuat", dibuat)
        .put("bulan_disalin", bulanDisalin)
        .put("transaksi", JSONArray().also { larik ->
            for (t in transaksi) larik.put(
                JSONObject()
                    .put("tanggal", t.tanggal).put("nominal", t.nominal).put("pengeluaran", t.pengeluaran)
                    .put("nama", t.nama).put("keterangan", t.keterangan).put("kategori", t.kategori)
                    .apply {
                        if (t.perluDiperiksa) put("perlu_diperiksa", true)
                        t.nilaiLama?.takeIf { it.isFinite() }?.let { put("nilai_lama", it) }
                    }
            )
        })
        .put("batas", JSONArray().also { larik ->
            for (b in batas) larik.put(
                JSONObject().put("bulan", b.bulan).put("nominal", b.nominal).apply { b.kategori?.let { put("kategori", it) } }
            )
        })
        .toString(1)

    /**
     * Memasukkan isi cadangan. Bila gagal di tengah, basis data kembali seperti semula.
     *
     * @param ganti true menghapus dulu semua catatan yang ada, false hanya menambah yang belum ada
     */
    fun pulihkan(db: SQLiteDatabase, ganti: Boolean): Hasil {
        val dikenal = db.rawQuery("SELECT _id FROM categories", null).use { c -> generateSequence { if (c.moveToNext()) c.getInt(0) else null }.toSet() }
        require(transaksi.all { it.kategori in dikenal } && batas.all { it.kategori == null || it.kategori in dikenal })
        db.beginTransaction()
        try {
            if (ganti) {
                db.delete("transactions", null, null)
                db.delete("budgets", null, null)
            }
            val ada = ambil(db, "")
            // Dua catatan kembar yang memang dicatat dua kali tetap dua, jadi yang dihitung banyaknya.
            val sisa = ada.transaksi.groupingBy { it.isi }.eachCount().toMutableMap()
            val transaksiBaru = transaksi.filter { t ->
                val n = sisa[t.isi] ?: 0
                if (n > 0) sisa[t.isi] = n - 1
                n == 0
            }
            val batasAda = ada.batas.map { it.kategori to it.bulan }.toSet()
            val batasBaru = batas.filter { (it.kategori to it.bulan) !in batasAda }
            for (t in transaksiBaru) db.insertOrThrow("transactions", null, ContentValues().apply {
                put("amount", t.nominal)
                put("title", t.nama)
                put("expense", if (t.pengeluaran) 1 else 0)
                put("date", t.tanggal)
                put("description", t.keterangan)
                put("category", t.kategori)
                put("needs_review", if (t.perluDiperiksa) 1 else 0)
                put("legacy_value", t.nilaiLama)
            })
            for (b in batasBaru) db.insertOrThrow("budgets", null, ContentValues().apply {
                put("category", b.kategori)
                put("month", b.bulan)
                put("limit_amount", b.nominal)
            })
            db.setTransactionSuccessful()
            return Hasil(transaksiBaru.size, batasBaru.size)
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        private const val APLIKASI = "InsightKu"
        private const val VERSI = 1
        private val BULAN = Regex("\\d{4}-\\d{2}")

        fun ambil(db: SQLiteDatabase, bulanDisalin: String): Cadangan {
            val transaksi = ArrayList<Catatan>()
            db.rawQuery(
                "SELECT amount, title, expense, date, description, category, needs_review, legacy_value FROM transactions ORDER BY _id", null
            ).use {
                while (it.moveToNext()) transaksi += Catatan(
                    it.getLong(0), it.getString(1), it.getInt(2) == 1, it.getString(3), it.getString(4), it.getInt(5),
                    it.getInt(6) == 1, if (it.isNull(7)) null else it.getDouble(7)
                )
            }
            val batas = ArrayList<Batas>()
            db.rawQuery("SELECT category, month, limit_amount FROM budgets ORDER BY _id", null).use {
                while (it.moveToNext()) batas += Batas(if (it.isNull(0)) null else it.getInt(0), it.getString(1), it.getLong(2))
            }
            return Cadangan(Waktu.keTeks(java.util.Date()), transaksi, batas, bulanDisalin)
        }

        /**
         * Seluruh isi diperiksa di sini, sebelum basis data disentuh.
         * @throws TerlaluBaru atau pengecualian lain bila teksnya bukan cadangan InsightKu yang utuh
         */
        fun dariTeks(teks: String): Cadangan {
            val akar = JSONObject(teks.removePrefix("\uFEFF"))
            require(akar.getString("aplikasi") == APLIKASI)
            if (akar.getInt("versi") > VERSI) throw TerlaluBaru()
            return Cadangan(
                dibuat = akar.getString("dibuat"),
                transaksi = akar.getJSONArray("transaksi").tiap { t ->
                    Catatan(
                        t.getLong("nominal").also { require(it >= 0) }, t.getString("nama"), t.getBoolean("pengeluaran"),
                        t.getString("tanggal").also { require(it.isNotBlank()) }, t.getString("keterangan"), t.getInt("kategori"),
                        t.optBoolean("perlu_diperiksa"), if (t.has("nilai_lama")) t.getDouble("nilai_lama") else null
                    )
                },
                batas = akar.getJSONArray("batas").tiap { b ->
                    Batas(
                        if (b.has("kategori")) b.getInt("kategori") else null,
                        b.getString("bulan").also { require(it.matches(BULAN)) }, b.getLong("nominal").also { require(it > 0) }
                    )
                }.distinctBy { it.kategori to it.bulan },
                bulanDisalin = akar.optString("bulan_disalin")
            )
        }

        private fun <T> JSONArray.tiap(baca: (JSONObject) -> T): List<T> = List(length()) { baca(getJSONObject(it)) }
    }
}
