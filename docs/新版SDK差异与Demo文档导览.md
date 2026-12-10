# 新版 SDK 差异与 Demo 文档导览

> 更新：2026-12-04 · 对应 SDK **0.4.7** / Demo **1.13.58 (118)**
> 本文是「读哪份文档」的入口：先讲新 SDK 与老原生 SDK 的区别，再给出 Demo 文档体系与推荐阅读顺序。
> **八维文档总入口**：[Demo 文档中心](00-Demo文档中心.md)；SDK 侧八维文档见 `MATEYOU-SDK/docs/00-文档中心.md`。
> 详细逐项矩阵见 SDK 仓库 `MATEYOU-SDK/docs/archive/archive/新旧SDK功能对比-三套源码梳理.md`；**当前版本逐项能力以 `MATEYOU-SDK/docs/SDK交付功能说明与调用清单.md`（0.4.7）为准**。
>
> 0.4.4→0.4.7 增量：拒绝帧/软复位/退避加固（0.4.4）、iOS 被动断连软失败（0.4.5）与 `0x5C` 长超时（0.4.6）、原生 `RingCloud` 渠道凭证必填 + `0xEC` 4 字节兼容 + `queryOsaMode()` + `CONNECTING` 上报去重（0.4.7）。Demo 侧对应改造见 `docs/首次连接友好化说明.md` 与 `docs/OSA按钮态改造说明.md`。

---

## 一、三套 SDK 是什么关系

| | 老 iOS 原生 | 老 Android 原生 | 新 MATEYOU-SDK |
| --- | --- | --- | --- |
| 位置 | `D:\works\v19\LongvonSDK_iOS` | `D:\works\v19\LongvonSDKAndroid` | `D:\works\v19\MATEYOU-SDK` |
| 语言 | Objective-C | Java（双 BLE 栈） | UTS 单一真相源 → Kotlin / Swift / ArkTS / JS |
| 门面 | `LongvonSDKManager` | `LongvonSDK` 单例 | `RingSdk` / `createRingSdk()` |
| 版本 | 文档 1.0.9 / 工程 1.0.0 | 1.1.1 (8) | 0.4.3 |
| 服务端 | 强依赖（init 登录、拉模块开关） | 强依赖（init 拉模块开关） | 可选，`RingCloudClient` 独立显式调用 |
| 租户 | 写死 `appName=JM` | `appName=JM` / `tenantCode=LF` | `appName` 必配，空值拒绝绑定/上传 |

一句话：新 SDK 把老两套各自独立、协议硬编码的原生库，收敛为「一份 UTS 源码 → 四端生成」的工程化 SDK，并补上老端缺失的 OEM 多租户与渠道能力。

---

## 二、核心区别（按影响排序）

### 1. 架构与交付
- **老**：两套独立原生库，各自维护协议与 BLE 栈（`LongvonSDKAndroid` 甚至 FastBle + RxAndroidBle 双栈并存，后者是死分支）。
- **新**：11 个 UTS 共享文件 + 四端平台入口；`build-sources.cjs` 生成经典 JS SDK 与 Harmony ArkTS，`generate-native.cjs` 同步 Android AAR / iOS Swift 的原生传输层。四端导出一致，冻结 61 通用导出 + 1 Android-only、30 个 `RingSdk` 门面方法、9 个云方法、31 个命令工厂，并有用例与门禁守护（本机 `verify-gate` 12/12 通过，2 项平台构建受限跳过）。

### 2. 连接稳定性（渠道 App 零代码）
新 SDK 把老端散落在 App/Demo 里的连接逻辑全部内建：
- 分阶段超时、CCCD 写入作为 ready 边界、MTU 协商（Android 251）、32 深度串行写队列 + busy 重试；
- **generation 四层隔离**（会话 / 门面 / OSA / 原生），杜绝迟到回调；
- 被动断连指数退避自动重连（±25% 抖动）；**0.4.2** 修复写失败 `WRITE_FAILED:133` 后断连清理误伤退避链的问题（独立 `reconnectEpoch`）；
- 老 SDK 靠全局 `static lock` / `works` 单任务队列去抖，曾导致 `closeOSA` 死锁（1.0.8 才修）。

