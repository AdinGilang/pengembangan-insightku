package com.dicoding.myinsight.inti

object Persen {
    /** Membagi 100% ke tiap nilai sehingga jumlahnya selalu tepat 100, bukan 99 atau 101. */
    fun bagi(nilai: List<Long>): List<Int> {
        val total = nilai.sum()
        if (total <= 0) return nilai.map { 0 }
        val dasar = nilai.map { (it * 100 / total).toInt() }.toMutableList()
        nilai.indices.sortedByDescending { nilai[it] * 100 % total }
            .take(100 - dasar.sum())
            .forEach { dasar[it]++ }
        return dasar
    }
}
