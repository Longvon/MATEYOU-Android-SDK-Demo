# MATEYOU · SDK 与 Demo 对接总览（正式生产版）

| 项 | 值 |
|---|---|
| **文档版本** | v1.10.14（2026-11-26） |
| **适用 SDK 版本** | v19-ring-sdk **0.3.12**（Android AAR + UTS 多端插件） |
| **适用 Demo 版本** | v19-ring-demo **1.10.14**（versionCode 56） |
| **适用固件** | 01.08.05（已验证） |
| **适用平台** | 原生 Android（Kotlin），minSdk 29 / targetSdk 36 |
| **文档性质** | 交付客户的一份文档看懂「SDK 交付了什么 → Demo 怎么接 → 怎么验证 → 已知边界」 |

> 本文是**当前正式生产版入口总览**。历史版本文档（如 `SDK-Demo对接总览-v1.4.1.md`）按版本号归档，仅供追溯。所有版本号取自唯一真相源：SDK 取 `MATEYOU-SDK/package.json`，Demo 取 `MATEYOU-Android-SDK-Demo/version.json`。详细专项结论见 [正式版发布验证报告](../正式版发布验证报告.md)。

---

## 1. 版本对应关系

| 组件 | 版本 | 交付物 / 真相源 |
|---|---|---|
| SDK（UTS 真相源 + 多端门面） | 0.3.12 | `MATEYOU-SDK/package.json`、`MATEYOU-SDK/CHANGELOG.md` |
| Android AAR | 0.3.12 | `app/libs/v19-ring-sdk-0.3.12.aar`（Demo 内嵌）；SDK 侧 `.build/releases/` 同名产物 |
| Demo App | 1.10.14 (56) | `MATEYOU-Android-SDK-Demo/version.json`，APK `v19-ring-demo-1.10.14.apk` |
| 帮助文档 | 随 SDK 0.3.12 同步 | `assets/help/ring_help.json`（83 条）、`docs/SDK开发帮助文档.md` |
| 服务端睡眠查询代理 | 随包提供 | `server/sleep-query-server.cjs`（渠道密钥放业务后台，不下发 App） |

**版本链**（完整记录见 `DEMO_CHANGELOG.md` 与 `MATEYOU-SDK/CHANGELOG.md`）：

```
SDK  0.2.9(稳定性) ── 0.3.0(蓝牙四维优化) ── 0.3.1(拒绝帧/DIS) ── 0.3.2(14B历史头)
     ── 0.3.3(历史分页) ── 0.3.4(完整帧头判断) ── 0.3.5(AAR补齐云端解绑/固件路径/系统配对) ── 0.3.6(历史数据读取上传) ── 0.3.7(云端错误提示) ── 0.3.8(历史帧长度字段) ── 0.3.9(自动分批与真机上传验证) ── 0.3.10(新增RRI历史上传) ── 0.3.11(扫描找回与默认自动重连) ── 0.3.12(Android AAR新增OSA实时逐秒回调)
Demo 1.4.1 ── 1.5.x/1.6.x(连接/固件/帮助/UI) ── 1.7.0(睡眠云端)
     ── 1.8.0(OSA模块) ── 1.8.1(OSA四项) ── 1.9.0(四色图表/全屏)
     ── 1.9.1(安全区修复) ── 1.9.2(新测量清旧数据) ── 1.9.3(OSA帮助补全) ── 1.9.4(全量测试UI一致性) ── 1.9.5(读取时间时区显示) ── 1.9.6(设备信息固件同源) ── 1.9.7(隐藏原始固件段) ── 1.9.8(首页串码与MAC同页) ── 1.9.9(串码来源纠正为广播名) ── 1.9.10(真机修复直连串码) ── 1.10.x(补齐SDK未暴露能力/云端设备管理) ── 1.10.3(云端绑定字段手填) ── 1.10.4(账号密码登录+本地RSA)      ── 1.10.5(演示账号密码预填直接提交) ── 1.10.6(统一Token会话+退出登录) ── 1.10.7(SDK历史数据读取上传) ── 1.10.8(云端错误提示) ── 1.10.9(历史帧长度字段) ── 1.10.10(自动分批与真机上传验证) ── 1.10.11(移除演示凭据并全面测试) ── 1.10.12(新增心率RRI上传) ── 1.10.13(SDK 0.3.11扫描回连优化) ── 1.10.14(SDK 0.3.12 OSA实时逐秒回调)
```

---

## 2. SDK 交付了什么（0.3.12）

### 2.1 三层架构

