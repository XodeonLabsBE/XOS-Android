# XOS Android

**XOS Android is a touch-first portable workspace shell for Android 13 and newer.** It adapts the XOS desktop idea to a phone or tablet, with a top status bar, app dock, movable and resizable app windows, files, notes, themes, wallpaper, and keyboard and mouse controls.

[![Download the Android APK](fall-guys-android.png)](https://github.com/XodeonLabsBE/XOS-Android/releases/tag/XOS-Release)

## Download and install

Download the single APK from the [XOS-Release page](https://github.com/XodeonLabsBE/XOS-Android/releases/tag/XOS-Release). Open the downloaded APK on an Android 13+ device and follow Android's install prompt. Android may ask you to allow installation from the app used to open the file.

XOS Android is an early development build distributed for direct installation. It is not on Google Play and is not a Windows emulator or a replacement for Android.

XOS Android is free to download and use. There are no paid features or subscription requirements.

## Controls

- **Touch:** tap apps and dock buttons; drag an app window by its title bar; drag its lower handle to resize it.
- **Mouse:** click and hover; drag windows; dock icons magnify on hover when enabled.
- **Keyboard:** `F11` toggles immersive mode; `Esc` closes the launcher/window or leaves immersive mode; `Ctrl+Alt+S` opens Start; `Ctrl+Alt+E` opens Files; `Ctrl+Alt+N` opens Notes; the keyboard Menu key opens Start.
- **Back:** closes the topmost XOS window, then the Start panel, then leaves immersive mode.

## Portable files and privacy

Use **Files → Choose a folder** to grant XOS access to a folder through Android's system folder picker. XOS stores Notes as `XOS-Notes.txt` inside that selected folder, so the file can travel with the folder. Without a selected folder, Notes stay in XOS's private app storage. Theme, dock, wallpaper URI, and other settings are stored locally by Android for this app installation.

XOS requests no broad shared-storage permission. Android controls access to the folder and wallpaper you choose. Removing XOS from the phone removes private app data; files saved in a user-selected folder remain there.

## Build from source

Requirements: JDK 17 or newer, Android SDK Platform 35, and the Gradle wrapper included in this repository.

```powershell
./gradlew.bat assembleDebug
```

The installable development APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The debug APK is signed with Android's local debug key; it is intended for sideload testing, not Play Store distribution.

## Project documentation

- [User guide](USER_GUIDE.md)
- [Build and release notes](BUILD.md)
- [Architecture](ARCHITECTURE.md)
- [GitHub Wiki](https://github.com/XodeonLabsBE/XOS-Android/wiki) (the repository wiki must be enabled in GitHub settings before pages can be published there)
- [Wiki pages in this source checkout](docs/wiki/Home.md)

## README screenshots to add

Capture a clean 16:9 tablet or landscape-phone desktop with the top bar and dock, the Personalization screen, a folder opened through the Android picker, and the same desktop with a mouse connected and a window being resized. Save the PNGs in `docs/screenshots/` and avoid showing personal files or account details.

## Current limitations

- XOS Android is a native workspace shell; it does not run Windows `.exe` applications.
- App settings remain on the device. Notes can be stored in a selected shared folder.
- Wallpaper selection stores an Android content URI, which may not resolve if the image is moved or access is revoked.
- Interactive acceptance on multiple Android phone and tablet sizes is still needed.

## Release layout

`XOS-Release` contains the current APK only and is the Latest release. `XOS-OLD` is reserved for archived Android APK versions. The Windows application is maintained separately in [XOS](https://github.com/XodeonLabsBE/XOS).
