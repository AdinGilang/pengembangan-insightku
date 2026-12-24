package com.dicoding.myinsight.inti

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Mengambil total, tanggal, dan nama toko dari tulisan struk.
 * Hasilnya hanya usulan: pengguna selalu memeriksa sebelum menyimpan.
 */
object PembacaStruk {
    /** Satu kata hasil pengenalan teks beserta letaknya di foto. */
    data class Kata(val teks: String, val kiri: Int, val atas: Int, val bawah: Int, val kanan: Int = kiri) {
        val tengah get() = (atas + bawah) / 2
    }

    /** Ruang di bawah judul JUMLAH pada nota bertabel, sampai baris total. */
    data class Kolom(val kiri: Int, val kanan: Int, val atas: Int, val bawah: Int, val tinggiHuruf: Int)

    enum class Keyakinan { TINGGI, SEDANG, RENDAH }

    data class Tanggal(val tahun: Int, val bulan: Int, val hari: Int)

    /**
     * @param pilihanLain total lain yang masuk akal, saat angka di struk tidak saling cocok
     * @param kategori nomor kategori di Skema, bila tokonya dikenali
     * @param barang harga tiap barang, bila [total] dijumlahkan dari kolom JUMLAH karena angka totalnya tidak terbaca
     * @param angka nominal lain di struk untuk dipilih pengguna, bila [total] tidak ditemukan
     */
    data class Hasil(
        val total: Long?, val pilihanLain: Long?, val keyakinan: Keyakinan, val tanggal: Tanggal?,
        val toko: String?, val kategori: Int?, val barang: List<Long> = emptyList(), val angka: List<Long> = emptyList()
    )

    private class Toko(val pola: Regex, val nama: String, val kategori: Int?)

    private const val MAKAN = 2
    private const val TRANSPORTASI = 5
    private const val KESEHATAN = 8
    private const val BELANJA = 14
    private val TOKO = listOf(
        Toko(Regex("INDOMARET|INDOMARCO"), "Indomaret", BELANJA),
        Toko(Regex("ALFAMIDI|MIDI UTAMA"), "Alfamidi", BELANJA),
        Toko(Regex("ALFAMART|SUMBER ALFARIA"), "Alfamart", BELANJA),
        Toko(Regex("SUPERINDO|SUPER INDO"), "Superindo", BELANJA),
        Toko(Regex("HYPERMART"), "Hypermart", BELANJA),
        Toko(Regex("TRANSMART"), "Transmart", BELANJA),
        Toko(Regex("GUARDIAN"), "Guardian", KESEHATAN),
        Toko(Regex("WATSONS"), "Watsons", KESEHATAN),
        Toko(Regex("KIMIA FARMA"), "Kimia Farma", KESEHATAN),
        Toko(Regex("PERTAMINA|SPBU"), "Pertamina", TRANSPORTASI),
        Toko(Regex("KFC|KENTUCKY"), "KFC", MAKAN),
        Toko(Regex("MCDONALD"), "McDonald's", MAKAN),
        Toko(Regex("STARBUCKS"), "Starbucks", MAKAN)
    )

    /** Jenis usaha dari tulisan di kepala nota, untuk toko yang tidak ada di daftar. */
    private val USAHA = listOf(
        Regex("BENGKEL|MOTOR|SPARE ?PART|\\bBAN\\b|\\bOLI\\b") to TRANSPORTASI,
        Regex("APOTE[KC]|KLINIK|FARMA") to KESEHATAN,
        Regex("WARUNG|RESTO|RUMAH MAKAN|KOPI|COFFEE|CAFE|BAKSO|AYAM|SATE|KITCHEN") to MAKAN,
        Regex("SWALAYAN|MINIMARKET|SUPERMARKET|TOSERBA|GROSIR") to BELANJA
    )

    /** Kata yang selisih tingginya kurang dari setengah tinggi huruf dianggap sebaris: label di kiri, angka di kanan. */
    fun susunBaris(kata: List<Kata>): List<String> = kelompokkan(kata).map { b -> b.joinToString(" ") { it.teks } }

