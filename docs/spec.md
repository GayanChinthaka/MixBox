# Build an Android TV home launcher for a Xiaomi Mi Box 4

## Goal

Build a new Android TV home launcher app from scratch. It must be ad-free, lightweight and good-looking, and it must work well on one specific device: my Xiaomi Mi Box 4. It replaces the stock Google TV launcher as the app that opens when I press the Home button on the remote.

## Target device (test on this real device)

| Item | Value |
|---|---|
| Device | Xiaomi Mi Box 4 (`MIBOX4`, codename `oneday`) |
| Android | 9 (API 28) |
| CPU ABI | `armeabi-v7a` (32-bit ARM), Mali-450 MP GPU (OpenGL ES 2.0) |
| RAM | 2 GB |
| Screen | 1920x1080, TV, no touch screen |
| Input | D-pad remote only: up, down, left, right, OK, Back, Home |
| Stock launcher | `com.google.android.tvlauncher` |
| ADB | Network ADB is on: `adb connect <TV-IP>:5555` |

## Tech stack

- Kotlin, Gradle with Kotlin DSL, a single `app` module.
- Jetpack Compose for TV (`androidx.tv:tv-material`) for the UI. Use the latest stable versions of all libraries.
- `minSdk 21`, `compileSdk` and `targetSdk` at the latest stable level.
- Build only the `armeabi-v7a` and `arm64-v8a` ABIs if any native code comes in. Prefer no native code.
- DataStore (or Room if needed) for settings, favourites, custom labels and app order.
- No ads, no analytics, no Firebase, no crash-reporting SDKs, no network calls, and NO `INTERNET` permission.
- Permissions needed in the manifest (add others only if a v1 feature needs them, and tell me why):
  - `ACCESS_NETWORK_STATE` for the Wi-Fi / Ethernet / VPN status icons.
  - `ACCESS_WIFI_STATE` if the Wi-Fi icon shows signal strength.
  - `BLUETOOTH` (for API <= 30) and `BLUETOOTH_CONNECT` (for API 31+) to show Bluetooth connection status.
  - `READ_EXTERNAL_STORAGE` (for API <= 32) and `READ_MEDIA_IMAGES` (for API 33+) for the built-in local image picker.
  - `REQUEST_DELETE_PACKAGES` for the "Uninstall" option in the edit menu.
- Release build with R8 minification and resource shrinking. Add a Baseline Profile if it helps start-up time.

## Features: version 1 (must have)

1. **Home & Back button behaviour.**
   - Main activity has intent filters for `MAIN` + `HOME` + `DEFAULT`, and `MAIN` + `LEANBACK_LAUNCHER`.
   - Set `launchMode="singleTask"`. Pressing Home while the launcher is open does not recreate it; it scrolls back to the first row.
   - Pressing Back on the home screen does not exit or crash the launcher; it moves focus back to the first item in the Favourites row. If Favourites is empty, it focuses the first item in All apps.
2. **App rows & banner fallback.**
   - Show all installed apps that have a `LEANBACK_LAUNCHER` or `LAUNCHER` activity.
   - Row 1: **Favourites** (apps I pin).
   - Row 2: **All apps**.
   - Use the app's TV banner (`ApplicationInfo.banner` / `loadBanner`). If there is no banner (e.g. sideloaded mobile apps), extract the dominant color from the app icon off the main thread and generate a clean card with a subtle gradient background, the centered icon, and label.
   - Declare a `<queries>` element in the manifest for these intents, so that app lists work on newer Android versions too. Do not use `QUERY_ALL_PACKAGES`.
3. **Live app list.** Update the rows when an app is installed, updated or removed, without a restart.
4. **Edit mode.** Long-press OK on a card to open a menu:
   - Add to or remove from favourites
   - Move left or right
   - Rename app label
   - Set custom banner image from local storage
   - Hide the app
   - Open the app info page (`ACTION_APPLICATION_DETAILS_SETTINGS`)
   - Uninstall
5. **Hidden apps.** A settings page lists hidden apps and lets me show them again.
6. **Top bar & live status indicators.**
   - Clock (12/24-hour follows the system setting) and date.
   - Status icons: Wi-Fi / Ethernet connection state, Bluetooth connected device indicator, and an active VPN indicator badge.
   - Minimal RAM usage pill (e.g. `RAM: 1.4/2 GB`) showing current memory usage via `ActivityManager.MemoryInfo` (read-only display, no killing in v1).
   - Quick buttons for: Android TV Settings, Wi-Fi settings, and input sources if the device has them.
7. **Built-in Local Image Picker (important for Android TV 9).**
   - Do not rely only on `ACTION_OPEN_DOCUMENT` because Android TV 9 often lacks a system file picker.
   - Build a simple D-pad friendly image browser screen that scans `/sdcard/Pictures`, `/sdcard/Download`, and app-accessible storage so I can pick wallpapers and custom banners directly.
   - Copy the picked image (scaled down) into the app's own storage, so that the wallpaper or banner stays if the original file is deleted.