```
UTS 门面（真相源：utssdk/{interface,protocol,session,driver,cloud}）
   ├─ build:sources ──> 多端插件（Android / iOS / Harmony / JS）
   └─ native/android ──> v19-ring-sdk-0.3.12.aar ──> 原生 App / 本 Demo
契约守护：npm run check:contract（四端导出/方法/命令一致 + v19app 插件一致）
```

- **UTS 是真相源**：协议、命令、会话逻辑先在 `uni_modules/v19-ring-sdk/utssdk/` 维护，再生成多端代码。
- **Android AAR 独立构建**：`native/android` 单独出 AAR，供原生 App `implementation(files(...))` 引入。
- **契约守护**：`npm run check:contract` 校验四端 SDK 与 v19app 集成副本一致，防止插件漂移。

### 2.2 核心能力

| 类别 | 能力 | 代表 API / 命令 |
|---|---|---|
| 扫描连接 | 软件过滤扫描、历史 MAC 直连、CCCD 订阅、连接优先级、断连自愈 | `scan()` / `connect(id)` / `setConnectionPriority(level)` |
| 稳定传输 | 分阶段超时、写看门狗、会话软复位保连接、分页续取 | `RingConfig`（8000ms / 1 次） |
| 版本信息 | GATT DIS 标准版本直读 + 私有 `AA 64 00` 固件版本 | `getDeviceInfoStrings()`、`getFirmwareVersion()` |
| 单次测量 | 心率、血氧、呼吸率、HRV、加速度、触摸、体温、快检 | `getHeartRate()` 等，进度包 + 最终结果 |
| 历史数据 | 心率/血氧/温度/OSA/睡眠历史 + 0.3.10 RRI 原始历史，多包收齐、乱序去重 | `getHistoryCounts()`、`queryHistory()`、`getRriHistory()` |
| 连续数据 | 实时流、绿光流、OSA 持续监测（10h 自动关） | `startRealtime()`、`startOsaRealtime()` / `stopOsaRealtime()` |
| 睡眠 | 睡眠原始基础数据读取，供 App 上传云端 | `sleepBaseFromContinuousHistory()` |
| OSA | 独立进入/退出、模式历史、实时四字段（HR/SpO₂/运动量/PI） | `enterOsahs()` / `exitOsahs()`、`getModeHistory()` |
| 云端（UTS/JS + Android AAR） | 设备绑定、固件路径、六类健康数据上传（含 RRI `type=5`）、Android 历史读取→上传编排 | `RingCloud` / `RingHistoryUploader`（睡眠查询仍在业务后台） |

### 2.3 0.3.x 关键稳定性修复

1. **扫描连接优化（0.3.0）**：历史 MAC 直连优先、直连失败回退 12s 扫描、首台设备 2s 提前收尾；连接默认 `8000ms / 1 次`，最坏耗时 36s→16s；GATT/发现/订阅分阶段超时（60/20/20 各计各的）；写看门狗不再自行物理断连，改由会话软复位处理。
2. **拒绝帧识别（0.3.1）**：`AA <cmd> FE` 解析为 `rejected/failure/errorCode=0xFE`，不再误判协议错误导致软复位；DIS `firmwareRevision` 作为私有固件命令兜底。
3. **14 字节历史头兼容（0.3.2）**：固件 01.08.05 睡眠历史帧为 `#6 数据长度 + 14 字节头`（214B），兼容旧的 `+6` 布局。
4. **历史分页续取（0.3.3）**：真机一次历史读取只回一包时 SDK 自动重发同一命令，每页重置超时，上限 `count+3` 防死循环。
5. **完整帧头判断（0.3.4）**：历史布局自动判断改为校验完整 `AA 61 / AA EB` 帧头，修复数据段含 `AA` 导致的误切分与 `PROTOCOL_ERROR`。
6. **AAR 能力补齐（0.3.5）**：Android AAR 补齐 `RingCloud.unbindDevice()` / `getFirmwareDownloadPath()` 与 `RingSdk.removePairing()`；OTA 仅查升级包地址，DFU 烧录不在 SDK 内。
7. **历史读取上传（0.3.6 起，0.3.10 新增 RRI）**：Android AAR 提供 `RingHistoryUploader`，支持睡眠基础/血氧/体温/运动/OSA 五类历史按官方接口上传；0.3.8 修正长度字段为 `b[5]`，0.3.9 超过 500 条自动分批，五类真机共 1915 条 `code=200`；0.3.10 新增第六类心率 RRI（`0x8A → baseDataRecord type=5`，每样本单值），首轮 1479 条、1.10.12 正式包复验 1543 条均 `code=200`。UTS/iOS/Harmony 已同步 `0x8A` 命令与解析，编排类仍为 Android AAR 专有。
8. **扫描与回连（0.3.11，四端共用核心）**：扫描前先通过 `scanRecoveryEnabled` / `recoverConnectedNative` 找回系统已连接但停播的戒指；iOS 用 `retrieveConnectedPeripherals`（GATT 服务 UUID `8653000A-...` + 广播 UUID `8ec9000a-...`），无硬件过滤 + 软件过滤兜底，已连接外设跳过重复 `central.connect`。共享门面 `autoReconnect` 默认改为 true，原生 Swift Package 同步有界指数退避；主动 `disconnect()`/`dispose()`、命令超时与协议错误仍不重连。Android/Harmony 平台适配器无等价系统枚举时幂等成功，Android 原有 MAC 直连与软件过滤保持不变。
9. **OSA 实时逐秒回调（0.3.12，仅 Android AAR）**：新增 `sdk.onOsaRealtimeData` 与 `RingOsaRealtimeSample`。开启 OSA 持续监测 / 实时流后，SDK 收到 0x85 有效数据帧按本机接收时刻约每 1 秒回调一条结构化样本（bpm/spo2/motion/PI + 时间戳），App 无需自行在 `onPacket` 里节流解析。首帧立即、不足 1 秒丢弃、断连重置、dispose 释放；与 `onPacket`、`getRealtimeSnapshot()`、`startOsaRealtime()` 完全并行，不改变任何既有逻辑。本版 iOS/Harmony/UTS 无行为变更，仅版本号同步。

