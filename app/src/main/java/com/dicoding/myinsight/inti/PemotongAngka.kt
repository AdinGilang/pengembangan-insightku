package com.dicoding.myinsight.inti

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Mencari angka tulisan tangan di nota bertabel, lalu merapikannya menjadi gambar kecil yang siap dibaca model.
 * Letak kolom dan baris total diketahui dari tulisan cetaknya, yang sudah dibaca pengenal teks.
 */
object PemotongAngka {
    const val TINGGI = 32
    const val LEBAR = 160
    private const val TINGGI_TINTA = 26
    private const val TEPI = 4

    /** @param minus angkanya didahului tanda kurang, biasanya potongan harga */
    class Sel(val gambar: FloatArray, val kiri: Int, val atas: Int, val kanan: Int, val bawah: Int, val minus: Boolean)

    /** @param total calon angka total, yang paling mungkin lebih dulu */
    class Hasil(val barang: List<Sel>, val total: List<Sel>)

    /** Bagian foto yang diperiksa, sudah dibagi terang kertasnya. [hitam] tinta pulpen, [garis] tinta warna apa pun. */
    class Bidang(val x0: Int, val y0: Int, val w: Int, val h: Int, val hitam: FloatArray, val garis: FloatArray)

    fun bidang(px: IntArray, w: Int, h: Int, kiri: Int, atas: Int, kanan: Int, bawah: Int): Bidang {
        val x0 = kiri.coerceIn(0, w - 1); val y0 = atas.coerceIn(0, h - 1)
        val lw = kanan.coerceAtMost(w) - x0; val lh = bawah.coerceAtMost(h) - y0
        val k = 16
        val kw = lw / k + 1; val kh = lh / k + 1
        val terang = Array(3) { FloatArray(kw * kh) }
        val isi = IntArray(256)
        for (by in 0 until kh) for (bx in 0 until kw) for (c in 0..2) {
            isi.fill(0); var n = 0
            for (y in max(0, by * k - 8) until min(lh, by * k + k + 8) step 2) for (x in max(0, bx * k - 8) until min(lw, bx * k + k + 8) step 2) {
                isi[px[(y0 + y) * w + x0 + x] shr (16 - 8 * c) and 255]++; n++
            }
            var s = 0; var v = 255
            while (v > 0 && s + isi[v] < n * 0.25) { s += isi[v]; v-- }
            terang[c][by * kw + bx] = max(v, 40).toFloat()
        }
        val halus = Array(3) { c -> FloatArray(kw * kh) { i ->
            var s = 0f; var n = 0
            for (dy in -2..2) for (dx in -2..2) { val yy = i / kw + dy; val xx = i % kw + dx; if (yy in 0 until kh && xx in 0 until kw) { s += terang[c][yy * kw + xx]; n++ } }
            s / n
        } }
        val hitam = FloatArray(lw * lh); val garis = FloatArray(lw * lh)
        for (y in 0 until lh) {
            val fy = ((y - k / 2f) / k).coerceIn(0f, kh - 1f); val iy = min(fy.toInt(), max(0, kh - 2)); val ty = fy - iy; val jy = min(iy + 1, kh - 1)
            for (x in 0 until lw) {
                val fx = ((x - k / 2f) / k).coerceIn(0f, kw - 1f); val ix = min(fx.toInt(), max(0, kw - 2)); val tx = fx - ix; val jx = min(ix + 1, kw - 1)
                val p = px[(y0 + y) * w + x0 + x]
                var besar = 0f; var kecil = 9f
                for (c in 0..2) {
                    val t = halus[c]
                    val l = (t[iy * kw + ix] * (1 - tx) + t[iy * kw + jx] * tx) * (1 - ty) + (t[jy * kw + ix] * (1 - tx) + t[jy * kw + jx] * tx) * ty
                    val v = (p shr (16 - 8 * c) and 255) / l
                    if (v > besar) besar = v
                    if (v < kecil) kecil = v
                }
                val hi = (1 - besar).coerceIn(0f, 1f); val ga = (1 - kecil).coerceIn(0f, 1f)
                // Pena yang samar tetap netral warnanya, sedangkan garis tabel dan tulisan cetak biru atau merah.
                hitam[y * lw + x] = if (ga - hi < hi * 0.35f) min(1f, hi * 1.3f) else hi
                garis[y * lw + x] = max(ga, hitam[y * lw + x])
            }
        }
        return Bidang(x0, y0, lw, lh, hitam, garis)
    }

