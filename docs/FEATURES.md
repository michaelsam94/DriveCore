# DriveCore features

DriveCore is an Android Automotive OS head-unit app. It is not a phone app. The manifest requires `android.hardware.type.automotive`.

**DriveCore is a simulator and demonstrator. It is not an ISO 26262-qualified component, and its alerts are advisory.**

`CarSensorManager` is not used. Sensor-style reads go through `CarPropertyManager` and `VehiclePropertyIds`. The app has no `INTERNET` permission.

## Screenshots

No head-unit screenshots are in this repository. The development machine has no Android Automotive system image, so the UI has not been captured on an emulator. The downloadable APK is the thing to install on an Automotive AVD.

## F1 — Live drive dashboard

The Drive screen shows speed, gear, power or regen, state of charge, and range. Units follow the display-unit setting. A stale speed signal is called out on the dashboard instead of being shown as a fresh number. Gauges are drawn for a car display: a 270° speed arc, a bidirectional power meter, an SoC ring, and a P-R-N-D gear row.

## F2 — Vehicle: tires and climate

The Vehicle screen lists pressure for the front-left, front-right, rear-left, and rear-right tires, plus cabin temperature, setpoint, outside temperature, fan level, and A/C state. Tire and climate area IDs come from `CarPropertyConfig` when the Vehicle HAL exposes them. On a standard (non-privileged) install, tire pressure and climate writes that need signature permissions stay on the simulated HVAC and TPMS ECUs.

## F3 — Safety alert center

The native engine evaluates alerts on the 1 ms simulation tick, not on a UI sample. Rules include overspeed, low and critical tire pressure, rapid pressure loss, low state of charge, battery over-temperature, harsh braking, a door open while moving, an unfastened driver belt, a lost ECU signal, and an end-to-end counter or CRC failure. Critical conditions stay visible until they clear. The Alerts screen lists history stored in Room. Deep link: `drivecore://alerts/{alertId}`.

## F4 — CAN bus monitor

Parked only. While the vehicle is moving, the screen is replaced with an “Available when parked” card. When parked, the monitor attaches to the native frame ring and shows CAN id and DLC. Frames are copied on the simulator thread only while that monitor is attached.

## F5 — VHAL property inspector

Parked only, on the Bus destination. `CarPropertyManager.getPropertyList()` supplies access, change mode, area IDs, and sample-rate limits. A missing permission is shown as “Permission required” and does not crash the app. Unsupported properties are labeled “Not supported by this vehicle”.

## F6 — Simulator and fault injection

The Sim screen starts and stops the native engine and can silence the TPMS ECU. Source modes are:

1. **Standalone** — the engine generates every signal and the Vehicle HAL is ignored.
2. **VHAL-driven** — the default. HAL speed and gear are the inputs. The C++ model derives rpm, power, state of charge, temperatures, and the IMU.
3. **VHAL-only** — pass-through. Signals the vehicle does not expose stay unsupported.

Scenarios shipped in `assets/scenarios/`: Urban, Highway, Tire slow leak, Battery thermal event, Door-ajar drive. `tools/drive_cycle_to_vhal.py` replays a scenario CSV into the emulator Vehicle HAL at 10 Hz.

The engine health line shows tick lateness, dropped frames, and native heap.

## F7 — Session recorder and history

Room stores session rows. The Sessions screen lists them. A session detail screen is opened with `drivecore://session/{sessionId}`. `TelemetryService` is a foreground service with a Stop action and a tap that deep-links into the app. `ExportWorker` writes a candump-style file under the app’s external files directory. `SessionCompactionWorker` drops session files older than 14 days. Export does not need a storage permission.

## F8 — Settings

Parked only. The screen states the safety disclaimer: simulator, not ISO 26262, alerts are advisory, and telemetry stays on the head unit. While driving, the same screen shows the parked-only card.

## Native telemetry engine

The C++20 engine in `native/` runs six ECUs (VCU, IMU, BMS, HVAC, TPMS, body) on a virtual CAN bus at 500 kbit/s. Frames use the DBC in `native/dbc/drivecore.dbc` (Intel bit order, plus a Motorola codec). Protected VCU and IMU frames carry a 4-bit alive counter and an SAE J1850 CRC-8. The gateway writes a latest-value snapshot through a lock-free triple buffer. Alerts use a 256-deep single-producer ring that does not drop. Raw CAN frames use a 4096-deep ring that drops the newest frame on overflow. Kotlin drains those buffers at 60 Hz through one direct `ByteBuffer` per batch. JNI methods are registered in `JNI_OnLoad` and are not exported as `Java_` symbols.

## Driving restrictions

`CarUxRestrictionsManager` is observed on the `dc-car` thread, never on the main looper. Distraction optimization hides the bus monitor, the property inspector, and settings behind the parked-only card. The activity is declared `distractionOptimized`, so the app enforces those rules itself.

## Permissions and flavors

| Flavor | What it is |
|---|---|
| `standard` | Sideload demo. Dangerous and normal car permissions only. Tires, detailed rpm, and climate writes that need a privileged install come from the simulator. |
| `privileged` | Adds `CAR_TIRES`, `CAR_ENGINE_DETAILED`, and `CONTROL_CAR_CLIMATE` for a priv-app install. See `tools/install_privileged.sh` and `tools/Android.bp`. |

Runtime prompts for speed, energy, and notifications are deferred while the car is moving. Denied speed and energy reads fall back to simulated values.

## Theming

Night Cluster is the default theme. Brand colors are resource tokens (`dc_brand_400` and the rest) and are listed in `overlayable.xml`. `:rro:sample-oem` is a sample runtime resource overlay that recolors the brand to amber. Dynamic color is off on purpose.

## Download

The release APK is built by GitHub Actions (`.github/workflows/release.yml`), not checked into git.

- Latest release, including the asset download API URL: <https://api.github.com/repos/michaelsam94/DriveCore/releases/latest>
- Direct file: <https://github.com/michaelsam94/DriveCore/releases/latest/download/DriveCore-standard-release.apk>

The `assets[].url` field in that API response is the asset download endpoint (`https://api.github.com/repos/michaelsam94/DriveCore/releases/assets/<id>`). Fetch the bytes with `Accept: application/octet-stream`. `assets[].browser_download_url` is the direct file link.

```bash
curl -sL https://api.github.com/repos/michaelsam94/DriveCore/releases/latest \
  | jq -r '.assets[] | select(.name=="DriveCore-standard-release.apk") | .url'
```

Install that APK on an Automotive emulator or head unit. A phone image will reject it because the automotive feature is required. The CI signature is a demo key generated in the workflow. It is not an OEM platform key.
