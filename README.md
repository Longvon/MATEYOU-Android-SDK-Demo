# V19 智能戒指 SDK 测试 Demo

一个基于 `v19-ring-sdk-0.3.12.aar` 的原生 Android 测试 App，用来在真机上验证戒指 SDK 的全部主要能力。采用科技 / 医疗 / 健康管理风格：**首页常驻「会话控制」（权限 / Open / 扫描 / 断开 / 重建 / 连接优先级）与设备列表**，其余 10 个模块以导航卡片呈现（含云端设备管理、高级命令），点击进入二级页面；二级页支持右→左滑动返回首页，首页禁用滑动防误退。单次命令在底部数据面板显示字段详情与原始帧，连续数据（实时流 / OSA）显示动态折线图表；页面同时展示 SDK 调用路径与介绍，并支持中英文一键切换。连接后顶部显示电量与「戒指固件 / SDK / Demo」版本摘要，按钮按状态着色，日志仍在独立终端窗口。扫描按设备数量智能连接（1 台自动连、多台优先连最近用过的），手动点击设备自动切换。新增「版本管理」模块集中查看版本详情与历史；根目录 `version.json` 是版本号唯一真相源，每次更新必须递增版本并记录变更。

## 一、它是什么

- 工程：原生 Android（Kotlin），AGP 9.2.1 / Gradle 9.4.1 / JDK 21。
- SDK：`app/libs/v19-ring-sdk-0.3.12.aar`，通过 `implementation(files(...))` 引入。
- 配置：`app/src/main/assets/ring-config.json`（复制自 SDK 交付包，UUID 需与真实戒指一致）。
- 定位：SDK 功能验证工具，不是正式产品 App；覆盖 BLE/命令测试，并提供睡眠上传、云端绑定、官方 get-token 手动调试入口（凭证由使用者输入，Demo 不内置）。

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
└── DEMO_CHANGELOG.md                       # 自动生成的 Demo 更新日志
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

