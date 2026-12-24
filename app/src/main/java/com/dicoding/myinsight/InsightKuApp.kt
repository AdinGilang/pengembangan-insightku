package com.dicoding.myinsight

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.dicoding.myinsight.data.Pengaturan

class InsightKuApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Sebelum layar pertama dibuat, supaya tidak berkedip dari terang ke gelap.
        AppCompatDelegate.setDefaultNightMode(Pengaturan(this).modeMalam)
    }
}
