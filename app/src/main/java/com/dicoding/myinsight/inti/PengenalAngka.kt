package com.dicoding.myinsight.inti

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.exp
import kotlin.math.ln

/**
 * Membaca satu harga tulisan tangan di nota, misalnya "55-000" yang nolnya ditulis bersambung.
 * Jaringan saraf kecil yang dilatih khusus untuk ini. Bobotnya dibaca dari aset angka.bin.
 *
 * Masukannya 32 baris x 160 kolom, tinta 1 dan kertas 0. Keluarannya, untuk tiap langkah dari kiri ke kanan,
 * log peluang dari [HURUF] ditambah satu kemungkinan kosong. "K" berarti tiga nol di belakang, apa pun bentuk tulisannya.
 */
class PengenalAngka(bobot: InputStream) {
    companion object {
        const val TINGGI = 32
        const val LEBAR = 160
        const val HURUF = "0123456789K"
        const val KOSONG = 11
        private const val TANDA = 0x414E474B
    }

    /** Lapisan konvolusi, disusul ReLU dan pengecilan [susutY] x [susutX]. */
    private class Lapisan(
        val masuk: Int, val keluar: Int, val ky: Int, val kx: Int, val py: Int, val px: Int,
        val susutY: Int, val susutX: Int, val relu: Boolean, val bobot: FloatArray, val geser: FloatArray
    )

    private class Peta(val dalam: Int, val tinggi: Int, val lebar: Int, val isi: FloatArray)

    private val lapisan: List<Lapisan> = DataInputStream(bobot.buffered()).use { d ->
        require(d.readInt() == TANDA) { "Bukan berkas bobot pengenal angka" }
        List(d.readUnsignedByte()) {
            val masuk = d.readUnsignedShort()
            val keluar = d.readUnsignedShort()
            val u = IntArray(7) { d.readUnsignedByte() }
            val skala = FloatArray(keluar) { d.readFloat() }
            val geser = FloatArray(keluar) { d.readFloat() }
            val per = masuk * u[0] * u[1]
            val mentah = ByteArray(per * keluar).also(d::readFully)
            Lapisan(
                masuk, keluar, u[0], u[1], u[2], u[3], u[4], u[5], u[6] == 1,
                FloatArray(mentah.size) { mentah[it] * skala[it / per] }, geser
            )
        }
    }

    /** Aman dipanggil dari beberapa thread sekaligus. */
    fun kenali(sel: FloatArray): Array<FloatArray> {
        require(sel.size == TINGGI * LEBAR) { "Ukuran gambar harus $TINGGI x $LEBAR" }
        val akhir = lapisan.fold(Peta(1, TINGGI, LEBAR, sel)) { p, l -> susutkan(konvolusi(p, l), l) }
        return Array(akhir.lebar) { t ->
            val nilai = FloatArray(akhir.dalam) { akhir.isi[it * akhir.lebar + t] }
            val puncak = nilai.max()
            val jumlah = ln(nilai.sumOf { exp((it - puncak).toDouble()) }).toFloat() + puncak
            FloatArray(nilai.size) { nilai[it] - jumlah }
        }
    }

    private fun konvolusi(p: Peta, l: Lapisan): Peta {
        val th = p.tinggi + 2 * l.py - l.ky + 1
        val lb = p.lebar + 2 * l.px - l.kx + 1
        val hasil = FloatArray(l.keluar * th * lb)
        val masuk = p.isi
        // Baris yang seluruhnya nol tidak perlu dihitung. Di sel nota jumlahnya banyak.
        val kosong = BooleanArray(p.dalam * p.tinggi) { b -> (b * p.lebar until (b + 1) * p.lebar).all { masuk[it] == 0f } }
        var w = 0
        for (k in 0 until l.keluar) {
            val awal = k * th * lb
            hasil.fill(l.geser[k], awal, awal + th * lb)
            for (m in 0 until l.masuk) for (ky in 0 until l.ky) {
                val yAwal = maxOf(0, l.py - ky)
                val yAkhir = minOf(th, p.tinggi + l.py - ky)
                for (y in yAwal until yAkhir) {
                    val dari = (m * p.tinggi + y + ky - l.py) * p.lebar - l.px
                    if (kosong[m * p.tinggi + y + ky - l.py]) continue
                    if (l.kx == 3) tambahTiga(hasil, awal + y * lb, masuk, dari, l.bobot, w, lb, p.lebar, l.px)
                    else for (x in 0 until lb) hasil[awal + y * lb + x] += l.bobot[w] * masuk[dari + x]
                }
                w += l.kx
            }
        }
        if (l.relu) for (i in hasil.indices) if (hasil[i] < 0f) hasil[i] = 0f
        return Peta(l.keluar, th, lb, hasil)
    }

    /** Satu baris dengan inti selebar tiga. Tepi kiri dan kanan dihitung terpisah supaya bagian tengahnya cepat. */
    private fun tambahTiga(
        hasil: FloatArray, ke: Int, masuk: FloatArray, dari: Int, bobot: FloatArray, w: Int, lebar: Int, lebarMasuk: Int, tepi: Int
    ) {
        val a = bobot[w]
        val b = bobot[w + 1]
        val c = bobot[w + 2]
        val awal = tepi
        val akhir = lebar - tepi
        for (x in awal until akhir) hasil[ke + x] += a * masuk[dari + x] + b * masuk[dari + x + 1] + c * masuk[dari + x + 2]
        for (x in 0 until lebar) if (x < awal || x >= akhir) for (i in 0..2) {
            if (x + i - tepi in 0 until lebarMasuk) hasil[ke + x] += bobot[w + i] * masuk[dari + x + i]
        }
    }

    /** Diambil yang terbesar dari tiap kotak. */
    private fun susutkan(p: Peta, l: Lapisan): Peta {
        if (l.susutY == 1 && l.susutX == 1) return p
        val th = p.tinggi / l.susutY
        val lb = p.lebar / l.susutX
        val hasil = FloatArray(p.dalam * th * lb)
        for (k in 0 until p.dalam) for (y in 0 until th) for (x in 0 until lb) {
            var besar = Float.NEGATIVE_INFINITY
            for (dy in 0 until l.susutY) for (dx in 0 until l.susutX) {
                val v = p.isi[(k * p.tinggi + y * l.susutY + dy) * p.lebar + x * l.susutX + dx]
                if (v > besar) besar = v
            }
            hasil[(k * th + y) * lb + x] = besar
        }
        return Peta(p.dalam, th, lb, hasil)
    }
}
