package com.dicoding.myinsight

import com.dicoding.myinsight.inti.PengenalAngka
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.DataInputStream
import java.io.File

/** Hasil di Kotlin harus sama dengan hasil program pelatihnya. */
class PengenalAngkaTest {
    @Test
    fun samaDenganModelAsli() {
        val pengenal = PengenalAngka(File("src/main/assets/angka.bin").inputStream())
        DataInputStream(javaClass.getResourceAsStream("/angka-contoh.bin")!!.buffered()).use { d ->
            val jumlah = d.readInt()
            val ukuran = d.readInt()
            val langkah = d.readInt()
            val kelas = d.readInt()
            repeat(jumlah) {
                val sel = FloatArray(ukuran) { d.readUnsignedByte() / 255f }
                val hasil = pengenal.kenali(sel)
                assertEquals(langkah, hasil.size)
                for (t in 0 until langkah) for (k in 0 until kelas) {
                    val harap = d.readFloat()
                    // Peluang yang nyaris nol boleh berbeda sedikit.
                    assertEquals(Math.exp(harap.toDouble()), Math.exp(hasil[t][k].toDouble()), 1e-3)
                }
            }
        }
    }
}
