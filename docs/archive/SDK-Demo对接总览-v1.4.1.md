# MATEYOU · SDK 与 Demo 对接总览

> ⚠️ **历史归档文档（SDK 0.2.9 / Demo 1.4.1）**。正式生产版请查阅 [SDK-Demo对接总览-v1.10.14.md](SDK-Demo对接总览-v1.10.14.md)（SDK 0.3.12 / Demo 1.10.14）。本文仅作版本追溯保留。

| 项 | 值 |
|---|---|
| **文档版本** | v1.4.1（2026-11-24） |
| **适用 SDK 版本** | v19-ring-sdk **0.2.9**（Android AAR） |
| **适用 Demo 版本** | v19-ring-demo **1.4.1**（versionCode 13） |
| **适用平台** | 原生 Android（Kotlin / Java），minSdk 29 / targetSdk 36 |
| **文档性质** | 一份文档看懂「SDK 交付了什么 → Demo 怎么接 → 怎么验证」 |

> 本文是**入口总览**，按版本号归档；细节以SDK仓库 `MATEYOU-SDK/docs/` 与 Demo `docs/` 下的专项文档为准。所有版本号取自唯一真相源：SDK 取 `MATEYOU-SDK/package.json`，Demo 取 `MATEYOU-Android-SDK-Demo/version.json`。版本随代码变更必须递增。

---

## 1. 版本对应关系（先看这张表）

| 组件 | 版本 | 交付物 / 真相源 |
|---|---|---|
| SDK（仓库 + 插件 + 多端门面） | 0.2.9 | `MATEYOU-SDK/package.json`、`CHANGELOG.md` |
| Android AAR | 0.2.9 | `v19-ring-sdk-0.2.9.aar`（SHA256 `edfb497c…9a0ebbad29b1ef`），已纳入 Demo `app/libs/` |
| Demo App | 1.4.1 (13) | `MATEYOU-Android-SDK-Demo/version.json`，APK 文件名 `v19-ring-demo-1.4.1.apk` |
| 帮助文档 | 随 SDK 0.2.9 同步生成 | `assets/help/ring_help.json`（54 条），`docs/SDK开发帮助文档.md` |

**历史版本链**（完整记录见 `docs/DEMO_CHANGELOG.md` 与 `MATEYOU-SDK/CHANGELOG.md`）：

```
SDK  0.2.6 ── 0.2.7(DIS直读/连接优先级) ── 0.2.8(纯UTS自动重连) ── 0.2.9(稳定性修复)
Demo 1.1.x ── 1.2.0 ── 1.2.1(测量不断连) ── 1.2.2(真机三修) ── 1.2.3(安全区)
     ── 1.3.0/1.3.1(稳定性+自动重连) ── 1.4.0/1.4.1(会话控制首页化+扫描智能连接+冷启动直连修复)
```

---

## 2. SDK 交付了什么（0.2.9）

### 2.1 三层架构

```
UTS 门面（真相源）──build:sources──> 多端插件（Android/iOS/Harmony/JS）
        │
        └── native/android（独立构建 AAR）──> v19-ring-sdk-0.2.9.aar ──> 原生 App / 本 Demo
```

- **UTS 是真相源**：协议、命令、会话逻辑先在 `uni_modules/v19-ring-sdk/utssdk/` 维护，再生成多端代码。
- **Android AAR 独立构建**：`native/android` 用 Gradle 单独出 AAR，供原生 App 直接 `implementation(files(...))`。
- **契约守护**：`npm run check:contract` 校验四端 SDK 与 v19app 集成副本一致。

### 2.2 核心能力

