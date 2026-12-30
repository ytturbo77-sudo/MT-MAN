# MT MAN — Mobile Gaming Performance, Stability & Diagnostic Manager

MT MAN is a native Android gaming diagnostic, stability monitoring, and floating telemetry HUD utility written in **Kotlin** and **Jetpack Compose (Material 3)**.

It prioritizes **engineering honesty**, **non-root safety**, and **real Android API telemetry** over fake "FPS booster" promises.

## Core Features

- **Real-Time Gaming Dashboard**: Battery temperature, battery level/power-saver state, available RAM, CPU hardware/cores, active display refresh rate (Hz), MT MAN UI render FPS, network latency/jitter/loss, connection type, gyroscope presence, and sensor count.
- **Documented Status Thresholds**: Every reading is classified as `EXCELLENT`, `GOOD`, `WARNING`, `CRITICAL`, or `NOT_AVAILABLE` with transparent explanations.
- **Performance Monitor**: Live RAM & thermal graphs, Thermal API (`PowerManager.getCurrentThermalStatus`, API 29+) reporting, supported display modes, and explicit distinction between panel Hz, MT MAN's own Choreographer FPS, and OS-restricted 3rd-party game FPS (`N/A`).
- **Network Stability Analyzer**: Configurable diagnostic endpoints (Cloudflare, Google, Quad9, custom host/IP with validation), DNS lookup timing, TCP RTT latency probes, jitter, packet loss %, bounded HTTPS throughput tests (1 MB down / 256 KB up), and Room-persisted interruption history.
- **Gyroscope & Sensor Lab**: Hardware inspection for Gyroscope, Accelerometer, Magnetometer, Gravity, Linear Acceleration, and Rotation Vector with live 3-axis oscilloscope, sample rate (Hz), noise standard deviation, calibration tips, and honest missing-gyroscope warnings.
- **Aim & Motion Lab**: Standalone touch-interval responsiveness pad, drag & scope zoom reticle simulator (1x/2x/4x/8x), optional live gyroscope aiming visualization, and Room-backed sensitivity profiles.
- **Floating Gaming HUD Overlay**: Real `WindowManager` (`TYPE_APPLICATION_OVERLAY`) foreground service with notification controls, **Mini / Pro / Full** modes, draggable persisted coordinates, transparency & scale sliders, metric visibility toggles, minimize/close, and live sparkline.
- **Official Shizuku Integration (`dev.rikka.shizuku:api:13.1.5`)**: Detects installation, running binder, permission grant/revocation, Binder death, and UID (`2000` ADB vs `0` ROOT — explicitly never spoofing ADB as ROOT). Uses a strict allowlist with audit logging and zero arbitrary shell execution.
- **Safe Optimization Center**: Evidence-based recommendations, safe system Settings deep-links (Display Refresh, Battery Saver, Wi-Fi, App Info), and before/after delta logging in Room.
- **Gaming Sessions & Reports**: Launchable app selector (`<queries>` intent, no `QUERY_ALL_PACKAGES`), pre-flight readiness check, live session recording, side-by-side comparison, and secure **JSON / CSV** exports via `FileProvider` (with CSV formula-injection sanitization).
- **Device Information & HONOR Compatibility**: Full hardware report with tailored MagicOS notes for HONOR models (e.g., X9b, X6c).
- **Localization & Themes**: Live **English (LTR)** / **Arabic (RTL)** toggle and **Obsidian Dark / Silver Light / System** theming.

## Permissions Explanation

- `INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE`: User-initiated network diagnostics and Wi-Fi link metadata.
- `SYSTEM_ALERT_WINDOW`: Optional; strictly for the floating Gaming HUD overlay.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`: Keeps the user-launched HUD overlay active with a persistent notification (`gaming_overlay_telemetry`).
- `POST_NOTIFICATIONS`: Runtime permission on Android 13+ for the HUD control notification.

No `ROOT`, Accessibility Service, `QUERY_ALL_PACKAGES`, or broad storage permissions are requested.

## Shizuku Setup Guide

1. Install Shizuku from the official repository (`https://github.com/RikkaApps/Shizuku`).
2. Start Shizuku using Wireless Debugging (ADB mode, UID 2000) or root (UID 0).
3. Open **MT MAN → More → Shizuku Manager**, tap **Refresh**, then **Authorize**.

## Compatibility & Known Limitations

- **Minimum SDK**: Android 7.0 (API 24)
- **Target / Compile SDK**: Android 17 (API 37)
- **3rd-Party Game FPS**: Android does not expose another app's SurfaceFlinger frame buffer to normal apps. MT MAN clearly displays `N/A`.
- **Per-Core CPU %**: `/proc/stat` is restricted on Android 8+.
- **Network Latency**: Reflects RTT to the chosen diagnostic endpoint, not private game-match servers.
- **HONOR X9b / X6c**: Verify actual hardware specs on physical devices; MagicOS App Launch battery controls may pause background HUD services unless set to manual management.

## Build & Test

```bash
./gradlew assembleDebug
./gradlew :app:testDebugUnitTest
```

## License

Apache License 2.0 — see [LICENSE](LICENSE).