> 已知固件边界：`AA 73 00` 真机不回包；`AA 85 01` 单独发送不回 ACK（仅在 OSA 组合 `AA EE 00` 后确认）；`getCurrentMode`（`AA EC 00`）在固件 01.08.05 返回 4 字节 `AA EC 01 00`，SDK 按 3 字节解析会报 `INVALID_PACKET_LENGTH`——以上均由软复位/帮助说明兜底，不影响主流程。`fwRevStr` 来自云端设备列表，不是 BLE 命令返回值。

---

## 3. Demo 怎么接（1.10.14）

### 3.1 依赖与工程

| 项 | 值 |
|---|---|
| 工程 | 原生 Android，`app/libs/v19-ring-sdk-0.3.12.aar` 直接引入 |
| 配置 | `app/src/main/assets/ring-config.json`（BLE UUID 与超时配置，须与真实戒指一致） |
| 构建 | AGP 9.2.1 / Gradle 9.4.1 / JDK 21，minSdk 29 / targetSdk 36 |
| 权限 | Android 12+ `BLUETOOTH_SCAN/CONNECT`；Android 11- 定位权限 + 定位开关 |
| 版本真相源 | 根目录 `version.json`；`build.gradle.kts` 构建期读取，不硬编码 |
| 日志 | 独立终端窗口（页眉终端图标打开），按命令类型语义着色 |

### 3.2 页面结构

- **首页**：状态卡（连接 / 电量 / 固件·SDK·Demo 版本摘要）+ **常驻会话控制区**（权限 / Open / 扫描 30s / 停止 / 断开 / 重建 / 连接优先级 + 设备列表）+ 10 个模块卡片（02–11 连续编号）+ 顶部页眉（语言 / 日志图标 + 动态光影）。
- **模块导航**：设备信息与版本、实时测量、数据流、OSA监测、睡眠监测、设备动作、云端设备管理、高级命令、诊断工具、版本管理。其中「活动与历史」「测量模式」按需求在首页导航隐藏。
- **二级页**：右上角 `←` 返回，或手指右→左滑动返回首页；首页不监听滑动，防止误滑退出。
- **数据面板**：单次数据显示字段详情 + 原始帧；连续数据（实时流 / OSA）显示 **HR/SpO₂/运动量/PI 四色动态曲线**，图例显示当前值，标题栏支持「全屏 / 窗口」切换；固定展示 SDK 调用路径 / 命令字节。新测量启动会先清空图表与详情，避免显示上次遗留数据。

### 3.3 扫描连接策略

```
扫描 30s 结束 → 按设备数量决策：
  0 台  → 自动直连上次设备（若未连接且有历史 MAC）；失败才弹排查指引
          （充电盒/未佩戴/广播弱 + 手动直连上次设备）
  1 台  → 自动连接
  ≥2 台 → 含最近连接过的 MAC 则自动连接该台；全为新设备则列表手选
手动点设备按钮 → 若已连接其他设备，先断开旧的再连接目标（设备切换）
历史 MAC 持久化 → SharedPreferences(v19_ring_devices) 保存 last_mac/known_devices
```

