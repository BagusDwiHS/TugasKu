# TugasKu — Latihan Pertemuan 13 (Firebase Auth, Firestore, FCM)

Aplikasi pengelola tugas kuliah: daftar/login email+password, CRUD tugas realtime di
Cloud Firestore, dan notifikasi push lewat Firebase Cloud Messaging.

- **Package / applicationId:** `com.ma.tugasku`
- **Collection Firestore:** `tasks`
- **minSdk 24 · compileSdk/targetSdk 36** · Kotlin + View XML (bukan Compose)

## Struktur

```
app/src/main/java/com/ma/tugasku/
├── LoginActivity.kt                # login + cek sesi
├── RegisterActivity.kt             # registrasi email/password
├── MainActivity.kt                 # daftar tugas, CRUD realtime, logout, izin notifikasi
├── TaskAdapter.kt                  # RecyclerView adapter
├── Task.kt                         # model: id, title, course, deadline, isDone, userId, createdAt
└── MyFirebaseMessagingService.kt   # penerima pesan FCM
```

## Yang harus dilakukan sebelum Run

1. **Taruh `google-services.json`** di folder `app/` (sejajar `app/build.gradle.kts`).
   Unduh dari Firebase Console → Project settings → Your apps → Android app.
   Pastikan *Android package name* di Firebase sama dengan `com.ma.tugasku`.
   Kalau di Firebase kamu memakai package lain, ganti `namespace` dan `applicationId`
   di `app/build.gradle.kts`, ganti `package`/`import` di semua file Kotlin, lalu daftarkan
   ulang package itu di Firebase.

2. **Authentication** → Sign-in method → aktifkan **Email/Password**.

3. **Firestore Database** → Create database (mis. `asia-southeast2`).
   Untuk praktikum boleh *test mode*, tetapi aturan yang benar ada di `firestore.rules`:

   ```
   match /tasks/{taskId} {
     allow read, update, delete: if request.auth != null
       && request.auth.uid == resource.data.userId;
     allow create: if request.auth != null
       && request.auth.uid == request.resource.data.userId;
   }
   ```

4. **Cloud Messaging** tidak perlu diaktifkan manual — cukup dependency `firebase-messaging`
   dan service di `AndroidManifest.xml`.

5. Buka project di Android Studio → **Sync Now** → **Run** di emulator **dengan Google Play
   Services** (bukan AOSP), karena pembuatan token FCM butuh Google Play Services.

## Uji FCM

1. Jalankan aplikasi, login, lalu di Logcat filter kata `FCMToken`
   (baris di antara `=== FCM TOKEN SUCCESS ===` dan `=========================`).
2. Firebase Console → **Messaging** → Create your first campaign → Firebase Notification
   messages → Create.
3. Isi judul & isi pesan, lalu **Send test message** dan tempel token tadi → **Test**.
4. Notifikasi muncul; saat aplikasi di background isinya dibaca dari
   `meta-data default_notification_channel_id = tugasku_default_channel`.

## Checklist uji (Latihan)

- [ ] Register akun baru → langsung masuk ke daftar tugas.
- [ ] Logout → kembali ke Login, sesi berakhir.
- [ ] Login ulang → tugas lama masih ada.
- [ ] Tambah, edit, hapus tugas → daftar berubah tanpa refresh (addSnapshotListener).
- [ ] Centang tugas → berstatus selesai dan pindah ke bawah daftar.
- [ ] Daftar kosong menampilkan teks empty state.
- [ ] Akun berbeda tidak melihat tugas akun lain.
- [ ] Pesan uji FCM muncul saat aplikasi di depan maupun di background.

## Catatan teknis

- `google-services.json` sengaja dimasukkan `.gitignore` (isinya API key) — berkasnya tetap
  harus ada di `app/` saat build.
- Field `id` tidak ditulis ke Firestore (`@get:Exclude`), nilainya diambil dari `document.id`.
- `isDone` diberi `@get:PropertyName("isDone")` supaya nama field di Firestore tidak berubah
  menjadi `done` (kebiasaan JavaBean untuk properti berawalan `is`).
- Listener Firestore di-`remove()` di `onDestroy()` agar tidak ada listener menggantung.
