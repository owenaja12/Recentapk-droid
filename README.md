# Custom Recents

Proyek hiburan: menampilkan layar Recent Apps kustom lewat AccessibilityService.

## Build
Push ke GitHub, buka tab **Actions**, pilih run terbaru, unduh artifact `CustomRecents-debug-apk`.

## Pakai
1. Install APK, buka app.
2. Aktifkan Accessibility dan Usage Access.
3. Buka Recent Apps. Kalau tidak muncul, cek Logcat tag `CustomRecents` dan sesuaikan nama class di `RecentsService.kt`.
