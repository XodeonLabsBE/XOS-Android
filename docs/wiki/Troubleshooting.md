# Troubleshooting

## Android says the app cannot be installed

Check that the device runs Android 13 or later and that the APK download completed. Download the APK again from the [XOS-Release page](https://github.com/XodeonLabsBE/XOS-Android/releases/tag/XOS-Release) if Android reports a parse or package error.

## Android blocks the installation

Android may require a one-time permission for the app used to open the APK. In Android Settings, allow that app to install unknown apps, then return to the installer. You can turn the permission off afterward.

## A selected wallpaper no longer appears

The wallpaper URI points to a document selected through Android. If the file was moved or its access grant was revoked, select the image again in Settings.

## Files cannot see a folder

Use Files → Choose a folder again and grant access in Android's folder picker. XOS can only browse folders that Android grants to it.

## Keyboard shortcut does not work

Check that a physical keyboard is connected. Some Android devices or keyboards reserve key combinations; use the onscreen app grid and Settings as alternatives.