    private fun kelompokkan(kata: List<Kata>): List<List<Kata>> {
        if (kata.isEmpty()) return emptyList()
        val tinggi = kata.map { it.bawah - it.atas }.sorted()[kata.size / 2].coerceAtLeast(1)
        val baris = mutableListOf<MutableList<Kata>>()
        for (k in kata.sortedBy { it.atas + it.bawah }) {
            val tengah = (k.atas + k.bawah) / 2.0
            val sebaris = baris.lastOrNull()?.takeIf { b -> abs(b.map { (it.atas + it.bawah) / 2.0 }.average() - tengah) < tinggi * 0.5 }
            if (sebaris != null) sebaris.add(k) else baris.add(mutableListOf(k))
        }
        return baris.map { b -> b.sortedBy { it.kiri } }
    }

    /**
     * Meluruskan letak kata dari struk yang miring, difoto dari samping, atau kertasnya melengkung, supaya label dan
     * angkanya sebaris lagi. Dicari kemiringan [a], perubahan kemiringan dari atas ke bawah [b], dan lengkungan [c]
     * yang membuat kata-katanya paling rapat berkumpul menjadi baris.
     */
    fun luruskan(kata: List<Kata>): List<Kata> {
        if (kata.size < 6) return kata
        val tinggi = kata.map { it.bawah - it.atas }.sorted()[kata.size / 2].coerceAtLeast(4).toDouble()
        val x = DoubleArray(kata.size) { (kata[it].kiri + kata[it].kanan) / 2.0 }
        val y = DoubleArray(kata.size) { kata[it].tengah.toDouble() }
        val kiri = x.min()
        val lebar = (x.max() - kiri).coerceAtLeast(1.0)
        val atas = y.min()
        val panjang = (y.max() - atas).coerceAtLeast(1.0)
        fun geser(i: Int, a: Double, b: Double, c: Double): Double {
            val u = (x[i] - kiri) / lebar
            return (a + b * ((y[i] - atas) / panjang - 0.5)) * (x[i] - kiri) + c * tinggi * 4 * u * (1 - u)
        }
        val kotak = tinggi / 4
        val isi = IntArray(((panjang + lebar * 2 + tinggi * 12) / kotak).toInt() + 8)
        fun nilai(a: Double, b: Double, c: Double): Double {
            isi.fill(0)
            for (i in x.indices) {
                val n = ((y[i] - geser(i, a, b, c) - atas + lebar + tinggi * 6) / kotak).toInt()
                if (n in isi.indices) isi[n]++
            }
            var jumlah = 0.0
            for (n in 1 until isi.size - 1) jumlah += isi[n] * (isi[n] + 0.7 * (isi[n - 1] + isi[n + 1]))
            // Bila sama rapatnya, dipilih yang paling sedikit mengubah.
            return jumlah / x.size - abs(a) * 0.8 - abs(b) * 0.8 - abs(c) * 0.08
        }
        var terbaik = Triple(0.0, 0.0, 0.0)
        var skor = nilai(0.0, 0.0, 0.0)
        fun cari(langkahA: Double, langkahB: Double, langkahC: Double, na: Int, nb: Int, nc: Int) {
            val (a0, b0, c0) = terbaik
            for (i in -na..na) for (j in -nb..nb) for (k in -nc..nc) {
                val a = a0 + i * langkahA
                val b = b0 + j * langkahB
                val c = c0 + k * langkahC
                val s = nilai(a, b, c)
                if (s > skor) {
                    skor = s
                    terbaik = Triple(a, b, c)
                }
            }
        }
        cari(0.0125, 0.05, 0.4, 28, 7, 8)
        cari(0.004, 0.0167, 0.133, 3, 3, 3)
        val (a, b, c) = terbaik
        return kata.mapIndexed { i, k ->
            val g = geser(i, a, b, c).roundToInt()
            k.copy(atas = k.atas - g, bawah = k.bawah - g)
        }
    }

    private val JUDUL_LAIN = Regex("HARGA|SATUAN|BARANG|BANYAK|NAMA|QTY|KETERANGAN")
    private val KAKI = Regex("TOTAL|HORMAT|TANDA|PENERIMA|PERHATIAN")

