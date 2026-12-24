package com.dicoding.myinsight.inti

enum class StatusAnggaran { AMAN, MENDEKATI, TERCAPAI, LEWAT }

/** Perhitungan anggaran. Semua uang dalam rupiah bulat, tanpa pecahan. */
object Anggaran {
    const val AMBANG_DEKAT = 80
    const val AMBANG_PENUH = 100

    /** Persentase harus turun sejauh ini di bawah ambang sebelum peringatan yang sama boleh muncul lagi. */
    private const val JARAK_ULANG = 5

    /** null berarti batas belum diatur. */
    fun status(terpakai: Long, batas: Long): StatusAnggaran? = when {
        batas <= 0 -> null
        terpakai > batas -> StatusAnggaran.LEWAT
        terpakai == batas -> StatusAnggaran.TERCAPAI
        terpakai * 100 >= batas * AMBANG_DEKAT -> StatusAnggaran.MENDEKATI
        else -> StatusAnggaran.AMAN
    }

    /**
     * Uang yang boleh dipakai per hari sampai akhir bulan, termasuk hari ini, dibulatkan turun ke ribuan.
     * null bila batas belum diatur atau sudah habis.
     */
    fun sisaPerHari(batas: Long, terpakai: Long, tagihanMendatang: Long, tanggal: Int, jumlahHari: Int): Long? {
        val sisa = batas - terpakai - tagihanMendatang
        if (batas <= 0 || sisa <= 0 || tanggal !in 1..jumlahHari) return null
        return sisa / (jumlahHari - tanggal + 1) / 1000 * 1000
    }

    /**
     * Sisa jatah hari ini: jatah yang dihitung di awal hari, dikurangi yang sudah dibelanjakan hari ini. Negatif bila sudah lewat.
     * Dipakai di Beranda dan Catat supaya angkanya sama.
     *
     * @param terpakai seluruh pengeluaran bulan ini, termasuk [hariIni]
     * @return null bila batas belum diatur atau sudah habis sebelum hari ini
     */
    fun sisaHariIni(batas: Long, terpakai: Long, hariIni: Long, tanggal: Int, jumlahHari: Int): Long? =
        sisaPerHari(batas, terpakai - hariIni, 0, tanggal, jumlahHari)?.minus(hariIni)

    /** Rata-rata pengeluaran, dibulatkan turun ke ribuan kecuali yang kecil. Dipakai di Beranda dan Laporan supaya angkanya sama. */
    fun rataPerHari(terpakai: Long, hari: Int): Long = (terpakai / hari).let { if (it >= 10_000) it / 1000 * 1000 else it }

    /** Terlalu awal untuk menebak akhir bulan bila belum lewat 7 hari atau catatannya masih sedikit. */
    fun cukupData(tanggal: Int, jumlahTransaksi: Int, jumlahHariBerbeda: Int): Boolean =
        tanggal >= 7 && jumlahTransaksi >= 5 && jumlahHariBerbeda >= 4

    /**
     * Jumlah pembayaran besar yang biasanya sekali sebulan, seperti kos atau cicilan: paling sedikit
     * sepuluh kali nilai tengah transaksi dan sepersepuluh total bulan itu.
     */
    fun sekaliBayar(nominal: List<Long>): Long {
        if (nominal.isEmpty()) return 0
        val tengah = nominal.sorted()[nominal.size / 2]
        val total = nominal.sum()
        return nominal.filter { it >= tengah * 10 && it * 10 >= total }.sum()
    }

    /** Perkiraan akhir bulan dari semua nominal pengeluaran bulan ini. */
    fun perkiraan(nominal: List<Long>, tanggal: Int, jumlahHari: Int): Long {
        val tetap = sekaliBayar(nominal)
        return perkiraan(nominal.sum() - tetap, tetap, 0, tanggal, jumlahHari)
    }

    /**
     * Perkiraan pengeluaran akhir bulan. Tagihan tetap tidak ikut dikalikan,
     * supaya bayar kos di awal bulan tidak membuat perkiraan melonjak.
     */
    fun perkiraan(tidakTetap: Long, tetap: Long, tagihanMendatang: Long, tanggal: Int, jumlahHari: Int): Long {
        require(tanggal in 1..jumlahHari)
        return tetap + tagihanMendatang + (tidakTetap * jumlahHari + tanggal - 1) / tanggal
    }

    fun lajuBerlebih(perkiraan: Long, batas: Long): Boolean = batas > 0 && perkiraan * 100 > batas * 110

    /**
     * @param kirim ambang yang perlu diberitahukan sekarang, atau null
     * @param tercatat ambang yang dianggap sudah diberitahukan setelah ini
     */
    data class Keputusan(val kirim: Int?, val tercatat: Set<Int>)

    /**
     * Menentukan peringatan setelah transaksi berubah. Tiap ambang hanya dikirim sekali,
     * dan bila dua ambang terlewati sekaligus, cukup yang tertinggi.
     *
     * @param batasBerubah true saat pengguna baru mengubah batas: keadaannya ditampilkan di layar, bukan lewat notifikasi
     */
    fun putuskan(terpakai: Long, batas: Long, tercatat: Set<Int>, batasBerubah: Boolean = false): Keputusan {
        if (batas <= 0) return Keputusan(null, emptySet())
        val masihBerlaku = tercatat.filter { terpakai * 100 >= batas * (it - JARAK_ULANG) }.toSet()
        val terlewati = listOf(AMBANG_DEKAT, AMBANG_PENUH).filter { terpakai * 100 >= batas * it }.toSet()
        val baru = terlewati - masihBerlaku
        val puncak = baru.maxOrNull()?.takeIf { !batasBerubah && it > (masihBerlaku.maxOrNull() ?: 0) }
        return Keputusan(puncak, masihBerlaku + terlewati)
    }
}