    private val JUDUL_KOLOM = Regex("JUML.{0,3}|JML\\W?|TOTAL|HARGA")
    private val JUDUL_LAIN = Regex("BANYAK.*|NAMA.*|BARANG|SATUAN|HARGA|QTY|PCS|KETERANGAN|UNIT|SPARE.*")
    private val LABEL_TOTAL = Regex("\\W*(TOTAL|JUMLAH).*")

    /** Letak kolom harga: kotak judulnya, dan baris total bila tulisannya ketemu. */
    private class Tata(val kiri: Int, val kanan: Int, val atas: Int, val bawah: Int, val totalKiri: Int, val totalAtas: Int, val totalBawah: Int)

    private fun tata(kata: List<PembacaStruk.Kata>): Tata? {
        val besar = kata.map { it to it.teks.uppercase() }
        var judul: PembacaStruk.Kata? = null
        var terbanyak = 0
        for ((k, t) in besar) {
            if (!JUDUL_KOLOM.matches(t)) continue
            val tinggi = (k.bawah - k.atas).coerceAtLeast(8)
            val sebaris = besar.count { (l, u) -> l !== k && l.kiri < k.kiri && abs(l.tengah - k.tengah) < tinggi * 2 && JUDUL_LAIN.matches(u) }
            if (sebaris > terbanyak || (sebaris == terbanyak && sebaris > 0 && judul != null && k.kiri > judul.kiri && abs(k.tengah - judul.tengah) < tinggi * 2)) {
                terbanyak = sebaris; judul = k
            }
        }
        val j = judul ?: return null
        val tj = (j.bawah - j.atas).coerceAtLeast(8)
        val sambung = besar.firstOrNull { (l, u) -> l !== j && u == "TOTAL" && abs(l.tengah - j.tengah) < tj && j.kiri - l.kanan in 0..tj * 2 }?.first
        val kiri = sambung?.kiri ?: j.kiri
        val label = besar.filter { (l, u) -> LABEL_TOTAL.matches(u) && l.tengah > j.bawah + tj * 4 && l.kiri < j.kanan }.map { (l, u) ->
            val tl = l.bawah - l.atas
            val rp = besar.filter { (r, v) -> v.startsWith("RP") && r !== l && abs(r.tengah - l.tengah) < tl && r.kiri - l.kanan in -tl..tl * 3 }.minByOrNull { it.first.kiri }
            val ujung = when {
                rp == null && Regex(".*RP\\W*\\d.*").matches(u) -> l.kiri + ((l.kanan - l.kiri) * (u.indexOf("RP") + 3.0) / u.length).toInt()
                rp == null -> l.kanan
                Regex("RP\\W?").matches(rp.second) -> rp.first.kanan
                else -> rp.first.kiri + (tj * 1.4).toInt()
            }
            Triple(l, ujung, rp != null || "RP" in u)
        }.maxWithOrNull(compareBy({ it.third }, { it.first.atas }))
        val tandaTangan = besar.filter { (l, u) -> u.startsWith("HORMAT") && l.atas > j.bawah + tj * 6 }.maxByOrNull { it.first.atas }?.first
        return when {
            label != null -> Tata(kiri, j.kanan, j.atas, j.bawah, label.second, label.first.tengah - tj / 2, label.first.tengah + tj / 2)
            tandaTangan != null -> Tata(kiri, j.kanan, j.atas, j.bawah, kiri - tj, tandaTangan.atas - tj * 5 / 2, tandaTangan.atas - tj * 3 / 2)
            else -> Tata(kiri, j.kanan, j.atas, j.bawah, -1, -1, -1)
        }
    }

