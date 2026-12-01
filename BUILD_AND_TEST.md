# Build & Testing Instructions — CodeX Offline IDE

## Prerequisites
- JDK 17 or JDK 21 (`JAVA_HOME` configured)
- Android SDK (API 36) with `ANDROID_SDK_ROOT` set
- Python 3.11 installed on the build host (required by Chaquopy 17.2.0 to pre-compile bundled `.py` assets)

## Build Debug APK
```bash
gradle :app:assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

## Build Release APK
Configure signing environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) or place `my-upload-key.jks` at the project root, then run:
```bash
gradle :app:assembleRelease
```
Output: `app/build/outputs/apk/release/app-release.apk`

## Run Unit & Robolectric Tests
```bash
gradle :app:testDebugUnitTest
```
Tests verify:
- Real offline Java 8 compilation (`Janino`) + DEX packaging (`dalvik-dx`) + execution (`Hello from CodeX` and multi-class projects) + in-app fallback interpreter
- Compiler line diagnostics extraction
- Room database project persistence, file CRUD, search, and code formatting
- Brand and developer credit string resources

## Manual On-Device Language Verification
1. **Python:** Create Python -> *Hello World*, tap **Run**, verify `Hello from CodeX` in console; test *Calculator* for interactive `input()`.
2. **Java:** Create Java -> *Hello World*, tap **Run**, verify `Hello from CodeX` in console; test *Basic Class Project* for multi-package OOP compilation.
3. **HTML & CSS:** Create HTML -> *Blank Website* or CSS -> *CSS Styling Lab*, verify live offline WebView rendering, Split mode, and Full-screen preview with airplane mode enabled.
