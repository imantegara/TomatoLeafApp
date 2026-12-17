# Tomat Scan — deteksi penyakit daun tomat (Faster R-CNN DenseNet121 + FPN)

- Satu model: DenseNet121 -> FPN -> RPN -> RoI Align (model.onnx, 95 MB) => kotak + kelas penyakit.
- Test: kelas benar ~92%, mean IoU ~0,91, 100% kotak IoU>=0,5.
- Logo aplikasi: buah tomat + garis scan di atas gradient indigo. Sumber di `logo/gen_logo.py` (jalankan `python gen_logo.py` untuk membuat ulang PNG 512 px + semua VectorDrawable). Terpasang sebagai ikon launcher (adaptive, termasuk ikon tema Android 13+) dan header aplikasi.

## Identitas aplikasi
- Nama di HP: **Tomat Scan**, ID paket `com.example.tomatoscan` (diatur di `app/build.gradle.kts`).
- ID ini berbeda dari versi sebelumnya (`com.example.tomatofrcnn`), jadi saat di-install akan menjadi aplikasi BARU,
  bukan update, dan bisa terpasang berdampingan dengan versi lama.
- Kode (package `com.example.tomatofrcnn`) dan model sama persis; hanya `applicationId` yang diganti.

## Desain UI
- Tema indigo, terang + gelap otomatis (ikut pengaturan HP), warna ada di `res/values/colors.xml` dan `res/values-night/colors.xml`.
- Kartu hasil: badge status (Sehat / Penyakit terdeteksi / Keyakinan rendah), bar keyakinan, 3 kemungkinan teratas.
- Tanpa dependensi tambahan (hanya AppCompat + drawable XML).
- Model (`model.onnx`) dan kode inferensi tidak diubah.

## Build APK lewat GitHub Actions
PENTING: upload lewat browser dibatasi 25 MB per file, jadi model (95 MB) TIDAK bisa
di-upload lewat web. Gunakan git (batas 100 MB per file):

    cd TomatoFrcnn
    git init
    git add .
    git commit -m "app deteksi daun tomat"
    git branch -M main
    git remote add origin https://github.com/USERNAME/NAMA-REPO.git
    git push -u origin main

(Atau GitHub Desktop: Add local repository -> Commit -> Publish/Push.)

Lalu: tab **Actions** -> **Build APK** -> tunggu hijau -> **Artifacts** ->
`tomat-scan-apk` -> ekstrak -> `tomat-scan.apk` -> install di HP.

APK hanya untuk HP 64-bit (arm64-v8a).
