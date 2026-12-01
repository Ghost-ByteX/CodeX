# CodeX Offline IDE

**CodeX Offline IDE** is a 100% offline-first Android coding IDE built with Kotlin, Jetpack Compose, Material Design 3, Room, DataStore, Storage Access Framework, Android WebView, Sora Editor, Chaquopy (Python 3.11), and Janino + Dalvik DX (Java 8).

- **Package Name:** `com.codex.offlineide`
- **Minimum SDK:** Android 8.0 (API 26)
- **Target SDK:** API 36
- **Developer:** Emon (2026)

## Core Offline Engines

1. **Python 3.11 (Chaquopy 17.2.0):** Embedded CPython 3.11 interpreter packaged inside the APK (`arm64-v8a`, `armeabi-v7a`, `x86_64`) with standard library support, multi-file local imports, live `stdout`/`stderr`, tracebacks, cooperative stop interruption, and interactive `input()` via the integrated console.
2. **Java 8 Offline Compiler & ART Runner:** Compiles multi-file/multi-package `.java` projects with Java 8 source compatibility using **Janino (`org.codehaus.janino:janino`)** against bundled core Java stubs (`assets/java_stubs.jar`, zero `javax.lang.model` dependency), converts `.class` bytecode into Dalvik `.dex` locally via **`dalvik-dx`**, and executes `Main.main(String[] args)` inside Android ART via `InMemoryDexClassLoader` with `ThreadGroup`-scoped `System.out`/`System.err`/`System.in` (`Scanner` input supported) plus an in-app Java fallback interpreter.
3. **HTML / CSS / JS Live Preview:** Sandboxed offline Android `WebView` resolving local relative files (`styles.css`, `script.js`, local images/SVGs, multi-page HTML navigation), blocking external internet access, supporting Split Editor/Preview, Live auto-reload, and Full-Screen Preview.
4. **Advanced Code Editor:** Powered by **Sora Editor 0.24.4** with TextMate syntax highlighting, line numbers, auto-indentation, auto-closing brackets, code completion, find & replace, undo/redo, copy/cut/paste/select-all, multiple tabs, custom fonts (`JetBrains Mono`, `Fira Code`, `Roboto Mono`), 5 editor themes, compiler diagnostic squiggles, and an accessory symbol keyboard bar.

## Documentation

- [Installation Instructions](INSTALLATION.md)
- [Build & Testing Guide](BUILD_AND_TEST.md)
- [Bengali User Guide (বাংলা নির্দেশিকা)](USER_GUIDE_BN.md)