### 3.4 关键调用链

```
权限 → RingManager.open() → RingSdk.open()
扫描 → doScan() → RingManager.scan() → SDK onDevice 回调 → 首页设备按钮
连接 → connectScannedDevice(id) → 断开旧设备 → RingManager.connect() → ready 回调
      → 自动读电量 + 固件版本（AA 64 00，DIS 兜底）
测量 → startMeasure() → RingManager.request() → [先清空旧图表/详情]
      → 进度包推进弹窗 → 最终读数显示 → 完成即止（不补发 stopMeasurement）
睡眠 → 基础历史 AA 61 35 → SleepCloudClient 转 type=4 → 上传业务后台
      → 业务后台带渠道密钥查询 sleep-data → App 展示报告
OSA  → startOsaRealtime()（AA EE 00 + AA 85 01）→ 四色实时曲线 → stopOsaRealtime()
断连 → handleSdkState(disconnected) → scheduleAutoReconnect()（1s/2s/4s，最多3次）
```

### 3.5 云端登录、绑定与 Token（1.10.6 统一会话）

依据参考工程 `LongvonSDKAndroid/APP_API_DOC.md`、`LOGIN_API_DOC.md` 与 SDK 官方接口文档，云端顺序仍是「登录换 Token → 绑定设备 → 上传数据」。1.10.12 起账号与密码由使用方在弹窗中自行填写，App 不内置任何演示凭据；登录后 Token 通过 `CloudSession` 持久化：

| 登录方式 | 默认地址 | appName | 说明 |
|---|---|---|---|
| App mLogin（推荐） | `https://admin.longvon.com/dev-api/auth/mLogin` | `MATEYOU` | 参考文档明确为真实账号密码登录；Body 为 RSA 密文 `username` / `password` |
| SDK get-token（兼容） | `https://api.longvon.com/api/auth/get-token` | `JM` | 官方 SDK 文档未读取 `password`，网关可能忽略；保留给既有渠道 |

| 步骤 | UI 入口 | 手动输入 | 落盘策略 |
|---|---|---|---|
| 登录 | 08 云端设备管理 →「账号密码登录」 | 登录方式、登录地址、账号、密码、`accessKey`、`accessSecret`、`appName`、`tenantCode`、`TimeZone`、`My-Language`；账号/密码均需手动填写 | 只保存 `access_token`、换算后的有效期、`appName`、时区、语言；密码与渠道密钥不保存、不写日志 |
| 绑定戒指 | 08 云端设备管理 →「云端绑定戒指」 | `devMac`、用户 Token、Token 有效期（分钟）、API 地址、`appName`、`TimeZone`、`My-Language`，弹窗内显示实际请求预览 | 保存到睡眠云端配置，便于上传/查询复用 |

要点：

- 登录弹窗打开后需手动填写账号与密码，再点「登录并保存」换取 Token。Token 成功后自动写回睡眠配置与绑定/上传入口，可继续执行云端业务。
- 账号/密码在 App 本机用内置**公钥**做 `RSA/ECB/PKCS1Padding` + `Base64(NO_WRAP)`，私钥只在服务端；参考实现中“客户端内嵌私钥”的风险已规避。
- 正式版不预置任何账号或密码；密码只保存在当前输入框，不写入日志或 `SharedPreferences`，关闭弹窗即丢弃。账号按参考源码正则限制为 1–50 位字母或数字。
- `expires_in` 在两份文档中分别为秒（`604800`）和分钟（`10080`）：Demo 按数值自动识别（≥100000 视为秒并除以 60），统一保存为分钟，仍可在睡眠页/绑定弹窗手改。
- 登录接口须由服务端加入**网关认证白名单**；登录地址与绑定/上传 API 地址分开配置，二者均要求 HTTPS。
- 官方 `bindDevByMac` 的 Body **只有 `devMac`**；Token 决定用户。`appName` 需与获取 Token 时一致；`TimeZone` 使用 Java 时区 ID；`devMac` 默认取已连接设备但仍可手改为云端已录入的 MAC。

### 3.6 Token 持久化与统一调用（1.10.6）

