# MixBox

An ad-free, lightweight home launcher for Android TV, made for the Xiaomi Mi Box 4 (Android 9, 2 GB RAM). The specification is in [docs/spec.md](docs/spec.md).

Package: `com.pokerlanka.mixbox` · No ads · No analytics. The internet is used only to download pictures: those of the movie and show rows on Home, and the Photos wallpaper from Bing when you choose it.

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

## Make the Home button open MixBox

Android lets an app turn this on by itself only after one ADB command. Run it once:

```bash
adb shell pm grant com.pokerlanka.mixbox android.permission.WRITE_SECURE_SETTINGS
```

Then turn **Home button opens MixBox** on or off in launcher settings. To take the permission back, use `pm revoke` in place of `pm grant`.

Without the permission, the switch opens the TV's accessibility settings, where you turn on **MixBox Home button**. The Mi Box 4 has no accessibility settings, so there the switch does nothing until you run the command.

- `cmd package set-home-activity` does not work on this TV. It answers "Success", but Android still opens the stock launcher, which has a higher priority than an installed app may have.
- `adb shell am force-stop com.pokerlanka.mixbox` turns the service off. Turn it on again after that. An update with `adb install -r` keeps it on.
- `adb shell input keyevent HOME` does not go through the service, so the stock launcher shows for about 5 seconds first. Test with the remote.

Remove the launcher and all its settings:

```bash
adb uninstall com.pokerlanka.mixbox
```

## Use

| Remote | What it does |
|---|---|
| OK | Open the app, movie or show |
| Long-press OK | On Home: Remove, Move left, Move right. On Apps: Add to Home (for apps not on Home yet), App info, Uninstall. Apps is always in alphabetical order |
| Back | On Apps: go to Home. On Home: go to the first favourite |
| Down | On Home: the rows of your apps, and **Customize Home** at the bottom |
| Home | Go to the first favourite (when **Home button opens MixBox** is on) |
| Up | The **Home \| Apps** tabs (favourites, or all apps), free memory (the broom), Wi-Fi settings, TV settings, launcher settings |

The broom closes the apps that wait in the background and shows how much memory that freed. Apps that are doing something, such as playing music, stay open. An app that was closed takes a little longer to open the next time.

**Background** in launcher settings is a gradient or photos:

- **Gradient**: choose one of the five tiles.
- **Photos**: photos of the day from Bing. **Change photo** sets how often a new one comes: every hour, 3, 6 or 12 hours, or every day. It changes only while MixBox is on screen. **Next photo** changes it now. **Blur** is off, soft or strong. Without internet the last photo stays.

## Rows on Home

Below **Favourite Apps**, Home shows the rows that apps publish for the Android TV home screen, for example *MixFlix: Continue Watching*. MixBox reads them from Android's TV provider. For this, press OK once on **Show movies and shows from your apps** and allow it (`READ_TV_LISTINGS`).

- **Customize Home**, at the bottom of Home, turns rows on and off and changes their order.
- Rows of apps that are no longer on the TV (such as PatchWall and Mi Channel after you remove them) and Google's Apps Spotlight advertisements are left out.
- Dialog Play publishes no rows. MixBox shows shortcuts to its Live TV, Catch-up and On demand pages instead.
- MixTube publishes no rows yet. Its rows will appear here without a change in MixBox when it does.

## Changes

**2.2.0**

- Launcher settings have a new look, with switches and wallpaper tiles.
- The wallpaper is a gradient or photos. Photos can also change every 12 hours, and **Next photo** changes the photo now. Blur has three levels: off, soft and strong.
- Fixed: on the Mi Box 4, **Home button opens MixBox** could be turned off but not on again. It needs one ADB command, see "Make the Home button open MixBox".
- Customize Home leaves out the rows of apps that are not on the TV, and Google's advertised apps.
- Removed the image picker, and with it the storage permissions. A picture that was picked before becomes the Midnight gradient.
- New permission: `WRITE_SECURE_SETTINGS`, only for the Home button switch.

**2.1.0**