8. **Wallpaper & blur (Android 9 compatible).**
   - Built-in dark gradient wallpapers, plus picking an image via the built-in local image picker.
   - **Important:** Do NOT use Compose `Modifier.blur()` (it only works on Android 12+ / API 31 and does nothing on Android 9). Instead, apply a dim overlay and, if blur is enabled, blur the wallpaper bitmap **once** when selected and save/cache the pre-blurred scaled bitmap on disk. Downscale the bitmap first, then blur it with a pure Kotlin stack blur. Do not use RenderScript.
   - Dim / blur intensity setting so text and cards always stay readable.
9. **Launcher settings page.** Wallpaper, dim/blur slider, hidden apps, card size (small / medium / large), show or hide app labels, accent colour, and "reset to default".

## Features: version 2 (only after I approve version 1)

- Dynamic subtle ambient glow behind the rows based on the focused app's dominant color (must default to **OFF** due to Mi Box 4's Mali-450 GPU; only enable if D-pad scrolling stays stutter-free).
- Recent Apps / Background App Closer using `UsageStatsManager` (`killBackgroundProcesses()` mode). Note: granting `GET_USAGE_STATS` on Android TV 9 requires `adb shell appops set <package> GET_USAGE_STATS allow` — ask for my approval before running it.
- Optional Force-Stop mode (only if I explicitly ask for it later; do not add ADB libraries or `INTERNET` permission in v1).
- User-defined categories (extra rows such as "Movies", "Games").
- Android TV "Watch Next" / "Continue watching" row from the TV provider, if the Mi Box 4 has data in it.
- A screensaver-friendly clock mode.
- Backup and restore of launcher settings to a JSON file.

## Design

- Make an original design. Do not copy the look of the Google TV launcher, Apple tvOS, Projectivy or any other existing launcher.
- Dark theme, calm colours, one accent colour that I can change in settings.
- Big, clear cards for viewing from a sofa 3 metres away. Text at least 16 sp on cards and 20 sp for row titles.
- Focus must always be obvious: the focused card grows a little (about 1.1x), gets a light border or glow, and the movement is smooth (about 150 ms). No focus may ever get lost or jump to an unexpected place.
- Follow the TV safe area: keep content 48 dp from the left and right edges and 27 dp from the top and bottom.

## Performance budget (Mi Box 4 has only 2 GB RAM and Mali-450 GPU)

- Cold start to a usable home screen: under 1.5 seconds on the Mi Box 4.
- Memory use of the launcher process while idle on the home screen: under 120 MB (check with `adb shell dumpsys meminfo <package>`).
- Scrolling rows with the D-pad has no visible stutter.
- Load app banners and extract dominant colors off the main thread, and cache them as scaled-down bitmaps. Do not keep full-size images in memory.
- Release APK size: under 8 MB.

## How to work

1. **Plan first.** Before you write code, show me a short plan: project structure, main screens, data model and the milestones below. Wait for my OK.
2. **Work in milestones.** After each milestone, build a debug APK, install it on the Mi Box 4 with ADB, open it, and check it on the device:
   - M1: Project setup, home/back intent handling, "All apps" row with dominant color fallback cards that opens apps.
   - M2: Favourites row, edit-mode menu (favourite, reorder, rename, hide, app info, uninstall), app order saved across restarts.
   - M3: Top bar (clock, date, Wi-Fi/BT/VPN status, RAM pill), built-in local image picker (custom banner & wallpaper), pre-blurred wallpaper caching, settings page, hidden apps.
   - M4: Polish: focus animations, performance checks against the budget above, release build.
3. **Check on the real device, not only in an emulator.** Useful commands:
   - `adb connect <TV-IP>:5555`
   - `adb install -r app/build/outputs/apk/debug/app-debug.apk`
   - `adb shell monkey -p <package> -c android.intent.category.LEANBACK_LAUNCHER 1`
   - `adb exec-out screencap -p > screen.png` (look at the screen)
   - `adb shell input keyevent KEYCODE_DPAD_RIGHT` (move focus with the D-pad)
   - `adb shell input keyevent KEYCODE_HOME`
   - `adb logcat -d | grep -E "FATAL EXCEPTION|<package>"`
   - `adb shell dumpsys meminfo <package>`
   Take a screenshot after each milestone and look at it, so that you can find layout and focus problems.
4. **Make it the Home app only when I ask.** At M4, show me the command and wait for my OK before you run it:
   `adb shell cmd package set-home-activity <package>/<MainActivity>`
   If the Home button on the remote still opens the stock launcher after that, tell me. Do not disable `com.google.android.tvlauncher` (or `com.google.android.tvrecommendations`) without my approval. Give me the command to undo every change you make to the device.
5. **Report honestly.** At the end of each milestone, tell me what works, what you tested on the device, what you did not test, and any problem you found.

## Do not

- Do not uninstall or disable any app on the TV except your own launcher, unless I approve it.
- Do not add any SDK that sends data off the device or request the `INTERNET` permission in v1.
- Do not change TV system settings (`settings put ...`, `appops set ...`) without my approval.
