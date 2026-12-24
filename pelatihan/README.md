# Melatih pembaca angka tulisan tangan

Hasilnya `app/src/main/assets/angka.bin` (sekitar 0,2 MB), dipakai oleh `inti/PengenalAngka.kt`.
Masukannya potongan satu nominal berukuran 32 x 160. Keluarannya angka 0-9 dan `K`, yaitu ekor ribuan seperti ",000" atau coretan "00".

## Langkah

Butuh Python 3.12 dengan `torch`, `numpy`, `opencv-python`, dan `pillow`. Jalankan dari folder ini.

1. Unduh MNIST ke `data/` dengan nama `train-images-idx3.gz`, `train-labels-idx1.gz`, `t10k-images-idx3.gz`, `t10k-labels-idx1.gz`.
2. Buat data latihan dan data uji buatan (nomor pertama adalah benih acak):

       mkdir set
       python gen.py 1 16000 set/a1 train
       python gen.py 99 2000 set/uji t10k

3. Latih: `python train.py 3 0.0035 - m.pt a` (jumlah putaran, laju belajar, model awal atau `-`, keluaran, awalan data).
   Model saat ini dilatih empat putaran bertahap, dengan campuran potongan tulisan asli.
4. Pasang ke aplikasi: `python ekspor.py m.pt`. Perintah ini menimpa `angka.bin` dan contoh untuk `PengenalAngkaTest`.

## Tulisan tangan asli

Kalau folder `angka/` (`5_nama.png`) dan `ekor/` (`nama.png`) berisi potongan tinta putih di latar hitam, `gen.py` ikut memakainya.
Potongan nominal utuh untuk menguji ditaruh di `sel/dev/` dengan nama `25K__nama.png`.
Folder-folder itu tidak ikut di repo karena berasal dari nota pribadi.

## Akurasi model saat ini (24 Desember 2026)

Dihitung per nominal, dan harus tepat seluruhnya.

| Pengujian | Benar |
|---|---|
| Nota yang tidak dipakai melatih | 9 dari 12 |
| Uji silang, nota yang diuji disembunyikan dari latihan | 32 dari 45 |
| Uji silang yang sama, tanpa potongan tulisan asli | 21 dari 45 |

Kesalahan yang tersisa: angka terakhir sebelum ekor ribuan hilang (60 ribu terbaca 6 ribu), 3 tertukar dengan 5, dan 7 dengan 2.
Tulisan asli paling menaikkan akurasi, jadi tambahan foto nota lebih berguna daripada tambahan data buatan.
