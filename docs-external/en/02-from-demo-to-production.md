# 02 · From Demo to Production

> Demo 1.13.64 (124) · [Index](README.md) · [中文](../zh-CN/02-from-demo-to-production.md)

The Demo explains call sequencing but must not be shipped as-is. This page lists what to reuse and what to replace.

## 1. What can be reused

| Item | Description |
| --- | --- |
| `RingManager` wrapper pattern | Single instance holding the SDK, callbacks dispatched to the main thread, per-packet `status` check |
| Connection flow | Standard scan → select device → connect → disconnect → rebuild instance |
| Permission requests | Timing and guidance for requesting Bluetooth/location in a foreground Activity |
| Command bytes & parsing | Help docs and log console reveal the command and response behind every button |
| Log integration | How to wire `setLogSink` structured logs for troubleshooting |

## 2. What must be replaced

| Item | Demo behaviour | Production requirement |
| --- | --- | --- |
| Credentials | No built-in demo credentials; entered by the user | `accessKey`/`accessSecret` stay in the channel backend; App holds only the user Token (memory + system-secure storage) |
| Login | User enters account/password to exchange a Token | Use your own login session to issue the user Token; never hard-code credentials |
| UI | Button-based test panel | Business-flow pages; hide factory commands and debug entries |
| Config | Example values in `config/ring-config.json` | Fill in real firmware UUIDs; confirm `historyLayout` / `historyLengthMode` switches |
| Multi-ring identity | Demo supports switching for debugging | Fix device ownership per business needs |
| Help / log window | Everything open | Close the debug log window in production or gate it; logs must not contain plaintext phone numbers / tokens / keys |

## 3. Key implementation constraints

1. **Token persistence**: use a `CloudSession`-style class to persist the Token and its expiry; bind/unbind/upload/OTA queries all read from the snapshot. Logout clears only the local Token and expiry — **cloud device binding remains unchanged**.
2. **Cloud calls block**: all cloud HTTP methods are blocking — run them on a worker thread, never the main thread.
3. **Unified timeout handling**: timeout/protocol errors go through "disconnect → reconnect → resend"; the command queue does not auto-resume.
4. **Promise ≠ success**: check every `RingPacket.status`; `failure` / `notWorn` are not success.
5. **Three unbind operations**: device `unbind` command, cloud `unbindDevice()`, system pairing `removePairing()` are not interchangeable.
6. **Stream exclusion**: green light, glucose, red/infrared light and OSA share the notification channel and cannot run concurrently; reconnect after stopping red/infrared light.

## 4. Suggested engineering boundaries

```
Your App
├── Business layer   login session, user identity, business-flow pages
├── Adapter layer    RingManager (single instance + main-thread callbacks + status check)
├── SDK              v19-ring-sdk-0.5.2.aar (do not modify source)
└── Backend          server-sdk (channel credentials + nine queries)
```

**Principle**: pages never call BLE or HTTP directly — go through the SDK adapter layer; platform differences stay in the adapter, no scattered `if (platform)` in business logic.

## 5. Pre-release red-line checks

| Item | Check |
| --- | --- |
| Privacy compliance | Privacy policy link reachable; first-launch consent dialog, no collection or SDK init before consent |
| Permission rationale | Purpose text for each permission; request on use, guidance on denial; no excess permissions |
| Transport security | HTTPS everywhere; Android network security config correct |
| Data redaction | Logs and analytics free of plaintext phone numbers, tokens, keys; test config stripped from production |
| Credential security | Channel keys not in APK; tokens in Keystore/secure storage, never plaintext on disk |

> Affected platforms: Android only. For other platforms see the companion SDK repository at `docs-external/en/07-platform-integration.md` (cross-repository document, not linked from this repo).