`app/src/main/java/com/longvon/android_sdk_demo/CloudSession.kt` 是 Demo 内 Token 与云端配置的**唯一持久化入口**。启动时调用 `CloudSession.init(context)`；登录后调用 `CloudSession.saveLogin(...)`；所有需要 Token 的模块不再各自读取 `SharedPreferences`，统一通过 `CloudSession.snapshot(appVersion)` 获取 `SleepCloudSettings`。

| 需要 Token 的能力 | 入口 | 调用方式 |
|---|---|---|
| 账号密码登录 | 08 →「账号密码登录」 | 成功后 `CloudSession.saveLogin(token, minutes, appName, timeZone, language, apiBase)` |
| 云端绑定戒指 | 08 →「云端绑定戒指」 | `CloudSession.snapshot()` → `SleepCloudClient.bindDevice(mac)` |
| 云端解绑戒指 | 08 →「云端解绑戒指」 | `CloudSession.snapshot()` → `SleepCloudClient.unbindDevice(mac)` |
| 睡眠基础数据上传 | 06 →「上传睡眠基础数据」 | `CloudSession.snapshot()` → `SleepCloudClient.uploadBase(...)`（内部 `setUserToken`） |
| 历史数据同步上传 | 08 →「历史数据同步上传」 | `CloudSession.snapshot()` → `RingCloud` + `RingHistoryUploader`（内部读取历史并上传） |
| OTA 固件地址查询 | 08 →「OTA固件地址查询」 | `CloudSession.snapshot()` → `SleepCloudClient.queryFirmwarePath(...)` |
| 退出登录 | 08 →「退出登录」 | `CloudSession.clearLogin()`；`token()` / `isLoggedIn()` 可判断会话状态 |

会话字段：`token`、`tokenMinutes`、`appName`、`timeZone`、`language`、`apiBase`；非身份配置 `phone`、`gateway` 仍保留，方便下次登录复用。退出登录只清 Token 与有效期，**不解绑云端设备、不操作戒指、不清除系统蓝牙配对**。重新登录后其他模块自动从会话取到新 Token。

### 3.7 历史数据同步上传（1.10.14 / SDK 0.3.12）

SDK 0.3.6 起 Android AAR 提供 `RingHistoryUploader`：调用 `sync(kinds, progress, done)` 后，SDK 用 `RingSdk.request()` 串行读取戒指历史，转换成官方 API 字段，再通过 `RingCloud` 上传。0.3.8 修正真机历史帧长度字段 `b[5]`，0.3.9 超过 500 条自动顺序分批并把 OSA 骨架校验错误改为明确编码；0.3.10 新增第六类「心率历史(RRI)」。Demo 08 云端设备管理「历史数据同步上传」弹窗由 `HistoryUploadKind.values()` 自动生成六个勾选项，结束时汇总成功/失败与记录数。

| 勾选项 | 读取 | 上传 | 转换口径 |
|---|---|---|---|
| 睡眠基础数据 | `0x61 35` | `baseDataRecord/batchInsert` | 4 字节小端 → `type=4` / `dataValue` |
| 血氧历史 | `0x61 02` | `dataSpo2Record/batchInsertNew` | 每样本 1 字节 → `mySpO2` |
| 体温历史 | `0x61 21` | `dataCtmpRecord/batchInsertNew` | 每样本 1 字节 → `ctmp`；过滤 255，不做客户端换算 |
| 步数/距离/卡路里 | `0x61 11` + `0x61 25` + `0x61 28` | `dataStepsCalorieRecord/batchInsertNew` | 2 字节小端；距离/卡路里 ÷100，三类长度必须一致 |
| 心率历史(RRI) | `0x8A 00` | `baseDataRecord/batchInsert` | 14 字节头 + N×2 字节小端 RRI → `type=5`，**每样本单值一条**，300～2000 ms |
| OSA 历史 | `0xEB 00` | `lookeeRecord/osaDataInsert` | 4 字节样本 → 包/明细两层；全 255 分段，仅保留 >4 条有效段 |

约束：同步前需登录并确认云端设备归属；戒指保持连接。历史帧必须是 14 字节业务头布局（长度字段 `b[5]`），单批超过 500 条自动顺序分批；**上传成功后不自动删除戒指历史**，失败不自动重试。绑定接口返回“账号已绑定一个同样类型的设备”时继续上传，由数据接口判定归属；其他绑定失败直接终止。官方 §5.1 的 RRI 逗号分隔示例在真机服务端返回 `code=500`，因此 `type=5` 按每样本单值上传，心率/压力由服务端异步计算。OSA 的 `0xEB` 字段投影来自参考 App，仍需厂商真机最终确认。UTS/iOS/Harmony 已同步 `getRriHistory()` / `deleteRriHistory()` 与 `0x8A` 解析，编排类仍为 Android AAR 专有。真机 01.08.05 上 RRI 读取 23 包，首轮上传 1479 条、1.10.12 正式包复验 1543 条，服务端均 `code=200`。

