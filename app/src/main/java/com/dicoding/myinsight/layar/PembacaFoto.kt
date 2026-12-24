package com.dicoding.myinsight.layar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.dicoding.myinsight.inti.PembacaStruk
import com.dicoding.myinsight.inti.PemotongAngka
import com.dicoding.myinsight.inti.PenaksirNota
import com.dicoding.myinsight.inti.PengenalAngka
import com.dicoding.myinsight.inti.PembacaStruk.Kata
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.IOException
import kotlin.math.roundToInt

/**
 * Membaca foto struk di ponsel, di luar thread utama. Bila sekali baca belum meyakinkan, foto yang sama dibaca lagi
 * dengan ukuran lain, dan kolom JUMLAH dibaca tersendiri: tulisan tangan sering baru terbaca di ukuran tertentu.
 */
object PembacaFoto {
    private const val SISI_MAKS = 3200

    /** @throws IOException bila fotonya tidak bisa dibuka */
    fun muat(context: Context, foto: Uri): Bitmap {
        fun buka() = context.contentResolver.openInputStream(foto) ?: throw IOException("Foto tidak bisa dibuka")
        val ukuran = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        buka().use { BitmapFactory.decodeStream(it, null, ukuran) }
        val pilihan = BitmapFactory.Options()
        while (maxOf(ukuran.outWidth, ukuran.outHeight) / (pilihan.inSampleSize.coerceAtLeast(1) * 2) >= SISI_MAKS / 2 &&
            maxOf(ukuran.outWidth, ukuran.outHeight) / pilihan.inSampleSize.coerceAtLeast(1) > SISI_MAKS * 5 / 4
        ) pilihan.inSampleSize = pilihan.inSampleSize.coerceAtLeast(1) * 2
        val gambar = buka().use { BitmapFactory.decodeStream(it, null, pilihan) } ?: throw IOException("Bukan gambar")
        val putar = when (buka().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0) }) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        return putar(gambar, putar)
    }

    @Volatile private var pengenalAngka: PengenalAngka? = null

    /** Model angka tulisan tangan, dimuat sekali saja. */
    fun pengenalAngka(context: Context): PengenalAngka = pengenalAngka ?: synchronized(this) {
        pengenalAngka ?: PengenalAngka(context.applicationContext.assets.open("angka.bin")).also { pengenalAngka = it }
    }

    /** @param angka pembaca tulisan tangan. ML Kit hanya andal untuk huruf cetak */
    fun baca(foto: Bitmap, kini: PembacaStruk.Tanggal, angka: PengenalAngka): PembacaStruk.Hasil {
        val pengenal = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            var gambar = foto
            var utama = kenali(pengenal, gambar)
            // Struk difoto menyamping atau terbalik.
            val arah = (utama.sudut / 90).roundToInt() * 90
            if (arah != 0) {
                gambar = putar(gambar, -arah.toFloat())
                utama = kenali(pengenal, gambar)
            }
            val pertama = susun(utama, kini, emptyList())
            if (pertama.keyakinan == PembacaStruk.Keyakinan.TINGGI) return pertama

            var tangan = bacaTangan(gambar, utama, angka)
            if (tangan != null && tangan.taksiran.yakin && pertama.toko != null) return gabungkan(pertama, tangan)
            val setengah = kenali(pengenal, gambar, skala = 0.5f)
            if (tangan == null) tangan = bacaTangan(gambar, setengah, angka)
            val kolom = PembacaStruk.cariKolom(utama.kata) ?: PembacaStruk.cariKolom(setengah.kata)
            val barang = if (kolom == null || tangan != null) emptyList() else {
                val potongan = listOf(1f, 0.6f, 0.35f).map { kenali(pengenal, gambar, kolom, it) }
                PembacaStruk.isiKolom((listOf(utama, setengah) + potongan).map { it.kata }, kolom)
            }
            // Tanggal, toko, dan total diambil dari pembacaan mana pun yang menemukannya.
            val a = susun(utama, kini, barang)
            val b = susun(setengah, kini, barang)
            val (baik, lain) = if (nilai(b) > nilai(a)) b to a else a to b
            // Dua kali baca hasilnya berbeda, jadi pengguna yang memilih.
            val beda = lain.total?.takeIf { baik.total != null && it != baik.total && baik.keyakinan != PembacaStruk.Keyakinan.TINGGI && lain.barang.isEmpty() }
            val cetak = baik.copy(
                pilihanLain = baik.pilihanLain ?: beda,
                tanggal = baik.tanggal ?: lain.tanggal, toko = a.toko ?: b.toko, kategori = a.kategori ?: b.kategori,
                angka = if (baik.total == null) (a.angka + b.angka).distinct().sortedDescending().take(6) else emptyList()
            )
            return if (tangan == null) cetak else gabungkan(cetak, tangan)
        } finally {
            pengenal.close()
        }
    }

    /** @param mungkin semua nilai yang mungkin untuk totalnya, untuk dicocokkan dengan bacaan ML Kit */
    private class Tangan(val taksiran: PenaksirNota.Taksiran, val bertabel: Boolean, val mungkin: Set<Long>)

    private fun bacaTangan(gambar: Bitmap, bacaan: Bacaan, angka: PengenalAngka): Tangan? {
        val px = IntArray(gambar.width * gambar.height)
        gambar.getPixels(px, 0, gambar.width, 0, 0, gambar.width, gambar.height)
        val sel = PemotongAngka.potong(px, gambar.width, gambar.height, bacaan.kata)
        val barang = sel.barang.map { PenaksirNota.calon(angka.kenali(it.gambar)) }
        val total = sel.total.map { PenaksirNota.calon(angka.kenali(it.gambar)) }
        val potongan = sel.barang.indices.filter { sel.barang[it].minus }.toSet()
        val taksiran = PenaksirNota.taksir(barang, potongan, total) ?: return null
        return Tangan(taksiran, sel.barang.isNotEmpty(), total.flatten().map { it.nilai }.toSet())
    }

    private fun gabungkan(cetak: PembacaStruk.Hasil, tangan: Tangan): PembacaStruk.Hasil {
        val t = tangan.taksiran
        // ML Kit hanya dipercaya di nota bertabel bila modelnya juga menganggap angka itu mungkin.
        val dariCetak = cetak.total?.takeIf { it >= 1000 && cetak.barang.isEmpty() }
        if (dariCetak != null && !tangan.bertabel) return cetak
        if (!t.cocok && dariCetak != null && dariCetak in tangan.mungkin) {
            return cetak.copy(pilihanLain = null, keyakinan = PembacaStruk.Keyakinan.SEDANG, barang = emptyList(), angka = emptyList())
        }
        return cetak.copy(
            total = t.total, pilihanLain = t.lain, angka = emptyList(),
            // Potongan harga tidak bisa ditulis sebagai penjumlahan, jadi hanya totalnya yang dipakai.
            barang = if (t.barang.size > 1 && t.barang.all { it > 0 }) t.barang else emptyList(),
            keyakinan = when {
                // Satu barang yang sama dengan totalnya bukan bukti kuat: bisa salah baca dengan cara yang sama.
                t.yakin && t.barang.size > 1 -> PembacaStruk.Keyakinan.TINGGI
                t.cocok -> PembacaStruk.Keyakinan.SEDANG
                else -> PembacaStruk.Keyakinan.RENDAH
            }
        )
    }

    /** Total yang tertulis di struk didahulukan dari hasil menjumlahkan barang. */
    private fun nilai(h: PembacaStruk.Hasil) = when {
        h.total == null -> 0
        h.barang.isNotEmpty() -> 1
        else -> 4 - h.keyakinan.ordinal
    }

    private class Bacaan(val kata: List<Kata>, val sudut: Float)

    /** Dipakai pengujian: kata mentah dari sekali baca. */
    internal fun kataMentah(foto: Bitmap, skala: Float): List<Kata> =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { kenali(it, foto, skala = skala).kata }

    private fun susun(b: Bacaan, kini: PembacaStruk.Tanggal, barang: List<Long>): PembacaStruk.Hasil {
        return PembacaStruk.baca(PembacaStruk.susunBaris(PembacaStruk.luruskan(b.kata)), kini, barang)
    }

    /** Letak kata selalu dikembalikan dalam ukuran [gambar] penuh, walau yang dibaca hanya sebagian atau diperkecil. */
    private fun kenali(pengenal: TextRecognizer, gambar: Bitmap, kolom: PembacaStruk.Kolom? = null, skala: Float = 1f): Bacaan {
        var kiri = 0
        var atas = 0
        var bagian = gambar
        if (kolom != null) {
            kiri = kolom.kiri.coerceIn(0, gambar.width - 1)
            atas = kolom.atas.coerceIn(0, gambar.height - 1)
            val lebar = kolom.kanan.coerceAtMost(gambar.width) - kiri
            val tinggi = kolom.bawah.coerceAtMost(gambar.height) - atas
            if (lebar < 8 || tinggi < 8) return Bacaan(emptyList(), 0f)
            // Diberi tepi putih, karena tulisan yang menempel di pinggir foto sering terlewat.
            val tepi = kolom.tinggiHuruf * 2
            bagian = Bitmap.createBitmap(lebar + tepi * 2, tinggi + tepi * 2, Bitmap.Config.ARGB_8888)
            Canvas(bagian).apply {
                drawColor(Color.WHITE)
                drawBitmap(gambar, (tepi - kiri).toFloat(), (tepi - atas).toFloat(), null)
            }
            kiri -= tepi
            atas -= tepi
        }
        if (skala != 1f) {
            bagian = Bitmap.createScaledBitmap(
                bagian, (bagian.width * skala).toInt().coerceAtLeast(32), (bagian.height * skala).toInt().coerceAtLeast(32), true
            )
        }
        if (bagian.width < 32 || bagian.height < 32) return Bacaan(emptyList(), 0f)
        val baris = Tasks.await(pengenal.process(InputImage.fromBitmap(bagian, 0))).textBlocks.flatMap { it.lines }
        val kata = baris.flatMap { it.elements }.mapNotNull { e ->
            e.boundingBox?.let {
                Kata(
                    e.text, (it.left / skala).toInt() + kiri, (it.top / skala).toInt() + atas,
                    (it.bottom / skala).toInt() + atas, (it.right / skala).toInt() + kiri
                )
            }
        }
        // Baris pendek sering salah sudut, jadi hanya yang cukup panjang yang dipakai.
        val sudut = baris.filter { it.text.length >= 6 }.map { it.angle }.sorted()
        return Bacaan(kata, if (sudut.isEmpty()) 0f else sudut[sudut.size / 2])
    }

    private fun putar(b: Bitmap, derajat: Float): Bitmap =
        if (derajat == 0f) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(derajat) }, true)
}
