package com.dicoding.myinsight.inti

/**
 * Satu-satunya tempat uang dibaca dan ditulis. Nilainya selalu rupiah bulat (Long),
 * jadi tidak ada pembulatan seperti pada Float.
 */
object Rupiah {
    /** Batas wajar satu transaksi: Rp999.999.999.999. */
    const val MAKS = 999_999_999_999L

    private val POLOS = Regex("\\d+")
    private val BERTITIK = Regex("\\d{1,3}(\\.\\d{3})+")

    /** "25.000", "Rp 25.000", dan "25000" menjadi 25000. Tulisan yang meragukan, seperti "1.2.3", menjadi null. */
    fun urai(teks: String): Long? {
        val bersih = teks.trim().removePrefix("Rp").replace(" ", "").replace("\u00A0", "")
        if (!POLOS.matches(bersih) && !BERTITIK.matches(bersih)) return null
        return bersih.replace(".", "").toLongOrNull()?.takeIf { it <= MAKS }
    }

    /** 25000 menjadi "25.000". */
    fun angka(nilai: Long): String {
        val tanda = if (nilai < 0) "-" else ""
        val digit = nilai.toString().removePrefix("-")
        return tanda + digit.reversed().chunked(3).joinToString(".").reversed()
    }

    /** 25000 menjadi "Rp25.000", dan -25000 menjadi "-Rp25.000". */
    fun format(nilai: Long): String =
        if (nilai < 0) "-Rp" + angka(nilai).removePrefix("-") else "Rp" + angka(nilai)

    /** 3041000 menjadi "Rp3,04 juta". Untuk perkiraan, yang tidak perlu angka lengkap. */
    fun singkat(nilai: Long): String {
        val (satuan, nama) = when {
            nilai >= 1_000_000_000 -> 1_000_000_000L to "miliar"
            nilai >= 1_000_000 -> 1_000_000L to "juta"
            else -> return format(nilai)
        }
        val perseratus = nilai / (satuan / 100)
        val pecahan = (perseratus % 100).toString().padStart(2, '0').trimEnd('0')
        return "Rp" + angka(perseratus / 100) + (if (pecahan.isEmpty()) "" else ",$pecahan") + " " + nama
    }

    /** Nominal transaksi dengan tanda, supaya masuk dan keluar tidak hanya dibedakan warna. */
    fun bertanda(nilai: Long, pengeluaran: Boolean): String = (if (pengeluaran) "−" else "+") + format(nilai)
}
