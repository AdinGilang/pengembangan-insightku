package com.dicoding.myinsight

import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dicoding.myinsight.inti.PembacaStruk
import com.dicoding.myinsight.layar.PembacaFoto
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Foto nota asli dari kamera ponsel. Fotonya memuat data pribadi, jadi tidak disimpan di proyek: salin dulu ke
 * files/nota di perangkat dengan nama "total_nama.jpg". Tanpa foto, pengujian ini dilewati.
 */
@RunWith(AndroidJUnit4::class)
class NotaAsliTest {
    private val angka = PembacaFoto.pengenalAngka(InstrumentationRegistry.getInstrumentation().targetContext)
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val foto = ctx.filesDir.resolve("nota").listFiles().orEmpty().sortedBy { it.name.substringAfter('_') }

    @Test fun baca() {
        assumeTrue(foto.isNotEmpty())
        var benar = 0
        for (f in foto) {
            val t = System.currentTimeMillis()
            val b = PembacaFoto.muat(ctx, Uri.fromFile(f))
            val h = PembacaFoto.baca(b, PembacaStruk.Tanggal(2026, 12, 24), angka)
            val harap = f.name.substringBefore('_').toLong()
            if (h.total == harap) benar++
            Log.i("NOTA", "${if (h.total == harap) "OK " else "-- "}${f.name} $h ${System.currentTimeMillis() - t}ms")
        }
        Log.i("NOTA", "benar $benar dari ${foto.size}")
    }

    @Test fun rekam() {
        assumeTrue(foto.isNotEmpty())
        ctx.filesDir.resolve("nota.txt").printWriter().use { w ->
            for (f in foto) {
                val b = PembacaFoto.muat(ctx, Uri.fromFile(f))
                for (skala in listOf(1f, .5f)) {
                    w.println("# ${f.name} $skala ${b.width}x${b.height}")
                    for (k in PembacaFoto.kataMentah(b, skala)) w.println("${k.kiri} ${k.atas} ${k.kanan} ${k.bawah} ${k.teks}")
                }
            }
        }
    }
}
