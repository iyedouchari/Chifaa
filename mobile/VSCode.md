# CHIFAA in VS Code on Windows

Open this mobile folder in VS Code. Press Ctrl+Shift+B to run CHIFAA.
The first run downloads the Android 15 Google APIs x86_64 image if needed,
creates CHIFAA_API_35, starts it in a separate window and installs the debug APK.
Save your Kotlin edits and press Ctrl+Shift+B again to rebuild and reopen the app.

Use Terminal > Run Task for all Android tasks.

- Unit tests run on Windows without the emulator.
- Android tests run on the device and include the age gate test. Use a fresh
  emulator for these tests. Connected tests can also run on other attached devices.
- Logcat streams the emulator logs. Press Ctrl+C to stop streaming.
- Build debug APK writes app/build/outputs/apk/debug/app-debug.apk.

The app expects the API on your PC at port 8080. Android uses
http://10.0.2.2:8080/api/v1 to reach it. Start the backend separately
for features that use the network.

This workspace uses the SDK in %LOCALAPPDATA%\Android\Sdk, JDK 25,
the Gradle wrapper and Android compile SDK 37.0. The VS Code terminal
settings apply to newly opened terminals in this folder.