    private class Bercak(val x0: Int, val y0: Int, val x1: Int, val y1: Int, val titik: IntArray) {
        val lebar get() = x1 - x0 + 1
        val tinggi get() = y1 - y0 + 1
        val tengah get() = (y0 + y1) / 2f
    }

    /**
     * @param px piksel ARGB foto yang sudah tegak
     * @param kata tulisan yang dikenali di foto itu, dengan letak dalam ukuran yang sama
     */
    fun potong(px: IntArray, w: Int, h: Int, kata: List<PembacaStruk.Kata>): Hasil {
        // Semua ukuran di bawah dihitung untuk tulisan judul setinggi sekitar 30 piksel.
        val tinggi = (tata(kata)?.let { it.bawah - it.atas } ?: (kata.filter { TANDA_RP.matches(it.teks.uppercase()) }.maxOfOrNull { it.bawah - it.atas } ?: return Hasil(emptyList(), emptyList())) / 2)
        val kecil = (tinggi / 30f).roundToInt()
        if (kecil <= 1) return potongPas(px, w, h, kata)
        val lw = w / kecil; val lh = h / kecil
        val p = IntArray(lw * lh)
        for (y in 0 until lh) for (x in 0 until lw) {
            var r = 0; var g = 0; var b = 0
            for (dy in 0 until kecil) for (dx in 0 until kecil) { val c = px[(y * kecil + dy) * w + x * kecil + dx]; r += c shr 16 and 255; g += c shr 8 and 255; b += c and 255 }
            val n = kecil * kecil
            p[y * lw + x] = (r / n shl 16) or (g / n shl 8) or (b / n)
        }
        val hasil = potongPas(p, lw, lh, kata.map { it.copy(kiri = it.kiri / kecil, atas = it.atas / kecil, bawah = it.bawah / kecil, kanan = it.kanan / kecil) })
        fun asal(s: Sel) = Sel(s.gambar, s.kiri * kecil, s.atas * kecil, s.kanan * kecil + kecil - 1, s.bawah * kecil + kecil - 1, s.minus)
        return Hasil(hasil.barang.map(::asal), hasil.total.map(::asal))
    }

    private fun potongPas(px: IntArray, w: Int, h: Int, kata: List<PembacaStruk.Kata>): Hasil {
        val t = tata(kata) ?: return Hasil(emptyList(), lepas(px, w, h, kata))
        val lebar = t.kanan - t.kiri
        val ujung = if (t.totalAtas > 0) t.totalBawah + lebar else min(h, t.bawah + lebar * 9)
        val condong = if (t.totalAtas > 0) t.totalKiri - t.kiri else 0
        val b = bidang(px, w, h, t.kiri - lebar * 11 / 10 + min(0, condong + lebar / 4), t.atas, t.kanan + lebar + max(0, condong), ujung)
        val y0 = t.bawah - b.y0
        val yAkhir = if (t.totalAtas > 0) t.totalAtas - b.y0 else b.h
        val kiri = garisTegak(b, t.kiri - b.x0, lebar, y0, yAkhir, if (t.totalAtas > 0 && t.totalKiri > 0) t.totalKiri - b.x0 else null)
        val datar = garisDatar(b, kiri, t.kanan - b.x0, y0)
        val jarak = datar.zipWithNext { a, c -> c.y - a.y }.filter { it > 15 }.sorted().let { if (it.isEmpty()) lebar * 0.4f else it[it.size / 2] }
        val barang = mutableListOf<Sel>()
        val total = mutableListOf<Sel>()
        for (berwarna in listOf(false, true)) {
            val tinta = tinta(b, kiri, datar, t.kanan - b.x0, berwarna)
            val batasBarang = if (t.totalAtas > 0) (yAkhir - jarak * 0.35f).toInt() else b.h
            if (barang.isEmpty()) barang += baris(b, tinta, y0, batasBarang, { kiri[it] + 3 }, t.kanan - b.x0 - kiri[y0], jarak, datar, null)
            if (t.totalAtas > 0 && total.isEmpty()) {
                val tepi = t.totalKiri - b.x0
                val pisah = t.totalBawah - b.y0 + jarak * 0.7f
                total += baris(
                    b, tinta, (yAkhir - jarak * 0.8f).toInt(), min(b.h.toFloat(), t.totalBawah - b.y0 + jarak * 2.5f).toInt(),
                    { if (it < pisah) max(tepi + 2, kiri[it] + 3) else tepi - (lebar * 0.2f).toInt() }, t.kanan - b.x0 - kiri[y0], jarak, datar,
                    (yAkhir + t.totalBawah - b.y0) / 2f
                )
            }
        }
        return Hasil(barang, total)
    }

