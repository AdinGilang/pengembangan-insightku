package com.dicoding.myinsight.data

import java.util.Date

/**
 * @param value rupiah bulat, selalu positif. Arah uangnya ada di [isExpense].
 * @param nilaiLama nilai asli dari InsightKu versi 1, hanya untuk transaksi yang dipindahkan
 */
data class Transaction(
    val id: Int,
    val value: Long,
    val title: String,
    val isExpense: Boolean,
    val date: Date,
    val desc: String,
    val category: Int,
    val perluDiperiksa: Boolean = false,
    val nilaiLama: Double? = null
)

/** Transaksi untuk ditampilkan di daftar, lengkap dengan nama kategorinya. */
data class BarisTransaksi(
    val id: Int,
    val title: String,
    val value: Long,
    val isExpense: Boolean,
    val idKategori: Int,
    val category: String,
    val date: String,
    val perluDiperiksa: Boolean
)

data class Kategori(val id: Int, val nama: String, val pengeluaran: Boolean)

data class JumlahKategori(val id: Int, val nama: String, val jumlah: Long)

/** Satu batas anggaran dan pemakaiannya. [kategori] dan [nama] kosong untuk batas total. */
data class Posisi(val idBatas: Int, val kategori: Int?, val nama: String?, val batas: Long, val terpakai: Long) {
    val sisa get() = batas - terpakai
}
