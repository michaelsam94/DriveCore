# Engineering decisions

## CarSensorManager

`CarSensorManager` is deprecated and is not referenced. Speed, energy, tires, climate and the other sensor-style values go through `CarPropertyManager` and `VehiclePropertyIds`.

## Triple buffer instead of a seqlock

The latest `VehicleSnapshot` is published through a lock-free triple buffer: one writer slot, one staged slot, one reader slot. The reader always copies a complete POD, so a 1 kHz writer and a 60 Hz reader never tear a snapshot and the writer never waits. A seqlock would also be lock-free, but a torn retry on the reader is extra work at drain time and is harder to prove under TSan. Control-plane structs (alert policy, scenario, faults, climate, external inputs) use the same buffer in the other direction. Run mode and the CAN-monitor flag are plain atomics. A mutex exists only for JNI callers that publish those control buffers; the sim thread never takes it.

## Demand-driven CAN copy

Raw frames are copied into the 4096-deep SPSC ring only while `monitorAttached` is true (the CAN monitor is visible or a recording is active). Overflow drops the newest frame and increments `droppedFrames`. Drop-oldest would require the producer to move the consumer's tail.

## Policy in Kotlin, evaluation in C++

Thresholds, hysteresis and priorities are domain types. `UpdateAlertPolicyUseCase` validates them and pushes a packed `AlertPolicyWire` into the engine. The alert engine evaluates every 1 ms tick. The UI never decides whether a 150 ms brake spike happened.

## NDK `std::jthread`

NDK r28 libc++ hides `std::jthread` unless `_LIBCPP_ENABLE_EXPERIMENTAL` is set, because `stop_token` is still marked experimental. The Android native target defines that macro. The types are in the NDK headers; this is not a second implementation.

## Privileged permissions are string literals

Public `android.car` in API 35 does not declare `CAR_TIRES`, `CAR_ENGINE_DETAILED` or `CONTROL_CAR_CLIMATE` as Java constants. The privileged flavor manifest uses the AOSP permission name strings. The standard flavor omits them and labels simulated tires, RPM and climate writes.

## `NO_CONFIG`

API 35 `CarUxRestrictions` has no distinct `NO_CONFIG` bit. `mapUxRestrictions` sets both `noSetup` and `noConfig` from `UX_RESTRICTIONS_NO_SETUP` (bit 64).

## NativeEngine visibility

`NativeEngine` is `internal` to `:core:telemetry-native`. `NativeTelemetrySource` is the type other modules inject. `WireFormat` is public so the data layer can pack scenario and policy buffers without a second layout definition.

## Darwin clock

Host tests run on macOS. See THREADING.md for the `clock_nanosleep` fallback.

## Power, range and outside temperature

Power (V×I) and range (SoC × 75 kWh / 155 Wh/km) are derived in the gateway. They are not DBC signals. Outside temperature comes from the scenario plant, not from a CAN frame. Night mode and fuel type are VHAL properties when that source is available.

## In-memory settings

`settings.proto` is the DataStore schema. The running settings repository is still an in-memory `StateFlow` so a process restart returns to defaults. Proto persistence is the next step; the schema is already in `:core:datastore`.

## Emulator KPIs

This machine has no Automotive system image, so the published timing numbers are from the host test binary. The AAOS targets in the README stay targets until they are measured on an Automotive AVD.