| 类别 | 能力 | 代表 API / 命令 |
|---|---|---|
| 扫描连接 | 软件过滤扫描、MAC 直连、CCCD 订阅、连接优先级、断连自愈重试 | `scan()` / `connect(id)` / `setConnectionPriority(level)` |
| 版本信息 | GATT DIS 标准版本直读 + 私有版本命令 | `getDeviceInfoStrings()`（0x2A26/27/28）、`getVersion()`（`AA 73 00`） |
| 单次测量 | 心率、血氧、呼吸率、HRV、加速度、触摸、体温、快检 | `getHeartRate()` 等，进度包 + 最终结果 |
| 历史数据 | 心率/血氧/温度/OSA 历史，多包收齐 | `getHistoryCounts()`、`queryHistory()` |
| 连续数据 | 实时流、绿光流、OSA 持续监测（10h 自动关） | `startRealtime()`、`startOsaRealtime()` / `stopOsaRealtime()` |
| 设备动作 | 飞行模式、解绑、恢复出厂 | 危险命令，测试谨慎 |
| 云端（UTS/JS 层） | 设备绑定、固件路径、数据上传 | `RingCloud`（原生 AAR 不含，仅 uni-app 插件） |

### 2.3 0.2.9 关键修复（稳定性）

1. **呼吸率 0x5C 纳入长超时**：与其他数十秒测量同用 75s 超时，修复「测完必断连」。
2. **会话软复位**：命令超时 / 偶发脏帧只失效在途任务、**保持 GATT 连接**（`softFail()`）；真正传输错误才物理断连。
3. **扫描兜底**：目标 ServiceUUID 未广播时，用设备名前缀（V19/Ring/V19_HRV）与 ServiceData UUID 命中，缓解「戒指在旁边却扫不到」。
4. **UTS 同步**：driver 以 `SOFT:` 前缀区分会话级错误，不触发物理断连。

> 已知边界：`AA 73 00` 真机不回包；`AA 85 01` 单独发送固件不回 ACK（仅在 OSA 组合 `AA EE 00` 后才确认）——两者均由软复位兜底，不再导致断连。`fwRevStr` 来自云端设备列表，不是 BLE 命令返回值。

---

## 3. Demo 怎么接（1.4.0）

### 3.1 依赖与工程

| 项 | 值 |
|---|---|
| 工程 | 原生 Android，`app/libs/v19-ring-sdk-0.2.9.aar` 直接引入 |
| 配置 | `app/src/main/assets/ring-config.json`（BLE UUID 与超时配置，须与真实戒指一致） |
| 构建 | AGP 9.2.1 / Gradle 9.4.1 / JDK 21，minSdk 29 / targetSdk 36 |
| 权限 | Android 12+ `BLUETOOTH_SCAN/CONNECT`；Android 11- 定位权限 + 定位开关 |
| 日志 | 独立终端窗口（页眉终端图标打开），按命令类型语义着色 |

### 3.2 页面结构（1.4.0 变化）

- **首页**：状态卡（连接 / 电量 / 版本摘要）+ **常驻会话控制区**（申请权限 / Open / 扫描 30s / 停止 / 断开 / 重建 / 连接优先级 + 设备列表）+ 8 个模块卡片 + 顶部页眉（语言 / 日志图标 + 动态光影）。
- **二级页**：右上角 `←` 返回，或**手指右→左滑动返回首页**；首页不监听滑动，防止误滑退出。
- **数据面板**：单次数据显示字段详情 + 原始帧；连续数据显示自绘 HR/SpO₂ 双曲线；固定展示 SDK 调用路径 / 命令字节。

### 3.3 扫描连接策略（1.4.0 核心）

```
扫描 30s 结束 → 按设备数量决策：
  0 台  → 排查指引弹窗（充电盒/未佩戴/广播弱 + 直连上次设备）
  1 台  → 自动连接
  ≥2 台 → 含最近连接过的 MAC 则自动连接该台；全为新设备则列表手选

手动点设备按钮 → 若已连接其他设备，先断开旧的再连接目标（设备切换）
历史 MAC 持久化 → SharedPreferences(v19_ring_devices) 保存 last_mac/known_devices
```

### 3.4 关键调用链

```
权限 → RingManager.open() → RingSdk.open()
扫描 → doScan() → RingManager.scan() → SDK onDevice 回调 → front page 设备按钮
连接 → connectScannedDevice(id) → 断开旧设备 → RingManager.connect() → ready 回调
      → readBatteryAfterConnect() + readVersionInfoAfterConnect()（自动读电量/版本）
测量 → startMeasure() → RingManager.request() → 进度包推进弹窗 → 最终读数显示
      → 完成即止（不再补发 stopMeasurement，避免固件不回 ACK 导致断连）
断连 → handleSdkState(disconnected) → scheduleAutoReconnect()（1s/2s/4s，最多3次）
```

