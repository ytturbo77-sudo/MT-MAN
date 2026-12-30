# Changelog

## [1.0.0] - 2026-12-30

### Added
- Complete MT MAN Android application in Kotlin and Jetpack Compose (Material 3).
- Obsidian Black, Graphite, Crimson Red, and Silver design system with bundled Chakra Petch, Inter, and JetBrains Mono fonts.
- Custom adaptive launcher icon and hero banner artwork.
- Real diagnostic engines: `PerformanceEngine`, `NetworkEngine`, `SensorEngine`, `ShizukuManager` (API 13.1.5), `PermissionHelper`, and `TelemetryCoordinator`.
- Real floating `GamingHudService` overlay with Mini, Pro, and Full modes, drag persistence, transparency/scale sliders, and foreground service controls.
- Room database (`MtManDatabase`) with 8 entities (device snapshots, gaming sessions, performance records, network records, sensor diagnostics, user profiles, optimization history, audit logs) and DataStore preferences.
- All 15 screens including Splash, Onboarding, Dashboard, Performance Monitor, Network Analyzer, Gyroscope & Sensor Lab, Aim & Motion Lab, HUD Settings, Shizuku Manager, Optimization Center, Gaming Sessions, Device Information, Reports & Exports (JSON/CSV), Settings (Arabic RTL / English LTR, Dark / Light), and About.
- JVM unit tests and Robolectric tests covering diagnostic thresholds, network math, Room persistence, CSV sanitization, RTL strings, SensorEngine, PerformanceEngine, and ShizukuManager.
- Documentation (`README.md`, `SECURITY.md`, `CONTRIBUTING.md`, `LICENSE`).
