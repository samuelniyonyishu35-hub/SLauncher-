# SLauncher

SLauncher is an Android home-screen launcher built with Kotlin and the Android SDK.

## Initial target
- Android 13 (API 33) and newer.
- Native Android launcher role (HOME).
- Hybrid visual direction: iOS 26-inspired glass surfaces with Android 16 usability.
- Lightweight implementation suitable for mid-range devices.

## Build
The GitHub Actions workflow builds a debug APK on every push to `main`.
Download it from the workflow run's **Artifacts** section.

## Current foundation
The first milestone provides a launcher home screen, app drawer, app search, app launching, and in-launcher swipe gestures. Android's system navigation remains controlled by Android; configure Gesture navigation in system Settings.
