# MATEYOU-Android-SDK-Demo

> **目录与命名**：本工程根目录为 `D:/works/v19/MATEYOU-Android-SDK-Demo`（旧名 `Android-SDK-Demo`），Gradle 项目名 `MATEYOU-Android-SDK-Demo`，打包后 App 显示名 `MATEYOU-T`（`applicationId` 仍为 `com.longvon.android_sdk_demo`，保证真机覆盖安装）。配套 SDK 工程为 `D:/works/v19/MATEYOU-SDK`（旧名 `v19sdk`）。下文及历史文档中的旧目录名均指同一工程；`v19-ring-sdk-*.aar` / `v19-ring-sdk-demo-*.apk` 为产物文件名，未随项目名改动。

> **📚 文档入口**：[Demo 文档中心](docs/00-Demo文档中心.md) — Demo 文档索引与 SDK 八维文档导航。SDK 侧总入口见 [MATEYOU-SDK/docs/00-文档中心.md](../MATEYOU-SDK/docs/00-文档中心.md)。
>
> **🌐 对外文档（渠道集成方）**：[docs-external/README.md](docs-external/README.md) — Demo 使用指南、从 Demo 到正式 App、真机验证环境，提供[中文](docs-external/zh-CN/README.md)与[English](docs-external/en/README.md)双语版本。`docs/` 为内部维护文档，请勿直接分发给客户。

一个基于 `v19-ring-sdk-0.4.8.aar` 的原生 Android 测试 App（当前版本 **1.13.60**），用来在真机上验证戒指 SDK 的全部主要能力。采用科技 / 医疗 / 健康管理风格：**首页常驻「会话控制」（权限 / Open / 扫描 / 断开 / 重建 / 连接优先级）与设备列表**，其余 13 个模块按六阶段调试流程（连接与准备 / 设备识别 / 实时采集 / 历史数据 / 设备控制 / 平台对接）以导航卡片呈现，编号 02–14 连续，点击进入二级页面；二级页支持右→左滑动返回首页，首页禁用滑动防误退。单次命令在底部数据面板显示字段详情与原始帧，连续数据（实时流 / OSA）显示动态折线图表；页面同时展示 SDK 调用路径与介绍，并支持中英文一键切换。连接后顶部显示电量与「戒指固件 / SDK / Demo」版本摘要，按钮按状态着色，日志仍在独立终端窗口。扫描按设备数量智能连接（1 台自动连、多台优先连最近用过的），手动点击设备自动切换。新增「版本管理」模块集中查看版本详情与历史；根目录 `version.json` 是版本号唯一真相源，每次更新必须递增版本并记录变更。

## 一、它是什么

