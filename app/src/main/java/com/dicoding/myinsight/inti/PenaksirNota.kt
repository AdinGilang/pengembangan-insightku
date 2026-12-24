package com.dicoding.myinsight.inti

import kotlin.math.exp
import kotlin.math.ln

/**
 * Menggabungkan bacaan harga tiap barang dan totalnya. Tulisan tangan sering punya beberapa bacaan yang mungkin,
 * jadi dipilih susunan yang jumlahnya cocok dengan total.
 */
object PenaksirNota {
    /** @param skor logaritma peluang, makin dekat ke 0 makin yakin */
    data class Calon(val nilai: Long, val skor: Double)

    /** @param cocok jumlah barangnya sama dengan total yang tertulis */
    data class Taksiran(val total: Long, val barang: List<Long>, val lain: Long?, val cocok: Boolean, val yakin: Boolean)

    private const val HURUF = "0123456789K"
    private const val KOSONG = 11
    private const val LEBAR = 24
    private const val JUMLAH_MAKS = 4000

    /** Selisih skor yang masih diterima supaya jumlahnya cocok. Lebih dari ini berarti dipaksakan. */
    private const val TOLERANSI = 9.0

    /** Mengubah keluaran model menjadi beberapa nilai yang paling mungkin. */
    fun calon(keluaran: Array<FloatArray>, banyak: Int = 8): List<Calon> {
        // Tiap awalan menyimpan dua skor: berakhir di kosong, dan berakhir di hurufnya sendiri.
        var berkas = mapOf("" to doubleArrayOf(0.0, Double.NEGATIVE_INFINITY))
        for (langkah in keluaran) {
            val baru = HashMap<String, DoubleArray>()
            fun tambah(teks: String, ke: Int, skor: Double) {
                val s = baru.getOrPut(teks) { doubleArrayOf(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY) }
                s[ke] = gabung(s[ke], skor)
            }
            for ((teks, s) in berkas) {
                val semua = gabung(s[0], s[1])
                tambah(teks, 0, semua + langkah[KOSONG])
                for (h in HURUF.indices) {
                    val p = langkah[h].toDouble()
                    if (p < -14) continue
                    if (teks.isNotEmpty() && teks.last() == HURUF[h]) {
                        tambah(teks, 1, s[1] + p)
                        tambah(teks + HURUF[h], 1, s[0] + p)
                    } else tambah(teks + HURUF[h], 1, semua + p)
                }
            }
            berkas = baru.entries.sortedByDescending { gabung(it.value[0], it.value[1]) }.take(LEBAR).associate { it.key to it.value }
        }
        val nilai = LinkedHashMap<Long, Double>()
        for ((teks, s) in berkas) {
            val (n, denda) = nilaiDari(teks) ?: continue
            nilai[n] = gabung(nilai[n] ?: Double.NEGATIVE_INFINITY, gabung(s[0], s[1]) - denda - janggal(n))
        }
        return nilai.map { Calon(it.key, it.value) }.sortedByDescending { it.skor }.take(banyak)
    }

    /** Harga yang jarang ada di nota sedikit dikurangi peluangnya. Yang tertulis jelas tetap menang. */
    private fun janggal(n: Long): Double =
        (if (n < 10_000) 1.0 else 0.0) + (if (n >= 1_000_000) 1.5 else 0.0) + (if (n % 5_000 != 0L) 0.7 else 0.0)

    /** "55K" menjadi 55.000. Nota jarang memuat harga di bawah seribu, jadi "55" juga dianggap 55.000 dengan [denda]. */
    internal fun nilaiDari(teks: String): Pair<Long, Double>? {
        val angka = teks.substringBefore('K')
        if (angka.isEmpty() || angka[0] == '0' || angka.length > 7 || teks.substringAfter('K', "").isNotEmpty()) return null
        val n = angka.toLong()
        return when {
            teks.endsWith('K') -> if (angka.length <= 5) n * 1000 to 0.0 else null
            n < 1000 -> n * 1000 to 2.5
            n % 100 == 0L -> n to 0.0
            else -> n to 3.0
        }
    }

    /**
     * @param barang calon nilai tiap barang dari atas ke bawah
     * @param potongan barang yang ditandai minus
     * @param total calon nilai tiap tempat yang mungkin berisi total. Yang ditulis paling akhir di urutan terakhir
     */
    fun taksir(barang: List<List<Calon>>, potongan: Set<Int> = emptySet(), total: List<List<Calon>>): Taksiran? {
        val isi = barang.withIndex().filter { it.value.isNotEmpty() }
        val tempat = total.filter { it.isNotEmpty() }
        if (isi.isEmpty() && tempat.isEmpty()) return null
        val bebas = isi.sumOf { it.value[0].skor }

        // Semua jumlah yang mungkin, masing-masing dengan susunan terbaiknya.
        var jumlah = mapOf(0L to Pair(0.0, emptyList<Long>()))
        for ((i, calon) in isi) {
            val baru = HashMap<Long, Pair<Double, List<Long>>>()
            for ((s, lama) in jumlah) for (c in calon) {
                val nilai = if (i in potongan) -c.nilai else c.nilai
                val skor = lama.first + c.skor
                if (skor > (baru[s + nilai]?.first ?: Double.NEGATIVE_INFINITY)) baru[s + nilai] = skor to lama.second + nilai
            }
            jumlah = if (baru.size <= JUMLAH_MAKS) baru
            else baru.entries.sortedByDescending { it.value.first }.take(JUMLAH_MAKS).associate { it.key to it.value }
        }

        class Cocok(val total: Long, val barang: List<Long>, val skor: Double)
        val cocok = if (isi.isEmpty()) emptyList() else tempat.flatMap { t ->
            t.mapNotNull { c ->
                jumlah[c.nilai]?.takeIf { c.nilai > 0 }?.let { (skor, susunan) -> Cocok(c.nilai, susunan, skor + c.skor - bebas - t[0].skor) }
            }
        }.sortedByDescending { it.skor }
        val terbaik = cocok.firstOrNull()
        if (terbaik != null && terbaik.skor > -TOLERANSI) {
            val kedua = cocok.firstOrNull { it.total != terbaik.total }
            val jauh = kedua == null || terbaik.skor - kedua.skor > 3
            // Satu barang yang totalnya sama hanya bukti lemah bila dua-duanya diragukan.
            // Makin banyak yang harus digeser supaya jumlahnya cocok, makin mungkin cocoknya hanya kebetulan.
            return Taksiran(terbaik.total, terbaik.barang, if (jauh) null else kedua?.total, true, jauh && terbaik.skor > -2)
        }

        val susunan = isi.map { (i, c) -> if (i in potongan) -c[0].nilai else c[0].nilai }
        val dariBarang = susunan.sum().takeIf { isi.isNotEmpty() && it > 0 }
        val tertulis = tempat.maxByOrNull { it[0].skor }
        if (tertulis == null) return dariBarang?.let { Taksiran(it, susunan, null, cocok = false, yakin = false) }
        // Total yang tertulis satu bacaan saja, sedangkan jumlah barang mengumpulkan kesalahan semua barisnya.
        return Taksiran(tertulis[0].nilai, emptyList(), dariBarang?.takeIf { it != tertulis[0].nilai }, cocok = false, yakin = false)
    }

    private fun gabung(a: Double, b: Double): Double {
        if (a == Double.NEGATIVE_INFINITY) return b
        if (b == Double.NEGATIVE_INFINITY) return a
        val besar = maxOf(a, b)
        return besar + ln(1 + exp(minOf(a, b) - besar))
    }
}