---

## 4. 怎么验证（真机清单）

环境：Android 10+ 真机 + 戒指（固件 01.08.05）；确认 `ring-config.json` 三个 UUID 与戒指一致。逐项结果见 [正式版发布验证报告](../正式版发布验证报告.md)。

| # | 场景 | 预期 | 判据（日志/界面） |
|---|---|---|---|
| 1 | 首页会话控制扫描 | 30s 后按策略连接 | `V19DIAG` 扫描日志 + 自动连接记录 |
| 2 | 单设备 / 多设备扫描 | 自动连接、优先最近设备 | `[扫描] 自动连接 …` |
| 3 | 扫描零结果 | 自动直连上次设备；失败才弹排查指引 | `[自动直连]` 日志 |
| 4 | 手动点设备 | 断开旧设备再连新设备 | `[设备切换] 断开 … → 连接 …` |
| 5 | 二级页右→左滑动 | 返回首页；首页滑动无退出 | `[手势] …` 日志 |
| 6 | 单次测量结束 | 连接保持、无超时断连 | 电量轮询持续 |
| 7 | 249 进度包 | 只推进度、不当时读数 | 弹窗进度条 |
| 8 | 测量失败（如 247 平放） | 显示中文原因 + 错误码 | 失败弹窗 |
| 9 | 新测量启动 | 清空上次图表与详情 | 图表空态 + 「等待结果」 |
| 10 | 呼吸率测量 | 75s 长超时，不误断连 | 无 10s 超时断连 |
| 11 | 断连恢复 | 自动重连 1s/2s/4s 最多 3 次 | `[自动重连] 1/3 …` |
| 12 | DIS 版本直读 / 固件版本 | 01.08.05 + DIS 三段 | 版本弹窗 |
| 13 | OSA 开启 / 停止 | 四色曲线滚动、状态正确 | `实时：HR … SpO₂ … 运动量 … PI …` |
| 14 | OSA 全屏 / 窗口 | 切换往返正常、按钮可点 | 标题栏「窗口 / 全屏」 |
| 15 | 睡眠上传 / 查询 | 上报成功、按日期返回报告 | 上传/查询弹窗 |
| 16 | 中英文切换 | 全局文案同步，BLE 不断开 | 语言图标点击 |
| 17 | 帮助「?」 | 83 条说明、SDK 签名 / 命令字节 | 帮助弹窗 |
| 18 | 账号密码登录弹窗 | 账号/密码由用户手动填写，提交后 RSA 加密换取 Token；Token 持久化到 `CloudSession`；App 不内置演示凭据 | `[云端设备] 账号密码登录 …（密码不写日志）`；`登录成功：$masked`；日志提示 Token 已写回绑定/上传配置 |
| 19 | 云端绑定弹窗 | 手改字段后按预览发起请求；Token 从 `CloudSession.snapshot()` 读取 | `[云端设备] 绑定 … appName… TimeZone… tokenTTL…` |
| 20 | 退出登录 | 确认后清空本机 Token 与有效期，其他云端模块不再持有 Token | `[云端设备] 已退出登录，本机 Token 已清除…`；重新打开绑定弹窗 Token 为空 |
| 21 | 历史数据同步上传 | 勾选类型后串行读戒指历史并上传；逐项成功/失败汇总 | `[历史同步] 开始读取 …`；完成后汇总条数；失败项保留服务端 msg |

直连快捷键（戒指不广播时）：冷启动 `am start -n com.longvon.android_sdk_demo/.MainActivity --es connect_mac <MAC>`（须先 force-stop 才触发 onCreate）。

---

## 5. 文档索引（按主题查找）