- The Home button of the remote can open MixBox. See "Make the Home button open MixBox".
- The broom in the top bar closes background apps to free memory.
- New wallpaper choice: Online photos, which change by themselves.
- Wallpapers fade into each other.
- Fixed: a full storage or a damaged settings file could stop MixBox from starting.
- Fixed: Home pressed in launcher settings now goes to the first favourite.
- Fixed: the first network speed after a movie was an average of the whole time away.
- Fixed: a card kept its old picture when the app published a new one.
- Fixed: the Reset question starts on Cancel, not on Reset.
- Removed the unused code for custom names and banners. Hidden apps shows only when there are any.
- New permissions: `KILL_BACKGROUND_PROCESSES` for the broom, and `WAKE_LOCK` so that Home closes the screensaver.

**2.0.0**

- Home shows the rows of your apps, with posters, below Favourite Apps. Customize Home chooses the rows and their order.
- The last card of Favourite Apps, **+**, adds and removes favourites.
- The name of the selected app, movie or show appears under its card, also when App names is off.
- Text, cards and spacing are smaller, like the standard Android TV home screen. In movie rows the selected card stays at the left and the row moves.
- The selected card has a real neon glow that fades out evenly, and a drop shadow.
- New permissions: `READ_TV_LISTINGS` and `READ_EPG_DATA` to read the rows, and `INTERNET` to download their pictures.

**1.2.0**

- The top bar has two rows. The first row shows the time and date on the left and the network speed and memory on the right; it cannot be selected. The second row has Home | Apps on the left and the settings buttons on the right.
- Moving between Home and Apps fades and slides the page instead of jumping, and the bar under the tab name slides to the open tab.
- The selected app grows smoothly and gets a soft glow in the highlight colour.
- Network speed in the top bar, in KB/s or in Mbps (launcher settings, KB/s by default). Memory shows two decimals.
- TV settings and Wi-Fi settings now show MixBox behind their side panel instead of a black screen.

**1.1.1**

- Holding OK on the remote to open an app's menu no longer presses the menu's first entry when OK is let go. Before, this could remove an app from Home by accident.
- The menu is smaller, opens next to the app instead of in the middle of the screen, and has fewer entries: Remove, Move left and Move right on Home; Add to Home, App info and Uninstall on Apps.
- Apps is always in alphabetical order. Rename, custom banner and hide are gone from the menu.

**1.1.0**

- **Home | Apps** tabs at the top left: Home shows the favourites, Apps shows all apps. The time and date move to the top right corner.
- The App names setting is back (off by default).
- The Wi-Fi and Bluetooth icons are gone from the top bar, and with them the Wi-Fi name setting and the location and Bluetooth permissions.

**1.0.1**

- App cards have one fixed size, about 20% smaller than the old Small size.
- The top bar can show the Wi-Fi network name and the name of connected Bluetooth headphones or speakers.
- Removed settings: card size, dim, accent colour and app labels. Labels are always shown. The highlight colour follows the wallpaper. Photo wallpapers get a fixed 30% shade, so that text stays readable.

**1.0.0** — first release.

## Code map

| Path | What |
|---|---|
| `data/AppRepository.kt` | Installed apps, updated on install / update / remove |
| `data/TvRows.kt` | The rows that apps publish for Home, and the Dialog Play shortcuts |
| `data/LauncherSettings.kt`, `LauncherPrefs.kt` | Everything saved, as one JSON value in DataStore |
| `image/CardArtLoader.kt` | TV banner, or icon + colour from the icon (Palette), in an LRU cache |
| `image/ImageStore.kt`, `Bitmaps.kt` | Saves the wallpaper photo; blurs it once and caches it (pure Kotlin, no RenderScript) |
| `image/PosterLoader.kt` | The pictures of the rows |
| `image/OnlineWallpaper.kt` | Photos: which photo is next, and when |
| `image/Download.kt` | The only code that uses the internet |
| `home/HomeButtonService.kt` | Makes the Home button open MixBox. Runs in its own process |
| `status/FreeMemory.kt` | Closes background apps |
| `status/DeviceStatus.kt` | VPN and RAM for the top bar |
| `ui/HomeScreen.kt` | Home and Apps tabs, focus handling, edit actions |
| `ui/HomePage.kt`, `ui/ProgramCard.kt` | The rows on Home and their cards |
| `ui/FocusCard.kt` | The card behind all cards: growth, glow, shadow |
| `ui/CustomizeScreen.kt` | Customize Home, and adding favourites with + |
| `ui/SettingsScreen.kt` | Settings, and apps hidden in older versions |
| `ui/Glyphs.kt` | Top bar icons drawn in code (no icon library) |
