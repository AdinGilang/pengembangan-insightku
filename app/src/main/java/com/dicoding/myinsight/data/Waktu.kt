package com.dicoding.myinsight.data

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Tanggal di basis data selalu memakai angka Latin, apa pun bahasa ponselnya. */
object Waktu {
    private const val POLA = "yyyy-MM-dd HH:mm:ss"
    private val INDONESIA: Locale = Locale.forLanguageTag("id-ID")

    fun keTeks(tanggal: Date): String = SimpleDateFormat(POLA, Locale.US).format(tanggal)

    fun dariTeks(teks: String): Date? = try {
        SimpleDateFormat(POLA, Locale.US).parse(teks)
    } catch (e: ParseException) {
        null
    }

    /** 24 Des 2026 */
    fun pendek(tanggal: Date): String = tulis("d MMM yyyy", tanggal)

    /** 31 Des */
    fun hariBulan(tanggal: Date): String = tulis("d MMM", tanggal)

    /** 09.12 */
    fun jam(tanggal: Date): String = tulis("HH.mm", tanggal)

    /** Desember 2026 */
    fun bulanTahun(tanggal: Date): String = tulis("LLLL yyyy", tanggal).replaceFirstChar { it.uppercase() }

    /** Desember */
    fun bulan(tanggal: Date): String = tulis("LLLL", tanggal).replaceFirstChar { it.uppercase() }

    /** "Hari ini, 24 Desember", "Kemarin, 23 Desember", lalu "Selasa, 22 Desember". */
    fun hari(tanggal: Date, kini: Calendar = Calendar.getInstance()): String {
        val kemarin = (kini.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -1) }
        val awalan = when (kunciHari(tanggal)) {
            kunciHari(kini.time) -> "Hari ini"
            kunciHari(kemarin.time) -> "Kemarin"
            else -> tulis("EEEE", tanggal).replaceFirstChar { it.uppercase() }
        }
        val tahunSama = keTeks(tanggal).take(4) == keTeks(kini.time).take(4)
        return "$awalan, " + tulis(if (tahunSama) "d MMMM" else "d MMMM yyyy", tanggal)
    }

    fun hariIni(tanggal: Date): Boolean = kunciHari(tanggal) == kunciHari(Date())

    private fun kunciHari(tanggal: Date) = keTeks(tanggal).substring(0, 10)
    private fun tulis(pola: String, tanggal: Date) = SimpleDateFormat(pola, INDONESIA).format(tanggal)
}

/** Dari [awal] (termasuk) sampai sebelum [akhir]. */
data class Rentang(val awal: String, val akhir: String) {
    /** Bulan dalam bentuk 2026-12. */
    val kunci: String get() = awal.substring(0, 7)

    companion object {
        fun bulan(kapan: Calendar = Calendar.getInstance()): Rentang {
            val awal = awalBulan(kapan)
            val akhir = (awal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
            return Rentang(Waktu.keTeks(awal.time), Waktu.keTeks(akhir.time))
        }

        fun hari(kapan: Calendar = Calendar.getInstance()): Rentang {
            val awal = awalHari(kapan)
            val akhir = (awal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
            return Rentang(Waktu.keTeks(awal.time), Waktu.keTeks(akhir.time))
        }

        /**
         * Bulan-bulan sebelum [kapan], yang terdekat lebih dulu.
         * @param sampaiTanggal bila diisi, tiap bulan hanya dihitung sampai tanggal itu
         */
        fun sebelumnya(kapan: Calendar, jumlah: Int, sampaiTanggal: Int? = null): List<Rentang> = (1..jumlah).map { n ->
            val awal = awalBulan(kapan).apply { add(Calendar.MONTH, -n) }
            val penuh = bulan(awal)
            if (sampaiTanggal == null || sampaiTanggal >= awal.getActualMaximum(Calendar.DAY_OF_MONTH)) {
                penuh
            } else {
                val akhir = (awal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, sampaiTanggal) }
                Rentang(penuh.awal, Waktu.keTeks(akhir.time))
            }
        }

        private fun awalBulan(kapan: Calendar) = awalHari(kapan).apply { set(Calendar.DAY_OF_MONTH, 1) }

        private fun awalHari(kapan: Calendar) = (kapan.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
}
