package com.dicoding.myinsight.pengingat

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.dicoding.myinsight.MainActivity
import com.dicoding.myinsight.R
import com.dicoding.myinsight.data.BatasBulanan
import com.dicoding.myinsight.data.DBOpenHelper
import com.dicoding.myinsight.data.Pengaturan
import com.dicoding.myinsight.data.Rentang
import com.dicoding.myinsight.data.Waktu
import com.dicoding.myinsight.inti.Anggaran
import com.dicoding.myinsight.inti.Pesan
import java.util.Calendar

/** Memeriksa anggaran dan mengirim notifikasi. Dipanggil di luar thread utama. */
object Pengingat {
    private const val SALURAN = "anggaran"
    private const val NOTIFIKASI_ANGGARAN = 1
    private const val NOTIFIKASI_LAJU = 2

    /** Pengguna sudah meminta diingatkan, dan ponsel mengizinkannya. */
    fun aktif(context: Context): Boolean = Pengaturan(context).ingatkan && diizinkan(context)

    fun diizinkan(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED)

    /**
     * Dipanggil setiap transaksi atau batas berubah, dan sekali sehari.
     * Selama notifikasi mati, tidak ada yang dicatat sebagai terkirim, jadi peringatannya menyusul setelah dinyalakan.
     */
    @Synchronized
    fun periksa(context: Context, batasBerubah: Boolean = false) {
        if (!aktif(context)) return
        val db = DBOpenHelper.ambil(context)
        val kini = Calendar.getInstance()
        val akhir = akhirBulan(kini)
        val bulan = Rentang.bulan(kini)
        BatasBulanan.siapkan(context, db, bulan)
        for (posisi in db.daftarAnggaran(bulan)) {
            val lama = db.ambangTercatat(posisi.idBatas)
            val putusan = Anggaran.putuskan(posisi.terpakai, posisi.batas, lama, batasBerubah)
            if (putusan.tercatat != lama) db.catatAmbang(posisi.idBatas, putusan.tercatat)
            val pesan = Pesan.anggaran(posisi.nama, posisi.batas, posisi.terpakai, akhir)
            val tanda = "batas-${posisi.idBatas}"
            if (pesan == null) {
                // Transaksinya dikoreksi atau batasnya dinaikkan, jadi peringatan lama tidak berlaku lagi.
                NotificationManagerCompat.from(context).cancel(tanda, NOTIFIKASI_ANGGARAN)
            } else if (putusan.kirim != null) {
                kirim(context, tanda, NOTIFIKASI_ANGGARAN, pesan)
            }
        }
    }

    /** Ambang yang sudah diberitahukan, untuk dipulihkan bila perubahan diurungkan. */
    fun catatan(context: Context): Map<Int, Set<Int>> {
        val db = DBOpenHelper.ambil(context)
        return db.daftarAnggaran(Rentang.bulan()).associate { it.idBatas to db.ambangTercatat(it.idBatas) }
    }

    fun pulihkan(context: Context, catatan: Map<Int, Set<Int>>) {
        val db = DBOpenHelper.ambil(context)
        val masihAda = db.daftarAnggaran(Rentang.bulan()).map { it.idBatas }.toSet()
        for ((idBatas, ambang) in catatan) if (idBatas in masihAda) db.catatAmbang(idBatas, ambang)
    }

    /** Sekali sebulan paling banyak, dan hanya bila batas belum mendekati 80%. */
    fun periksaLaju(context: Context) {
        if (!aktif(context)) return
        val kini = Calendar.getInstance()
        val bulan = Rentang.bulan(kini)
        val pengaturan = Pengaturan(context)
        val tanggal = kini.get(Calendar.DAY_OF_MONTH)
        val jumlahHari = kini.getActualMaximum(Calendar.DAY_OF_MONTH)
        if (pengaturan.bulanLaju == bulan.kunci || jumlahHari - tanggal < 3) return
        val db = DBOpenHelper.ambil(context)
        BatasBulanan.siapkan(context, db, bulan)
        val total = db.daftarAnggaran(bulan).firstOrNull { it.kategori == null } ?: return
        val (transaksi, hari) = db.kepadatan(bulan)
        if (!Anggaran.cukupData(tanggal, transaksi, hari)) return
        if (total.terpakai * 100 >= total.batas * Anggaran.AMBANG_DEKAT) return
        val perkiraan = Anggaran.perkiraan(db.nominalPengeluaran(bulan), tanggal, jumlahHari)
        if (!Anggaran.lajuBerlebih(perkiraan, total.batas)) return
        kirim(context, null, NOTIFIKASI_LAJU, Pesan.laju(perkiraan, total.batas))
        pengaturan.bulanLaju = bulan.kunci
    }

    /** "31 Des" */
    fun akhirBulan(kini: Calendar): String = Waktu.hariBulan(
        (kini.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) }.time
    )

    @SuppressLint("MissingPermission") // Sudah diperiksa di aktif().
    private fun kirim(context: Context, tanda: String?, nomor: Int, pesan: Pesan.Isi) {
        val pengelola = NotificationManagerCompat.from(context)
        pengelola.createNotificationChannel(
            NotificationChannelCompat.Builder(SALURAN, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.channel_budget))
                .setDescription(context.getString(R.string.channel_budget_detail))
                .build()
        )
        val buka = PendingIntent.getActivity(
            context, nomor,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_TUJUAN, if (nomor == NOTIFIKASI_LAJU) MainActivity.LAPORAN else MainActivity.ANGGARAN)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // Nominal tidak ditampilkan di layar kunci.
        val umum = NotificationCompat.Builder(context, SALURAN)
            .setSmallIcon(R.drawable.i_anggaran)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.notification_private))
            .build()
        pengelola.notify(
            tanda, nomor,
            NotificationCompat.Builder(context, SALURAN)
                .setSmallIcon(R.drawable.i_anggaran)
                .setContentTitle(pesan.judul)
                .setContentText(pesan.rincian)
                .setStyle(NotificationCompat.BigTextStyle().bigText(pesan.rincian))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(umum)
                .setContentIntent(buka)
                .setAutoCancel(true)
                .build()
        )
    }
}
