package com.dicoding.myinsight.data

import android.content.Context

/** Batas bulan lalu dipakai lagi di bulan baru, sekali saja, siapa pun yang lebih dulu membukanya. */
object BatasBulanan {
    @Synchronized
    fun siapkan(context: Context, db: DBOpenHelper, bulan: Rentang) {
        val pengaturan = Pengaturan(context)
        val terakhir = pengaturan.bulanDisalin
        if (terakhir == bulan.kunci) return
        // Bila semua batas dihapus di bulan terakhir yang dibuka, batas yang lebih lama tidak dihidupkan lagi.
        db.salinBatasSebelumnya(bulan, terakhir)
        pengaturan.bulanDisalin = bulan.kunci
    }
}
