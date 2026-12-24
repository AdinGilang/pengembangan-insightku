package com.dicoding.myinsight.data

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import com.dicoding.myinsight.R

/** Pilihan pengguna. Isinya kecil, jadi cukup SharedPreferences. */
class Pengaturan(context: Context) {
    private val isi: SharedPreferences = context.applicationContext.getSharedPreferences("pengaturan", Context.MODE_PRIVATE)

    var hijau: Boolean
        get() = isi.getBoolean("hijau", true)
        set(nilai) = isi.edit().putBoolean("hijau", nilai).apply()

    /** [TERANG], [GELAP], atau [IKUT_PONSEL]. */
    var mode: Int
        get() = isi.getInt("mode", TERANG)
        set(nilai) = isi.edit().putInt("mode", nilai).apply()

    val modeMalam: Int
        get() = when (mode) {
            GELAP -> AppCompatDelegate.MODE_NIGHT_YES
            IKUT_PONSEL -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            else -> AppCompatDelegate.MODE_NIGHT_NO
        }

    var kaca: Boolean
        get() = isi.getBoolean("kaca", true)
        set(nilai) = isi.edit().putBoolean("kaca", nilai).apply()

    var ingatkan: Boolean
        get() = isi.getBoolean("ingatkan", false)
        set(nilai) = isi.edit().putBoolean("ingatkan", nilai).apply()

    /** Bulan yang batasnya sudah disalin, supaya batas yang sengaja dihapus tidak muncul lagi. */
    var bulanDisalin: String
        get() = isi.getString("bulan_disalin", "").orEmpty()
        set(nilai) = isi.edit().putString("bulan_disalin", nilai).apply()

    /** Bulan yang peringatan lajunya sudah dikirim. */
    var bulanLaju: String
        get() = isi.getString("bulan_laju", "").orEmpty()
        set(nilai) = isi.edit().putString("bulan_laju", nilai).apply()

    /** Waktu cadangan terakhir berhasil dibuat, atau kosong. */
    var cadanganTerakhir: String
        get() = isi.getString("cadangan_terakhir", "").orEmpty()
        set(nilai) = isi.edit().putString("cadangan_terakhir", nilai).apply()

    companion object {
        const val TERANG = 0
        const val GELAP = 1
        const val IKUT_PONSEL = 2
    }

    val tema: Int get() = if (hijau) R.style.Theme_InsightKu_Hijau else R.style.Theme_InsightKu_Ungu
}
