# SLauncher

A native Android home-screen launcher written in Kotlin.

## Features in version 0.2.0
- Home screen with date, clock, customizable favorites and a customizable app dock (up to five apps).
- Create, edit and delete named app folders; choose the apps inside each folder.
- Hide and restore apps from the app library.
- App library with live search and configurable 3–6 column grid.
- Launch installed apps; long-press an app to open Android App info.
- Android home-screen role registration.
- Native Android widgets: add widgets from the home screen; long-press a widget to remove it.
- Appearance settings: translucent glass-style panels, light/dark mode, teal/blue/violet/gold accent.
- Quick access to Android Home app settings to make SLauncher the default launcher.
- Compatible third-party icon packs using common ADW/Nova/Go/Atom theme intents and `appfilter.xml`.
- Wallpaper picker shortcut.
- Internal swipe-up gesture to open the app library and swipe-down gesture to return home.
- GitHub Actions debug APK build.

## Build requirements
- JDK 17
- Android SDK Platform 35
- Gradle 8.9

Run `gradle assembleDebug` from the project root. GitHub Actions runs the same build on pushes to `main` and uploads `SLauncher-debug`.

## Set as default launcher
Install the APK, press Home, then choose SLauncher as the Home app when Android displays the chooser. You can also change the default under Android Settings → Apps → Default apps → Home app.

## System navigation limitation
A normal launcher cannot replace Android's privileged Back/Home/Recents navigation bar or system gesture controller. Enable Android's own Gesture navigation in system settings. SLauncher implements its own gestures inside the launcher.

## Notes
The icon-pack feature supports packs that expose standard launcher theme metadata and an `appfilter.xml`. Some newer or proprietary icon packs may use incompatible formats. No proprietary Apple, Samsung, Google, or Huawei icon artwork is bundled.
