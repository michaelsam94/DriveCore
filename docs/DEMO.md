# Demo script

DriveCore is a simulator. Alerts in this script are advisory.

1. Create an Automotive AVD (Android Automotive with Google APIs, x86_64, API 33 or 34) and boot it.
2. `./gradlew :app:assembleStandardDebug`
3. `adb install -r app/build/outputs/apk/standard/debug/app-standard-debug.apk`
4. Open DriveCore. The dashboard starts the native engine in VHAL-driven mode.
5. In another terminal: `python3 tools/drive_cycle_to_vhal.py tools/scenarios/urban.csv`
6. Confirm the speedometer follows the trace and, once speed is above 0 in gear D, driving restrictions replace the Bus screen with "Available when parked".
7. Open Sim and silence the TPMS ECU (or load `tire_leak`). A critical tire banner should appear. It stays until the condition clears.
8. Start a recording. Leave the app (for example open navigation). The foreground notification says "Recording drive session" and includes Stop.
9. Tap Stop. The session row should show an end time. Export writes a candump under the app's external files directory:
   `adb pull /sdcard/Android/data/tech.softera.drivecore/files/sessions/`
10. Open the log in SavvyCAN or `candump` tooling. Frames look like `(1734012345.123456) vcan0 0C1#11223344AABBCCDD`.

Privileged install, when the image allows `adb root`, is `tools/install_privileged.sh`.
