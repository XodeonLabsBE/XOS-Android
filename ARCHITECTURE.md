# Architecture

XOS Android is a native Java Activity with Android framework views and no third-party runtime libraries.

- `MainActivity` builds the desktop shell, top bar, dock, launcher, movable/resizable app windows, keyboard shortcuts, and immersive mode.
- `SharedPreferences` stores local UI preferences.
- The Storage Access Framework grants per-folder access to user-selected files. XOS does not request broad storage permission.
- Notes are saved as `XOS-Notes.txt` in the selected folder when one is connected; otherwise they use app-private storage.
- Wallpaper access uses a persistable content URI from Android's document picker.

The app targets API 35 and supports API 33+. It does not emulate Windows or execute `.exe` binaries.