    /** Mencari kolom JUMLAH. Hanya dianggap tabel bila ada judul kolom lain di dekatnya. */
    fun cariKolom(kata: List<Kata>): Kolom? {
        for (judul in kata.filter { Regex("JUML.{0,3}|JML\\W?").matches(it.teks.uppercase()) }) {
            val tinggi = (judul.bawah - judul.atas).coerceAtLeast(1)
            val lebar = (judul.kanan - judul.kiri).coerceAtLeast(tinggi)
            if (kata.none { it !== judul && abs(it.tengah - judul.tengah) < tinggi * 2 && JUDUL_LAIN.containsMatchIn(it.teks.uppercase()) }) continue
            val kaki = kata.filter { it.atas > judul.bawah + tinggi && KAKI.containsMatchIn(it.teks.uppercase()) }.minOfOrNull { it.atas }
            val bawah = kaki ?: kata.maxOf { it.bawah }
            if (bawah > judul.bawah) {
                // Lebih longgar ke kanan, karena nota yang difoto miring melebar ke bawah.
                return Kolom(judul.kiri - lebar * 3 / 10, judul.kanan + lebar * 8 / 10, judul.bawah, bawah, tinggi)
            }
        }
        return null
    }

    private class Bacaan(val y: Int, val nilai: Long, val mutu: Int)

    /**
     * Harga tiap barang di kolom JUMLAH, dari atas ke bawah.
     * @param pembacaan hasil beberapa kali membaca foto yang sama. Untuk tiap baris dipakai yang paling jelas.
     */
    fun isiKolom(pembacaan: List<List<Kata>>, kolom: Kolom): List<Long> {
        val semua = pembacaan.flatMap { kata ->
            val dalam = kata.filter { (it.kiri + it.kanan) / 2 in kolom.kiri..kolom.kanan && it.tengah > kolom.atas && it.tengah < kolom.bawah }
            kelompokkan(dalam).mapNotNull { b ->
                angkaTangan(b.joinToString(" ") { it.teks })?.let { (nilai, mutu) -> Bacaan(b.map { it.tengah }.average().toInt(), nilai, mutu) }
            }
        }.sortedBy { it.y }
        val baris = mutableListOf<MutableList<Bacaan>>()
        for (b in semua) {
            val sama = baris.lastOrNull()?.takeIf { b.y - it.map { x -> x.y }.average() < kolom.tinggiHuruf * 0.7 }
            if (sama != null) sama.add(b) else baris.add(mutableListOf(b))
        }
        return baris.map { b ->
            val jelas = b.maxOf { it.mutu }
            b.filter { it.mutu == jelas }.groupingBy { it.nilai }.eachCount().maxByOrNull { it.value }!!.key
        }
    }

    private val RIBUAN_TANGAN = Regex("([1-9]\\d{0,2})[ .,'`°-]*([0OQCUDR]{2,3})")

    /**
     * Angka tulisan tangan. Nolnya sering terbaca sebagai huruf, misalnya "30 rOO", dan pemisahnya bisa berupa strip.
     * Harga di bawah seribu dianggap ditulis dalam ribuan: nota jarang memuat Rp30.
     * @return nilai dan tingkat kejelasannya, makin besar makin jelas
     */
    fun angkaTangan(teks: String): Pair<Long, Int>? {
        val t = bersihkan(teks.uppercase()).trim(' ', '.', ',', '-', '=', '/').replace(Regex("^[A-Z|](?=\\d)"), "")
        uang(t)?.let { n -> if (n >= 1000) return n to 3 }
        RIBUAN_TANGAN.matchEntire(t)?.let { m -> return m.groupValues[1].toLong() * 1000 to m.groupValues[2].length - 1 }
        return Regex("[1-9]\\d{0,2}").matchEntire(t)?.let { it.value.toLong() * 1000 to 0 }
    }

    /** @param kolom harga tiap barang dari [isiKolom], bila struknya nota bertabel */
    fun baca(baris: List<String>, kini: Tanggal, kolom: List<Long> = emptyList()): Hasil {
        val rapi = baris.map { it.uppercase().trim() }.filter { it.isNotEmpty() }
        val toko = kenaliToko(rapi)
        val kepala = rapi.take(8).joinToString("\n")
        val dariKolom = kolom.sum().takeIf { it in 1..Rupiah.MAKS }
        val (total, lain, yakin) = cariTotal(rapi, dariKolom)
        val totalDicetak = cariTotal(rapi, null).first
        return Hasil(
            total, lain, yakin, rapi.firstNotNullOfOrNull { cariTanggal(it, kini) }, toko?.nama ?: namaToko(rapi),
            toko?.kategori ?: USAHA.firstOrNull { it.first.containsMatchIn(kepala) }?.second,
            barang = if (total != null && total == dariKolom && total != totalDicetak) kolom else emptyList(),
            angka = if (total == null) nominalLain(rapi) else emptyList()
        )
    }