| 想了解 | SDK 侧（`MATEYOU-SDK/docs/`） | Demo 侧（`MATEYOU-Android-SDK-Demo/docs/`） |
|---|---|---|
| 总览与版本 | `CHANGELOG.md` | **本文**、[正式版发布验证报告](../正式版发布验证报告.md)、[DEMO_CHANGELOG.md](../DEMO_CHANGELOG.md) |
| AAR 接入细节 | `Android-AAR对接文档.md`、`Android-SDK打包与第三方集成指南.md` | README.md 第一节 |
| 全量 API | `SDK_API对外接口文档.md`、`SDK功能清单.md` | `SDK开发帮助文档.md`（83 条按钮） |
| 打包发布 | `多端SDK打包与发布.md`、`uni-app-x SDK开发与交付流程.md` | README.md 第三/七节 |
| 协议细节 | `PROTOCOL-NOTES.md`、`V08-固件协议.xlsx` | 帮助文档命令字节 |
| 异常码 | `异常码.docx`（243–255，249=测量中） | 帮助文档 + 测量失败弹窗 |
| 云端对接 | `CLOUD-INTEGRATION.md` | README.md、本文第 3.4 节 |
| 睡眠业务 | `业务流程与代码导读.md` | `SleepCloudClient.kt`、本文第 3.4 节 |
| 联调验证 | `真机联调执行清单.md`、`VALIDATION.md` | 本文第 4 节、发布验证报告 |

> 版本一致性规则：改 SDK 命令/字段 → 升 SDK 版本并同步四端 → 运行 `node scripts/sync-help-docs.cjs` → 升 Demo 版本 → `node scripts/bump-version.cjs` → `npm run check:contract` → 重新打包。每一步版本号都必须标注，禁止「改了代码不升版本」。

---

## 6. 交付清单与已知边界

**交付产物**

| 产物 | 路径 |
|---|---|
| Demo APK | `.build/v19-ring-demo-1.10.14.apk`（由 `app/build/outputs/apk/debug/app-debug.apk` 归档） |
| SDK AAR | `MATEYOU-SDK/.build/releases/v19-ring-sdk-0.3.12.aar`（Demo 内嵌同名） |
| 服务端代理 | `server/sleep-query-server.cjs` |
| 验证报告 | `docs/正式版发布验证报告.md` |

**已知边界（发布时随包说明）**

- 本版已移除预填演示账号/密码，登录凭据由使用方自行填写；App 不内置任何账号或密码。真实环境账号/密码、`accessKey`/`accessSecret`、设备 MAC 是否已在云端录入仍需客户提供，登录/绑定/上传端到端需在客户环境验证。
- 登录接口需服务端加入网关认证白名单；`expires_in` 单位在两份文档中不一致，Demo 已自动换算，但仍建议服务端最终明确单位。
- 获取 Token 与云端绑定均要求 HTTPS 地址；官方文档示例中的 `http://api.longvon.com` 与 SDK 校验不一致，需由服务方确认实际域名/重定向后再联调。
- `getCurrentMode`（`AA EC 00`）与当前固件 01.08.05 返回长度不符，帮助文档已标注暂不可用；不影响 OSA 持续监测主流程。
- iOS / Harmony 真编译需 macOS + Xcode / DevEco Studio 环境；本版完成的是源码静态检查与类型检查。
- 建议客户现场做 48h 连续稳定性跑测（长时间 OSA 监测 + 反复连接/测量）后再规模部署。

---

## 7. 变更记录（本文档）