- **权限**：Android 12+ 申请 `BLUETOOTH_SCAN/CONNECT`；Android 11 及以下申请定位且需打开定位开关。
- **设备电量**：连接成功后自动调用 `getBattery()`（`AA 0D 00`）一次，顶部状态条显示 `percent`、电压和充电状态；点「电量 getBattery」可手动刷新。断开或重建 SDK 后电量复位为 `--`。
- **版本信息**：连接成功后自动调用 `getDeviceInfo()`（`AA 64 00`）一次，顶部显示「戒指固件 / SDK 0.3.12 / Demo 当前版本」摘要（版本由 `version.json` 运行时读取）（Demo 版本由 `version.json` 提供）；点摘要或「版本信息」按钮打开详情弹窗，集中查看固件字段 `firmware0..3`、SDK 版本（来自 `package.json` 同步元数据）、Demo 版本（`versionName/versionCode`）以及 `fwRevStr` 来源说明。`AA 73 00` 已知真机不回包，只在弹窗内二次确认后手动检测；断连后戒指版本清空，重新连接自动读取。
- **连接优先级（0.2.7）**：「01 会话控制」新增「连接优先级 setConnectionPriority」按钮，三档选择 HIGH（高吞吐低延迟）/ BALANCED（默认）/ LOW_POWER（低功耗），对应 SDK `RingSdk.setConnectionPriority(level)`，底层走 `BluetoothGatt.requestConnectionPriority()`。建议开实时流/OSA 持续监测前设为 HIGH。
- **DIS 版本直读（0.2.7）**：「02 设备信息与时间」新增「DIS版本直读 getDeviceInfoStrings」按钮，直读 GATT 标准 DIS 服务（`0x180A`）的 `0x2A26/0x2A27/0x2A28` 固件/硬件/软件修订字符串，结果写入版本信息弹窗的 DIS 段落（弹窗内也有「读取DIS版本」按钮）。与 `0x64` 命令的 4 段整数来源不同，二者不可互相冒充。
- **单次命令**：电量、版本、设备信息、时间、校时、心率、血氧、呼吸、HRV、加速度、触摸、体温、快检、活动数据等。
- **历史**：心率 `0x11`、血氧 `0x21`、温度 `0x36`、OSA/模式历史，多包自动收齐；0.3.10 新增「心率原始历史 0x8A (RRI)」按钮，读取 14 字节头 + N×2 字节小端 RRI，可在「历史数据同步上传」勾选后按官方 `baseDataRecord type=5` 每样本单值上报（首轮 1479 条，1.10.12 正式包复验 1543 条，均 code=200）。
- **数据流**：实时流走 `request`；绿光流走 `startGreenLight/stopGreenLight`（不走 request）；OSA 持续监测走 `startOsaRealtime/stopOsaRealtime` 独立方法。**已知固件行为**：单独发送 `AA 85 01` 固件不回 ACK；SDK 0.2.9 起命令超时改为**会话软复位**（清在途任务、保持 GATT 连接），不再物理断连，Demo 提示改用 OSA 路径（固件仅在 `AA EE 00` 之后才确认 0x85 命令）。
- **断连自动恢复（0.2.9）**：非主动断连（对端断开 / 信号丢失 / GATT 异常）时自动用最近连接目标重连，递增退避 1s→2s→4s、最多 3 次；主动点「断开连接」或「重建实例」不会触发。命令超时与偶发脏包已在 SDK 层软复位、不再走到断连路径，因此测量/普通命令超时不再掉线。
- **呼吸率长超时（0.2.9）**：呼吸率 `0x5C` 与心率/血氧同属数十秒连续测量，已纳入 `measurementTimeoutMs`（默认 75 秒）。此前误用普通 10 秒超时导致呼吸率测完必断连，本次修复。
- **测量与 249**：心率/血氧/呼吸率/体温/快检测量期间会连续回传 `249`（功能正常、正在测量）。SDK 将其标为 `status=measuring`、保留 `values.measurementStatus=249` 供弹窗显示，并过滤掉被污染的读数；弹窗只推进进度条，等真实读数到达、`request` 完成后才显示数值。连续 249 不会提前结束测量。
- **测量失败语义**：测量回包为失败状态时，弹窗直接显示**错误码与 SDK 解码的语义**（如 `错误码 247：戒指被平放`），不再只显示笼统的「设备返回失败」——真机测试中 247 平放曾被误读为 App 故障。
- **扫描零结果自动直连**：30 秒扫描未发现任何广播时，若有历史连接 MAC 且当前未连接，Demo 会自动直连上次设备（日志标记 `[自动直连]`），让用户无感恢复；只有没有历史 MAC、已连接其他设备，或自动直连也失败时才弹排查指引（充电盒内 / 平放未佩戴 / 广播弱），指引内仍可手动「直连上次设备」。真机验证过「戒指不广播但直连 500ms 就绪」的情况。SDK 0.2.9 扫描还增加设备名前缀（V19/Ring）与 ServiceData UUID 兜底命中，缓解固件广播内容变化导致的漏扫。
- **测量结束清理**：测量 `request` 完成（拿到最终回包）即代表固件测量已自然结束，此时**不再自动补发 stopMeasurement，保持连接不断开**——真机固件对测量结束后的 `0x70` 停止命令常不回 ACK，自动补发会等满超时触发 `COMMAND_TIMEOUT` 并被 SDK 物理断开 GATT（即"每次测完就断连"的根因）。测量中需要中止时：点「停止当前测量」或「关闭并中止测量」会先断开连接立即取消在途测量，再自动重连并补发停止命令（此路径固件处于测量中，会正常回 ACK）；结果页打开时点「停止当前测量」或「知道了」则直接关闭并释放按钮。SDK 的停止类型覆盖心率(1)、血氧(2)、呼吸率(3)、RRI/HRV(4)、快检(6)；加速度、触摸、体温没有专用停止类型，中断时通过断开重连终止会话。
- **实时快照**：开启实时流并收到 `0x85` 回包后，点「读取实时快照(同步)」可立即拿到最新一帧（bpm/spo2/motion/PI/状态/接收时刻/原始帧），对应 SDK 的 `getRealtimeSnapshot()`；无需在 `onPacket` 里自行缓存。设备发全 255 停止帧后状态显示"已停止"并保留最后数值，断连后返回 null。
- **OSA 持续监测（0.2.6）**：「开启OSA持续监测(10h)」调用 SDK 独立方法，内部按 `AA EE 00` → `AA 85 01` 开启，默认 10 小时到点自动关闭；「停止OSA持续监测」按 `AA 85 02` → `AA ED 00` 无 ACK 写入关闭，避免固件不回 ACK 导致超时断连；「读取OSA监测状态(同步)」显示是否激活与剩余时间。结束原因通过 `onOsaRealtimeEnd` 回调区分为 `auto/manual/disconnected`。
- **固件版本 fwRevStr（重要）**：根据 `v19sdk/docs/SDK_API对外接口文档.md`，`fwRevStr` 是**数据上传接口的 HTTP Header**（服务端转换为 `firmwareVersion`），其值来自云端已绑定设备列表 `POST /api/system/sdk/devInfo/myDevList` 的 `data[].fwRevStr`；它不是 BLE 命令返回值。本机「版本 getVersion」下发 `AA 73 00`，按 v19app《安卓源码功能对照与SDK缺口》只对应 GATT DIS 软件版本 0x2A28 且明确标注「不等价」，当前真机固件不响应该命令，会 `COMMAND_TIMEOUT` 并断连，这是文档记录的既有缺口，不是取值错误。需要固件版本时，应先在 v19app 点「刷新」取得 `fwRevStr`，再用于 `queryFirmware()` 与上传 Header；空版本号会触发服务端 `TooManyResults(500)`。本 Demo 1.10.14 已提供账号密码登录（凭据由使用方自行填写、App 不内置演示账号/密码、本地 RSA 加密）、统一 Token 会话与退出登录，并通过 SDK 0.3.12 的 `RingHistoryUploader` 提供六类历史数据读取上传；但不含云端设备列表查询，因此仍不展示 `fwRevStr`；上传 Header 的固件值使用本 Demo 已读取的同源固件版本。
- **危险操作**：飞行模式、解绑、恢复出厂，测试时谨慎。