    private val BUKAN_UANG = Regex("TELP|TLP|\\bHP\\b|\\bWA\\b|NPWP|\\bNO\\b|REK|KODE|\\bJL\\b")

    private fun nominalLain(baris: List<String>): List<Long> = baris.filterNot { BUKAN_UANG.containsMatchIn(it) }
        .flatMap { b -> CALON_UANG.findAll(bersihkan(b)).mapNotNull { uang(it.value) }.toList() }
        .filter { it in 1_000..99_999_999 }.distinct().sortedDescending().take(6)

    private val PEMISAH = Regex("[.,]\\s+(?=[\\dO]{2,3})")
    private val CALON_UANG = Regex("(?<![\\dA-Z.,/:-])[\\dOIL][\\dOIL.,]*[\\dOIL](?![\\dA-Z/:-])|(?<![\\dA-Z.,/:-])\\d(?![\\dA-Z.,/:-])")

    /** "12.500", "12,500", dan "12.500,00" menjadi 12500. "12.50" ditolak karena artinya tidak pasti. */
    fun uang(teks: String): Long? {
        val t = teks.uppercase().replace("RP", "").replace(PEMISAH) { it.value[0].toString() }.trim().trim('.', ',')
        if (t.none { it.isDigit() }) return null
        val bersih = t.replace('O', '0').replace('I', '1').replace('L', '1')
        val tanpaSen = Regex("^(\\d{1,3}(?:([.,])\\d{3})*)([.,])\\d{2}$").find(bersih)?.let { m ->
            // Sen hanya dianggap ada bila pemisahnya berbeda dari pemisah ribuan.
            val ribuan = m.groupValues[2]
            if (ribuan.isNotEmpty() && ribuan != m.groupValues[3]) m.groupValues[1] else null
        } ?: bersih
        if (!Regex("\\d+|\\d{1,3}(\\.\\d{3})+|\\d{1,3}(,\\d{3})+").matches(tanpaSen)) return null
        return tanpaSen.replace(".", "").replace(",", "").toLongOrNull()?.takeIf { it <= Rupiah.MAKS }
    }

    /** Titik dua, titik beruntun, dan tanda rupiah dibuang. "47 .500" disatukan lagi menjadi "47.500". */
    private fun bersihkan(baris: String): String = baris
        .replace(Regex("\\bT[O0]T[A4]?[L1I]\\b"), "TOTAL").replace("TUNA1", "TUNAI")
        .replace(Regex("(?<![A-Z])(RP|IDR)\\.?(?=[\\s:\\dO]|$)"), " ")
        .replace(Regex("[:=]|\\.{2,}|\\s\\.(?=\\s)"), " ")
        .replace(PEMISAH) { it.value[0].toString() }
        .replace(Regex("(?<![\\d.,])(\\d{1,3})\\s+[.,]?(\\d{3})(?![\\d.,])"), "$1.$2")
        .trim()

    /** Angka uang paling kanan di satu baris yang sudah dibersihkan. */
    private fun uangTerakhir(baris: String): Long? = CALON_UANG.findAll(baris).toList().lastOrNull()?.let { uang(it.value) }

    private val LABEL = Regex("^.*(TOTAL|JUMLAH|BAYAR)\\s*")

    /** "TOTAL 60-000": angka tulisan tangan setelah labelnya. */
    private fun tanganSetelahLabel(baris: String): Long? =
        if (!LABEL.containsMatchIn(baris)) null else {
            // "RP" sering terbaca "RO" atau "HP", dan nol di ujung sering hilang: "RO 64.0".
            val angka = baris.replace(LABEL, "").trim().replace(Regex("^[A-Z]{1,3}[ .]*(?=\\d)"), "")
            (Regex("([1-9]\\d{0,2})[.,]0").matchEntire(angka)?.let { it.groupValues[1].toLong() * 1000 to 1 } ?: angkaTangan(angka))
                ?.takeIf { it.second > 0 }?.first
        }

    private val AWAL_TOTAL = Regex("TOTAL|HARGA JUAL|^JUMLAH")

    /** Harga barang di atas baris total, untuk memeriksa angka totalnya. */
    private fun jumlahBarang(b: List<String>): Long? {
        val batas = b.indexOfFirst { AWAL_TOTAL.containsMatchIn(it) }
        if (batas < 2) return null
        val harga = b.take(batas).filter { t -> t.any { it.isLetter() } && !BUKAN_UANG.containsMatchIn(t) }
            .mapNotNull(::uangTerakhir).filter { it >= 500 }
        return harga.sum().takeIf { harga.size >= 2 && it <= Rupiah.MAKS }
    }