| 文档版本 | 日期 | 对应 SDK / Demo | 变更 |
|---|---|---|---|
| v1.4.1 | 2026-11-24 | 0.2.9 / 1.4.1 | 历史归档版：扫描零结果冷启动直连修复 |
| v1.9.3 | 2026-11-25 | 0.3.4 / 1.9.3 | 正式生产版首版：升级 0.3.x 稳定性链、OSA 独立模块与四色全屏图表、睡眠云端流程、65 条帮助、完整验证清单与已知边界 |
| v1.9.4 | 2026-11-25 | 0.3.4 / 1.9.4 | 全量测试修订：帮助/总览/README 版本同步、UI 模块编号统一为 01–09、状态图例两行防断字、诊断帮助提示修正 |
| v1.9.5 | 2026-11-25 | 0.3.4 / 1.9.5 | 读取时间结果弹窗新增本机时区（含 UTC 偏移）、转换后本地时间与 UTC 时间，保留原始 Unix 时间戳；帮助条目同步 |
| v1.9.6 | 2026-11-25 | 0.3.4 / 1.9.6 | 「设备信息 getDeviceInfo」弹窗固件版本与首页同源（getFirmwareVersion + DIS 兜底），原始 AA 64 00 段保留作核对 |
| v1.9.7 | 2026-11-25 | 0.3.4 / 1.9.7 | 按反馈隐藏弹窗中未定义编码的原始固件段 0.0.0.0，仅保留同源固件版本与原始载荷 |
| v1.9.8 | 2026-11-25 | 0.3.4 / 1.9.8 | 首页设备行下方新增串码行，与 MAC 同页展示（误将 15 字节番号字段当串码） |
| v1.9.9 | 2026-11-25 | 0.3.4 / 1.9.9 | 串码来源纠正：改从 BLE 广播名 MATEYOU_XXXXXXXX 后缀提取（真机 3B410007），番号字段不再冒充串码；SDK 三端注释同步澄清 |
| v1.9.10 | 2026-11-25 | 0.3.4 / 1.9.10 | 真机调试修复直连/自动重连路径串码 `--`：补 BluetoothAdapter.getRemoteDevice(mac).name 兜底；扫描与直连两路径真机均显示 3B410007 |
| v1.10.1 | 2026-11-25 | 0.3.5 / 1.10.1 | SDK AAR 补齐云端解绑/固件路径查询/系统配对清除；Demo 新增云端设备管理(08)与高级命令(09)模块，帮助 65→79 条；OTA 只查地址不烧录 |
| v1.10.2 | 2026-11-25 | 0.3.5 / 1.10.2 | 按官方《SDK_API对外接口文档》(2026-11-15) 核对：官方接口标注一致；解绑/OTA 明确标为渠道私有；记录 Token 获取与 HTTP/HTTPS 域名差异 |
| v1.10.3 | 2026-11-25 | 0.3.5 / 1.10.3 | 修复云端绑定异常的可配置性：新增官方 get-token 手动输入弹窗（凭证不落盘），绑定弹窗开放 devMac/Token/有效期/appName/TimeZone/My-Language 并预览请求；Token 有效期改按官方 expires_in 分钟制（默认 10080），帮助 79→80 条 |
| v1.10.4 | 2026-11-25 | 0.3.5 / 1.10.4 | 按 `APP_API_DOC.md` 改为账号密码登录：新增本地公钥 RSA 加密，App mLogin 为推荐方式、SDK get-token 兼容；自动识别 expires_in 秒/分钟，密码不落盘 |
| v1.10.5 | 2026-11-25 | 0.3.5 / 1.10.5 | 按用户要求把演示账号/密码预填到登录弹窗，可直接提交换取 Token；Token 写回绑定/上传配置并明确提示后续业务入口；帮助说明标注正式交付前移除预填值 |
| v1.10.6 | 2026-11-25 | 0.3.5 / 1.10.6 | 新增 `CloudSession` 统一持久化 Token 与云端配置；所有需要 Token 的模块改为 `CloudSession.snapshot()` 调用；新增「退出登录」按钮与帮助条目（80→81），整理 Token 调用点文档 |
| v1.10.7 | 2026-11-25 | 0.3.6 / 1.10.7 | SDK 新增 `RingHistoryUploader`：读取戒指历史并按官方接口上传；Demo 增加可勾选的同步弹窗、逐项日志与汇总结果；帮助 81→82 条 |
| v1.10.8 | 2026-11-25 | 0.3.7 / 1.10.8 | 云端错误透传 `msg`；“账号已绑定同类型设备”重复绑定提示不再阻断历史上传 |
| v1.10.9 | 2026-11-25 | 0.3.8 / 1.10.9 | 历史帧长度字段修正为 `b[5]`；真机血氧/体温/运动上传成功，睡眠因 1440 条超过单批上限未上传 |
| v1.10.10 | 2026-11-25 | 0.3.9 / 1.10.10 | 超过 500 条自动分批、OSA 校验错误明确化；真机五类历史同步完成，合计 1915 条，服务端均 code=200 |
| v1.10.11 | 2026-11-25 | 0.3.9 / 1.10.11 | 移除预填演示账号/密码，登录凭据改为使用方自行填写；全面测试通过并重新打包正式 APK |
| v1.10.12 | 2026-11-26 | 0.3.10 / 1.10.12 | 历史同步新增心率 RRI：0x8A 读取 + `baseDataRecord type=5` 每样本单值上传；帮助 82→83 条；真机首轮 1479 条、正式包复验 1543 条均 code=200 |
| v1.10.13 | 2026-11-26 | 0.3.11 / 1.10.13 | 四端共用核心优化扫描与回连：iOS 找回系统已连接外设、无过滤扫描兜底、已连接直入服务发现；共享门面与 Swift Package 默认被动断连自动重连 |
| **v1.10.14** | 2026-11-26 | **0.3.12 / 1.10.14** | Android AAR 新增 `onOsaRealtimeData` OSA 实时逐秒回调与 `RingOsaRealtimeSample`，约 1s 节流、与 onPacket 并行；GoldenTest 覆盖字段投影/帧过滤/节流边界；仅 Android 行为变更，其他端版本号同步 |
