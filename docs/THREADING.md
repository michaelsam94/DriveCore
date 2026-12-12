# Threading

| Thread | Owner | Rate | Responsibility | Blocking allowed? |
|---|---|---|---|---|
| `dc-sim` (native `std::jthread`) | C++ engine | 1 kHz physics tick, ECUs at their own periods (10–1000 ms) | Vehicle model, ECU frame encoding, virtual bus, gateway decode, signal store write, alert evaluation | **Never** (no locks, no allocation on the hot path, no logging except via a lock-free log ring) |
| `dc-drain` (Kotlin single-thread dispatcher) | `NativeTelemetrySource` | 60 Hz (16 ms) | Drain snapshot/alerts/frames from native into Kotlin, map to domain models, emit to flows | No |
| `dc-car` (`HandlerThread`) | `CarServiceConnection` | event-driven | Receives `Car` lifecycle, property and UX-restriction callbacks. The main looper is never passed to `Car.createCar` | No |
| `Dispatchers.IO` | repositories | — | Room, DataStore, candump file writing | Yes |
| `Dispatchers.Default` | use cases | — | Statistics, session aggregation, CSV parsing | CPU only |
| Main | Compose | vsync | Rendering only | **Never** |

`dc-sim` sleeps with an absolute `CLOCK_MONOTONIC` deadline. On Android that is `clock_nanosleep(..., TIMER_ABSTIME, ...)`. Darwin host builds use a relative `nanosleep` computed from the same absolute deadline, because Darwin has no `clock_nanosleep`. If a tick is more than 250 ms late the deadline is rebased so `nativeStop` can still join inside 100 ms.

Untrusted apps cannot use `SCHED_FIFO`. The sim thread calls `setpriority(PRIO_PROCESS, gettid(), -8)` on Android and checks the return value. An OEM build would instead run this loop on a privileged real-time thread or inside an AIDL HAL service.

The sim thread never calls `AttachCurrentThread`. Kotlin passes a direct `ByteBuffer` and native fills a batch.