### 3. 协议解析严谨度
- 拒绝帧 `AA <cmd> FE` 识别为 `rejected`，不再误判协议错误；删除回显 `AA 62 type` / `AA 8C 00` 正确解码为 ack；
- `RingHistoryFramer` 按长度字段切帧、不搜索 `AA`（payload 内可合法出现 `AA`）；历史布局双兼容，不确定时抛 `HISTORY_LAYOUT_UNCONFIRMED`，不猜测；
- `Promise` 完成不等于业务成功，逐包检查 `status`；测量状态 golden 向量 13 码固化。

### 4. 能力增量
新 SDK 独有或更完整：HRV / 三轴加速度独立命令、快检 `0xD6`、测量模式读写 `0x66/0x67`、睡眠时段 `0x5D/0x5F`、通讯检测 `0x99`、工厂命令（开关保护）、`RingHistorySync` 六类「读→传→删」（仅 `code==200` 删除）、模块开关注入、渠道机构九类数据查询、OEM 白标设备名前缀。
- **OSA 逐秒**：三套都有，新 SDK 已上提 UTS 四端同源、800ms 节流；老端曾误记为「仅 Android AAR」，实为双方都有。
- **血糖**：三套都能采原始特征；新 SDK 增加两阶段进度与无进展看门狗。Demo 按产品范围隐藏，SDK 命令能力保留。

### 5. 工程化与可观测
- **0.4.1** 结构化日志 `setLogSink(sink, minLevel)` / `logEvent(level, scope, message)`：毫秒时间戳 + DEBUG/INFO/WARN/ERROR 分级，敏感字段（token/password/accessSecret/authorization）脱敏，监听器异常隔离；兼容老 `onLog`。
- **0.4.3** 系统蓝牙开关四端对齐：`getBluetoothState()` / `requestEnableBluetooth()` / `onBluetoothStateChange()` / `offBluetoothStateChange()`，注册监听后立即回调当前状态。Android 走 `ACTION_REQUEST_ENABLE`（须前台 Activity，13+ 不能静默开启）；iOS 无公开开启 API，降级跳系统设置页；鸿蒙 `access.enableBluetooth()`。原生 AAR / iOS Swift 门面命名不同（`bluetoothState(done)` 与 `onBluetoothStateChange(false, listener)`），跨端对接需注意。

### 6. 仍有缺口（不是新 SDK 退化）
- DFU 完整引擎未内置：老 Android 有 Nordic 2.9.0 完整状态机；新 SDK 只做「查地址 + 下载 + 交付本地路径」，升级由宿主集成 DFU 库（已决策走 iOS 式先行）。
- iOS `willRestoreState` 未实现（老 iOS 实际也被注释失效）。
- 连接后自动校时未编排：老 Android 连接后 1s 自动校时，新 SDK 需显式 `setTime()`。
- 电量历史 `0x36` 只有通用路径，无老 iOS 式专用封装。
- 原生 AAR 能力少于 UTS 插件：无 `collectBloodGlucose` 编排、PPG 聚合、`RingHistorySync`、`deviceNamePrefixes` 等，集成前先看能力边界。
- 产物：Android AAR 已重编至 **0.4.7**（`MATEYOU-SDK/.build/releases/v19-ring-sdk-0.4.7.aar`）并完成真机复验；iOS 0.4.6 XCFramework 已重编、0.4.7 源码包在 `MATEYOU-SDK/dist/client-delivery-0.4.7/`；鸿蒙字节码 HAR 已产出。iOS/鸿蒙真机矩阵仍需相应工具链环境复验。

---

## 三、Demo 文档体系

Demo 是 Kotlin 原生 Android App（`app/libs/v19-ring-sdk-0.4.7.aar`），定位是 SDK 功能验证工具，不是正式产品 App。文档分布如下：

### 入口文档
| 文档 | 用途 |
| --- | --- |
| `README.md`（根目录） | **首选**。功能概览、目录结构、运行步骤、01–14 模块导航、双认证配置、按钮颜色、日志窗口、帮助文档维护流程、真机联调关注点、从 Demo 到正式 App 的建议。 |
| `docs/DEMO_CHANGELOG.md` | 自动生成的版本变更记录，当前 **1.13.58**；由 `version.json` 驱动，勿手改。 |
| `docs/SDK开发帮助文档.md` | 按按钮列出 SDK 调用/参数/回包/注意，与 App 内「?」一致，SDK 0.4.7。 |
| `docs/首次连接友好化说明.md` | 系统配对引导、系统已连接识别、`CONNECTING` 单次上报与真机复验。 |
| `docs/OSA按钮态改造说明.md` | 进入 OSA 页查询戒指真实模式并按结果启停按钮。 |
| `version.json` | Demo 版本号唯一真相源；`app/build.gradle.kts` 构建时读取，不硬编码。 |

