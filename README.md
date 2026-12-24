# InsightKu

Aplikasi Android pencatat keuangan. Semua catatan disimpan di ponsel, tanpa akun dan tanpa server.

## Menjalankan

1. Buka folder ini di Android Studio, lalu tunggu Gradle Sync selesai. Sync pertama butuh internet.
2. Pilih ponsel atau emulator (Android 7.0 ke atas), lalu tekan Run.
3. Tes perhitungan: `./gradlew test` (Windows: `gradlew.bat test`).

## Isi

- `inti/`: perhitungan murni (rupiah, anggaran, kalkulator, saran, pembaca struk, CSV). Semua punya tes.
- `data/`: SQLite beserta pemindahan data dari versi 1.
- `layar/`: Beranda, Transaksi, Anggaran, Laporan, Catat, Pengaturan.
- `tampilan/`: komponen gambar sendiri, termasuk bilah kaca.
- `pengingat/`: notifikasi anggaran.
- `../pelatihan/` di akar proyek: skrip untuk melatih pembaca angka tulisan tangan.

## Cadangan

Pengaturan > Cadangkan catatan menyimpan transaksi dan batas ke berkas JSON (`data/Cadangan.kt`). Berkasnya tidak dienkripsi.
Saat dipulihkan, isinya bisa digabung dengan catatan di ponsel atau menggantikannya, dan bisa diurungkan.

## Pindai struk

Semua dibaca di ponsel, foto tidak dikirim ke mana pun.

1. ML Kit membaca teks cetak dan mencari letak kolom jumlah.
2. `PemotongAngka` memotong nominal tulisan tangan.
3. `PengenalAngka` membaca tiap potongan dengan model sendiri (`assets/angka.bin`).
4. `PenaksirNota` mencocokkan jumlah barang dengan total. Kalau ragu, aplikasi menawarkan dua nominal.

Tulisan tangan masih bisa salah baca. Ukuran akurasinya ada di `pelatihan/README.md`.

`NotaAsliTest` membaca foto dari `files/nota/<total>_<nama>.jpg` di ponsel uji. Foto nota asli tidak disertakan, jadi tes ini dilewati kalau fotonya tidak ada.

## Kredit

- Tampilan diadaptasi dari [Minus](https://github.com/isaacsa51/Minus) karya isaacsa51, Apache License 2.0. Kodenya ditulis ulang.
- Huruf Google Sans Flex, SIL Open Font License 1.1. Berkas di `res/font` adalah potongan statis dari huruf aslinya.
- Pembaca struk memakai Google ML Kit.
- Data latihan angka: MNIST (LeCun, Cortes, Burges).
