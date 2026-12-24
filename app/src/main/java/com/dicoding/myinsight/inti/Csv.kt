package com.dicoding.myinsight.inti

object Csv {
    /** Tulisan yang diawali tanda rumus diberi petik, supaya Excel tidak menjalankannya. */
    private fun kolom(teks: String): String {
        val aman = if (teks.isNotEmpty() && teks[0] in "=+-@\t\r") "'$teks" else teks
        return if (aman.any { it in "\",;\n\r" }) "\"" + aman.replace("\"", "\"\"") + "\"" else aman
    }

    /** Memakai titik koma, karena itu pemisah kolom di Excel berbahasa Indonesia. Diawali penanda UTF-8 supaya huruf terbaca benar. */
    fun susun(judul: List<String>, baris: List<List<String>>): String =
        "\uFEFF" + (listOf(judul) + baris).joinToString("\r\n", postfix = "\r\n") { it.joinToString(";") { k -> kolom(k) } }
}