### 按主题查找
| 文档 | 什么时候看 |
| --- | --- |
| `docs/SDK开发帮助文档.md` | 想查某个按钮的功能、SDK 签名、命令字节、参数、回包与注意事项。由脚本从 SDK 源码生成，与 App 内「?」弹窗内容一致。 |
| `docs/help_entries.json` | **人工维护源**。新增/修改按钮说明时改这里，然后运行 `node scripts/sync-help-docs.cjs` 同步生成帮助文档与 App 内资源。 |
| `docs/archive/SDK-Demo对接总览-v1.10.14.md` | 想看 SDK 与 Demo 的整体对接链路：三层架构、页面结构、扫描连接策略、Token 会话、六类历史上传、真机验证清单、文档索引。注意它基于 0.3.12，作为链路基线读，新能力看 README 与 CHANGELOG。 |
| `docs/archive/真机全量测试报告-1.13.14.md` | 真机验证记录与已知异常归类，含 1.13.11~1.13.14 四项专项复验（入口调整、渠道 Token 按钮、结构化日志、自动重连）。 |
| `docs/正式版发布验证报告.md` | 发布口径的验证报告。 |
| `docs/App功能清单-三大类规划.md` | 早期功能规划，了解模块划分由来。 |
| 历史 `SDK-Demo对接总览-v1.10.x.md` 系列 | 版本演进快照，排查「某能力何时引入」时回看。 |

### SDK 侧配套文档（`D:\works\v19\MATEYOU-SDK\docs\`）
| 文档 | 用途 |
| --- | --- |
| `archive/新旧SDK功能对比-三套源码梳理.md` | 本文第二部分的完整版：逐功能域、逐命令码、BLE 机制、回调语义、OSA 专项对比。 |
| `SDK_API对外接口文档.md` / `SDK功能清单.md` | 接口签名与能力清单（30 个门面方法、契约冻结导出）。 |
| `Android-AAR对接文档.md` | 第三方 Android App 集成 AAR 的 API、配置、错误码与能力边界（含蓝牙开关门面命名差异）。 |
| `iOS-SDK集成文档.md` | 第三方 iOS App 集成 Swift Package 的完整步骤与验收清单。 |
| `CLOUD-INTEGRATION.md` / `OEM渠道商接入指南.md` | 云端认证上传与渠道商 30 分钟最小闭环。 |
| `VALIDATION.md` / `四端验证矩阵.md` / `真机联调执行清单.md` | 门禁结果、四端能力覆盖与待复验项。 |
| `多端SDK打包与发布.md` / `Android-SDK打包与第三方集成指南.md` | 产物打包、发布与交付清单。 |

---

## 四、推荐阅读顺序

1. **先看本文 §二** 了解差异全貌，需要逐项证据再跳 `archive/新旧SDK功能对比-三套源码梳理.md`。
2. **跑起来 Demo**：根目录 `README.md` §三「怎么跑」+ §四「操作顺序」（01 常驻会话控制 → 自动连接 → 02–14 模块卡片）。
3. **查具体按钮**：App 内「?」或 `docs/SDK开发帮助文档.md`；要改说明则编辑 `help_entries.json` 后跑同步脚本。
4. **理解链路**：`SDK-Demo对接总览-v1.10.14.md`（Token/绑定/上传）与 `docs/archive/真机全量测试报告-1.13.14.md`（实测结论）。
5. **正式集成**：按平台选 `Android-AAR对接文档.md` 或 `iOS-SDK集成文档.md`，配合 `CLOUD-INTEGRATION.md` / `OEM渠道商接入指南.md`。

---

## 五、文档维护规矩

- 帮助文档是**生成物**：App 内 `assets/help/ring_help.json` 与 `docs/SDK开发帮助文档.md` 都不要手改；改 `docs/help_entries.json` 后执行 `node scripts/sync-help-docs.cjs`，校验用 `--check`。
- 版本号有唯一真相源：Demo 是 `version.json`，SDK 是 `package.json` + 插件 `package.json` + `build.gradle.kts` + `oh-package.json5`；每次变更用 `node scripts/bump-version.cjs --type patch --message "..."` 递增并同步产物。
- SDK 改命令行或方法签名后，门禁 `npm run verify` 与 `node scripts/sync-help-docs.cjs --check` 都应通过再交付。
