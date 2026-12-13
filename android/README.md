# FT Android preview

Open this directory as a Gradle project in Android Studio. The demo builds for
Android 7.0 (API 24) and later on arm64-v8a, armeabi-v7a and x86_64.
Use JDK 17 or 21, Android SDK 35, NDK 27.2.12479018 and CMake 3.22.1.
Set ANDROID_HOME or configure sdk.dir in an untracked local.properties.

```sh
./gradlew :demo:assembleDebug :ft:assembleRelease :demo:bundleDebug
./gradlew :demo:installDebug
```

The APK is in `demo/build/outputs/apk/debug/`. The demo's APK and app bundle
use a debug key for testing. The reusable Android host is in
`ft/build/outputs/aar/ft-release.aar`. It includes the Java activity and shrinker
rules. Your app builds the C++ code into its own shared library.

## Build a screen

1. Start from the demo module. Keep `implementation project(':ft')` or depend
   on the AAR from your app. Keep both `ft.hpp` and `android/ft_android.hpp`
   in their original relative locations.
2. Build your shared library with C++17 and the repository root on the include
   path. The activity must extend `dev.ft.FtActivity` and load that library.
   See [MainActivity](demo/src/main/java/dev/ft/demo/MainActivity.java)
   and [CMakeLists.txt](demo/CMakeLists.txt).
3. Register one screen callback in a single translation unit.

```cpp
#include "ft.hpp"

static void screen() {
    static bool alerts = true;
    static float volume = .7f;
    ft::begin();
    ft::heading("Sound");
    ft::checkbox("Alerts", &alerts);
    if (!alerts) ft::begin_disabled();
    ft::slider_float("Volume", &volume, 0, 1);
    if (!alerts) ft::end_disabled();
    if (ft::button("Restore defaults")) {
        alerts = true;
        volume = .7f;
    }
    ft::end();
}

FT_ANDROID_APP(screen)
```

Android runs the callback on the UI thread on creation and on user input.
Button taps trigger a second pass without input to refresh earlier controls.
Keep side effects inside event branches and long-running work off the UI thread.
Use distinct stable labels for interactive controls. Append `##id` to hide
a suffix. Keep text buffers valid, NUL-terminated UTF-8. State belongs to the
app. Static values survive rotation within the process but reset on process death.

## Scope

This preview uses a single, vertically scrolling column capped at 600 dp.
Its defaults follow desktop FT with outlined inputs, square checkboxes, neutral
buttons and a separate slider value. Interactive rows retain 48 dp touch targets.
It supports heading, text, wrapped text, separator, checkbox, slider_float,
button, single-line input (default or CharsDecimal), progress_bar, disabled
scopes and toast_success. Android supplies the keyboard, native selection,
scroll physics and accessibility. Views are reused by position and label.

Desktop window management, custom drawing, themes, tables, dither,
background updates, TUI and web hosting are outside this first Android subset.
The existing desktop path stays separate. [The same demo](demo/src/main/demo.cpp)
also builds on Linux from the repository root.

```sh
c++ -std=c++17 -I. android/demo/src/main/demo.cpp -o bill $(pkg-config --cflags --libs cairo x11) -pthread
```

Run `android/tests/check.sh` with JAVA_HOME set on Linux to test the JNI
callback against a host JVM. It checks changes, reset, UTF-8 boundaries and
slider values. Use the Android demo for touch, layout and keyboard testing.