### 模块导航与数据面板

- 首页常驻「① 会话控制」区（权限 / Open / 扫描 / 停止 / 断开 / 重建 / 连接优先级 + 设备列表），另有 8 个模块卡片（按 02–09 连续编号）：设备信息与版本、实时测量、数据流、OSA监测、睡眠监测、设备动作、诊断工具、版本管理。「活动与历史」「测量模式」两模块按需求在首页导航中隐藏，其按钮仍可通过对应二级入口访问。二级页面只显示该模块相关按钮，避免长列表堆叠。
- **页面手势**：二级页面手指由右向左滑动即可返回首页（与左上角 `←` 等效）；首页不监听滑动手势，防止误滑退出。手势仅观察事件不拦截，按钮点击、垂直滚动、弹窗交互都不受影响。
- 首页顶部新增与二级页同款页眉：标题 + 右上角语言 / 日志图标按钮 + 循环科技光影（配色不变），首页底部的中英文切换与日志文字按钮已移除；「日志终端」悬浮按钮暂时隐藏，日志入口统一收口到页眉终端图标。
- 二级页右上角语言 / 日志按钮使用统一简洁图标（地球、终端）与规范圆角底板，修复原先复用帮助图标导致的低对比度、形状不规则问题；页眉在保持深蓝→青绿配色不变的前提下加入循环科技光影，随页面可见性启停（首页与二级页各自独立启停）。
- **顶部安全区适配（挖孔/刘海/灵动岛）**：App 主动 edge-to-edge，并把「状态栏 + 挖孔」的顶部 inset 叠加到首页与二级页两套页眉的 `paddingTop`——深色渐变继续延伸到状态栏和前置摄像头区域后面，返回按钮 / 标题 / 图标按钮全部落在安全区内；左右与底部 inset（横屏角切、全面屏手势条）叠加到根容器。方案对直板挖孔、宽刘海、灵动岛药丸、曲面角切、Android 8~16 行为一致（targetSdk 35+ 的强制 edge-to-edge 由本方案主动接管）。跨端提示：uni-app x / iOS 侧对应能力是 `safe-area-inset-top`（CSS env）与 UTS `uni.getWindowInfo().statusBarHeight`，鸿蒙 NEXT 同走 safe-area 体系。
- 单次数据（电量 / 版本 / 测量 / 历史等）完成后，底部面板显示回包字段、原始帧与时间；按钮右侧「?」仍可打开完整帮助。
- 连续数据（实时流 / OSA 持续监测）的 `0x85` 回包进入自绘动态折线图：**绿色 HR / 橙色 SpO₂ / 紫色 运动量 / 青色 PI** 四条曲线，各自按量纲归一化，图例显示当前值；数据面板标题栏支持「全屏 / 窗口」切换（返回键优先退出全屏），环形缓冲持续滚动；日志窗口内容保持不变。
- 面板固定展示当前按钮的 SDK 调用路径、方法签名、命令字节与介绍，内容来自随 SDK 同步的帮助文档元数据。
- 面板右上角可折叠。真实实时流命令若因固件不回 ACK 超时，可用「演示实时波形」按钮验证图表渲染（明确标注为本地模拟，不是 SDK 读数）。

