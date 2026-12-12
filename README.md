# DriveCore

DriveCore is an Android Automotive OS instrument cluster for the head unit, not a phone app. A C++ engine simulates ECUs on a virtual CAN bus. A gateway decodes DBC frames. The Compose UI merges those signals with Vehicle HAL properties from `CarPropertyManager`.

**DriveCore is a simulator and demonstrator. It is not an ISO 26262-qualified component, and its alerts are advisory.**

Feature-by-feature description: [docs/FEATURES.md](docs/FEATURES.md). No head-unit screenshots are checked in; an Automotive system image was not available to capture them.

## Download the release APK

GitHub Actions builds and signs the standard release APK on every push to `main`. The file is not stored in git.

| | |
|---|---|
| Latest release API | https://api.github.com/repos/michaelsam94/DriveCore/releases/latest |
| Asset download API | The `assets[].url` field of that response (`https://api.github.com/repos/michaelsam94/DriveCore/releases/assets/<id>`). Send `Accept: application/octet-stream`. |
| Direct file | https://github.com/michaelsam94/DriveCore/releases/latest/download/DriveCore-standard-release.apk |

```bash
curl -sL https://api.github.com/repos/michaelsam94/DriveCore/releases/latest \
  | jq -r '.assets[] | select(.name=="DriveCore-standard-release.apk") | {api: .url, file: .browser_download_url}'
```

Install the APK on an Android Automotive emulator or head unit. A phone will reject it. The signature is a demo key created in CI, not an OEM platform key.

`CarSensorManager` is deprecated and is not used. Every sensor-style read goes through `CarPropertyManager` and `VehiclePropertyIds`.

Distribution is an OEM / system install (the `privileged` flavor, see `tools/Android.bp` and `tools/install_privileged.sh`) or a sideload for demos (the `standard` flavor). Play for cars does not accept this category. The app declares no `INTERNET` permission. Telemetry stays on the head unit. See `PRIVACY.md`.

## Requirement traceability

| Job requirement | Where DriveCore proves it |
|---|---|
| AAOS & Car API | `Car.createCar` on `dc-car`, `CarPropertyManager` subscriptions with area IDs from `CarPropertyConfig`, status and `SecurityException` handling, `CarUxRestrictionsManager`, car permissions, privileged install |
| Kotlin + C++ (NDK/JNI) | `:core:telemetry-native` (CMake, `RegisterNatives`, direct `ByteBuffer` batches, RAII) |
| Multithreading & concurrency | Lock-free SPSC rings and a triple buffer, absolute-deadline `dc-sim` thread, `dc-drain` dispatcher. See `docs/THREADING.md` |
| System-level thinking | ECU → CAN → gateway → signal store → fused VHAL properties, E2E counter/CRC, signal timeouts, driving restrictions, OEM recolor via `:rro:sample-oem` |

## Architecture

```
Compose UI  →  ViewModels  →  use cases (:domain, JVM only)
                              →  TelemetryRepositoryImpl (native snapshot ⊕ VHAL)
                              →  NativeTelemetrySource → libdrivecore_jni
Room (sessions, alerts) and scenario CSVs stay off the 1 kHz path.
```

## KPI targets

Measured on the host test binary where noted. Automotive-emulator numbers need an AAOS image, which is not installed here.

| Metric | Target (x86_64 AAOS emulator) | Measured here |
|---|---|---|
| Sim tick lateness p99 | < 1 ms | Host tests pass; emulator figure not measured |
| Signal change → alert event (native) | < 20 ms | Alert-engine unit tests cover the rules |
| Alert event → banner visible | < 100 ms | Not measured (no AAOS image) |
| Drain latency p99 | < 5 ms | Not measured on device |
| Dropped frames at steady state (monitor attached) | 0 | Host engine test expects 0 drops |
| Dashboard janky frames | < 1% | Not measured |
| Native heap growth over 60 min | ~0 | Not soaked |
| Cold start → first gauge frame | < 1.2 s | Not measured |

## Build

```bash
./gradlew :domain:test :app:assembleStandardDebug
cmake -S native -B native/build && cmake --build native/build && ./native/build/drivecore_tests
```

`minSdk` is 29. `compileSdk` / `targetSdk` are 35. ABIs are `x86_64` and `arm64-v8a`.

## Docs

`docs/THREADING.md`, `docs/DECISIONS.md`, `docs/PERMISSIONS.md`, `docs/DEMO.md`, `docs/TEST_REPORT.md`, `PRIVACY.md`.