---

## 4. 怎么验证（真机清单）

环境：Android 10+ 真机 + 戒指；确认 `ring-config.json` 三个 UUID 与戒指一致。

| # | 场景 | 预期 | 判据（日志/界面） |
|---|---|---|---|
| 1 | 首页会话控制扫描 | 30s 后按策略连接 | `V19DIAG` 扫描日志 + 自动连接记录 |
| 2 | 单设备扫描 | 自动连接，电量/版本自动读取 | `[扫描] 仅发现 1 台设备，自动连接` |
| 3 | 多设备含历史设备 | 自动连最近用过的 | `[扫描] 自动连接最近使用` |
| 4 | 手动点设备 | 断开旧设备再连新设备 | `[设备切换] 断开当前 … → 连接 …` |
| 5 | 二级页右→左滑动 | 返回首页 | `[手势] 二级页右→左滑动返回首页` |
| 6 | 首页滑动 | 无返回、无退出 | 界面不变 |
| 7 | 单次测量结束 | 连接保持 | 电量轮询持续、无 `COMMAND_TIMEOUT` |
| 8 | 呼吸率测量 | 75s 长超时，不误断连 | 无 10s 超时断连 |
| 9 | 断连恢复 | 自动重连 | `[自动重连] 1/3 …` → ready |
| 10 | DIS 版本直读 | 固件/硬件/软件修订字符串 | 版本弹窗 DIS 段落 |
| 11 | 扫描零结果 | 排查指引 + 直连按钮 | 弹窗显示 |
| 12 | 中英文切换 | 全局文案同步，BLE 不断开 | 语言图标点击 |

直连快捷键（戒指不广播时）：冷启动 `am start -n com.longvon.android_sdk_demo/.MainActivity --es connect_mac <MAC>`（须先 force-stop 才触发 onCreate）。

---

## 5. 文档索引（按主题查找）

| 想了解 | SDK 侧（`MATEYOU-SDK/docs/`） | Demo 侧（`MATEYOU-Android-SDK-Demo/docs/`） |
|---|---|---|
| 总览与版本 | **本文**、`CHANGELOG.md` | **本文**、[DEMO_CHANGELOG.md](../DEMO_CHANGELOG.md) |
| AAR 接入细节 | `Android-AAR对接文档.md`（以 0.2.9 为准） | README.md 第一节 |
| 全量 API | `SDK_API对外接口文档.md`、`SDK功能清单.md` | `SDK开发帮助文档.md`（54 条按钮） |
| 打包发布 | `Android-SDK打包与第三方集成指南.md`、`多端SDK打包与发布.md` | README.md 第三/七节 |
| 协议细节 | `PROTOCOL-NOTES.md`、`V08-固件协议.xlsx` | 帮助文档命令字节 |
| 异常码 | `异常码.docx`（243–255，249=测量中） | 帮助文档 + 测量失败弹窗 |
| 云端对接 | `CLOUD-INTEGRATION.md` | README.md 第七节（Demo 不含云端） |
| 联调验证 | `真机联调执行清单.md`、`VALIDATION.md` | 本文第 4 节 |

> 版本一致性规则：改 SDK 命令/字段 → 升 SDK 版本并同步四端 → 运行 `node scripts/sync-help-docs.cjs` → 升 Demo 版本 → 重新打包。每一步的版本号都必须标注，禁止「改了代码不升版本」。

---

## 6. 变更记录（本文档）

| 文档版本 | 日期 | 对应 SDK / Demo | 变更 |
|---|---|---|---|
| v1.4.0 | 2026-11-24 | 0.2.9 / 1.4.0 | 首版：整合 SDK 0.2.9 与 Demo 1.4.0 的对接、验证与文档索引；标注会话控制首页化、滑动返回、扫描智能连接 |
| v1.4.1 | 2026-11-24 | 0.2.9 / 1.4.1 | 真机验证修复：扫描零结果弹窗「直连上次设备」冷启动后回退持久化 MAC；文档版本与 Demo 1.4.1 对齐 |
