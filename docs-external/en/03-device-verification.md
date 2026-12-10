# 03 · Device Verification Environment

> Demo 1.13.64 (124) · [Index](README.md) · [中文](../zh-CN/03-device-verification.md)
> Source: SDK 0.5.2 / Demo 1.13.64 device test report (2026-12-10). Only verified facts and known boundaries are listed — no overstated coverage.

## 1. Verification environment

| Item | Value |
| --- | --- |
| Phone | Huawei ALN-AL00, Android 12 |
| Ring | MATEYOU smart ring (device identity redacted), firmware **01.08.06** |
| SDK | 0.5.2 (AAR `v19-ring-sdk-0.5.2.aar`) |
| Demo | 1.13.64 (124) |
| Result | Red/infrared light full chain passed on device; 1 non-blocking race condition found |

## 2. Verified chains

| Item | Status |
| --- | --- |
| SDK 0.5.2 AAR integration & install | ✅ Home shows `SDK 0.5.2 · Demo 1.13.64 (124)` |
| Help documentation | ✅ 83 button descriptions, including `AA DA 00` / `AA D7 00` |
| Six connection stages | ✅ Scan → connect → discover services → CCCD subscribe → ready |
| Firmware read | ✅ `AA 64 00` returns all zeros, correctly falls back to GATT DIS `0x2A26=01.08.06` |
| Firmware gate | ✅ `01.08.06 ≥ 01.08.06` checked before writing, then `AA DA 00` sent |
| Red/infrared light start | ✅ `AA DA 00` continuous raw stream, 6644 cumulative samples, u32 parsing correct |
| Red/infrared light stop | ✅ `AA D7 00` write completed, GATT disconnects by design |
| Reconnect after disconnect | ✅ Six stages fully restored, device/firmware re-identified |

## 3. Known boundaries & pending verification

| Item | Description |
| --- | --- |
| Stream start vs battery poll race | The 15-second battery poll `AA 0D 00` occupies the serial queue; if a start click lands in the in-flight window (~250ms), the SDK returns `NOT_READY_OR_BUSY`. Retry outside the window succeeds; non-blocking, fix recommended on SDK or Demo side |
| `AA 64 00` firmware fields all zeros | Vendor encoding not published, not an SDK defect; Demo falls back to DIS and labels the source |
| Low-firmware rejection branch on device | The available ring is already at 01.08.06, so the rejection branch cannot be reproduced on hardware; 99/99 local unit tests cover the gate logic |
| Cloud auth / nine channel queries | This round focused on BLE red/infrared protocol; no channel credentials injected; earlier report records it as pending |
| Red/infrared channel semantics split | Official protocol gives no channel definition; raw u32 only by design, awaiting firmware protocol supplement |
| iOS / Harmony device verification | Must be done in the respective toolchain environments; no Xcode / DevEco on this Windows host |

## 4. Advice for integrators

1. Verify red/infrared light on a ring with firmware ≥ 01.08.06; do not call the facade method before upgrading.
2. If starting a stream returns `NOT_READY_OR_BUSY`, wait and retry; if your App has periodic commands, avoid triggering them simultaneously with stream start.
3. Channel semantics and sample rate are not defined by the firmware — do not treat raw u32 as a physical quantity and do not invent dual-channel splitting.
4. Always reconnect after stopping a stream; never continue other measurements on the same connection.

## 5. Version mapping

| Combination | Note |
| --- | --- |
| SDK 0.5.2 + Demo 1.13.64 | Current delivery; red/infrared light verified on device |
| SDK 0.4.9 + Demo 1.13.61 | Previous version; source baseline for red/infrared protocol |
| SDK 0.4.8 + Demo 1.13.60 | Stability-fix version; six connection stages / OSA / green light verified on device |

> Full verification records are in the repository-internal document `docs/真机调试-Q6固件回退-0.5.2-2026-12-10.md` (internal maintenance document, not for external distribution).
