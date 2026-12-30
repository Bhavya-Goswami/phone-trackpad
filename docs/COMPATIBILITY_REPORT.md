# Phase 1 — Compatibility Report

**API surface:** `android.bluetooth.BluetoothHidDevice` (API 28+)  
**Transport:** Classic Bluetooth BR/EDR HID Device Profile (not BLE GATT HID for primary path)  
**Goal:** Host treats phone as standard HID mouse/keyboard — no host app.

---

## 1. Android versions

| Android | API | HID Device |
|---------|-----|------------|
| 8.x | 26–27 | ❌ No public `BluetoothHidDevice` |
| 9 | 28 | ✅ Introduced |
| 10–12 | 29–31 | ✅ Stable; runtime BT perms evolve |
| 12L–13 | 32–33 | ✅ `BLUETOOTH_CONNECT` / `SCAN` required |
| 14–15 | 34–35 | ✅ Same + stricter BG/BT policy |

**Support target:** minSdk **28**, targetSdk **35**  
**Practical floor:** Devices that actually ship HID Device in firmware (see OEM table).

---

## 2. Permissions

### Manifest (core)
```xml
<!-- API 28–30 -->
<uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30"/>
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30"/>
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" android:maxSdkVersion="30"/>

<!-- API 31+ -->
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT"/>
<uses-permission android:name="android.permission.BLUETOOTH_SCAN"
    android:usesPermissionFlags="neverForLocation"/>
<uses-permission android:name="android.permission.BLUETOOTH_ADVERTISE"/>

<!-- Session -->
<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE"/>
<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/> <!-- API 33+ -->
<uses-permission android:name="android.permission.VIBRATE"/>
```

### Runtime
| API | Request |
|-----|---------|
| ≤30 | Location (for discovery) + BT on |
| 31–32 | CONNECT + SCAN (+ ADVERTISE if used) |
| 33+ | Above + POST_NOTIFICATIONS |

**Note:** HID Device registration needs `BluetoothAdapter.getProfileProxy(..., HID_DEVICE)`. User must enable Bluetooth. Some OEMs need “nearby devices” / BT toggle in settings UI.

---

## 3. BLE vs Classic

| | Classic HID | BLE HID (HOGP) |
|--|-------------|----------------|
| Host sees native mouse/keyboard | ✅ Primary path | Possible but weaker Android support as *device* |
| Latency | Excellent for pointer | Good; not primary for this product |
| Android phone as HID device | `BluetoothHidDevice` | Not the main public path |

**Decision:** Classic BR/EDR HID Device only for v1. BLE optional later for niche hosts.

---

## 4. HID report descriptors (summary)

### Mouse (boot + report protocol)
Typical absolute-free relative mouse:
- Buttons: 3 (L/R/M) + optional 2
- X/Y: relative 8 or 16-bit
- Wheel: vertical relative
- Optional: AC Pan (horizontal scroll)

### Keyboard
- Boot keyboard report (modifier + 6 keys) **or** full N-key via report protocol
- Consumer Control collection for media/volume/brightness (Usage Page 0x0C)

### Consumer Control
Usages: Play/Pause, Scan Next/Prev, Mute, Vol+/−, Brightness+/−

**Implementation note:** Register **one composite descriptor** (Mouse + Keyboard + Consumer) so host gets one device with multiple interfaces — matches Magic-like single peripheral.

---

## 5. Manufacturer / device reality

| OEM / device class | HID Device support | Notes |
|--------------------|--------------------|-------|
| Google Pixel | Generally good | Reference devices |
| Samsung (recent flagships) | Mixed → often OK | One UI can restrict background BT |
| Xiaomi / Redmi / POCO | Spotty | MIUI/HyperOS may strip HID profile; need testing matrix |
| Oppo / Realme / OnePlus | Mixed | ColorOS/Oxygen quirks |
| Huawei (no GMS) | Unreliable | BT stack forks |
| Low-cost / Go editions | Often missing | Profile not in BT stack |
| Emulators | ❌ | No real HID Device |

**Unsupported / weak:**
- API < 28
- Devices where `getProfileProxy(HID_DEVICE)` never connects callback
- Some dual-app / work-profile restricted contexts
- Hosts that only accept BLE HOGP (rare for desktops)

**Workarounds:**
1. Probe at first launch: register dummy app → if fail, show “device not supported”
2. Keep screen interactive / FGS to avoid OEM kill
3. Disable battery optimization prompt for reliable reconnect
4. Fallback messaging only — **no fake HID over Wi‑Fi in core path** (would need host app; violates vision)

---

## 6. Host compatibility

| Host | Expectation |
|------|-------------|
| Windows 10/11 | Excellent for composite HID |
| macOS | Good mouse/keyboard; trackpad gestures are **host-side** (we send scroll/clicks only unless absolute/digitizer) |
| Linux | Good with BlueZ |
| Android tablet as host | Depends on tablet BT host stack |
| iPad | Pairs as HID mouse/keyboard when classic HID accepted |
| ChromeOS | Generally good |

**Important:** Multi-touch “trackpad gestures” on macOS/Windows are interpreted by the **host OS**. Phone sends relative motion + buttons + scroll (and optionally digitizer). True system gestures (Mission Control, etc.) need either host support for those reports or mapped shortcuts.

---

## 7. Known API pitfalls

1. `BluetoothHidDevice` requires app registered as HID app with SDP record; unregister on destroy.
2. Only **one** HID Device app typically active per adapter.
3. Connection is to a **paired** host; phone is peripheral, host initiates or accepts depending on role — follow `connect(BluetoothDevice)` patterns carefully.
4. Report IDs must match descriptor; wrong length → silent drop.
5. QoS / interrupt channel congestion if flooding reports — throttle to ~125–250 Hz max practical.
6. Doze + OEM battery: FGS type `connectedDevice` required on modern Android.
7. `BLUETOOTH_SCAN` with `neverForLocation` avoids location if not needed for classic bonded list.

---

## 8. Latency & battery targets

| Metric | Target |
|--------|--------|
| Touch → HID report | < 16 ms on mid-tier |
| Report rate | 60–125 Hz default; 250 Hz “gaming” optional |
| Idle connected | Minimal CPU; no touch sampling when idle |
| Screen | Keep-awake only while trackpad active; dim optional |

---

## 9. Test matrix (minimum)

- Pixel 6+ / Android 14–15  
- Samsung S21+ / One UI 5–6  
- One mid Xiaomi  
- Hosts: Win11 laptop, macOS, Linux BlueZ  
- Negative: emulator, API 27 image (expect fail)

---

## 10. Phase 1 conclusion

| Item | Result |
|------|--------|
| Feasible on stock Android | ✅ Yes, API 28+, OEM-dependent |
| Companion app on host | ❌ Not required when HID works |
| Primary risk | OEM BT stacks omitting HID Device |
| Mitigations | Capability probe, FGS, battery opt-out, clear unsupported UI |
| v1 profiles | Mouse + Keyboard + Consumer composite |

**Gate to Phase 2:** Scaffold app, permission flow, HID probe screen, empty `HidService`.