### 中英文切换

- 首页或二级页页眉右上角的语言图标按钮切换；状态、模块名、按钮、图例、数据面板标题与 SDK 调用标签同步更新。
- 不调用系统 locale 切换，避免 Activity 重建断开 BLE 会话；语言选择保存在 SharedPreferences。
- 帮助文档正文由 SDK 源码同步生成，保持中文原文（方法签名与命令字节不受语言影响）。

### 版本管理

- `version.json` 是 Demo 版本号唯一真相源：`versionName` / `versionCode` / 发布记录。`app/build.gradle.kts` 在配置阶段直接读取，不再硬编码版本号。
- 首页「09 版本管理」二级页提供三个按钮：「版本详情」打开戒指 / SDK / Demo 详情弹窗；「版本历史」展示每次递增的版本号、日期、摘要与变更明细；「刷新戒指固件」重新下发 `AA 64 00` 更新固件字段。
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

| 颜色 | 含义 |
|---|---|
| 蓝色 | 可操作（权限就绪、设备可连接、命令可执行） |
| 橙色 | 正在执行（扫描中、连接中、命令/测量进行中） |
| 绿色 | 已连接 / 操作成功 / 权限已就绪 |
| 灰色 | 当前不可用（未连接戒指、权限缺失、数据流已停止） |
| 红色 | 危险操作，或操作失败后的短暂提示 |
| 紫色 | 数据流已开启（实时流 / 绿光流） |

同一时刻只允许一条命令按钮处于橙色执行态，其余命令按钮自动置灰，避免并发命令互相干扰。

### 独立日志窗口

「日志终端」悬浮按钮当前暂时隐藏（布局中标记 `gone`，拖拽吸附逻辑保留，需要时改回 `visible` 即可）。日志入口统一收口到页眉右上角的终端图标按钮，首页与二级页均可打开。窗口模仿 Linux/macOS 控制台：深色背景、等宽字体、`tail -f` 标题、底部 shell 提示符。

**语义分类着色**（参照 ANSI 控制台配色，按命令类型区分）：

