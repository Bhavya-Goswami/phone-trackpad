# PhoneTrackpad — Development Master Plan

**Vision:** Phone as native Bluetooth HID trackpad / mouse / keyboard. Host sees a real peripheral. Magic Trackpad feel. No companion app when HID Device Mode works.

**Principles:** Native HID · Zero post-pair config · Low latency · Minimal premium UI · Smooth motion · Battery efficient · No ads · Offline

---

## Architecture

```
UI → Gesture Engine → Input Processing → Bluetooth HID Service → Android Bluetooth
```

| Layer | Responsibility |
|-------|----------------|
| UI | Compose screens, settings, haptics triggers |
| Gesture Engine | Multi-touch, gestures, palm rejection |
| Input Processing | Curves, smoothing, prediction, report packing |
| BT HID Service | Pair, connect, reconnect, HID register, reports |
| Android BT | `BluetoothHidDevice` + classic BR/EDR |

---

## Phases

### Phase 1 — Research ✅
Deliverable: `docs/COMPATIBILITY_REPORT.md`

### Phase 2 — Bluetooth Engine
Standalone foreground service:
- Discovery, pairing, reconnection
- HID registration + report descriptors
- Connection monitor, timeouts, recovery
- Multi-device memory, secure pairing
- Doze-friendly wake path

### Phase 3 — HID Profiles
| Profile | Reports |
|---------|---------|
| Mouse | Move, L/R/M click, v-scroll, h-scroll |
| Keyboard | Full keys, media, brightness, volume, shortcuts |
| Consumer | Play/pause, skip, prev, vol, mute |
| Future | Gamepad |

### Phase 4 — Trackpad Engine
- High-rate touch sampling, smoothing, accel curve
- Precision mode, momentum, velocity prediction
- Palm / accidental-touch rejection
- Gestures: 1f cursor/tap/dbl/long→RMB · 2f scroll · 3–4f configurable · pinch/rotate optional
- Sensitivity, natural scroll, pixel-perfect, high poll

### Phase 5 — Haptics
Distinct patterns: click, RMB, pair, disconnect, scroll, gesture, error

### Phase 6 — UI (Material 3 + Pixel + HIG cues)
Dark-first · minimal · rounded · animation-rich

Screens: Home · Trackpad · Keyboard · Settings · About

### Phase 7 — Smart Features
Auto-reconnect · nearby remembered · favorites · nicknames · RSSI/quality · battery

### Phase 8 — Advanced
Clipboard · phone battery over HID · macros · presentation / laser / desktop / draw / game modes

---

## Suggested Module Layout

```
app/
  ui/           # Compose: home, trackpad, keyboard, settings, about
  gesture/      # Touch pipeline, gestures, palm rejection
  input/        # Accel, smoothing, prediction, HID report builders
  bluetooth/    # HidService, connection, device store
  haptics/      # Vibration patterns
  data/         # Prefs, remembered devices
```

## Stack (recommended)
- Kotlin · Jetpack Compose · Material 3
- Min SDK 28 (HID Device API 28+), Target 35
- Foreground Service + Notification for active HID session
- DataStore for settings/devices
- Coroutines / Flow for connection state

## Build Order (MVP → Premium)
1. Empty app + permissions + BT HID probe
2. Register mouse descriptor → raw move/click
3. Trackpad surface → basic move/tap
4. Scroll + RMB long-press
5. Keyboard profile + simple IME-like UI
6. Reconnect + multi-device
7. Curves, haptics, polish UI
8. Advanced modes

## Non-goals (v1)
- iOS host companion
- Cloud sync
- Ads / analytics SDKs that phone home
- Root / custom ROM requirements
