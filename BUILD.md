# Build and release

## Requirements

- JDK 17 or newer
- Android SDK Platform 35 and Build Tools 35.0.0
- Gradle 8.9 (the checked-in wrapper downloads this version)

The app's minimum SDK is API 33 (Android 13). It has no third-party Android runtime dependencies.

## Build a debug APK

```powershell
./gradlew.bat assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`. Android signs debug builds with the local debug key, so this APK can be sideloaded for development. It is not a Play Store signing key.

## Release layout

- `XOS-Release` — published current release, with exactly one APK asset.
- `XOS-OLD` — published archive for previous Android APKs. Keep the current APK off this release; move each superseded APK here.

Every release must have a matching source commit on `main`. Update the app version in `app/build.gradle`, build the APK from that source, push the source to `main`, and attach the resulting APK to `XOS-Release`. When superseded, move the older APK into `XOS-OLD`.

For a production/Play Store build, create and securely retain a maintainer-owned signing key, configure it outside source control, and build a signed release APK. Never commit keystore files or passwords.