| 类别 | 颜色 | 示例 |
| --- | --- | --- |
| `→` 命令下发 | 青色 | `→ 电量 getBattery AA0D00` |
| `←` 回包/数据 | 蓝色 | `← 实时快照: …` |
| `✓` 成功 | 亮绿 | `✓ open 成功` |
| `✗` / 失败 / 超时 | 红色 | `✗ 连接失败: …` |
| `○` 提示/无数据 | 黄色 | `○ 无返回包` |
| `[包]` 协议解码 | 紫色 | `[包] battery/data …` |
| `[状态]` 会话状态 | 亮白加粗 | `[状态] ready` |
| `[诊断]` 诊断/对比 | 洋红 | `[诊断] 无过滤扫描…` |
| `[SDK:x]` 内部日志 | 暗灰 | `[SDK:scan] …` |
| HEX 帧 | 琥珀色 | `AA 0D 00`、`AA8501` |
| MAC 地址 | 蓝色 | `DF:1D:22:39:6B:0B` |

行首符号与 `[标签]` 使用加粗提示色模拟 shell 提示符；窗口顶部提供颜色图例并随中英文切换；正文支持长按选择复制片段。支持：

- 自动滚动到最新一行；
- `copy` 复制全部日志；
- `clear` 清空当前日志；
- 仅通过右上角 `×` 关闭，避免查看日志时误触外部；
- `[SDK:scope]` 行来自 SDK 自 0.2.4 起提供的 `onLog` 回调，与 Demo 自身日志共用同一窗口。

主页面不再内嵌日志区，日志内容与原实现保持一致，最近 300 行会保留在窗口中。Activity 销毁时会释放 SDK/GATT、扫描器、Handler 和弹窗，避免戒指被旧实例占死。

### 按钮帮助与开发帮助文档

每个操作按钮右侧有蓝色圆形「?」图标，点击弹出该按钮的功能介绍、SDK 调用签名、协议命令（含 OSA 组合命令）、参数、回包、注意事项和使用建议。文档内容不在 App 代码里硬编码，而是运行时从 `assets/help/ring_help.json` 读取。

文档维护流程：

1. 人工说明统一维护在 `docs/help_entries.json`，每条以按钮文字作为 `id`（如 `电量 getBattery`）。
2. 运行同步脚本：
   ```bash
   node scripts/sync-help-docs.cjs
   ```
   脚本从 `../v19sdk` 的 `RingProtocol.kt`、`RingSdk.kt` 以及 Demo 的 `RingManager.kt` / `BleDiagnostic.kt` 解析命令字节和方法签名，自动生成 `assets/help/ring_help.json` 与 `docs/SDK开发帮助文档.md`；人工说明不会被覆盖。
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

| 配置项 | 当前值 | 备选 | 判定方法 |
|---|---|---|---|
| `temperatureCommand` | 81 (0x51) | 15 (0x0F) | 下发体温命令看是否返回有效温度；0=进度、1=未佩戴都不是结果 |
| `writeType` | write | writeNoResponse | 写失败或无响应时切换重试 |
| `historyLengthMode` | payload | total | 历史长度对不上导致缺包/乱序时切换 |
| `historyLayout` | raw | byte-length | 元数据格式确认前只保留原始字节 |

## 七、从 Demo 到正式 App

- 保留 `RingManager` 的封装思路（单实例、回调主线程、逐包检查 status）。
- 把按钮式测试替换为业务流程页面；当前「账号密码登录」的账号/密码由使用方自行填写，App 不内置演示凭据，提交后换取 Token（参考 `LongvonSDKAndroid/APP_API_DOC.md`，App mLogin 推荐、SDK get-token 兼容）。Token 通过 `CloudSession` 持久化，绑定/解绑/上传/OTA 查询统一从 `CloudSession.snapshot()` 读取；「退出登录」只清本机 Token 与有效期，云端设备绑定保持不变。睡眠/上传流程见 `docs/SDK-Demo对接总览-v1.10.14.md`；SDK 0.3.12 新增的历史数据同步在「08 云端设备管理 → 历史数据同步上传」中勾选类型后串行读取并上报（注意：云端方法都是阻塞式 HTTP，必须放工作线程）。
- 超时/协议错误统一走 `断开 → 重连 → 重发`，命令队列不会自动续传。
