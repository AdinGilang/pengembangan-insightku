# InsightKu

Aplikasi Android pencatat keuangan. Semua catatan disimpan di ponsel, tanpa akun dan tanpa server.

## Pembaruan

### 2.0-dev6
- Cadangkan dan pulihkan catatan lewat satu berkas: bisa digabung, mengganti semua, dan diurungkan.
- Sisa hari ini di Beranda dan Catat memakai perhitungan yang sama.
- Laporan menampilkan total bulan di atas grafik.
- Tombol Simpan lebih menonjol, dan garis pegangan di layar Catat dihapus.

### 2.0-dev5
- Membaca nominal tulisan tangan di nota dengan model sendiri yang berjalan di ponsel.
- Menawarkan dua nominal bila hasil bacanya meragukan.
- Animasi saat berpindah tab.
- Semua tombol yang bisa diketuk terlihat timbul.
- Ikon kategori di pengaturan batas anggaran.
- Huruf judul dirapikan, termasuk nama bulan yang sebelumnya gepeng.
- Perbaikan: mengetik cepat di kotak batas tidak lagi menghilangkan angka.

### 2.0-dev4 dan sebelumnya
- Tampilan baru dengan mode terang dan gelap.
- Pindai struk dari kamera atau galeri.
- Beberapa struk bisa dipilih sekaligus, dan hasilnya dijumlahkan.
- Struk yang miring, difoto dari samping, atau melengkung diluruskan sebelum dibaca.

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
