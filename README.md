# LaguKu AI 🎵

Aplikasi Android pembuat musik AI seperti Suno, memakai API [sunoapi.org](https://sunoapi.org)
(host `https://apibox.erweima.ai`, `POST /api/v1/generate`, polling `GET /api/v1/generate/record-info`).

- Pengguna memasukkan API key sendiri di aplikasi (tersimpan terenkripsi AndroidKeyStore di HP, tidak pernah di-commit).
- Ketik judul, gaya/style (ada preset Horek Cek Sound Jawa Timur, Koplo Ambyar, Pop Galau, Lo-fi), lirik; generate menghasilkan 2 variasi.
- Putar hasil di aplikasi dan unduh MP3 ke folder Download HP.
- **Pembaruan online**: aplikasi mengecek rilis terbaru repo ini tiap dibuka; ada versi baru → tombol perbarui mengunduh & memasang APK baru. Setiap push ke `main` membangun APK dan menerbitkan rilis `v<versionName>` otomatis (GitHub Actions).

Naikkan `versionName`/`versionCode` di `app/build.gradle.kts` dan `VERSION` di `MainActivity.java` tiap rilis baru.
