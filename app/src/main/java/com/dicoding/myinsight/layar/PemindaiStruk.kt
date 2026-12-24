package com.dicoding.myinsight.layar

import android.app.Activity
import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.dicoding.myinsight.R
import com.dicoding.myinsight.inti.PembacaStruk
import com.dicoding.myinsight.tampilan.Pilihan
import com.dicoding.myinsight.tampilan.tanyaPilihan
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Calendar
import java.util.concurrent.ExecutionException

/**
 * Memotret satu atau beberapa struk lalu membaca tulisannya di ponsel. Fotonya tidak dikirim ke mana pun.
 * Harus dibuat sebelum layar mulai, karena mendaftarkan penerima hasil.
 */
class PemindaiStruk(
    private val layar: AppCompatActivity,
    private val saatMembaca: (ke: Int, dari: Int) -> Unit,
    private val saatHasil: (List<PembacaStruk.Hasil>) -> Unit,
    private val saatGagal: () -> Unit
) {
    private val pemotret = layar.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { hasil ->
        if (hasil.resultCode == Activity.RESULT_OK) {
            val foto = GmsDocumentScanningResult.fromActivityResultIntent(hasil.data)?.pages?.map { it.imageUri }.orEmpty()
            if (foto.isNotEmpty()) baca(foto) else saatGagal()
        }
    }

    private val pemilih = layar.registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(FOTO_MAKS)) { foto ->
        if (foto.isNotEmpty()) baca(foto)
    }

    /** Hasil pemindai bisa datang setelah layarnya ditutup. */
    private val terbuka get() = !layar.isFinishing && !layar.isDestroyed

    /** Pemindai Google diunduh saat pertama dipakai dan bisa gagal, jadi galeri selalu ditawarkan. */
    fun mulai() = layar.tanyaPilihan(
        layar.getString(R.string.scan_receipt),
        listOf(Pilihan(layar.getString(R.string.scan_camera)), Pilihan(layar.getString(R.string.scan_gallery)))
    ) { i -> if (i == 0) potret() else pilihFoto() }

    private fun pilihFoto() = pemilih.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    private fun potret() {
        val pilihan = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(FOTO_MAKS)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_BASE)
            .build()
        GmsDocumentScanning.getClient(pilihan).getStartScanIntent(layar)
            .addOnSuccessListener { if (terbuka) pemotret.launch(IntentSenderRequest.Builder(it).build()) }
            // Ponsel tanpa layanan pemindai Google tetap bisa memilih foto yang sudah ada.
            .addOnFailureListener { if (terbuka) pilihFoto() }
    }

    private fun baca(foto: List<Uri>) {
        layar.lifecycleScope.launch {
            val hasil = foto.mapIndexed { i, f ->
                saatMembaca(i + 1, foto.size)
                withContext(Dispatchers.Default) { bacaSatu(f) }
            }
            // Foto yang tidak bisa dibuka tetap dihitung, supaya pengguna tahu ada yang belum masuk.
            if (hasil.all { it == null }) saatGagal() else saatHasil(hasil.map { it ?: KOSONG })
        }
    }

    private fun bacaSatu(foto: Uri): PembacaStruk.Hasil? {
        val kini = Calendar.getInstance()
        return try {
            PembacaFoto.baca(
                PembacaFoto.muat(layar, foto),
                PembacaStruk.Tanggal(kini.get(Calendar.YEAR), kini.get(Calendar.MONTH) + 1, kini.get(Calendar.DAY_OF_MONTH)),
                PembacaFoto.pengenalAngka(layar)
            )
        } catch (e: IOException) {
            null
        } catch (e: ExecutionException) {
            null
        }
    }

    private companion object {
        const val FOTO_MAKS = 10
        val KOSONG = PembacaStruk.Hasil(null, null, PembacaStruk.Keyakinan.RENDAH, null, null, null)
    }
}
