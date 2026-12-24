package com.dicoding.myinsight.inti

/** Kalimat peringatan anggaran. Dipakai di Beranda dan di notifikasi, supaya bunyinya selalu sama. */
object Pesan {
    data class Isi(val judul: String, val rincian: String)

    /**
     * @param nama kategori, atau null untuk batas total
     * @param akhir hari terakhir bulan, misalnya "31 Des"
     * @return null bila masih aman atau batas belum diatur
     */
    fun anggaran(nama: String?, batas: Long, terpakai: Long, akhir: String): Isi? {
        return when (Anggaran.status(terpakai, batas)) {
            StatusAnggaran.LEWAT -> Isi(
                "${nama ?: "Pengeluaran bulan ini"} lewat ${Rupiah.format(terpakai - batas)} dari batas", "Batasnya ${Rupiah.format(batas)} sampai $akhir."
            )
            StatusAnggaran.TERCAPAI -> Isi(
                if (nama == null) "Batas bulan ini sudah habis" else "$nama sudah mencapai batas", "Batas ${Rupiah.format(batas)} terpakai seluruhnya."
            )
            StatusAnggaran.MENDEKATI -> Isi(
                "${nama ?: "Batas bulan ini"} sudah terpakai ${terpakai * 100 / batas}%", "Sisa ${Rupiah.format(batas - terpakai)} sampai $akhir."
            )
            else -> null
        }
    }

    fun laju(perkiraan: Long, batas: Long) = Isi(
        "Belanja bulan ini terlalu cepat",
        "Dengan laju sekarang, akhir bulan bisa mencapai sekitar ${Rupiah.format(perkiraan / 1000 * 1000)}. " +
            "Batasnya ${Rupiah.format(batas)}."
    )
}
