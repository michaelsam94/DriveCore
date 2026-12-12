# Test report

Recorded on this machine (macOS, no Automotive system image). Instrumented AAOS tests and the emulator KPI column were not run.

## Native host

`drivecore_tests` (GoogleTest), 21 tests, debug and ASan+UBSan: passed.

Covered: SPSC ring ordering and drop-newest accounting, triple-buffer torn-read stress, DBC Intel/Motorola round trip, SAE J1850 CRC known answers (`"123456789"` → `0x4B`), alert hysteresis including rapid tire loss, deterministic vehicle-model traces, ECU-silent signal loss, CRC fault → E2E warning, `stop()` joins within 100 ms, wire layout size asserts.

TSan and clang-tidy are wired (`-DDRIVECORE_TSAN=ON`, `.clang-tidy`) and run in CI. They were not re-run in this session after the Android NDK build.

## JVM

`:domain:test` passed after the Konsist scope was limited to the `:domain` module (a project-wide scope also sees Android modules). Fusion, policy validation, banner arbitration and the UX-restriction bit mapping are covered.

## Assemble

`:app:assembleStandardDebug` succeeded. The APK is an automotive app (`android.hardware.type.automotive` required) and the merged manifest does not declare `INTERNET`.

## Not measured here

Sim-tick p99, alert-to-banner latency, JankStats, and a 60-minute native heap soak need an Automotive emulator. Targets remain in the README.