- 工程：原生 Android（Kotlin），AGP 9.2.1 / Gradle 9.4.1 / JDK 21。
- SDK：`app/libs/v19-ring-sdk-0.4.8.aar`，通过 `implementation(files(...))` 引入。
  - 0.4.1 新增结构化日志 `setLogSink` / `logEvent`（敏感字段脱敏）；0.4.2 修复写失败后自动重连退避链断裂；0.4.3 四端对齐系统蓝牙开关 `getBluetoothState` / `requestEnableBluetooth` / `onBluetoothStateChange` / `offBluetoothStateChange`；0.4.4 修复拒绝帧 FE 误判、软复位联动底层写取消、Swift 删除白名单、鸿蒙 HAR 入口纳入门禁、退避硬上限与独立 reconnectEpoch；0.4.5/0.4.6 修复 iOS 被动断连与 `0x5C` 长测量超时；**0.4.7** 原生 `RingCloud` 渠道凭证必填、`0xEC` 兼容 3/4 字节帧并新增只读 `queryOsaMode()`、连接阶段 `CONNECTING` 上报去重。
  - Demo 1.13.56/57 配套：首次连接配对引导与系统已连接识别（见 `docs/首次连接友好化说明.md`）；OSA 页进入时按设备真实模式决定开启/停止按钮可用性（见 `docs/OSA按钮态改造说明.md`）。
  - 0.4.0 对齐 UTS 四端真相源：OSA 逐秒 800ms 节流、`requestMtu(251)`、睡眠时段读写（0x5D/0x5F）、通讯检测（0x99）、`deleteHistory` 补齐 0x35/0x36、RRI 历史（0x8A/0x8C）、云端 `appName` 多租户。原生 AAR 的绑定与带设备上传同样校验空 `appName`（`INVALID_CLOUD_CONFIG: appName`）。
  - 首页与二级页右上角齿轮是「常用配置」，按两套认证体系分组（2026-12-03 按渠道方最新口径调整，详见 `MATEYOU-SDK/docs/接口变更提单.md` SDK-API-2026-021）：① **个人用户认证**（SDK 用户认证 / 设备绑定 / 健康数据上传）：「账号密码登录」按钮（用「用户唯一标识 + 密码 + accessKey/accessSecret」调 `POST /api/auth/get-token-sdk` 获取个人 Token）、用户唯一标识（调试默认 13994265662，对应 §3 `username` 明文）、密码（用户唯一标识对应，RSA 加密）、个人用户 Token、TimeZone、My-Language 下拉（zh/en）、查询网关。**appName 已从 UI 移除**（get-token-sdk 不要求；绑定/上传所需租户归属标识由 Demo 内部固定 `MATEYOU`）。② **渠道用户认证**（渠道 App 获取平台健康数据结果）：渠道 API 地址、accessKey、accessSecret、**渠道账号**/**渠道密码**（原「渠道后台账号/密码」），以及「获取渠道 Token」按钮（用渠道账号/密码 + accessKey/accessSecret 调 `POST /api/auth/get-channel-token`，Token **仅内存持有、不落盘不显示**）。**验证码 code/uuid 与 RSA 公钥输入框已移除**（公钥按文档 §25 内置）。渠道分组凭证**不在源码中内置**（2026-12-04 质检整改）：首次打开需手工填入 accessKey/accessSecret/渠道账号/渠道密码（测试凭证见 `MATEYOU-SDK/config/ring-channel.local.json`，该文件已 gitignore、不入库）；保存一次后由本机记住，后续免填。生产 App 严禁内置或落盘明文渠道密钥，必须由可信服务端下发。「渠道数据获取」页字段默认读取渠道分组，查询前需先点「获取渠道 Token」完成认证。Token 有效期与上传 API 地址由 Demo 内部固定，界面不可见且不可修改。
  - ✅ 个人认证 `password` 字段口径已于 2026-12-09 由服务方书面确认：`get-token-sdk` 必须同时传 `username` + `password`，缺一返回 401；旧公开文档 §3（仅 `username`）属旧口径。Demo 设置页的密码输入框仅用于联调演示；正式 SDK 对外方法 `getUserToken(username, accessKey, accessSecret)` 的密码由 SDK 内置、调用方不提供。
  - **连接稳定性完全内建 SDK，渠道 App 零代码**：分阶段连接超时、连接重试、MTU 协商、被动断连自动重连（指数退避 + 抖动）、CCCD ready 边界、连接代数隔离、迟到 MTU 回调守卫，全部在 SDK 内完成。App 只需 `sdk.connect(id)` / `sdk.disconnect()`，无需监听断连或自行编排重连；可选订阅 `onReconnectState` 展示状态。
  - Demo 已暴露入口：睡眠页「设置/读取睡眠时段」、高级命令页「通讯检测 / 删除睡眠基础 0x35 / 删除电量 0x36 / 删除 RRI」，OSA 页逐秒样本在数据流面板呈现。
  - 注意：0.4.0 新增的 `RingHistorySync` 编排器 / 模块开关注入是 UTS 四端能力，原生 AAR 侧仍由 `RingHistoryUploader` + 云端查询承担；`deviceNamePrefixes` / `osaBatteryMinPercent` 等 UTS 配置项不在原生 `RingConfig` 中。
- 配置：`app/src/main/assets/ring-config.json`（复制自 SDK 交付包，UUID 需与真实戒指一致）。
- 定位：SDK 功能验证工具，不是正式产品 App；覆盖 BLE/命令测试，并提供睡眠上传、云端绑定、官方用户 get-token-sdk 与渠道 get-channel-token 手动调试入口。个人凭证（用户唯一标识 + 密码 + accessKey/accessSecret）由使用者输入；渠道分组凭证不在源码内置，首次使用需在设置页手工填写（见上文），生产 App 不得内置。渠道 Token 由「渠道账号 + 渠道密码 + accessKey/accessSecret」认证后内存持有，不再手填或落盘。
- **14 渠道数据获取的九类单项查询**：按文档 §15～§23 为心率/体温/血氧/步数/睡眠/压力/OSA/体动量/RRI 各设一个「单项查询」按钮与独立结果框，点哪类只查哪类、结果只写自己的框（按文档主字段逐项「字段: 值」列出，其他字段保留）；原「下拉类型 + 查询所选数据」按钮保留，用于以混合 JSON 查看完整原始响应。

## 二、目录结构

```
version.json                               # 版本号唯一真相源（versionName/versionCode/历史）
app/build.gradle.kts                       # 构建时读取 version.json，不硬编码版本号
app/src/main/
├── assets/ring-config.json                 # BLE UUID 与超时/分包配置
├── assets/help/ring_help.json              # 按钮帮助文档（由同步脚本生成，勿手改）
├── assets/version/version-history.json     # 版本历史（由 bump-version.cjs 生成，勿手改）
├── java/com/longvon/android_sdk_demo/
│   ├── RingManager.kt                      # SDK 封装层：配置加载/生命周期/命令/日志桥接
│   ├── MainActivity.kt                     # 测试面板：权限、按钮状态色、设备列表、? 入口
│   ├── HelpDocRepository.kt                # 读取 assets 帮助文档
│   ├── HelpDialog.kt                       # 按钮帮助弹窗
│   ├── VersionInfoDialog.kt                # 版本信息详情弹窗（戒指/SDK/Demo）
│   ├── VersionCatalogRepository.kt         # 读取版本历史快照
│   ├── VersionHistoryDialog.kt             # 版本历史弹窗
│   ├── L10n.kt                             # 中英文文案映射与语言持久化
│   ├── WaveformChartView.kt                # 自绘动态折线图（HR/SpO₂/运动量/PI 四色曲线，支持全屏）
│   └── TerminalLogDialog.kt                # 独立终端风格日志窗口（着色/复制/清空）
├── res/layout/activity_main.xml            # 首页模块导航 + 二级页面 + 数据面板 + 悬浮日志
├── res/layout/dialog_terminal.xml          # 终端窗口布局
├── res/layout/dialog_help.xml              # 帮助弹窗布局
├── res/layout/dialog_version_info.xml      # 版本信息弹窗布局
├── res/layout/dialog_version_history.xml   # 版本历史弹窗布局
├── res/values/strings.xml                  # 应用名
└── AndroidManifest.xml                     # 蓝牙/定位权限 + Activity 声明
docs/
├── help_entries.json                       # 人工维护的功能说明目录（新增按钮时在此追加）
├── SDK开发帮助文档.md                       # 自动生成的完整开发帮助文档
├── DEMO_CHANGELOG.md                       # 自动生成的 Demo 更新日志
├── MATEYOU-SDK-渠道技术团队接入说明.md     # 对外版：新版 SDK 差异、能力边界与接入步骤
├── 新版SDK差异与Demo文档导览.md            # 文档导航与版本差异索引
└── archive/                                # 历史版本（对接总览 v1.x / 真机调试报告），仅供追溯
scripts/
├── sync-help-docs.cjs                      # 从 SDK 源码同步命令字节/签名并生成文档
└── bump-version.cjs                        # 版本号递增与版本产物同步
```

## 三、怎么跑

1. 用 Android Studio 打开本项目（需 Android SDK Platform 36、JDK 17+）。
2. 手机开启蓝牙与定位，用数据线连接并打开 USB 调试。
3. 点 Run 安装到手机（minSdk 29，即 Android 10 及以上）。
4. 确认 `ring-config.json` 中的三个 UUID 与你的戒指一致（服务 `8653…`、广播 `8ec9…` 是两个不同的值）。

## 四、操作顺序

```
① 首页状态卡下方即是「会话控制」：申请权限 → Open 蓝牙 → 扫描 30s（无需进二级页）
② 扫描结束自动决策：仅 1 台自动连接；多台优先自动连最近用过的；全为新设备则点列表连接
   手动点任意设备：先断开当前设备再连接目标（设备切换）；也可用 connect_mac 直连
③ 首页点模块卡片进入二级页面，在页面内点按钮测试；右→左滑动或点 ← 返回首页
④ 底部数据面板查看单次详情 / 动态图表，以及 SDK 调用路径（首页无滑动手势，防误退）
```

### 多戒指工程调试（1.13.22 起，给渠道开发）

同一 App 内对**多台戒指分别走完整流程**（扫描→连接→绑定→测量/采集→上传），用于渠道技术团队真机验收。

**设备选择原则（1.13.31 起）**：戒指按**当前已连接 + 本次蓝牙扫描真实发现的设备**选择，**不永久固定连某一台**；设备列表只在本次会话有效，**重启 App 后清空**，需重新扫描。档案（绑定/测量/上传次数）仍按 MAC 持久化保留。

- **「扫描/连接戒指」**：华为/小米穿戴风格的设备选择——扫描前先列出当前已连接戒指（对齐老 Android `getConnectedRing` / 新 iOS `retrieveConnectedPeripherals`，戒指被系统连上时不广播也能点选），再列出周围**所有** BLE 蓝牙设备（**1.13.31 起已放开过滤限制**，不再按 UUID/名称拦截）。疑似戒指（广播 UUID `8ec9000a…` / serviceData / 广播名 V19/Ring/V19_HRV/MATEYOU）标注「戒指」并优先排序，手环、耳机、手机等标注「设备」排在后面，由渠道开发自行辨认点选。点选任一台即切换连接，不永久固定连某台；列表为空时提示让戒指进入广播态后重新扫描。
- **扫描排障日志**：设备选择弹窗把每条 BLE 广播写入 `V19DIAG`，标签为 `PICKER_ADV`（名称/MAC/RSSI/uuids/serviceData/是否命中）；未发现目标戒指时用 `adb logcat -d | grep PICKER_ADV` 查看周围所有广播的真实特征，确认戒指到底有没有广播。
- **诊断工具数据面板**：「诊断:无过滤扫描12s」发现的设备除写入日志外，同时回显到底部数据面板（名称/MAC/RSSI/广播 UUID，最近 3 台 + 累计台数）；面板高度有限，完整列表看日志。
- **手动 MAC 入口已移除**：App 内不再有「手动输入 MAC」「手动添加戒指」入口。戒指固件**常态不广播**，扫描经常 0 台属正常现象；请让戒指进入广播态（刚开机 / 长按功能键 / 从充电盒取出）后重新扫描。扫描 0 台时仍保留「直连上次设备」兜底。
- **切换策略**：点设备列表任一台的按钮即切换——自动断开当前戒指再连目标，列表保留全部戒指；切换会中止上一台在途测量并清理结果展示，避免数据串台。任一时刻只连一台（BLE 单连接策略）。
- **每台戒指独立档案**：按 MAC 持久化「已绑定 / 测量次数 / 上传次数 / 最近上传结果」，显示在设备按钮第二行，切换不丢失。采集与上传都取当前 `connectedId`，数据不会串到别的戒指；上传/历史同步进行中不建议切换。
- 推荐顺序：① 扫描/连接戒指列出设备 → 让戒指进入广播态后重扫 → ② 点某台连接 → ③ 云端绑定戒指 → ④ 测量/实时采集 → ⑤ 历史同步上传 → ⑥ 点另一台按钮切换，重复 ③–⑤。

- **权限**：Android 12+ 申请 `BLUETOOTH_SCAN/CONNECT`；Android 11 及以下申请定位且需打开定位开关。
- **系统蓝牙开关（SDK 0.4.3+）**：「Open 蓝牙」按钮颜色实时反映**系统蓝牙实际开关**——开启为绿色、关闭为橙色（点击仍会弹系统开启授权框）。状态由 SDK 统一 API `getBluetoothState` / `requestEnableBluetooth` / `onBluetoothStateChange` 驱动，Demo 不再自行注册系统广播；系统下拉栏切换蓝牙时按钮颜色也会跟随刷新。Android 13+ 不能静默开启蓝牙，授权框不可绕过。
- **设备电量**：连接成功后自动调用 `getBattery()`（`AA 0D 00`）一次，顶部状态条显示 `percent`、电压和充电状态；点「电量 getBattery」可手动刷新。断开或重建 SDK 后电量复位为 `--`。
- **版本信息**：连接成功后自动调用 `getDeviceInfo()`（`AA 64 00`）一次，顶部显示「戒指固件 / SDK 0.4.8 / Demo 当前版本」摘要（版本由 `version.json` 运行时读取）（Demo 版本由 `version.json` 提供）；点摘要或「版本信息」按钮打开详情弹窗，集中查看固件字段 `firmware0..3`、SDK 版本（来自 `package.json` 同步元数据）、Demo 版本（`versionName/versionCode`）以及 `fwRevStr` 来源说明。`AA 73 00` 在当前真机返回拒绝帧 `AA73FE`（errorCode=254，设备未开启/不支持），弹窗与数据面板给出中文原因并回显 AA 64 00 / GATT DIS 已读版本；断连后戒指版本清空，重新连接自动读取。
- **连接优先级（0.2.7）**：「01 会话控制」新增「连接优先级 setConnectionPriority」按钮，三档选择 HIGH（高吞吐低延迟）/ BALANCED（默认）/ LOW_POWER（低功耗），对应 SDK `RingSdk.setConnectionPriority(level)`，底层走 `BluetoothGatt.requestConnectionPriority()`。建议开实时流/OSA 持续监测前设为 HIGH。
- **DIS 版本直读（0.2.7）**：「02 设备信息与时间」新增「DIS版本直读 getDeviceInfoStrings」按钮，直读 GATT 标准 DIS 服务（`0x180A`）的 `0x2A26/0x2A27/0x2A28` 固件/硬件/软件修订字符串，结果写入版本信息弹窗的 DIS 段落（弹窗内也有「读取DIS版本」按钮）。与 `0x64` 命令的 4 段整数来源不同，二者不可互相冒充。
- **单次命令**：电量、版本、设备信息、时间、校时、心率、血氧、加速度、体温、快检、活动数据等。呼吸率 `AA 5C 00` 在当前真机固件返回 `AA5CFE`（errorCode=254），HRV 与触摸在当前真机同样受限，Demo 已从实时测量区移除这三个按钮，SDK 命令能力保留。快检为固件内置 60 秒流程，Demo 用专用弹窗连续请求 `AA D6 00`，逐行显示心率/血氧/运动并支持随时关闭。
- **历史**：心率 `0x11`、血氧 `0x21`、温度 `0x36`、OSA/模式历史，多包自动收齐；0.3.10 新增「心率原始历史 0x8A (RRI)」按钮，读取 14 字节头 + N×2 字节小端 RRI，可在「历史数据同步上传」勾选后按官方 `baseDataRecord type=5` 每样本单值上报（首轮 1479 条，1.10.12 正式包复验 1543 条，均 code=200）。
- **数据流**：「开启实时流」在真机固件 01.08.05 上不能直接走单条 `AA 85 01`——固件不回 ACK，会等满 `COMMAND_TIMEOUT`（SDK 软复位、保持 GATT 连接）；Demo 已改为走 SDK 已验证的 OSA 兼容会话：`AA EE 00` → `AA 85 01`（`startOsaRealtime`），「停止实时流」走 `AA 85 02` → `AA ED 00` 无 ACK 写入（`stopOsaRealtime`），点击后数据持续输出到四色曲线与日志，不再报错。绿光流走 `startGreenLight/stopGreenLight`（不走 request），提供 50Hz / 100Hz 两档（`AA DD 32` / `AA DD 64`，SDK 另支持 25Hz）；绿光是 `kind=greenLight` 的 u32 原始 ADC 样本，数据面板显示前几个值、图表用独立绿光单曲线自适应绘制（不混入 HR/血氧四色曲线）。SDK 协议只有绿光采集 `0xDD`，**没有红光流命令**（`0xDE` 是解绑）。**停止绿光流会按设计主动断开 GATT**（三端一致，SDK 不触发内建自愈）；Demo 在停止成功后自动重连最近设备并恢复会话，之后可继续其他测量，渠道 App 需在自己的 `stopGreenLight` 回调里主动 `connect`。OSA 持续监测走同一 `startOsaRealtime/stopOsaRealtime` 独立方法。
- **断连自动恢复（0.2.9）**：非主动断连（对端断开 / 信号丢失 / GATT 异常）时自动用最近连接目标重连，递增退避 1s→2s→4s、最多 3 次；主动点「断开连接」或「重建实例」不会触发。命令超时与偶发脏包已在 SDK 层软复位、不再走到断连路径，因此测量/普通命令超时不再掉线。
- **呼吸率长超时（0.2.9）**：呼吸率 `0x5C` 与心率/血氧同属数十秒连续测量，已纳入 `measurementTimeoutMs`（默认 75 秒）。此前误用普通 10 秒超时导致呼吸率测完必断连，本次修复。
- **测量与 249**：心率/血氧/呼吸率/体温/快检测量期间会连续回传 `249`（功能正常、正在测量）。SDK 将其标为 `status=measuring`、保留 `values.measurementStatus=249` 供弹窗显示，并过滤掉被污染的读数；弹窗只推进进度条，等真实读数到达、`request` 完成后才显示数值。连续 249 不会提前结束测量。
- **测量失败语义**：测量回包为失败状态时，弹窗直接显示**错误码与 SDK 解码的语义**（如 `错误码 247：戒指被平放`），不再只显示笼统的「设备返回失败」——真机测试中 247 平放曾被误读为 App 故障。
- **扫描零结果自动直连**：30 秒扫描未发现任何广播时，若有历史连接 MAC 且当前未连接，Demo 会自动直连上次设备（日志标记 `[自动直连]`），让用户无感恢复；只有没有历史 MAC、已连接其他设备，或自动直连也失败时才弹排查指引（充电盒内 / 平放未佩戴 / 广播弱），指引内仍可手动「直连上次设备」。真机验证过「戒指不广播但直连 500ms 就绪」的情况。SDK 0.2.9 扫描还增加设备名前缀（V19/Ring）与 ServiceData UUID 兜底命中，缓解固件广播内容变化导致的漏扫。
- **测量结束清理**：测量 `request` 完成（拿到最终回包）即代表固件测量已自然结束，此时**不再自动补发 stopMeasurement，保持连接不断开**——真机固件对测量结束后的 `0x70` 停止命令常不回 ACK，自动补发会等满超时触发 `COMMAND_TIMEOUT` 并被 SDK 物理断开 GATT（即"每次测完就断连"的根因）。测量中需要中止时：点「停止当前测量」或「关闭并中止测量」会先断开连接立即取消在途测量，再自动重连并补发停止命令（此路径固件处于测量中，会正常回 ACK）；结果页打开时点「停止当前测量」或「知道了」则直接关闭并释放按钮。SDK 的停止类型覆盖心率(1)、血氧(2)、呼吸率(3)、RRI/HRV(4)、快检(6)；加速度、触摸、体温没有专用停止类型，中断时通过断开重连终止会话。
- **OSA 持续监测（0.2.6）**：「开启OSA持续监测(10h)」调用 SDK 独立方法，内部按 `AA EE 00` → `AA 85 01` 开启，默认 10 小时到点自动关闭；「停止OSA持续监测」按 `AA 85 02` → `AA ED 00` 无 ACK 写入关闭，避免固件不回 ACK 导致超时断连。结束原因通过 `onOsaRealtimeEnd` 回调区分为 `auto/manual/disconnected`。OSA 页面仅保留这两个会话操作与说明入口，不再暴露进入/退出、当前模式、模式历史与状态读取按钮。
- **固件版本 fwRevStr（重要）**：根据 `MATEYOU-SDK/docs/SDK_API对外接口文档.md`，`fwRevStr` 是**数据上传接口的 HTTP Header**（服务端转换为 `firmwareVersion`），其值来自云端已绑定设备列表 `POST /api/system/sdk/devInfo/myDevList` 的 `data[].fwRevStr`；它不是 BLE 命令返回值。本机「版本 getVersion」下发 `AA 73 00`，按 v19app《安卓源码功能对照与SDK缺口》只对应 GATT DIS 软件版本 0x2A28 且明确标注「不等价」，当前真机固件返回拒绝帧 `AA73FE`（errorCode=254，设备拒绝/功能未开启），不是超时、断连或取值错误；Demo 会同时回显 AA 64 00 与 GATT DIS 已读版本。需要固件版本时，应先在 v19app 点「刷新」取得 `fwRevStr`，再用于 `queryFirmware()` 与上传 Header；空版本号会触发服务端 `TooManyResults(500)`。本 Demo 1.10.14 已提供账号密码登录（凭据由使用方自行填写、App 不内置演示账号/密码、本地 RSA 加密）、统一 Token 会话与退出登录，并通过 SDK 0.3.12 的 `RingHistoryUploader` 提供六类历史数据读取上传；但不含云端设备列表查询，因此仍不展示 `fwRevStr`；上传 Header 的固件值使用本 Demo 已读取的同源固件版本。
- **危险操作**：飞行模式、解绑、恢复出厂，测试时谨慎。

### 模块导航与数据面板

- **六阶段调试流程（1.13.4 起）**：首页常驻「01 会话控制」区（权限 / Open / 扫描 / 停止 / 断开 / 重建 / 连接优先级 + 设备列表），其余模块按工程人员调试动线分为六个阶段；编号保留原模块 ID（测量模式入口移除后 10 空缺），其余与二级页 section 标题、帮助目录一致：
  - **01 连接与准备**：02 诊断工具、03 版本管理
  - **02 设备识别**：04 设备信息与版本
  - **03 实时采集**：05 实时测量、06 数据流、07 OSA监测
  - **04 历史数据**：08 活动与历史、09 睡眠监测
  - **05 设备控制**：11 高级命令、12 设备动作（谨慎）
  - **06 平台对接**：13 云端设备管理、14 渠道数据获取
  - 此前隐藏的「活动与历史」已恢复首页入口；「测量模式」首页卡片已移除，SDK 能力与帮助词条保留但不再从首页直达。07 OSA监测页只保留持续监测开启/停止，进入/退出 OSA 与状态读取按钮已移除，模式历史仍在活动与历史页保留。二级页 section 标题编号带 tint 色标，便于按编号定位；首页提示给出建议操作顺序。
- **页面手势**：二级页面手指由右向左滑动即可返回首页（与左上角 `←` 等效）；首页不监听滑动手势，防止误滑退出。手势仅观察事件不拦截，按钮点击、垂直滚动、弹窗交互都不受影响。
- 首页顶部新增与二级页同款页眉：标题 + 右上角语言 / 日志图标按钮 + 循环科技光影（配色不变），首页底部的中英文切换与日志文字按钮已移除；「日志终端」悬浮按钮暂时隐藏，日志入口统一收口到页眉终端图标。
- 二级页右上角语言 / 日志按钮使用统一简洁图标（地球、终端）与规范圆角底板，修复原先复用帮助图标导致的低对比度、形状不规则问题；页眉在保持深蓝→青绿配色不变的前提下加入循环科技光影，随页面可见性启停（首页与二级页各自独立启停）。
- **顶部安全区适配（挖孔/刘海/灵动岛）**：App 主动 edge-to-edge，并把「状态栏 + 挖孔」的顶部 inset 叠加到首页与二级页两套页眉的 `paddingTop`——深色渐变继续延伸到状态栏和前置摄像头区域后面，返回按钮 / 标题 / 图标按钮全部落在安全区内；左右与底部 inset（横屏角切、全面屏手势条）叠加到根容器。方案对直板挖孔、宽刘海、灵动岛药丸、曲面角切、Android 8~16 行为一致（targetSdk 35+ 的强制 edge-to-edge 由本方案主动接管）。跨端提示：uni-app x / iOS 侧对应能力是 `safe-area-inset-top`（CSS env）与 UTS `uni.getWindowInfo().statusBarHeight`，鸿蒙 NEXT 同走 safe-area 体系。
- 单次数据（电量 / 版本 / 测量 / 历史等）完成后，底部面板显示回包字段、原始帧与时间；按钮右侧「?」仍可打开完整帮助。
- 连续数据（实时流 / OSA 持续监测）的 `0x85` 回包进入自绘动态折线图：**绿色 HR / 橙色 SpO₂ / 紫色 运动量 / 青色 PI** 四条曲线，各自按量纲归一化，图例显示当前值；数据面板标题栏支持「全屏 / 窗口」切换（返回键优先退出全屏），环形缓冲持续滚动；日志窗口内容保持不变。
- 面板固定展示当前按钮的 SDK 调用路径、方法签名、命令字节与介绍，内容来自随 SDK 同步的帮助文档元数据。
- 面板右上角可折叠。实时流与 OSA 持续监测的图表只显示设备真实 `0x85` 回包，Demo 不再提供本地模拟波形入口。

### 中英文切换

- 首页或二级页页眉右上角的语言图标按钮切换；状态、模块名、按钮、图例、数据面板标题与 SDK 调用标签同步更新。
- 不调用系统 locale 切换，避免 Activity 重建断开 BLE 会话；语言选择保存在 SharedPreferences。
- 帮助文档正文由 SDK 源码同步生成，保持中文原文（方法签名与命令字节不受语言影响）。

### 版本管理

- `version.json` 是 Demo 版本号唯一真相源：`versionName` / `versionCode` / 发布记录。`app/build.gradle.kts` 在配置阶段直接读取，不再硬编码版本号。
- 首页「03 版本管理」二级页提供三个按钮：「版本详情」打开戒指 / SDK / Demo 详情弹窗；「版本历史」展示每次递增的版本号、日期、摘要与变更明细；「刷新戒指固件」重新下发 `AA 64 00` 更新固件字段。
- 版本历史在构建时由脚本写入 `app/src/main/assets/version/version-history.json`，App 只读取不修改；中英文摘要/变更均可在 `version.json` 中维护，英文缺失时回退中文。
- 每次 SDK 或 Demo 内容更新都必须递增版本：
  ```bash
  # 默认 patch，推荐同时写明本次变更
  node scripts/bump-version.cjs --type patch --message "修复;优化" --message-en "Fix;Improve"
  # 新增能力用 minor，破坏性变更用 major
  node scripts/bump-version.cjs --type minor --summary "新增能力" --summary-en "New capability"
  # 只重新生成产物、不递增
  node scripts/bump-version.cjs --sync-only
  # 校验版本产物是否与 version.json 一致
  node scripts/bump-version.cjs --check
  ```


- 脚本会同步更新 `version.json`、运行时版本目录和 `docs/DEMO_CHANGELOG.md`；构建包版本随之变化，未递增版本的改动不应交付。

### 按钮状态颜色

页面顶部有状态图例；按钮颜色按当前状态自动变化：

| 颜色 | 含义                       |
| -- | ------------------------ |
| 蓝色 | 可操作（权限就绪、设备可连接、命令可执行）    |
| 橙色 | 正在执行（扫描中、连接中、命令/测量进行中）；「Open 蓝牙」按钮专指系统蓝牙关闭、点击可请求开启 |
| 绿色 | 已连接 / 操作成功 / 权限已就绪       |
| 灰色 | 当前不可用（未连接戒指、权限缺失、数据流已停止） |
| 红色 | 危险操作，或操作失败后的短暂提示         |
| 紫色 | 数据流已开启（实时流 / 绿光流）        |

同一时刻只允许一条命令按钮处于橙色执行态，其余命令按钮自动置灰，避免并发命令互相干扰。

### 独立日志窗口

「日志终端」悬浮按钮当前暂时隐藏（布局中标记 `gone`，拖拽吸附逻辑保留，需要时改回 `visible` 即可）。日志入口统一收口到页眉右上角的终端图标按钮，首页与二级页均可打开。窗口模仿 Linux/macOS 控制台：深色背景、等宽字体、`tail -f` 标题、底部 shell 提示符。

**语义分类着色**（参照 ANSI 控制台配色，按命令类型区分）：

| 类别             | 颜色   | 示例                       |
| -------------- | ---- | ------------------------ |
| `→` 命令下发       | 青色   | `→ 电量 getBattery AA0D00` |
| `←` 回包/数据      | 蓝色   | `← 实时快照: …`              |
| `✓` 成功         | 亮绿   | `✓ open 成功`              |
| `✗` / 失败 / 超时  | 红色   | `✗ 连接失败: …`              |
| `○` 提示/无数据     | 黄色   | `○ 无返回包`                 |
| `[包]` 协议解码     | 紫色   | `[包] battery/data …`     |
| `[状态]` 会话状态    | 亮白加粗 | `[状态] ready`             |
| `[诊断]` 诊断/对比   | 洋红   | `[诊断] 无过滤扫描…`            |
| `[SDK:x]` 内部日志 | 暗灰   | `[SDK:scan] …`           |
| `[ERROR]` 结构化错误 | 红色   | `[12:30:01.234][ERROR][SDK:protocol] decode failed …` |
| `[WARN]` 结构化警告 | 黄色   | `[12:30:02.001][WARN][SDK:reconnect] attempt=1 …` |
| HEX 帧          | 琥珀色  | `AA 0D 00`、`AA8501`      |
| MAC 地址         | 蓝色   | `DF:1D:22:39:6B:0B`      |

行首符号与 `[标签]` 使用加粗提示色模拟 shell 提示符；窗口顶部提供颜色图例并随中英文切换；正文支持长按选择复制片段。支持：

- 自动滚动到最新一行；
- `all / warn+err / sdk` 按钮循环切换筛选：全部、仅 WARN+ERROR、仅 SDK 日志；筛选只影响显示，原始日志仍保留，可随时切回；
- `copy` 复制全部日志（不受筛选影响，便于完整取证）；
- `clear` 清空当前日志；
- 仅通过右上角 `×` 关闭，避免查看日志时误触外部；
- SDK 0.4.1 起结构化日志走 `setLogSink(entry)`：每行带毫秒时间戳与 `DEBUG/INFO/WARN/ERROR` 级别，行首形如 `[12:30:01.234][ERROR][SDK:protocol]`；同时写入 logcat，便于 `adb logcat` 取证；
- 老 `onLog(scope, message)` 保留兼容但不再重复订阅，避免同一条日志显示两次；
- 渠道 App 可在自己的代码里调用 `sdk.logEvent(level, scope, message)`，把业务事件写进同一条时间线；Token / 密码 / accessSecret 字段会脱敏。

主页面不再内嵌日志区，日志内容与原实现保持一致，最近 300 行会保留在窗口中。Activity 销毁时会释放 SDK/GATT、扫描器、Handler 和弹窗，避免戒指被旧实例占死。

### 按钮帮助与开发帮助文档

每个操作按钮右侧有蓝色圆形「?」图标，点击弹出该按钮的功能介绍、SDK 调用签名、协议命令（含 OSA 组合命令）、参数、回包、注意事项和使用建议。文档内容不在 App 代码里硬编码，而是运行时从 `assets/help/ring_help.json` 读取。

文档维护流程：

1. 人工说明统一维护在 `docs/help_entries.json`，每条以按钮文字作为 `id`（如 `电量 getBattery`）。
2. 运行同步脚本：
   ```bash
   node scripts/sync-help-docs.cjs
   ```
   脚本从 `../MATEYOU-SDK` 的 `RingProtocol.kt`、`RingSdk.kt` 以及 Demo 的 `RingManager.kt` / `BleDiagnostic.kt` 解析命令字节和方法签名，自动生成 `assets/help/ring_help.json` 与 `docs/SDK开发帮助文档.md`；人工说明不会被覆盖。
3. SDK 调整命令或方法后，重新运行一次脚本即可同步全部按钮说明，无需改 App 代码。
4. 校验文档是否过期：
   ```bash
   node scripts/sync-help-docs.cjs --check
   ```
5. 脚本会把 SDK 中尚未加入帮助目录的命令列在 `undocumentedSdkCommands` 和 Markdown 末尾，新增命令不会漏掉。

## 五、读懂日志

- `→` 表示下发命令（后跟十六进制字节），`←` 表示收到回包。
- 角标含义：`[OK]` 成功、`[failure]` 失败、`[未佩戴]`/`[无数据]`/`[测量中-进度]` 是进度不是最终结果、`[空]` 无历史。
- 会话级错误（`COMMAND_TIMEOUT`、`PROTOCOL_ERROR`、断开等）需要断开重连后重试，不要重复补写命令。
- `onPacket` 会收到所有包（含进度包），界面日志因此比单次命令的结果更"啰嗦"，属正常。

## 六、真机联调关注点（来自 SDK 联调清单）

以下四项是协议待确认开关，确认后**只改 `ring-config.json`、不改代码**：

| 配置项                  | 当前值       | 备选              | 判定方法                            |
| -------------------- | --------- | --------------- | ------------------------------- |
| `temperatureCommand` | 81 (0x51) | 15 (0x0F)       | 下发体温命令看是否返回有效温度；0=进度、1=未佩戴都不是结果 |
| `writeType`          | write     | writeNoResponse | 写失败或无响应时切换重试                    |
| `historyLengthMode`  | payload   | total           | 历史长度对不上导致缺包/乱序时切换               |
| `historyLayout`      | raw       | byte-length     | 元数据格式确认前只保留原始字节                 |

## 七、从 Demo 到正式 App

- 保留 `RingManager` 的封装思路（单实例、回调主线程、逐包检查 status）。
- 把按钮式测试替换为业务流程页面；当前「账号密码登录」的账号/密码由使用方自行填写，App 不内置演示凭据，提交后换取 Token（参考 `LongvonSDKAndroid/APP_API_DOC.md`，App mLogin 推荐、SDK get-token 兼容）。Token 通过 `CloudSession` 持久化，绑定/解绑/上传/OTA 查询统一从 `CloudSession.snapshot()` 读取；「退出登录」只清本机 Token 与有效期，云端设备绑定保持不变。睡眠/上传流程见 `docs/archive/SDK-Demo对接总览-v1.10.14.md`；SDK 0.3.12 新增的历史数据同步在「08 云端设备管理 → 历史数据同步上传」中勾选类型后串行读取并上报（注意：云端方法都是阻塞式 HTTP，必须放工作线程）。
- 超时/协议错误统一走 `断开 → 重连 → 重发`，命令队列不会自动续传。
