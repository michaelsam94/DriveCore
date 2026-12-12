# Permissions

Protection levels below are the expected baseline. They have **not** been verified with `adb shell pm list permissions` because no Automotive system image is installed on this machine. Re-run that command on the target image and replace this note with the image's output.

| Permission | Expected level | Flavor |
|---|---|---|
| `android.car.permission.CAR_SPEED` | dangerous | standard |
| `android.car.permission.CAR_ENERGY` | dangerous | standard |
| `android.car.permission.CAR_POWERTRAIN` | normal | standard |
| `android.car.permission.CAR_INFO` | normal | standard |
| `android.car.permission.READ_CAR_DISPLAY_UNITS` | normal | standard |
| `android.car.permission.CAR_EXTERIOR_ENVIRONMENT` | normal | standard |
| `android.permission.POST_NOTIFICATIONS` | dangerous (API 33) | standard |
| `android.permission.FOREGROUND_SERVICE` | normal | standard |
| `android.permission.FOREGROUND_SERVICE_SPECIAL_USE` | normal | standard |
| `android.car.permission.CAR_TIRES` | signature\|privileged | privileged only |
| `android.car.permission.CAR_ENGINE_DETAILED` | signature\|privileged | privileged only |
| `android.car.permission.CONTROL_CAR_CLIMATE` | signature\|privileged | privileged only |

Not requested: `INTERNET`, location, camera, microphone, contacts, storage, Bluetooth, `QUERY_ALL_PACKAGES`.

Runtime prompts for speed, energy and notifications are defined as domain `AppPermission` values and are deferred while distraction optimization is active. The standard build falls back to simulated speed, energy and tires when those reads are unavailable.
