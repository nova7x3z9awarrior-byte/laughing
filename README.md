# Nexa Player

A focused Android video player built with Kotlin, Jetpack Compose and LibVLC. Debug APKs are split by CPU architecture to keep each download smaller. The CI workflow installs the Android 17 preview platform package before compiling. The build is checked with GitHub Actions.

## Features
- Local video library powered by Android MediaStore.
- Full-screen video playback with the video's audio track.
- Tap-to-toggle controls, playback speed, aspect mode and queue navigation.
- Customizable progress bar width and thickness.
- Private Vault protected by a local PIN and AES-256-GCM encryption.
- Vault imports use an in-app video picker styled like Home; videos and their titles are encrypted on-device and decrypted to a temporary cache file only for playback.

## Build
Use JDK 21 and Gradle 9.9.3 with Android 17 preview SDK Platform 37.0.

```bash
gradle --no-daemon --stacktrace testDebugUnitTest assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.
