# PhoneTrackpad

Android phone → native Bluetooth HID trackpad / mouse / keyboard.  
No companion app on the host when HID Device Mode is supported.

**minSdk 28 · targetSdk 35 · Kotlin · Jetpack Compose · Material 3**

## Build

```bash
export JAVA_HOME=…   # JDK 17+
export ANDROID_HOME=~/Library/Android/sdk
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Install

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Use

1. Pair your laptop/tablet in **system** Bluetooth settings (phone side).
2. Open PhoneTrackpad → grant BT permissions.
3. Select the host under **Paired devices** → Connect.
4. Open **Trackpad** or **Keyboard**.

## Project map

| Path | Role |
|------|------|
| `bluetooth/` | HID service, descriptors, reports, connection |
| `gesture/` | Trackpad engine (move, tap, scroll, long-press) |
| `haptics/` | Vibration patterns |
| `data/` | DataStore settings |
| `ui/` | Compose screens |

## Docs

- `MASTER_PLAN.md` — phases
- `docs/COMPATIBILITY_REPORT.md` — OEM / API notes
- `WORK_LOG.md` — session log