    private fun garisTegak(b: Bidang, judul: Int, lebar: Int, y0: Int, y1: Int, kaki: Int?): IntArray {
        var skor = 0f; var px = judul - lebar * 0.3f; var pm = 0f
        val langkah = max(1, (y1 - y0) / 240)
        var x = max(3, judul - lebar)
        while (x <= judul + 4) {
            // Di bawah, garisnya berada tepat di kanan tulisan "Rp.".
            val arah = if (kaki == null) 0f else (kaki + lebar * 0.1f - x) / max(1, y1 - y0)
            var m = arah - (if (kaki == null) 0.1f else 0.05f)
            val mAkhir = arah + (if (kaki == null) 0.1f else 0.05f)
            while (m <= mAkhir) {
                var kena = 0; var n = 0
                var y = y0
                while (y < y1) {
                    val xx = (x + m * (y - y0)).roundToInt()
                    if (xx in 1 until b.w - 1) {
                        val i = y * b.w + xx
                        if (b.garis[i] > 0.3f || b.garis[i - 1] > 0.3f || b.garis[i + 1] > 0.3f) kena++
                    }
                    n++; y += langkah
                }
                // Bila ada dua garis sama jelas, dipakai yang paling dekat ke judul.
                val s = kena / n.toFloat() - (judul - x) / lebar.toFloat() * 0.08f
                if (s > skor) { skor = s; px = x.toFloat(); pm = m }
                m += 0.004f
            }
            x += 2
        }
        val hasil = IntArray(b.h)
        if (skor < 0.45f) { px = judul - lebar * 0.3f; pm = if (kaki == null) 0f else (kaki - px) / max(1, y1 - y0); for (y in 0 until b.h) hasil[y] = (px + pm * (y - y0)).toInt().coerceIn(0, b.w - 1); return hasil }
        // Kertas yang melengkung membuat garisnya tidak lurus benar, jadi diikuti per bagian.
        var geser = 0
        var y = y0
        val blok = 48
        val simpan = HashMap<Int, Int>()
        while (y < y1) {
            var baik = -1f; var g0 = geser
            for (g in geser - 5..geser + 5) {
                var n = 0
                for (yy in y until min(y1, y + blok) step 2) { val xx = (px + pm * (yy - y0)).roundToInt() + g; if (xx in 0 until b.w && b.garis[yy * b.w + xx] > 0.35f) n++ }
                val s = n - abs(g - geser) * 0.8f
                if (s > baik) { baik = s; g0 = g }
            }
            geser = g0; simpan[(y - y0) / blok] = geser; y += blok
        }
        for (yy in 0 until b.h) {
            val g = simpan[((yy - y0) / blok).coerceIn(0, max(0, simpan.size - 1))] ?: 0
            hasil[yy] = ((px + pm * (yy - y0)).roundToInt() + g).coerceIn(0, b.w - 1)
        }
        return hasil
    }

    private class Datar(val y: Float, val m: Float, val x: Int) { fun di(xx: Int) = y + m * (xx - x) }

