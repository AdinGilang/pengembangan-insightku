package com.dicoding.myinsight.tampilan

import android.content.Context
import android.content.DialogInterface
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import com.dicoding.myinsight.R
import com.dicoding.myinsight.databinding.ItemPilihanBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * @param kategori ikon di depan nama: nomor kategori, [TOTAL] untuk batas total, atau null bila tanpa ikon
 */
class Pilihan(val nama: String, val keterangan: String? = null, val kategori: Int? = null) {
    companion object {
        const val TOTAL = 0
    }
}

/** Bayangan tombol di bawah dialog tidak terpotong. Isinya tetap dipotong, karena bisa digulir. */
fun AlertDialog.lepasBayanganTombol() {
    (getButton(DialogInterface.BUTTON_POSITIVE)?.parent as? ViewGroup)?.run {
        clipToPadding = false
        clipChildren = false
    }
}

/**
 * Dialog berisi daftar yang bisa diketuk.
 *
 * @param saatTutup dipanggil setiap dialog tertutup, juga setelah [saatPilih]
 */
fun Context.tanyaPilihan(
    judul: CharSequence, pilihan: List<Pilihan>, batal: Int = R.string.cancel, saatTutup: (() -> Unit)? = null, saatPilih: (Int) -> Unit
) {
    val daftar = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        clipToPadding = false
        clipChildren = false
        setPadding(dp(24f).toInt(), dp(4f).toInt(), dp(24f).toInt(), dp(8f).toInt())
    }
    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(judul)
        .setView(NestedScrollView(this).apply { addView(daftar) })
        .setNegativeButton(batal, null)
        .setOnDismissListener { saatTutup?.invoke() }
        .create()
    val alat = LayoutInflater.from(dialog.context)
    pilihan.forEachIndexed { i, p ->
        val baris = ItemPilihanBinding.inflate(alat, daftar, true)
        baris.nama.text = p.nama
        baris.keterangan.text = p.keterangan
        baris.keterangan.isVisible = p.keterangan != null
        baris.ikon.isVisible = p.kategori != null
        p.kategori?.let { baris.ikon.lencana(it) }
        baris.root.barisTumpuk(i, pilihan.size)
        baris.root.setOnClickListener {
            dialog.dismiss()
            saatPilih(i)
        }
    }
    dialog.show()
    dialog.lepasBayanganTombol()
}
