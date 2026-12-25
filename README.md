# MomentBox — Offline Reminder & Home Screen Widget (Xiaomi 15T Pro / HyperOS)

Aplikasi Android **100% offline** (tanpa `INTERNET` permission, tanpa backend, tanpa OAuth Spotify) untuk:
- Reminder lokal (**Room SQLite** + `AlarmManager.setExactAndAllowWhileIdle` + `BootReceiver`).
- Widget *home screen* (`4×2` default, bisa di-*resize* ke `4×3`) dengan:
  - Foto kustom (Android Photo Picker → disimpan lokal, *zoom* `1.0×–2.0×`, *pan X/Y*, *scrim* gelap & *edge gradient* biar wajah tetap jelas, ukuran aman di bawah limit Binder ~1MB).
  - Teks kustom + opsi **Backing Frosted Pill** (anti silau di outdoor).
  - *Pill* reminder terdekat (tap untuk tandai selesai / buka tab Reminder).
  - Kontrol lagu **Spotify** offline via `NotificationListenerService` + `MediaSessionManager` (*play/pause*, *next track*, tap judul buka Spotify, otomatis ciut jadi pill `Buka Spotify` saat idle).

## Struktur Project
- `app/src/main/java/com/momentbox/app/data/` — Room DB (`ReminderEntity`, `ReminderDao`, `AppDatabase`) & DataStore (`WidgetPreferences`).
- `app/src/main/java/com/momentbox/app/media/` — `PhotoProcessor` (downscale/crop/zoom/pan/scrim) & `MediaNotificationListener` (Spotify offline).
- `app/src/main/java/com/momentbox/app/reminder/` — `ReminderScheduler`, `ReminderAlarmReceiver`, `BootReceiver`.
- `app/src/main/java/com/momentbox/app/widget/` — `MomentBoxWidgetProvider` (`RemoteViews`).
- `app/src/main/java/com/momentbox/app/MainActivity.kt` — UI Jetpack Compose (Studio Widget, Reminder, Spotify & HyperOS checklist).

## Build APK Debug
```bash
gradle :app:assembleDebug
```
Hasil APK ada di:
`app/build/outputs/apk/debug/app-debug.apk`

## Setting Wajib di Xiaomi 15T Pro (HyperOS)
1. Buka tab **Spotify** di aplikasi MomentBox.
2. Aktifkan **Notification Access** untuk `MomentBox Media Listener`.
3. Buka **App Info → MomentBox**:
   - **Autostart**: ON
   - **Battery saver**: **No restrictions**
4. Tekan tahan layar kosong di *home screen* → **Widgets** → cari **MomentBox** → taruh di tengah halaman yang kosong.
