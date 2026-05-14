# Development Notes

## Project Layout

- `app/src/main/java/com/willb/batteryhealth/MainActivity.kt`
  - activity entry point
- `app/src/main/java/com/willb/batteryhealth/data/BatteryRepository.kt`
  - merges Android battery values and Shizuku results
- `app/src/main/java/com/willb/batteryhealth/data/SamsungBatteryParser.kt`
  - parses Samsung fields from `dumpsys battery`
- `app/src/main/java/com/willb/batteryhealth/shizuku/ShizukuManager.kt`
  - binder lifecycle, permission flow, user-service binding, timeout handling
- `app/src/main/java/com/willb/batteryhealth/shizuku/PrivilegedBatteryUserService.kt`
  - Shizuku user service that runs privileged battery reads
- `app/src/main/java/com/willb/batteryhealth/ui/BatteryHealthApp.kt`
  - Compose UI and TalkBack-focused semantics
- `app/src/test/java/com/willb/batteryhealth/data/SamsungBatteryParserTest.kt`
  - parser tests

## How The Battery Read Works

### 1. Normal Android read

The app first reads `Intent.ACTION_BATTERY_CHANGED` and `BatteryManager` values in the normal app process.

Used for:

- battery level
- status
- health state
- temperature
- voltage
- charge counter
- Android cycle count when available

### 2. Privileged Samsung read through Shizuku

If Shizuku is available and permission is granted, the app binds a Shizuku user service and runs:

```text
/system/bin/dumpsys battery
```

It also probes a few sysfs paths as secondary diagnostics:

- `/sys/class/power_supply/battery/cycle_count`
- `/sys/class/power_supply/battery/battery_cycle`
- `/sys/class/power_supply/battery/fg_asoc`
- `/sys/class/power_supply/battery/charge_full`
- `/sys/class/power_supply/battery/charge_full_design`

The primary Samsung source is still `dumpsys battery`.

## Samsung Field Mapping

- `mSavedBatteryAsoc`
  - shown as Samsung battery health percent
- `mSavedBatteryUsage`
  - stored raw
  - also converted to `raw / 100.0` as estimated cycles
- `mSavedBatteryBsoh`
  - shown as battery BSOH
- `battery FirstUseDate`
  - formatted to `YYYY-MM-DD`

## Cycle Count Logic

- If Android exposes a non-zero cycle count, that is the primary cycle count
- Otherwise the app falls back to Samsung `mSavedBatteryUsage / 100.0`
- The fallback is labeled `Estimated cycles`
- The raw `mSavedBatteryUsage` value is also shown so the conversion is transparent

## Important Shizuku Note

The privileged worker is a Shizuku user service, not a normal Android `Service`.

Important implementation detail:

- the user-service class must itself extend the generated AIDL stub
- it must not be implemented as a standard manifest-bound `Service`

The initial freeze bug came from using the wrong service shape. The fix was:

- `PrivilegedBatteryUserService` extends `IPrivilegedBatteryService.Stub()` directly
- `ShizukuManager` adds a bind timeout

## Accessibility Notes

The current Compose semantics strategy is:

- keep section titles as headings
- use short row-level semantics for value rows
- clear large container text semantics where needed
- give top summary tiles their own short spoken labels
- keep source information in the same spoken unit as the value

Examples:

- `Health, 96 percent. Source, Samsung dumpsys.`
- `Estimated cycles, 415. Source, Samsung dumpsys.`
- `Battery level, 92 percent. Source, Android API.`

## Build And Test

Debug build:

```powershell
.\gradlew.bat assembleDebug
```

Release build:

```powershell
.\gradlew.bat assembleRelease
```

Parser tests:

```powershell
.\gradlew.bat testDebugUnitTest
```

## Release And Signing

- The current release build is signed with the local debug signing config for easy local install and testing
- Replace this with a real release keystore before wide distribution
- Do not commit `local.properties`, keystores, or local signing secrets

## Install Over ADB

```powershell
adb install -r .\app\build\outputs\apk\release\app-release.apk
```

Launch:

```powershell
adb shell monkey -p com.willb.batteryhealth -c android.intent.category.LAUNCHER 1
```

## Close Behavior

- The app does not schedule background work
- The Shizuku battery worker is started on demand when the app refreshes
- On app stop, the app asks Shizuku to destroy and unbind the privileged worker
- Verified behavior:
  - while open, the app process and one `com.willb.batteryhealth:battery` worker process can exist
  - after a full app stop, no `batteryhealth` processes remain

Important note:

- going Home only backgrounds the app and is not the same as a full close
- the verified shutdown check was done with a full app stop

## Known Constraints

- Samsung vendor fields are not part of stable Android public API
- `mSavedBatteryUsage / 100` is treated here as a practical estimate, not a guaranteed Samsung contract
- sysfs paths vary by device and should be treated as secondary diagnostics
- Shizuku must be started again after reboot on non-root setups unless the device/setup supports automatic restart