    private fun garisDatar(b: Bidang, kiri: IntArray, kanan: Int, y0: Int): List<Datar> {
        val skor = FloatArray(b.h); val miring = FloatArray(b.h)
        val x0 = kiri[min(b.h - 1, y0)]
        for (y in 0 until b.h) {
            val xa = kiri[y] + 3
            var m = -0.08f
            while (m <= 0.08f) {
                var kena = 0; var n = 0
                var x = xa
                while (x < kanan) {
                    val yy = (y + m * (x - x0)).roundToInt()
                    if (yy in 1 until b.h - 1) { val i = yy * b.w + x; if (b.garis[i] > 0.3f || b.garis[i - b.w] > 0.3f || b.garis[i + b.w] > 0.3f) kena++ }
                    n++; x += 3
                }
                val s = if (n < 10) 0f else kena / n.toFloat() - abs(m) * 0.5f
                if (s > skor[y]) { skor[y] = s; miring[y] = m }
                m += 0.005f
            }
        }
        val hasil = mutableListOf<Datar>()
        var y = 0
        while (y < b.h) {
            if (skor[y] < 0.72f) { y++; continue }
            var a = y
            while (a < b.h && skor[a] >= 0.72f) a++
            val puncak = (y until a).maxOf { skor[it] }
            val rata = (y until a).filter { skor[it] >= puncak - 0.02f }
            // Tulisan cetak judul yang tebal bisa tampak seperti garis lebar; garis nota tipis.
            if (a - y < 24) hasil += Datar(rata.average().toFloat(), miring[rata[rata.size / 2]], x0)
            y = a
        }
        return hasil
    }

    /** Tinta tulisan tangan saja: garis tabel dihapus kecuali di tempat goresan pena melewatinya. */
    private fun tinta(b: Bidang, kiri: IntArray, datar: List<Datar>, kanan: Int, berwarna: Boolean): FloatArray {
        val asal = if (berwarna) b.garis else b.hitam
        val f = asal.copyOf()
        for (g in datar) {
            // Garis hitam dikenali dari hitamnya saja, supaya cetakan berwarna di latar tidak ikut terbawa.
            val gelap = (kiri[g.y.toInt().coerceIn(0, b.h - 1)] + 4 until min(b.w, kanan) step 3).mapNotNull { x ->
                val y = g.di(x).roundToInt()
                if (y in 2 until b.h - 2) (y - 2..y + 2).maxOf { b.hitam[it * b.w + x] } else null
            }.sorted().let { if (it.isEmpty()) 0f else it[it.size / 2] }
            val garisHitam = gelap > 0.56f
            val d0 = if (garisHitam) b.hitam else b.garis
            val awal = IntArray(b.w) { -1 }; val akhir = IntArray(b.w); val pusat = IntArray(b.w)
            var geser = 0f
            for (x in 0 until b.w) {
                val p = (g.di(x) + geser).roundToInt()
                var c = -1; var kuat = 0.22f
                for (yy in p - 4..p + 4) if (yy in 0 until b.h) { val v = d0[yy * b.w + x] - abs(yy - p) * 0.09f; if (v > kuat) { kuat = v; c = yy } }
                if (c < 0) continue
                var a = c; var d = c
                while (a > 0 && d0[(a - 1) * b.w + x] > 0.2f && c - a < 14) a--
                while (d < b.h - 1 && d0[(d + 1) * b.w + x] > 0.2f && d - c < 14) d++
                awal[x] = a; akhir[x] = d; pusat[x] = p
                // Dasar angka yang menempel di garis tidak boleh menarik garisnya ikut naik.
                val beda = (a + d) / 2f - g.di(x) - geser
                if (d - a < 7 && abs(beda) <= 3f) geser = (geser + beda * 0.25f).coerceIn(-6f, 6f)
            }
            val ukuran = (kiri[g.y.toInt().coerceIn(0, b.h - 1)] + 4 until min(b.w, kanan)).filter { awal[it] >= 0 }.map { akhir[it] - awal[it] + 1 }.sorted()
            val tebal = if (ukuran.isEmpty()) 0 else ukuran[ukuran.size * 2 / 5]
            // Garis tabel tebalnya seragam. Yang tidak berlanjut ke kolom di kirinya dan membelah angka adalah coretan.
            val seragam = ukuran.count { abs(it - tebal) <= 2 } >= ukuran.size * 0.42f
            val tepi = kiri[g.y.toInt().coerceIn(0, b.h - 1)]
            val sebelah = (max(0, tepi - (kanan - tepi) / 2) until max(0, tepi - 8)).toList()
            val lanjut = sebelah.size < 20 || sebelah.count { x ->
                val y = g.di(x).roundToInt()
                (y - 4..y + 4).any { it in 0 until b.h && b.garis[it * b.w + x] > 0.25f }
            } >= sebelah.size * 0.5f
            fun terisi(arah: Int) = (tepi + 8 until min(b.w, kanan)).count { x ->
                val y = g.di(x).roundToInt()
                (8..15).any { d -> (y + arah * d).let { it in 0 until b.h && b.hitam[it * b.w + x] > AMBANG } }
            } / max(1, kanan - tepi - 8).toFloat()
            val membelah = !lanjut && terisi(-1) in 0.12f..0.85f && terisi(1) in 0.12f..0.85f
            if (garisHitam && (!seragam || membelah)) continue
            for (x in 0 until b.w) {
                // Lebih tebal dari garisnya sendiri berarti goresan pena menyentuh atau melewatinya.
                if (awal[x] < 0) continue
                if (akhir[x] - awal[x] + 1 > tebal + 2) {
                    // Angka yang duduk di atas garis hitam: bagian bawahnya milik garis.
                    if (garisHitam && tebal <= 6 && akhir[x] <= pusat[x] + tebal / 2 + 2) for (yy in pusat[x]..akhir[x]) f[yy * b.w + x] = 0f
                    continue
                }
                for (yy in awal[x]..akhir[x]) {
                    val q = yy * b.w + x
                    if (garisHitam || berwarna || b.hitam[q] < max(0.6f, gelap + 0.14f)) f[q] = 0f
                }
            }
        }
        for (y in 0 until b.h) for (x in max(0, kiri[y] - 3)..min(b.w - 1, kiri[y] + 3)) {
            var a = x; var d = x
            while (a > 0 && b.garis[y * b.w + a - 1] > 0.2f && x - a < 12) a--
            while (d < b.w - 1 && b.garis[y * b.w + d + 1] > 0.2f && d - x < 12) d++
            if (d - a + 1 <= 10) f[y * b.w + x] = 0f
        }
        return f
    }

