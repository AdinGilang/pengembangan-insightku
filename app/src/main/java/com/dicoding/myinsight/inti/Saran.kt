package com.dicoding.myinsight.inti

/** Saran dari catatan pengguna sendiri. Tidak menebak bila datanya belum cukup. */
object Saran {
    private const val BULAN_PERLU = 3

    data class Kenaikan(val selisih: Long, val persen: Int)

    /**
     * Kategori yang naik minimal 20% dan Rp50.000 dibanding rata-rata tiga bulan.
     * @param sebelumnya pengeluaran sampai tanggal yang sama di tiga bulan sebelumnya
     */
    fun kenaikan(kini: Long, sebelumnya: List<Long>): Kenaikan? {
        if (sebelumnya.size < BULAN_PERLU || sebelumnya.any { it <= 0 }) return null
        val rata = sebelumnya.sum() / sebelumnya.size
        val selisih = kini - rata
        if (rata <= 0 || selisih < 50_000 || selisih * 100 < rata * 20) return null
        return Kenaikan(selisih, (selisih * 100 / rata).toInt())
    }

    /** Nilai tengah tiga bulan penuh, dibulatkan naik ke Rp50.000. */
    fun usulanBatas(tigaBulan: List<Long>): Long? {
        if (tigaBulan.size < BULAN_PERLU || tigaBulan.any { it <= 0 }) return null
        val tengah = tigaBulan.sorted()[tigaBulan.size / 2]
        return (tengah + 49_999) / 50_000 * 50_000
    }
}