    /** Kata yang membuat "TOTAL ..." bukan jumlah yang harus dibayar. */
    private const val LAIN = "ITEM|QTY|DISK|DISC|HEMAT|VOUCHER|POIN|POTONGAN|PROMO|PPN|DPP|PAJAK|TAX|PAX|PCS|LITER|VOLUME|STAMP|BARANG|BULAN INI"
    private val BUKAN_TOTAL = Regex("(TOTAL|JUMLAH)\\s+($LAIN)|($LAIN)\\w*\\s+TOTAL")
    private val HITUNGAN = Regex("ITEM|PCS|QTY|PAX")
    private val SUBTOTAL = Regex("SUB[ .-]?TOTAL|HARGA JUAL")
    private val TOTAL_UTAMA = Regex("GRAND\\s?TOTAL|TOTAL (TAGIHAN|BAYAR|PEMBAYARAN|DIBAYAR)|JUMLAH (BAYAR|TAGIHAN)")
    private val TOTAL_BELANJA = Regex("TOTAL (BELANJA|PEMBELIAN)")
    private val TOTAL_BIASA = Regex("(?<![A-Z])TOTAL")
    private val JUMLAH = Regex("^JUMLAH(?! [A-Z])")
    private val DIBAYAR = Regex("TUNAI|CASH|TOTAL BAYAR|TOTAL PEMBAYARAN|^BAYAR")
    private val KEMBALI = Regex("(?<!DI)KEMBALI(?!KAN)|CHANGE")

    private fun cariTotal(baris: List<String>, dariKolom: Long?): Triple<Long?, Long?, Keyakinan> {
        val b = baris.map(::bersihkan)
        fun nilai(pola: Regex, tolak: Regex? = null): List<Long> = b.withIndex()
            .filter { (_, t) -> pola.containsMatchIn(t) && !BUKAN_TOTAL.containsMatchIn(t) && tolak?.containsMatchIn(t) != true }
            .mapNotNull { (i, t) ->
                val n = uangTerakhir(t) ?: tanganSetelahLabel(t) ?: b.getOrNull(i + 1)?.takeIf { x -> x.none { it.isLetter() } }?.let(::uangTerakhir)
                n?.takeUnless { it == 0L || (it < 100 && HITUNGAN.containsMatchIn(t)) }
            }

        val utama = nilai(TOTAL_UTAMA, SUBTOTAL)
        val biasa = nilai(TOTAL_BIASA, Regex("${SUBTOTAL.pattern}|${TOTAL_UTAMA.pattern}|${TOTAL_BELANJA.pattern}"))
        val semua = (utama.reversed() + biasa.reversed() + nilai(TOTAL_BELANJA).reversed()).distinct()
        val dibayar = nilai(DIBAYAR)
        // Kembalian boleh 0.
        val kembali = b.filter { KEMBALI.containsMatchIn(it) && "TERIMA" !in it }.mapNotNull(::uangTerakhir).lastOrNull()

        // Bukti terkuat: uang yang dibayar dikurangi kembalian sama dengan salah satu total.
        if (kembali != null) {
            val dariKembalian = dibayar.map { it - kembali }.filter { it > 0 }
            val cocok = semua.firstOrNull { it in dariKembalian }
            if (cocok != null) return Triple(cocok, null, Keyakinan.TINGGI)
            val hitung = dariKembalian.lastOrNull()
            if (hitung != null) {
                return if (semua.isEmpty()) Triple(hitung, null, Keyakinan.SEDANG) else Triple(semua[0], hitung, Keyakinan.RENDAH)
            }
        }
        val barang = jumlahBarang(b)
        if (barang != null) {
            if (barang in semua) return Triple(barang, null, Keyakinan.TINGGI)
            // Nol di ujung totalnya hilang: "6400" padahal barangnya berjumlah 64.000.
            if (semua.any { it * 10 == barang || it * 100 == barang }) return Triple(barang, null, Keyakinan.SEDANG)
        }
        if (dariKolom != null) {
            if (dariKolom in semua) return Triple(dariKolom, null, Keyakinan.TINGGI)
            // Tanpa ini, judul kolom JUMLAH dikira label, dan harga barang pertama dikira total.
            if (semua.isEmpty()) return Triple(dariKolom, null, Keyakinan.RENDAH)
        }
        if (semua.isNotEmpty()) {
            val lain = semua.getOrNull(1) ?: dariKolom
            return Triple(semua[0], lain, if (lain == null) Keyakinan.SEDANG else Keyakinan.RENDAH)
        }
        return Triple((nilai(JUMLAH) + nilai(SUBTOTAL)).lastOrNull(), null, Keyakinan.RENDAH)
    }

