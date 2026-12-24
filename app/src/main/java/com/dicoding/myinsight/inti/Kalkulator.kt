package com.dicoding.myinsight.inti

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Rumus sederhana di papan angka. Kali dan bagi didahulukan, hasilnya selalu rupiah bulat. */
object Kalkulator {
    const val OPERATOR = "+−×÷"
    const val PANJANG_MAKS = 24
    private const val DIGIT_MAKS = 12

    fun tekan(rumus: String, tombol: String): String = when {
        tombol.isEmpty() -> rumus
        tombol[0] in OPERATOR -> when {
            rumus.isEmpty() -> rumus
            rumus.last() in OPERATOR -> rumus.dropLast(1) + tombol
            else -> rumus + tombol
        }
        else -> tambahAngka(rumus, tombol)
    }

    private fun tambahAngka(rumus: String, digit: String): String {
        val angka = rumus.takeLastWhile { it.isDigit() }
        val awal = rumus.dropLast(angka.length)
        val baru = (angka + digit).trimStart('0').ifEmpty { "0" }
        return if (baru.length > DIGIT_MAKS || awal.length + baru.length > PANJANG_MAKS) rumus else awal + baru
    }

    fun hapus(rumus: String): String = rumus.dropLast(1)

    /**
     * Menambahkan harga dari struk ke rumus yang sudah ada. Harga tiap barang ikut ditulis selama muat,
     * kalau tidak cukup totalnya. Operator yang sudah diketik di ujung tetap dipakai.
     */
    fun tambah(rumus: String, harga: List<Long>): String {
        val total = harga.sum().toString()
        val rincian = harga.joinToString("+")
        if (hitung(rumus) == 0L && !adaOperator(rumus)) return if (rincian.length <= PANJANG_MAKS) rincian else total
        val awal = if (rumus.last() in OPERATOR) rumus else "$rumus+"
        if (awal.last() == '+' && (awal + rincian).length <= PANJANG_MAKS) return awal + rincian
        val gabung = awal + total
        return if (gabung.length <= PANJANG_MAKS) gabung else hitung(gabung)?.takeIf { it > 0 }?.toString() ?: rumus
    }

    /** null bila membagi dengan nol atau hasilnya di luar batas wajar. Operator di ujung diabaikan. Pembulatan hanya di akhir. */
    fun hitung(rumus: String): Long? {
        val bagian = Regex("\\d+|[$OPERATOR]").findAll(rumus.trimEnd { it in OPERATOR }).map { it.value }.toList()
        if (bagian.isEmpty()) return 0
        val suku = mutableListOf(bagian[0].toBigDecimalOrNull() ?: return null)
        for (i in 1 until bagian.size - 1 step 2) {
            val kanan = bagian[i + 1].toBigDecimalOrNull() ?: return null
            when (bagian[i]) {
                "+" -> suku.add(kanan)
                "−" -> suku.add(kanan.negate())
                "×" -> suku.add(suku.removeAt(suku.size - 1).multiply(kanan, MathContext.DECIMAL128))
                else -> {
                    if (kanan.signum() == 0) return null
                    suku.add(suku.removeAt(suku.size - 1).divide(kanan, MathContext.DECIMAL128))
                }
            }
        }
        val hasil = suku.fold(BigDecimal.ZERO) { a, b -> a.add(b) }.setScale(0, RoundingMode.HALF_UP)
        return if (hasil.abs() > BigDecimal.valueOf(Rupiah.MAKS)) null else hasil.toLong()
    }

    fun adaOperator(rumus: String): Boolean = rumus.trimEnd { it in OPERATOR }.any { it in OPERATOR }

    /** "28000+3500" ditampilkan sebagai "28.000 + 3.500". */
    fun tampil(rumus: String): String =
        Regex("\\d+|[$OPERATOR]").findAll(rumus).joinToString("") {
            if (it.value[0] in OPERATOR) " ${it.value} " else Rupiah.angka(it.value.toLong())
        }.ifEmpty { "0" }
}
