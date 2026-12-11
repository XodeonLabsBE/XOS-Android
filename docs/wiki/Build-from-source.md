# Build from source

XOS Android is free to download and use. Its source is published in the public repository. To build the installable development APK locally, use JDK 17+, Android SDK Platform 35, and the Gradle wrapper in the repository.

```powershell
./gradlew.bat assembleDebug
```

The APK is at `app/build/outputs/apk/debug/app-debug.apk`. Android signs this debug build with the local debug key; it is intended for development and sideloading. See [BUILD.md](../../BUILD.md) for SDK setup, release workflow, and the `XOS-Release` / `XOS-OLD` convention.
