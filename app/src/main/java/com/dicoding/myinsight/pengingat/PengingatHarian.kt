package com.dicoding.myinsight.pengingat

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Sekali sehari sekitar pukul 19.00. Jam tepatnya diatur Android, supaya hemat baterai. */
class PengingatHarian(context: Context, parameter: WorkerParameters) : Worker(context, parameter) {

    override fun doWork(): Result {
        Pengingat.periksa(applicationContext)
        Pengingat.periksaLaju(applicationContext)
        return Result.success()
    }

    companion object {
        private const val NAMA = "pengingat-harian"
        private const val JAM = 19

        /** @param ulang false agar jadwal yang sudah berjalan tidak mundur */
        fun jadwalkan(context: Context, ulang: Boolean = true) {
            val kini = Calendar.getInstance()
            val nanti = (kini.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, JAM)
                set(Calendar.MINUTE, 0)
                if (!after(kini)) add(Calendar.DAY_OF_MONTH, 1)
            }
            val permintaan = PeriodicWorkRequest.Builder(PengingatHarian::class.java, 24, TimeUnit.HOURS)
                .setInitialDelay(nanti.timeInMillis - kini.timeInMillis, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    NAMA, if (ulang) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP, permintaan
                )
        }

        fun hentikan(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAMA)
        }
    }
}
