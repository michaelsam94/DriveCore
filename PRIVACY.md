# Privacy

DriveCore does not request `INTERNET`. Vehicle speed, energy, tire pressure and session logs stay on the head unit.

| Data | Leaves the device? | Shared? | User can delete? |
|---|---|---|---|
| Vehicle telemetry | No | No | Delete a session, or clear app data |
| Candump session logs | No | No | Same |
| Accounts, advertising IDs, crash SDKs | Not collected | — | — |

There is no account, so there is no account-deletion flow. Location is not read; speed comes from the Vehicle HAL or the simulator.
