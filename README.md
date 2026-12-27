# MixBox

An ad-free, lightweight home launcher for Android TV, made for the Xiaomi Mi Box 4 (Android 9, 2 GB RAM). The specification is in [docs/spec.md](docs/spec.md).

Package: `com.pokerlanka.mixbox` · No `INTERNET` permission · No analytics.

## Build

Needs JDK 17 or later and the Android SDK (platform 37.2).

```bash
./gradlew :app:assembleRelease     # app/build/outputs/apk/release/app-release.apk (about 1.4 MB)
./gradlew :app:assembleDebug       # debug build: much slower on the TV, use it only to debug
```

The release build is signed with the local debug key, so that it installs over ADB. Sign it with a real key before you give it to other people.

## Install on the TV

```bash
adb connect <TV-IP>:5555
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell cmd package compile -m speed-profile -f com.pokerlanka.mixbox   # optional: faster start at once
adb shell monkey -p com.pokerlanka.mixbox -c android.intent.category.LEANBACK_LAUNCHER 1
```

## Make it the Home app

```bash
adb shell cmd package set-home-activity com.pokerlanka.mixbox/.MainActivity
```

Undo:

```bash
adb shell cmd package set-home-activity com.google.android.tvlauncher/.MainActivity
adb uninstall com.pokerlanka.mixbox     # removes the launcher and all its settings
```

## Use

| Remote | What it does |
|---|---|
| OK | Open the app |
| Long-press OK | Edit menu: favourites, move, rename, custom banner, hide, app info, uninstall |
| Back on the home screen | Go to the first favourite |
| Home | Go to the first favourite (when MixBox is the Home app) |
| Up from the first row | Top bar: Wi-Fi settings, TV settings, launcher settings |

The top bar can show the Wi-Fi network name: turn on **Wi-Fi network name** in the launcher settings. Android gives the name only to apps with the location permission, so MixBox asks for it then. Bluetooth shows the name of connected headphones or speakers; the remote control is not listed.

Images for wallpapers and banners: put them in `Pictures` or `Download` on the TV (USB drive, or an app such as Send Files to TV), then allow storage access in the picker. Without that permission, the picker shows only `Android/data/com.pokerlanka.mixbox/files/Pictures`.

## Changes

**1.0.1**

- App cards have one fixed size, about 20% smaller than the old Small size.
- The top bar can show the Wi-Fi network name and the name of connected Bluetooth headphones or speakers.
- Removed settings: card size, dim, accent colour and app labels. Labels are always shown. The highlight colour follows the wallpaper. Photo wallpapers get a fixed 30% shade, so that text stays readable.

**1.0.0** — first release.

## Code map

| Path | What |
|---|---|
| `data/AppRepository.kt` | Installed apps, updated on install / update / remove |
| `data/LauncherSettings.kt`, `LauncherPrefs.kt` | Everything saved, as one JSON value in DataStore |
| `image/CardArtLoader.kt` | TV banner, or icon + colour from the icon (Palette), in an LRU cache |
| `image/ImageStore.kt`, `Bitmaps.kt` | Copies picked images; blurs the wallpaper once and caches it (pure Kotlin, no RenderScript) |
| `status/DeviceStatus.kt`, `BluetoothAudio.kt` | Network, VPN, Bluetooth and RAM for the top bar |
| `ui/HomeScreen.kt` | Rows, focus handling, edit actions |
| `ui/SettingsScreen.kt`, `ui/ImagePicker.kt` | Settings, hidden apps, the built-in image picker |
| `ui/Glyphs.kt` | Top bar icons drawn in code (no icon library) |
