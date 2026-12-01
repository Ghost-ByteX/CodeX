# Installation Instructions — CodeX Offline IDE

## System Requirements
- **OS:** Android 8.0 (Oreo, API 26) or newer
- **Architecture:** `arm64-v8a`, `armeabi-v7a`, or `x86_64`
- **Internet:** Not required after installation (100% offline IDE)

## Installing the APK on an Android Device

1. Locate the built APK file:
   - **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk`
   - **Release APK:** `app/build/outputs/apk/release/app-release.apk`
2. Transfer the `.apk` file to your Android phone via USB, Bluetooth, or local share.
3. Open the `.apk` file in your Android file manager.
4. If prompted, enable **Install unknown apps** for your file manager in Android Settings.
5. Tap **Install** and launch **CodeX Offline IDE**.

## Installing via ADB (Developer PC)
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
