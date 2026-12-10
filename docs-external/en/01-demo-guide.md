# 01 · Demo User Guide

> Demo 1.13.64 (124) · [Index](README.md) · [中文](../zh-CN/01-demo-guide.md)

## 1. What it is

An Android reference App demonstrating SDK 0.5.2 integration. Each SDK capability is exposed as a clickable button, with command bytes, packets and call logs displayed live — useful for understanding call sequencing and troubleshooting.

**It is not a production App**: credentials, UI and permission orchestration must be rewritten for your product — see [02 From Demo to Production](02-from-demo-to-production.md).

## 2. How to run

1. Open the project in Android Studio (Gradle project `MATEYOU-Android-SDK-Demo`).
2. Confirm `app/libs/v19-ring-sdk-0.5.2.aar` exists and `app/build.gradle.kts` references it via `implementation(files(...))`.
3. Enable USB debugging and Bluetooth on the phone, connect it.
4. Run the App and grant Bluetooth/location permissions (Android 12+ scan/connect; Android 6–11 location permission with services on).
5. On the home page, tap "Scan / Connect Ring" and select the target ring.

## 3. Home status bar

After connecting, the top shows: `Ring firmware: 01.08.06 · SDK 0.5.2 · Demo 1.13.64 (124)`.

- Firmware comes from `AA 64 00` (may return all zeros on real devices); the SDK falls back to GATT DIS `0x2A26` for the version string.
- Tap the status bar to view version details.

## 4. Feature modules

| Module | Content |
| --- | --- |
| 01 Session | Scan/connect, disconnect, rebuild SDK instance, Bluetooth switch |
| Device ID | Firmware version, device info, serial number |
| Realtime measurement | Heart rate, SpO2, temperature, HRV, respiration rate, etc. |
| History | Six history types read & upload |
| OSA | Continuous monitoring toggle and realtime samples |
| 06 Data Stream | Realtime stream, green light, red/infrared light, live chart |
| Cloud | Authorization, bind/unbind, data upload, channel query |
| Version | SDK/Demo version, help docs, refresh firmware |

## 5. Red/infrared light stream (new in 0.5.0)

In the "06 Data Stream" module:

1. Confirm firmware ≥ 01.08.06 (shown in the status bar).
2. Tap "Start red/infrared light stream" (`AA DA 00`); the data panel shows cumulative sample count, current packet count and raw u32 values live.
3. Tap "Stop red/infrared light stream" (`AA D7 00`); after the write completes, GATT disconnects by design.
4. After disconnect, rescan and reconnect before other measurements.

**Note**: starting the stream can collide with the 15-second battery poll (`AA 0D 00`), causing the SDK to return `NOT_READY_OR_BUSY`. Wait and retry — see [03 Device Verification Environment](03-device-verification.md) known boundaries.

## 6. Log console & help

- The log button at top-right opens an in-app terminal showing the full sequence of each SDK call (command hex, response, error code).
- Help contains 83 button descriptions, synced with SDK 0.5.2, including `AA DA 00` / `AA D7 00` entries.
- Chinese/English switch: the Demo sends the `My-Language` header (`zh` / `en` otherwise).

## 7. Reading the data panel

| Display | Meaning |
| --- | --- |
| `status` | `RingPacket.status`; `failure` / `notWorn` are not success |
| `raw` | Raw byte array (hex) |
| `values` | Parsed named fields (e.g. `percent`) |
| `samples` | Raw stream samples (green light / red-infrared); red light uses little-endian u32 per 4 bytes |
| Cumulative / Current | Total samples since stream start / samples in the current notification packet |