    private const val AMBANG = 0.42f

    private fun bercak(b: Bidang, f: FloatArray, y0: Int, y1: Int, kiri: (Int) -> Int): List<Bercak> {
        val lihat = BooleanArray(b.w * b.h)
        val antre = IntArray(b.w * b.h)
        val hasil = mutableListOf<Bercak>()
        for (y in max(0, y0) until min(b.h, y1)) for (x in max(0, kiri(y)) until b.w) {
            val i = y * b.w + x
            if (lihat[i] || f[i] < AMBANG) continue
            var n = 0; var a = 0
            antre[n++] = i; lihat[i] = true
            var xa = x; var xb = x; var ya = y; var yb = y; var puncak = 0
            while (a < n) {
                val p = antre[a++]; val px = p % b.w; val py = p / b.w
                xa = min(xa, px); xb = max(xb, px); ya = min(ya, py); yb = max(yb, py)
                if (f[p] > 0.58f) puncak++
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = px + dx; val ny = py + dy
                    if (nx < 0 || nx >= b.w || ny < y0 || ny >= y1 || ny < 0 || ny >= b.h) continue
                    val q = ny * b.w + nx
                    if (!lihat[q] && f[q] >= AMBANG && nx >= kiri(ny)) { lihat[q] = true; antre[n++] = q }
                }
            }
            // Tulisan cetak berwarna tidak pernah segelap pena hitam.
            if (n >= 8 && puncak > n / 5) hasil += Bercak(xa, ya, xb, yb, antre.copyOf(n))
        }
        return hasil
    }

    private fun baris(b: Bidang, f: FloatArray, y0: Int, y1: Int, kiri: (Int) -> Int, lebarKolom: Int, jarak: Float, datar: List<Datar>, utama: Float?): List<Sel> {
        val semua = bercak(b, f, y0, y1, kiri)
        fun miring(y: Float) = datar.minByOrNull { abs(it.y - y) }?.m ?: 0f
        fun letak(c: Bercak) = c.tengah - miring(c.tengah) * ((c.x0 + c.x1) / 2 - kiri(c.tengah.toInt()))
        val besar = semua.filter { it.tinggi in (jarak * 0.28f).toInt()..(jarak * (if (utama == null) 1.75f else 2.2f)).toInt() }.sortedBy(::letak)
        val kelompok = mutableListOf<MutableList<Bercak>>()
        for (c in besar) {
            val akhir = kelompok.lastOrNull()
            if (akhir != null && letak(c) - akhir.map(::letak).average() < jarak * 0.5f) akhir += c else kelompok += mutableListOf(c)
        }
        val pusat = kelompok.map { k -> k.map(::letak).average().toFloat() }
        for (c in semua) if (c.tinggi < (jarak * 0.28f).toInt()) {
            val i = pusat.indices.minByOrNull { abs(pusat[it] - letak(c)) } ?: continue
            if (abs(pusat[i] - letak(c)) < jarak * 0.5f) kelompok[i] += c
        }
        val hasil = kelompok.mapNotNull { sel(b, f, it, kiri, lebarKolom, jarak) }
        return if (utama == null) hasil else hasil.sortedBy { abs((it.atas + it.bawah) / 2f - b.y0 - utama) }
    }

    private fun sel(b: Bidang, f: FloatArray, isi: List<Bercak>, kiri: (Int) -> Int, lebarKolom: Int, jarak: Float): Sel? {
        var c = isi.sortedBy { it.x0 }
        val batas = (jarak * 0.28f).toInt()
        // Coretan kecil jauh di kanan bukan bagian angka.
        while (c.size > 1 && c.last().tinggi < batas && c.last().x0 - c.dropLast(1).maxOf { it.x1 } > jarak * 0.35f) c = c.dropLast(1)
        var minus = false
        while (c.size > 1 && c.first().tinggi < batas && c.any { it.tinggi >= batas }) {
            val s = c.first()
            val a = c.first { it.tinggi >= batas }
            val penuh = s.titik.size / (s.lebar * s.tinggi).toFloat()
            if (s.lebar > s.tinggi * 1.4f && s.lebar in (jarak * 0.18f).toInt()..(jarak * 0.8f).toInt() && penuh > 0.35f &&
                s.titik.size > jarak * 0.8f && abs(s.tengah - a.tengah) < a.tinggi * 0.3f && s.x1 <= a.x0 + 2
            ) minus = true
            c = c.drop(1)
        }
        val angka = c.filter { it.tinggi >= batas }
        if (angka.isEmpty()) return null
        val x0 = c.minOf { it.x0 }; val x1 = c.maxOf { it.x1 }
        // Goresan panjang yang menyentuh satu angka dipotong setinggi angka lainnya.
        var ya = angka.minOf { it.y0 }; var yb = angka.maxOf { it.y1 }
        if (angka.size > 1) for (a in angka) {
            val lain = angka.filter { it !== a }
            if (a.tinggi > jarak * 1.05f) {
                if (lain.minOf { it.y0 } - a.y0 > jarak * 0.35f) ya = lain.minOf { it.y0 } - 3
                if (a.y1 - lain.maxOf { it.y1 } > jarak * 0.45f) yb = lain.maxOf { it.y1 } + 3
            }
        }
        val lebar = x1 - x0 + 1; val tinggi = yb - ya + 1
        val n = c.sumOf { it.titik.size }
        val padat = n / (lebar * tinggi).toFloat()
        // Baris mendatar yang hampir penuh berarti angkanya dicoret.
        val penuh = IntArray(tinggi)
        for (k in c) for (p in k.titik) { val y = p / b.w - ya; if (y in 0 until tinggi) penuh[y]++ }
        val coret = (tinggi / 5 until tinggi * 4 / 5).count { penuh[it] > lebar * 0.5f }
        if (lebar < jarak * 0.8f || x0 - kiri((ya + yb) / 2) > lebarKolom * 0.55f) return null
        // Satu goresan panjang penanda "tidak ada lagi", bukan angka.
        if (n < (if (angka.size == 1) 5f else 3f) * hypot(lebar.toFloat(), tinggi.toFloat())) return null
        if (padat > 0.45f || (padat > 0.28f && coret > tinggi * 0.125f)) return null
        return Sel(rapikan(b, f, c, x0, ya, x1, yb), x0 + b.x0, ya + b.y0, x1 + b.x0, yb + b.y0, minus)
    }

    private fun rapikan(b: Bidang, f: FloatArray, isi: List<Bercak>, x0: Int, y0: Int, x1: Int, y1: Int): FloatArray {
        val w = x1 - x0 + 3; val h = y1 - y0 + 3
        val g = FloatArray(w * h)
        // Tepi goresan yang samar ikut diambil, supaya hasil pengecilannya halus.
        for (c in isi) for (p in c.titik) for (dy in -1..1) for (dx in -1..1) {
            val x = p % b.w + dx; val y = p / b.w + dy
            if (x in 0 until b.w && y in 0 until b.h && x - x0 + 1 in 0 until w && y - y0 + 1 in 0 until h) {
                g[(y - y0 + 1) * w + x - x0 + 1] = ((f[y * b.w + x] - 0.2f) / 0.4f).coerceIn(0f, 1f)
            }
        }
        return kecilkan(g, w, h)
    }

    /** Diperkecil dengan rata-rata luas menjadi tinggi [TINGGI_TINTA], rata kiri di gambar [LEBAR]x[TINGGI]. */
    fun kecilkan(g: FloatArray, w: Int, h: Int): FloatArray {
        val skala = h / TINGGI_TINTA.toFloat()
        val hasil = FloatArray(TINGGI * LEBAR)
        val atas = (TINGGI - TINGGI_TINTA) / 2
        for (y in 0 until TINGGI_TINTA) for (x in 0 until min(LEBAR - TEPI, (w / skala).toInt() + 1)) {
            var s = 0f; var n = 0f
            val ya = y * skala; val yb = ya + skala; val xa = x * skala; val xb = xa + skala
            var yy = ya.toInt()
            while (yy < yb && yy < h) {
                val by = min(yb, yy + 1f) - max(ya, yy.toFloat())
                var xx = xa.toInt()
                while (xx < xb) {
                    val l = by * (min(xb, xx + 1f) - max(xa, xx.toFloat()))
                    if (xx < w) s += l * g[yy * w + xx]
                    n += l; xx++
                }
                yy++
            }
            if (n > 0) hasil[(y + atas) * LEBAR + x + TEPI] = (s / n * 1.15f).coerceAtMost(1f)
        }
        return hasil
    }

    private fun lepas(px: IntArray, w: Int, h: Int, kata: List<PembacaStruk.Kata>): List<Sel> = kata.filter { TANDA_RP.matches(it.teks.uppercase()) }.mapNotNull { rp ->
        val tinggi = rp.bawah - rp.atas
        val angka = kata.filter { it !== rp && it.kiri > rp.kiri && it.kiri - rp.kanan < tinggi * 2 && abs(it.tengah - rp.tengah) < tinggi * 0.7f && MIRIP_ANGKA.containsMatchIn(it.teks.uppercase()) }
            .minByOrNull { it.kiri } ?: return@mapNotNull null
        val t = max(tinggi, angka.bawah - angka.atas)
        val b = bidang(px, w, h, rp.kanan + 2, min(rp.atas, angka.atas) - t / 4, angka.kanan + t, max(rp.bawah, angka.bawah) + t / 4)
        val kiri = max(0, angka.kiri - b.x0 - t / 4)
        baris(b, b.hitam, 0, b.h, { kiri }, b.w, t.toFloat(), emptyList(), b.h / 2f).firstOrNull()
    }

    /** "Rp" tulisan tangan sering terbaca "Pp". */
    private val TANDA_RP = Regex("[RPF][PD]\\W*")
    private val MIRIP_ANGKA = Regex("^\\W*[\\dLIBSOQ]{1,3}[.,][\\dOQDSB]{2,3}")
}