    private val HARI_DULU = Regex("(?<![\\d.,/-])(\\d{1,2})([./-])(\\d{1,2})\\2(\\d{4}|\\d{2})(?!\\d|\\2\\d|[.,]\\d)")
    private val TAHUN_DULU = Regex("(?<!\\d)(20\\d{2})([./-])(\\d{1,2})\\2(\\d{1,2})(?!\\d)")
    private val NAMA_BULAN = Regex("(?<!\\d)(\\d{1,2})[ -]?(JAN|FEB|MAR|APR|MEI|MAY|JUN|JUL|AGU|AUG|SEP|OKT|OCT|NOV|DES|DEC)[A-Z]*[ -]?(\\d{4}|\\d{2})(?!\\d)")
    private val BULAN = listOf("JAN", "FEB", "MAR", "APR", "MEI|MAY", "JUN", "JUL", "AGU|AUG", "SEP", "OKT|OCT", "NOV", "DES|DEC")
    /** Pengenal teks sering menyisipkan spasi: "23.12. 26". */
    private val SPASI_TANGGAL = Regex("(?<=\\d[./-])\\s+(?=\\d)")
    private val VERSI = Regex("(?<![A-Z])V(ER|ERSI)?[ .]*\\d+(\\.\\d+)+")

    /** Hari lebih dulu, kecuali tahunnya ditulis empat angka di depan. Tanggal mustahil, di masa depan, atau lebih dari setahun lalu ditolak. */
    fun cariTanggal(baris: String, kini: Tanggal): Tanggal? {
        val b = baris.uppercase().replace(VERSI, " ").replace(SPASI_TANGGAL, "")
        fun tahun(t: String) = t.toInt().let { if (it < 100) 2000 + it else it }
        val calon = TAHUN_DULU.findAll(b).map { it.groupValues }.map { Tanggal(it[1].toInt(), it[3].toInt(), it[4].toInt()) } +
            HARI_DULU.findAll(b).map { it.groupValues }.map { Tanggal(tahun(it[4]), it[3].toInt(), it[1].toInt()) } +
            NAMA_BULAN.findAll(b).map { it.groupValues }.map { g ->
                Tanggal(tahun(g[3]), BULAN.indexOfFirst { g[2] in it.split("|") } + 1, g[1].toInt())
            }
        return calon.firstOrNull { t ->
            t.bulan in 1..12 && t.hari in 1..panjangBulan(t.tahun, t.bulan) && nomorHari(kini) - nomorHari(t) in 0..366
        }
    }

    private fun panjangBulan(tahun: Int, bulan: Int) = when (bulan) {
        2 -> if (tahun % 4 == 0 && (tahun % 100 != 0 || tahun % 400 == 0)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

    private fun nomorHari(t: Tanggal): Int {
        val a = (14 - t.bulan) / 12
        val y = t.tahun + 4800 - a
        val m = t.bulan + 12 * a - 3
        return t.hari + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400
    }

    private fun kenaliToko(baris: List<String>): Toko? {
        val atas = baris.take(6).joinToString("\n")
        return TOKO.firstOrNull { it.pola.containsMatchIn(atas) }
    }

    /** Baris pertama yang sebagian besar huruf dan bukan alamat atau keterangan. */
    private fun namaToko(baris: List<String>): String? = baris.take(5).firstOrNull { b ->
        val huruf = b.count { it.isLetter() }
        huruf >= 3 && huruf * 10 >= b.count { !it.isWhitespace() } * 7 &&
            !Regex("^(JL|JALAN|NPWP|TELP|STRUK|NOTA|SELAMAT|KASIR|TANGGAL)\\b").containsMatchIn(b)
    }?.substringBefore(",")?.trim()?.take(40)?.lowercase()?.split(" ")?.joinToString(" ") { k -> k.replaceFirstChar { it.uppercase() } }
}
