# Architecture

XOS Android is a native Java Android application. A single Activity composes the desktop shell, top bar, dock, app launcher, and internal app windows with standard Android views.

- Minimum OS: Android 13 (API 33); compile and target SDK: 35.
- No external runtime libraries are required.
- Android Storage Access Framework grants scoped access to folders and wallpaper documents selected by the user.
- Notes and preferences are stored locally; no account or network service is required by the app.
- Touch, mouse, and keyboard input are handled using Android view events and Activity key dispatch.

See the top-level [architecture notes](../../ARCHITECTURE.md) for source layout and design details.
