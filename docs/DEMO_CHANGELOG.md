# Android SDK Demo 更新日志

> 由 `scripts/bump-version.cjs` 从 `version.json` 生成，请勿手工编辑。版本号唯一真相源：`version.json`。

当前版本：**1.13.64 (124)** · 发布日期：2026-12-10 · 对应 SDK：**0.5.2**

## 1.13.64 (124) — 2026-12-10

- 集成SDK 0.5.2(Q6固件全0自动回退DIS)真机调试版
- EN: Integrate SDK 0.5.2 (Q6 firmware all-zero auto fallback to DIS)

- 集成 SDK 0.5.2 AAR（Q6：AA 64 00 固件段全0时自动回退 GATT DIS 0x2A26，source 标识来源）
- 同步 SDK 0.5.1→0.5.2 patch 版本
- 固件升级地址查询按服务方契约对齐：Header devMac + Body 仅 versionNum（不再传硬件版本）
  - EN: Integrate SDK 0.5.2 AAR (Q6: auto fallback to GATT DIS 0x2A26 when 0x64 firmware segments all zero, source field marks origin)
  - EN: Sync SDK version 0.5.1 to 0.5.2 (patch)
  - EN: Firmware URL query aligned with vendor contract: devMac in Header, versionNum only in Body (no hardwareVersion)

## 1.13.63 (123) — 2026-12-10

- 集成SDK 0.5.1(Q2 RRI单值校验收紧)真机调试版
- EN: Integrate SDK 0.5.1 (Q2 RRI single-value validation)

- 集成 SDK 0.5.1 AAR（Q2：baseDataRecord type=5 RRI 校验收紧为每样本单值整数，拒绝逗号串）
- 同步 SDK 0.5.0→0.5.1 patch 版本
  - EN: Integrate SDK 0.5.1 AAR (Q2: baseDataRecord type=5 RRI validation tightened to single integer per sample, comma-separated values rejected)
  - EN: Sync SDK version 0.5.0 to 0.5.1 (patch)

## 1.13.62 (122) — 2026-12-08

- SDK 0.5.0 红光红外光真机调试版

- 集成SDK 0.5.0 AAR（027红光红外光协议+门面）

## 1.13.61 (121) — 2026-12-08

- SDK 0.4.9 真机测试版

- 集成SDK 0.4.9二进制AAR（含026用户Token单方法）

## 1.13.60 (120) — 2026-12-04

- 版本更新（patch）

- 移除Demo内置渠道联调凭证，改为设置页手工填入
- 源码不再含明文密钥
  - EN: Remove hardcoded channel credentials
  - EN: input via settings, no plaintext in source

## 1.13.59 (119) — 2026-12-04

- 版本更新（patch）

- 修复native排队任务Promise挂起
- 修复主动连新设备失败后被重连回旧设备
- 修复进度转发竞态
- 同步SDK 0.4.8
  - EN: Fix queued-task Promise hang
  - EN: fix reconnect-to-old-device
  - EN: fix progress race
  - EN: sync SDK 0.4.8

## 1.13.58 (118) — 2026-12-04

- 测试版：同步最新 AAR 并真机调试
- EN: Test build: sync latest AAR and device debugging

- 重新构建 SDK AAR 0.4.7
- App 名称 MATEYOU-T
- 命名与帮助文案同步
  - EN: Rebuild SDK AAR 0.4.7
  - EN: App name MATEYOU-T
  - EN: naming and help docs sync

## 1.13.57 (117) — 2026-12-04

- 测试版：重新打包并发布，首次连接友好化验证
- EN: Test build: repackaged for release with friendly first-connection verification

- 重新编译SDK AAR与Demo
- CONNECTING单次上报
- 首次连接配对引导
  - EN: Rebuilt SDK AAR and Demo
  - EN: single CONNECTING report
  - EN: first-pair guidance

## 1.13.56 (116) — 2026-12-04

- 首次连接友好化：连接状态去重与配对引导
- EN: Friendly first connection: dedupe CONNECTING and pair guidance

- SDK去重CONNECTING状态上报
- Demo首次配对引导与系统已连接识别
  - EN: Dedupe CONNECTING state in SDK
  - EN: first-pair guidance and system-connected detection in Demo

## 1.13.55 (115) — 2026-12-03

- 对齐渠道方认证口径：个人 get-token-sdk 增加密码，渠道认证字段与 Token 存储调整
- EN: Align channel auth contract: add password to get-token-sdk, rename channel fields and keep channel token in memory

- 个人认证改为用户唯一标识+密码换取 Token，Header 带 accessKey/accessSecret，移除 appName 输入框
  - EN: Personal auth uses user ID plus password with channel headers
  - EN: appName input removed

## 1.13.54 (114) — 2026-12-03

- 修正 Demo 版本号显示并产出可交付包
- EN: Fix Demo version display and produce a deliverable package

- 首页副标题硬编码 SDK 0.4.3 改为动态读取版本配置
- 重新编译使 SDK 0.4.7 版本资源打包进 APK
  - EN: Home subtitle hardcoded SDK 0.4.3 changed to dynamic version config
  - EN: rebuild so SDK 0.4.7 version resource is packaged into the APK

## 1.13.53 (113) — 2026-12-02

- 版本更新（patch）

- 接入 SDK 0.4.7 AAR：RingCloud 渠道凭证构造必填
  - EN: Integrate SDK 0.4.7 AAR: channel credentials required in RingCloud constructor

## 1.13.52 (112) — 2026-12-01

- 修正体温与体表温度显示顺序
- EN: Fix body temperature and skin temperature display order

- 体温弹窗按真机语义展示：celsius 为体表温度，skinCelsius 为体温；同步帮助词条与验证报告标注，SDK 解析与字段契约不变
  - EN: Temperature dialog now follows real-device semantics: celsius is skin temperature and skinCelsius is body temperature
  - EN: help and validation note updated, SDK parsing and field contract unchanged

## 1.13.51 (111) — 2026-12-01

- 移除首页设备控制下的测量模式入口
- EN: Remove measurement mode card from device control group

- 首页05设备控制分组删除10测量模式导航卡片，分组描述同步为高级命令与设备动作；SDK能力与帮助词条保留
  - EN: Remove the 10 measurement mode card from home device-control group
  - EN: update group subtitle
  - EN: SDK capability and help entries remain

## 1.13.50 (110) — 2026-12-01

- 同步OSA模块首页副标题
- EN: Sync OSA module home subtitle

- 首页OSA监测卡片副标题改为持续监测与实时数据，移除已删除按钮的旧描述
  - EN: Update home OSA card subtitle to continuous monitoring and live data, removing descriptions of deleted buttons

## 1.13.49 (109) — 2026-12-01

- OSA监测页移除底层命令与状态按钮
- EN: Remove low-level command and status buttons from OSA monitor page

- 删除进入OSA、退出OSA、当前模式、模式/OSA历史、读取OSA监测状态五个按钮；OSA页仅保留开启/停止持续监测与说明入口，SDK能力保留
  - EN: Remove enter/exit OSA, current mode, mode/OSA history and OSA status buttons from the OSA monitor page
  - EN: keep only start/stop monitoring and guide entries, SDK capabilities remain

## 1.13.48 (108) — 2026-12-01

- 绿光停流重连结果文案改为回调驱动
- EN: Drive green-stop reconnect message from connect callback

- 修复停止绿光流自动重连提示被固定延时吞掉的问题，改为在连接结果回调里回写数据面板
  - EN: Fix auto-reconnect message being skipped by fixed delay
  - EN: write data panel from actual connect callback

## 1.13.47 (107) — 2026-12-01

- 修复停止绿光流后无法继续测量
- EN: Fix inability to measure after stopping green light stream

- 停止绿光流 SDK 会主动断连且不触发内建重连；Demo 在停止成功后主动重连最近设备并恢复会话，避免后续测量 NOT_READY；同步帮助/README 说明渠道集成需自行 connect
  - EN: SDK disconnects GATT on green-light stop without built-in reconnect
  - EN: Demo now proactively reconnects the last device to resume measurements
  - EN: sync help/README for channel integrators

## 1.13.46 (106) — 2026-12-01

- 数据流新增绿光100Hz测试并修复绿光数据可见
- EN: Add green-light 100Hz test and fix green data visibility

- 数据流页面补充开启绿光流100Hz按钮；绿光原始样本(kind=greenLight)接入数据面板与绿光单曲线图表，解决点击绿光流图表无显示；帮助词条同步，说明SDK仅有绿光0xDD无红光流
  - EN: Add green-light 100Hz button
  - EN: wire greenLight raw samples into data panel and a dedicated single-curve chart
  - EN: sync help, note SDK has only green 0xDD and no red-light stream

## 1.13.45 (105) — 2026-12-01

- 数据流页面删除两个非设备数据入口
- EN: Remove two non-device entries from data stream page

- 数据流页面删除「读取实时快照(同步)」与「演示实时波形」按钮，图表只显示设备真实回包
  - EN: Remove realtime snapshot and local demo waveform buttons
  - EN: chart now shows only real device packets

## 1.13.44 (104) — 2026-11-30

- 修复开启实时流按钮的固件超时
- EN: Fix realtime stream timeout with firmware-compatible path

- 数据流开启实时流改走 AA EE 00 → AA 85 01 固件兼容路径，避免 COMMAND_TIMEOUT
- 停止实时流改走 AA 85 02 → AA ED 00 无 ACK 写入，并同步 OSA 状态
- 更新帮助词条与 README，说明单条 AA 85 01 的设备侧限制
  - EN: Route realtime start through AA EE 00 -> AA 85 01 to avoid COMMAND_TIMEOUT
  - EN: Stop realtime via no-ACK AA 85 02 -> AA ED 00 and sync OSA state
  - EN: Update help and README for the standalone AA 85 01 firmware limitation

## 1.13.43 (103) — 2026-11-30

- 快检改为60秒连续列表弹窗
- EN: Quick check shows 60-second continuous list

- 新增快检专用弹窗：60 秒内连续请求 AA D6 00，每收到一组结果追加一行，显示倒计时与已收条数
- 弹窗按钮在测量中为「关闭并停止快检」，关闭即断开重连中止在途请求；60 秒结束后变为「关闭」
- 帮助词条与 README 同步 60 秒连续快检语义，设备拒绝 AA D6 FE(254) 时立即停止
  - EN: Added a dedicated quick check dialog that issues AA D6 00 continuously for 60 seconds and appends each result as a row with countdown and sample count
  - EN: Dialog button shows Close and Stop during measurement and stops in-flight work via reconnect; after 60 seconds it becomes Close
  - EN: Help entries and README updated for 60-second continuous quick check; AA D6 FE (254) stops the session immediately

## 1.13.42 (102) — 2026-11-30

- 移除实时测量触摸按钮
- EN: Remove touch button from realtime measurement

- 实时测量区移除「触摸 getTouch」按钮，与呼吸率、HRV 一并不再暴露当前固件受限的测量入口
- 帮助词条由 86 项调整为 85 项，运行时帮助资源与 SDK 开发帮助文档同步
- SDK 仍保留 getTouch 命令能力，仅 Demo 界面不再暴露该入口
  - EN: Removed the Touch getTouch button from realtime measurement alongside respiration and HRV because current firmware limits these entries
  - EN: Help entries reduced from 86 to 85; runtime help resources and SDK guide regenerated
  - EN: SDK keeps getTouch capability; only the Demo UI no longer exposes it

## 1.13.41 (101) — 2026-11-30

- 移除实时测量HRV按钮
- EN: Remove HRV button from realtime measurement

- 实时测量区移除「HRV getHrv」按钮，与呼吸率按钮一并不再暴露当前固件受限的测量入口
- 帮助词条由 87 项调整为 86 项，运行时帮助资源与 SDK 开发帮助文档同步
- SDK 仍保留 getHrv 命令能力，仅 Demo 界面不再暴露该入口
  - EN: Removed the HRV getHrv button from realtime measurement alongside the respiration button because both are limited by current firmware
  - EN: Help entries reduced from 87 to 86; runtime help resources and SDK guide regenerated
  - EN: SDK keeps getHrv capability; only the Demo UI no longer exposes it

## 1.13.40 (100) — 2026-11-30

- 移除实时测量呼吸率按钮
- EN: Remove respiration button from realtime measurement

- 实时测量区移除「呼吸率 getRespiration」按钮，避免在当前固件上重复触发 AA5CFE(254) 拒绝
- 帮助词条由 88 项调整为 87 项，运行时帮助资源与 SDK 开发帮助文档同步
- SDK 仍保留 getRespiration 命令能力，仅 Demo 界面不再暴露该入口
  - EN: Removed the Respiration getRespiration button from realtime measurement to avoid repeated AA5CFE (254) rejections on current firmware
  - EN: Help entries reduced from 88 to 87; runtime help resources and SDK guide regenerated
  - EN: SDK keeps getRespiration capability; only the Demo UI no longer exposes it

## 1.13.39 (99) — 2026-11-30

- 呼吸率254拒绝文案与实测说明
- EN: Clarify respiration 254 rejection with wait test

- 呼吸率收到 AA5CFE(254) 拒绝帧时弹窗不再显示「测量完成」，改为「设备拒绝（未开始测量）」
- 拒绝结果增加固件排查提示：设备已明确拒绝，继续等待不会产生测量数据
- 真机实测拒绝后持续监听 75 秒仅有电量包、无呼吸率数据，结论写入帮助词条
- SDK 开发帮助文档与运行时帮助资源同步
  - EN: Respiration AA5CFE (254) no longer shows Measurement Complete; it now states Device Rejected (measurement not started)
  - EN: Rejection result adds firmware guidance: the device refused explicitly, so waiting produces no data
  - EN: Real-device test monitored 75 seconds after rejection and saw only battery packets; conclusion recorded in help entries
  - EN: SDK development guide and runtime help resources regenerated

## 1.13.38 (98) — 2026-11-30

- 设备时间自动回退getTime
- EN: Device time falls back to getTime

- 「设备时间 getDeviceTime」在 AA 52 00 超时后自动回退 AA 52 01，直接展示 Unix 时间戳与本地/UTC 转换时间
- 回退场景在结果弹窗与数据面板注明原命令超时、实际命令与回退来源，不再停在裸「命令失败」
- 利用 SDK 超时软复位保持 GATT 连接，回退命令无需重新连接
- 帮助词条与 SDK 开发帮助文档同步 seq=0/seq=1 真机行为
  - EN: Device Time getDeviceTime now falls back to AA 52 01 when AA 52 00 times out, showing the Unix timestamp and local/UTC conversion
  - EN: Result dialog and data panel state the original timeout, actual command and fallback source instead of a bare command failure
  - EN: SDK soft-reset keeps the GATT connection, so the fallback command needs no reconnect
  - EN: Help entries and SDK development guide synced with the seq=0/seq=1 real-device behavior

## 1.13.37 (97) — 2026-11-30

- 版本254拒绝帧显示中文原因与可用版本
- EN: Show readable 254 rejection with fallback versions

- AA 73 00 返回 AA73FE(errorCode=254) 时，结果弹窗与数据面板显示设备拒绝的中文语义，不再只有裸错误码
- 拒绝帧场景下同步回显 AA 64 00 固件、GATT DIS 固件/硬件/软件修订、SDK 与 Demo 版本
- 版本详情弹窗与手动检测路径更新 254 说明与确认提示，明确不是超时断连或 SDK 解析错误
- README 与帮助词条同步 254 语义，运行时帮助资源重新生成
  - EN: AA73FE (errorCode=254) now shows a readable device-rejection reason in the result dialog and data panel instead of a bare code
  - EN: Rejected version commands now mirror firmware from AA 64 00, GATT DIS firmware/hardware/software revisions, SDK and Demo versions
  - EN: Version dialog and manual 0x73 check explain 254 as a device-side rejection, not a timeout or SDK parsing error
  - EN: README and help entries synchronized; runtime help resources regenerated

## 1.13.36 (96) — 2026-11-30

- 补全数据面板业务闭环;同类按钮结果统一回显
- EN: Complete data panel loop; mirror results for all similar buttons

- 按钮点击后数据面板先显示已触发/已执行状态，不再残留上一次测量提示
- 命令回包、DIS直读、固件刷新、渠道/云端/睡眠异步结果统一回写数据面板
- finishBusy 仅对未回写的异步动作兜底收口，避免重复覆盖详细结果
- 测量中止与设备信息与版本模块帮助词条同步更新
  - EN: Buttons now put the data panel into an explicit triggered/executed state instead of keeping the previous measurement prompt
  - EN: Command packets, DIS reads, firmware refresh and channel/cloud/sleep async results are mirrored to the data panel
  - EN: finishBusy only closes actions that have not written a detailed result, preventing stale text from being overwritten
  - EN: Aborted measurements and Device & Versions help entries are synchronized

## 1.13.35 (95) — 2026-11-30

- 诊断结果回显数据面板
- EN: Show diagnostic BLE data in panel

- 诊断工具点击后数据面板不再停留等待命令数据
- onDevice 与日志同源回显设备名称/MAC/RSSI/广播UUID最近3台及累计台数
- onDone 显示汇总
- 帮助词条与 README 同步
  - EN: Diagnostic results now mirror BLE device name/MAC/RSSI/UUID from logs into the data panel (latest 3 plus total)
  - EN: onDone shows summary
  - EN: help entry and README updated

## 1.13.34 (94) — 2026-11-30

- 会话控制区精简两个按钮
- EN: Remove two session-control buttons

- 首页 01 会话控制移除「仅扫描列全部戒指」「多戒指工程调试说明」按钮及相关专用逻辑
- 保留扫描/连接戒指点选切换流程
- 帮助词条与 README 同步为 88 项
  - EN: Removed 'Scan all rings only' and 'Multi-ring guide' buttons from session controls and their dedicated logic
  - EN: kept picker-based selection and switching
  - EN: help catalog and README updated to 88 entries

## 1.13.33 (93) — 2026-11-30

- 状态栏显示已连接戒指蓝牙名与MAC
- EN: Show connected ring name and MAC in status bar

- 首页状态卡片 tvDashStatus 下新增一行 tvDashDevice,显示已连接戒指的蓝牙名称与 MAC
- 名称优先扫描记录再回退系统名,连接/断开/重连/切语言时随 renderStatusText 统一刷新
  - EN: Added tvDashDevice line under status card showing connected ring Bluetooth name and MAC
  - EN: name falls back from scan record to system name, refreshed on connect/disconnect/reconnect/locale change via renderStatusText

## 1.13.32 (92) — 2026-11-30

- 扫描列表刷新节流
- EN: Throttle picker list refresh

- 设备选择弹窗改为每 1.2 秒刷新一次,按首次发现顺序稳定排序避免信号跳动
- 点选时先停扫描定格列表
- 新设备首次出现仍立即插入
- 帮助文档同步
  - EN: Picker list refreshes every 1.2s with stable first-seen ordering
  - EN: taps stop scan first to freeze list
  - EN: new devices still insert immediately
  - EN: docs updated

## 1.13.31 (91) — 2026-11-30

- 放开蓝牙扫描过滤限制
- EN: Remove BLE scan filter

- 设备选择弹窗不再按 UUID/名称过滤,列出全部 BLE 设备
- 疑似戒指标注并优先排序,任何设备均可点选连接
- 保留 PICKER_ADV 广播日志
- 帮助文档与 README 同步
  - EN: Device picker no longer filters by UUID/name
  - EN: lists all BLE devices with likely-ring tagged and sorted first
  - EN: any device selectable
  - EN: PICKER_ADV logs kept
  - EN: docs updated

## 1.13.30 (90) — 2026-11-30

- 设备选择逻辑对齐三端 SDK
- EN: Align device picker with legacy SDKs

- 设备选择弹窗扫描前加入当前已连接戒指
- 采用无硬件过滤扫描加软件过滤并取三端名称规则并集
- 每条广播写入 V19DIAG PICKER_ADV 日志
- 帮助文档与 README 同步
  - EN: Picker now seeds currently connected rings, uses unfiltered scan plus software filter with unified name rules, logs every advertisement as V19DIAG PICKER_ADV, and updates docs

## 1.13.29 (89) — 2026-11-30

- 移除手动 MAC 入口
- EN: Remove manual MAC entry

- 设备选择弹窗与会话控制区移除手动输入/添加 MAC 入口
- 扫描零结果仅提示进入广播态重扫或直连上次设备
- 帮助文档与 README 同步为按扫描列表选择同类型戒指
  - EN: Removed manual MAC input/add entry from picker and session controls
  - EN: zero-result now only suggests advertising-mode rescan or last-device reconnect
  - EN: docs and README updated

## 1.13.28 (88) — 2026-11-30

- 版本更新（patch）

- 设备选择弹窗改用正确的广播扫描UUID 8ec9000a，与老安卓iOS SDK一致

## 1.13.27 (87) — 2026-11-30

- 版本更新（patch）

- 设备选择弹窗按戒指特性过滤同类型设备，修复手动输入MAC弹窗时序

## 1.13.26 (86) — 2026-11-30

- 版本更新（patch）

- 新增华为小米式设备选择弹窗，扫描列表点选连接

## 1.13.25 (85) — 2026-11-30

- 版本更新（patch）

- 兜底直连成功后补登记设备到列表，确保多戒指切换始终可用

## 1.13.24 (84) — 2026-11-30

- 版本更新（patch）

- 戒指改为扫描发现选择+手动兜底，设备列表不再永久固定

## 1.13.23 (83) — 2026-11-30

- 版本更新（patch）

- 新增手动添加戒指入口+修复扫描状态文字残留，完善多戒指工程调试

## 1.13.22 (82) — 2026-11-30

- 版本更新（patch）

- 新增多戒指工程调试：仅扫描列全部戒指 + 切换策略 + 每台戒指档案

## 1.13.21 (81) — 2026-11-29

- SDK 0.4.4 连接稳定性优化
- EN: SDK 0.4.4 connectivity stability

- 升级: SDK 0.4.4 稳定性优化（拒绝帧/软复位/白名单/HAR门禁）
  - EN: Upgrade: SDK 0.4.4 stability fixes

## 1.13.20 (80) — 2026-11-29

- 品牌名称统一为MATEYOU
- EN: Unify branding to MATEYOU

- 修改: App名称改为MATEYOU开发者平台，项目标题统一为MATEYOU
  - EN: Change: rename app to MATEYOU Developer Platform and unify project titles

## 1.13.19 (79) — 2026-11-29

- 限制结果框高度并预览前20条
- EN: Limit result box height and preview first 20 rows

- 修复:14渠道九类单项结果框大结果撑满屏幕导致后续类别按钮无法访问
  - EN: Fix: channel query result box could overflow screen and hide later dataset buttons

## 1.13.18 (78) — 2026-11-29

- 版本更新（patch）

- 渠道联调:预填ring-channel.local.json渠道密钥到齿轮设置②渠道分组
- 九类健康数据改为各自独立查询按钮+独立结果区按文档字段单项展示
  - EN: Channel debug: prefill channel secrets from ring-channel.local.json into settings group 2
  - EN: nine health datasets now have independent query buttons and result panes with doc field formatting

## 1.13.17 (77) — 2026-11-29

- 版本更新（patch）

- 升级SDK至0.4.3:四端蓝牙开关能力对齐
- Demo改用SDK统一API查询/请求开启/监听蓝牙状态
  - EN: Upgrade to SDK 0.4.3 with four-platform Bluetooth switch API
  - EN: Demo now uses SDK for Bluetooth state/enable/listen

## 1.13.16 (76) — 2026-11-29

- 版本更新（patch）

- 优化:01会话控制Open蓝牙按钮按系统蓝牙实际开关着色区分(开启绿/关闭橙)
- 新增系统蓝牙状态广播实时刷新
  - EN: UI: Open Bluetooth button now reflects real system Bluetooth state (on=green/off=orange) with live state broadcast

## 1.13.15 (75) — 2026-11-29

- 版本更新（patch）

- 修复:01会话控制Open蓝牙在手机蓝牙关闭时无法开启系统蓝牙
- 改为通过ACTION_REQUEST_ENABLE弹系统对话框请求开启,用户同意后再走SDK open
- 扫描/连接路径同步前置检查蓝牙开关
  - EN: Fix: Open Bluetooth button could not turn on system Bluetooth when it was off
  - EN: now requests enable via ACTION_REQUEST_ENABLE then calls SDK open
  - EN: scan path also checks Bluetooth state first

## 1.13.14 (74) — 2026-11-29

- SDK 0.4.2 修复写失败后重连退避链断裂
- EN: SDK 0.4.2 fixes reconnect backoff after write failure

- 升级AAR到0.4.2
- reconnectEpoch与connectEpoch分离,写失败断连不再误伤重连回调
- 契约守卫防回归
- 同步版本文案
  - EN: Upgrade AAR to 0.4.2
  - EN: separate reconnectEpoch from connectEpoch
  - EN: keep backoff alive after write failure
  - EN: add contract guard

## 1.13.13 (73) — 2026-11-29

- SDK 0.4.1 结构化日志接口对接 Demo 日志窗口
- EN: Wire SDK 0.4.1 structured logs into Demo log window

- 升级 AAR 到 0.4.1
- Demo 订阅 setLogSink 并按级别着色
- 日志窗口新增全部/仅问题/仅SDK筛选
- 同步 README SDK 版本
  - EN: Upgrade AAR to 0.4.1
  - EN: subscribe setLogSink with level colors
  - EN: add log filter
  - EN: sync docs

## 1.13.12 (72) — 2026-11-29

- 设置渠道分组补齐获取渠道Token按钮
- EN: Add get-channel-token button in settings channel group

- 渠道分组补充验证码code与uuid字段
- 新增获取渠道Token按钮用username/password/code换取并回写
- 帮助与README同步
  - EN: Add code/uuid fields and get-channel-token button in channel settings
  - EN: sync docs

## 1.13.11 (71) — 2026-11-29

- 云端模块卡片文案同步
- EN: Align cloud module card caption

- 首页云端设备管理卡片副标题移除登录字样,与个人登录入口移入设置保持一致
  - EN: Remove login from cloud module card caption to match moved entry

## 1.13.10 (70) — 2026-11-29

- 个人账号登录入口移入设置
- EN: Move personal login into settings

- 云端设备管理移除账号密码登录按钮
- 常用配置的个人用户认证分组新增登录入口
- 登录前保存当前配置并复用同一登录弹窗
- 帮助与说明同步
  - EN: Remove login from cloud device management
  - EN: add login in personal auth group
  - EN: save settings before login and reuse same dialog
  - EN: sync docs

## 1.13.9 (69) — 2026-11-29

- 修复帮助调用解析告警
- EN: Fix help method resolution warnings

- 帮助同步脚本解析 sdkMethod 时去除末尾括号，消除版本管理与云端设备管理等9条文档同步提示
  - EN: Strip trailing parentheses when resolving help sdkMethod
  - EN: remove 9 unresolved warnings

## 1.13.8 (68) — 2026-11-29

- 设置页拆分个人与渠道认证
- EN: Split personal and channel auth in settings

- 设置页按个人用户/渠道用户分组；个人Token用于绑定上传，渠道Token用于平台数据查询；渠道页默认读取设置中的渠道配置
  - EN: Settings grouped by personal and channel auth
  - EN: separate tokens
  - EN: channel page defaults from settings

## 1.13.7 (67) — 2026-11-29

- 配置界面文案校正：隐藏项说明同步
- EN: Align help text for hidden settings

- 帮助文档校正：Token有效期与上传API地址不可见不可改
- 常用配置调试默认值说明同步
  - EN: Help text aligns hidden TTL/API base and debug defaults

## 1.13.6 (66) — 2026-11-29

- 常用配置收敛：隐藏有效期/API地址，语言改下拉
- EN: Common settings simplified: hidden TTL/API base, language dropdown

- Token有效期与上传API地址从所有用户可见界面隐藏，改用Demo内部固定值
- My-Language改为zh/en下拉，对应中文/英文
- 调试预填appName=MATEYOU、用户唯一标识=13994265662
  - EN: Hide token validity and upload API base from all user-facing UIs
  - EN: My-Language dropdown supports zh/en
  - EN: Debug defaults appName=MATEYOU and user ID=13994265662

## 1.13.5 (65) — 2026-11-29

- 新增右上角齿轮常用配置与 appName 租户归属
- EN: Add gear icon common settings with tenant appName

- 首页/二级页右上角齿轮进入常用配置，录入 appName/用户标识/Token/API/时区并本地保存与回显
- appName 改为必配，去掉 MATEYOU 静默兜底；SDK 空 appName 在绑定/上传前拒绝
- 云端绑定/登录弹窗默认读取统一配置，切换登录模式不再改写租户归属
  - EN: Gear icon opens common settings with persisted appName and cloud parameters
  - EN: appName is required
  - EN: no MATEYOU fallback
  - EN: SDK rejects blank appName
  - EN: Cloud dialogs reuse the tenant config

## 1.13.4 (64) — 2026-11-29

- UI 按工程调试流程重构：六阶段分类与编号统一
- EN: UI restructured into six-stage engineering debug flow

- 首页模块导航从三大业务类改为六阶段调试流程(连接/识别/采集/历史/控制/平台)
- 模块编号与二级页section标题/帮助目录三处统一为01-14,消除08四重复与④⑤混用
- 恢复活动与历史、测量模式两个模块入口
- OSA操作收敛到07模块消除重复
- section标题编号色标与首页流程指引文案
- 首页卡片直接用模块no编号
  - EN: Six-stage debug flow navigation
  - EN: unified 01-14 numbering across cards/sections/help
  - EN: restored hidden modules
  - EN: deduplicated OSA entries

## 1.13.3 (63) — 2026-11-29

- 连接稳定性下沉 SDK：App 端零重连代码
- EN: Move connection stability into SDK: zero reconnect code in App

- SDK AAR 内建自动重连控制器与 MTU 迟到回调守卫，修复重连假ready死循环
- Demo 移除 App 侧自动重连编排，仅展示 SDK 重连状态
- RingConfig 新增 autoReconnect/reconnectMaxAttempts/reconnectBaseDelayMs/reconnectMaxDelayMs
  - EN: SDK built-in reconnect controller and MTU guard
  - EN: App reconnect logic removed

## 1.13.2 (62) — 2026-11-29

- 按产品范围收敛：本版本隐藏血糖功能
- EN: Hide glucose feature per product scope

- 移除高级命令页血糖三按钮与对应帮助词条
- 帮助生成脚本加入隐藏命令清单
- 相关中英文说明同步移除
  - EN: Remove glucose buttons and help entries
  - EN: add hidden-command list to help generator

## 1.13.1 (61) — 2026-11-29

- 原生 Demo 适配 SDK 0.4.0 AAR：依赖升级与构建归档
- EN: Native Demo adapted to SDK 0.4.0 AAR

- app/libs 与 build.gradle.kts 升级到 v19-ring-sdk-0.4.0.aar（已构建归档 + SHA256）
- RingManager.release 补清 onOsaRealtimeData 逐秒回调避免 Activity 泄漏
- MainActivity 新增 OSA 逐秒样本数据面板呈现（800ms 节流）
  - EN: Upgrade to v19-ring-sdk-0.4.0.aar
  - EN: clear onOsaRealtimeData on release
  - EN: show OSA per-second samples in data panel

## 1.13.0 (60) — 2026-11-29

- SDK 0.4.0 全面对齐升级：OSA 逐秒回调四端 + 800ms 节流修复 + 历史同步编排器 + 模块开关 + 血糖进度看门狗 + 上传重试 + DFU 前段

- OSA 逐秒回调 onOsaRealtimeData 上提 UTS 四端；节流 1000→800ms 修复
  - EN: OSA per-second callback on UTS four platforms
  - EN: throttle 1000->800ms fix

## 1.12.1 (59) — 2026-11-27

- 修复渠道模块 section 未参与二级页显隐切换导致常驻显示的问题
- EN: Fix channel section staying visible on all module pages

- 修复 sectionChannel 未加入 allSectionIds 导致渠道页面在所有二级模块常驻显示的 bug

## 1.12.0 (58) — 2026-11-27

- 首页模块导航按三大类分组重排：基础测量/渠道获取/用户上传
- EN: Regroup dashboard navigation into three categories: measurement, channel, upload

- 首页模块导航按三大类分组：① 基础测量功能 ② 渠道 SDK 获取数据 ③ 用户上传数据，每组标题+组内卡片
- 导航卡片全局连续编号（02 起），消除原「08」重复 4 次的问题
- 为模块定义新增 group 归属与 navGroups 分组标题；按钮与二级页面逻辑零改动
- 新增 docs/App功能清单-三大类规划.md 详细功能清单
  - EN: Dashboard navigation regrouped into three categories with headers and module cards
  - EN: Continuous card numbering from 02, removing duplicated '08' labels
  - EN: Added ModuleDef.group and navGroups; buttons and detail pages untouched

## 1.11.0 (57) — 2026-11-26

- 新增渠道数据获取：页面输入机构参数换取渠道Token并查询九类算法结果
- EN: Add channel data access: enter institution params to get channel token and query 9 algorithm datasets

- 新增「渠道数据获取」独立分组：页面输入渠道 API 地址、accessKey/accessSecret、渠道账号/密码、RSA 公钥、用户唯一标识、时间与数据类型
- 新增 ChannelDataClient：渠道 Token 换取（RSA 加密账号密码）+ 九类服务端算法结果查询（心率/体温/血氧/步数/睡眠/压力/OSA/体动量/RRI）
- 支持 lastVersion 增量游标（BigInteger 比较避免精度丢失）、满批续查、仅 HTTPS 且禁止重定向，渠道凭证不落盘不写日志
- CloudRsa 增加 encryptWithKey 支持自定义渠道公钥，保留原有用户 Token 登录行为
- 原有单用户历史数据上传逻辑完全保留，未改动 RingCloud/RingHistoryUploader 路径
  - EN: Add an independent Channel Data section with inputs for channel API base, accessKey/secret, channel account/password, RSA public key, user ID, time and dataset
  - EN: Add ChannelDataClient: channel token issuance (RSA-encrypted credentials) plus 9 server-computed dataset queries
  - EN: Support lastVersion cursor (BigInteger), full-page continuation, HTTPS-only with redirects disabled; credentials never persisted
  - EN: CloudRsa gains encryptWithKey for custom channel keys while preserving user-token login behavior
  - EN: Existing single-user history upload logic is untouched

## 1.10.14 (56) — 2026-11-26

- SDK 0.3.12补OSA逐秒回调
- EN: SDK 0.3.12 adds OSA per-second callback

- SDK 0.3.12在Android AAR新增onOsaRealtimeData逐秒回调与RingOsaRealtimeSample,1s节流
- 仅Android AAR行为变更,其他端仅版本同步
  - EN: SDK 0.3.12 adds onOsaRealtimeData per-second callback and RingOsaRealtimeSample in Android AAR with 1s throttle
  - EN: Android-only behavior change

## 1.10.13 (55) — 2026-11-26

- SDK 0.3.11四端扫描回连优化
- EN: SDK 0.3.11 cross-platform scan and reconnect optimization

- SDK 0.3.11共享核心新增扫描前系统已连接外设找回与默认自动重连
- iOS RingBle补retrieveConnectedPeripherals、无过滤扫描软件过滤与已连接直入服务发现
- 原生Swift Package补有界自动重连
  - EN: SDK 0.3.11 adds shared scan recovery and default auto-reconnect
  - EN: iOS RingBle gains retrieveConnectedPeripherals, unfiltered scan with software filter and already-connected fast path
  - EN: native Swift Package gains bounded auto-reconnect

## 1.10.12 (54) — 2026-11-26

- 历史同步新增心率RRI上传
- EN: History sync adds heart-rate RRI upload

- SDK 0.3.10新增0x8A RRI历史读取与baseDataRecord type=5上传
- 历史同步弹窗自动显示心率历史(RRI)勾选项
- 真机RRI读取23包，首轮上传1479条、1.10.12正式包复验1543条，均code=200
  - EN: SDK 0.3.10 adds 0x8A RRI history read and type=5 upload
  - EN: history sync dialog shows heart-rate checkbox
  - EN: real-device 23 RRI packets, 1479 rows first pass and 1543 rows on 1.10.12 final APK, both code=200

## 1.10.11 (53) — 2026-11-25

- 移除预填演示凭据并全面测试
- EN: Remove prefilled demo credentials and full test pass

- 移除演示账号密码预填
- 正式版登录凭据由用户自行输入
- 全面测试通过
  - EN: Remove prefilled demo credentials
  - EN: credentials entered by user
  - EN: full test pass

## 1.10.10 (52) — 2026-11-25

- 历史上传自动分批与OSA错误明确化
- EN: Auto-batch history upload and explicit OSA errors

- SDK 0.3.9历史上传超过500条自动顺序分批
- OSA校验失败返回明确错误码
- 真机血氧/体温/运动已上传成功
  - EN: SDK 0.3.9 auto-batches history uploads above 500 rows
  - EN: OSA validation returns explicit codes
  - EN: real-device SpO2/temperature/activity uploads succeeded

## 1.10.9 (51) — 2026-11-25

- 修正真机历史帧长度字段
- EN: Fix real-device history frame length field

- SDK 0.3.8修正历史帧长度字段为b[5]，真机14字节头布局可通过校验
- 睡眠Demo上传转换同步修正
- 继续验证五类历史读取上传
  - EN: SDK 0.3.8 reads history length from b[5]
  - EN: real-device 14-byte header now passes
  - EN: sleep upload conversion updated
  - EN: continue five-kind history upload verification

## 1.10.8 (50) — 2026-11-25

- 修复历史同步云端绑定提示
- EN: Improve history sync cloud binding feedback

- SDK 0.3.7透传云端msg
- 同类型设备已绑定时继续按devMac上传并给出最终上传结果
- 修复真机绑定code=500提示不可见的问题
  - EN: SDK 0.3.7 surfaces cloud msg
  - EN: same-type-device binding warning no longer blocks upload
  - EN: fixes invisible code=500 binding error on device

## 1.10.7 (49) — 2026-11-25

- SDK新增历史数据读取上传
- EN: SDK adds history read and upload

- SDK 0.3.6新增RingHistoryUploader，串行读取戒指历史并上传官方云端接口
- 支持睡眠基础/血氧/体温/运动三合一/OSA五类历史，复用CloudSession Token
- 云端设备管理新增历史数据同步上传弹窗与汇总结果
- 帮助81到82条，总览与验证报告同步
  - EN: SDK 0.3.6 adds RingHistoryUploader for serialized ring history read and cloud upload
  - EN: Supports sleep base, SpO2, temperature, activity and OSA history with unified token
  - EN: Cloud device page adds history sync dialog and result summary
  - EN: Help 81 to 82
  - EN: overview and validation report updated

## 1.10.6 (48) — 2026-11-25

- 新增云端退出登录与统一Token会话
- EN: Add cloud logout and unified token session

- 新增CloudSession统一持久化Token与云端配置，所有需要Token的模块从snapshot读取
- 云端设备管理新增退出登录按钮，仅清本机Token与有效期
- 帮助新增退出登录条目并整理Token调用点，帮助80到81条
- 睡眠页与云端弹窗Token状态保持同步
  - EN: Add CloudSession as the single persistent token/config source
  - EN: Add logout button clearing only local token and validity
  - EN: Add logout help and document token consumers, help 80 to 81
  - EN: Keep sleep settings and cloud dialogs token state in sync

## 1.10.5 (47) — 2026-11-25

- 登录弹窗预填演示账号密码并直接提交
- EN: Login dialog prefills demo credentials for direct submission

- 账号密码登录弹窗预填用户提供的演示账号与密码，输入框可见且可修改
- 提交时直接使用输入框当前值进行RSA加密并获取Token
- Token成功后写回云端绑定/上传配置，日志提示可继续后续业务
- 帮助说明标注演示凭据仅用于调试，正式交付前移除
  - EN: Prefill provided demo account and password in login dialog and keep them editable
  - EN: Submit current input values with local RSA encryption and fetch token
  - EN: Write token back to bind/upload settings with follow-up log
  - EN: Help notes mark demo credentials as debug-only and to be removed before production

## 1.10.4 (46) — 2026-11-25

- 云端登录改为账号密码方式
- EN: Cloud login switched to account/password

- 新增本地RSA公钥加密工具，账号/密码明文输入后加密发送，私钥不落客户端
- 按APP_API_DOC实现App mLogin并保留SDK get-token兼容模式
- 自动识别expires_in秒/分钟并统一保存分钟
- 登录弹窗支持登录地址/appName/tenantCode手填，密码不保存
  - EN: Add local RSA public-key helper
  - EN: encrypt account/password before sending
  - EN: Implement App mLogin per APP_API_DOC and keep SDK get-token compatible
  - EN: Auto-detect expires_in seconds/minutes and save minutes
  - EN: Manual login URL/appName/tenantCode fields
  - EN: password never stored

## 1.10.3 (45) — 2026-11-25

- 云端绑定字段可手动输入并补齐官方获取Token流程
- EN: Cloud binding fields editable and official token flow added

- 新增获取用户Token弹窗：accessKey/accessSecret/appName/RSA加密username/tenantCode手动输入，凭证不落盘
- 云端绑定弹窗：devMac/Token/有效期/appName/TimeZone/My-Language可编辑并预览请求
- Token有效期默认按官方文档10080分钟，不再固定60分钟
- 帮助80条与云端说明同步
  - EN: Add manual get-token dialog with one-time credentials
  - EN: Make cloud bind request fields editable with request preview
  - EN: Use official expires_in minutes default 10080
  - EN: Sync help catalog to 80 entries

## 1.10.2 (44) — 2026-11-25

- 按官方 API 文档标注云端接口归属与边界
- EN: Align cloud endpoint labels with the official API document

- 云端设备管理说明按 SDK_API对外接口文档(2026-11-15)区分官方接口(get-token/bindDevByMac/5类上传)与渠道私有接口(removeDev/firmware-update)，帮助条目同步；标注 HTTP 域名与 HTTPS 配置的差异。

## 1.10.1 (43) — 2026-11-25

- 统一新增模块编号与帮助条目 section
- EN: Align new module numbers with help entries

- 云端设备管理 08、高级命令 09、诊断 10、版本管理 11，与首页卡片连续编号一致；帮助条目同步。

## 1.10.0 (42) — 2026-11-25

- 补齐 SDK 未暴露能力：云端绑定/解绑、系统配对、OTA地址查询、高级设备命令
- EN: Expose remaining SDK capabilities: cloud bind/unbind, pairing, OTA path, advanced commands

- SDK 0.3.5 AAR 补齐 RingCloud.unbindDevice/getFirmwareDownloadPath 与 RingSdk.removePairing；Demo 新增云端设备管理、高级命令两个模块，复用睡眠云端配置。

## 1.9.10 (41) — 2026-11-25

- 修复直连/自动重连路径串码显示 -- 补系统设备名兜底
- EN: Fix serial on direct-connect path via system device name fallback

- 真机调试发现直连（不经扫描）时 foundDevices 无设备名，串码显示 --。renderSerialLine 增加 BluetoothAdapter.getRemoteDevice(mac).name 兜底，并在固件读取完成后延时补绘。扫描与直连两条路径真机均显示 3B410007。

## 1.9.9 (40) — 2026-11-25

- 修正串码来源：改从 BLE 广播名 MATEYOU_XXXXXXXX 提取
- EN: Fix serial: read from BLE advertising name MATEYOU_XXXXXXXX

- 串码不再取 AA 64 00 应答的 15 字节番号字段（字符集未定义，非串码），改为从扫描到的广播名后缀提取，真机如 MATEYOU_3B410007 → 3B410007；番号字段保留在日志与版本弹窗中作协议原始载荷记录。

## 1.9.8 (39) — 2026-11-25

- 首页设备行下方新增串码显示，与 MAC 同页
- EN: Show device serial next to MAC on home page

- 首页 MAC 地址下方新增串码行，展示 AA 64 00 应答的 15 字节番号字段（协议未定义字符集，按 HEX 展示），与固件版本异步读取后自动刷新；断连/换设备时清空，中英文标签同步。
- 版本信息弹窗将该字段标签由「原始载荷」明确为「串码(15字节番号字段，HEX)」，与首页口径一致。
  - EN: Home page now shows the device serial right below the MAC address, sourced from the 15-byte serial field in the AA 64 00 response (HEX, charset undefined); refreshed asynchronously with firmware info, cleared on disconnect, bilingual label synced.
  - EN: Version dialog relabels that field from raw payload to serial (15-byte, HEX) to match the home page.

## 1.9.7 (38) — 2026-11-25

- 隐藏设备信息弹窗原始固件段
- EN: Hide raw firmware segments in device-info dialog

- 设备信息结果弹窗不再显示未定义编码的 AA6400 原始 0.0.0.0，仅保留同源固件版本与原始载荷
  - EN: Device-info dialog no longer shows undefined raw 0.0.0.0 segments
  - EN: keeps confirmed firmware and raw payload

## 1.9.6 (37) — 2026-11-25

- 设备信息弹窗固件版本与首页同源
- EN: Align device-info dialog firmware with home summary

- 设备信息结果弹窗不再拼接 AA6400 原始 0.0.0.0，改显示首页已确认固件版本并保留原始段
  - EN: Device-info result dialog now shows homepage-confirmed firmware instead of raw 0.0.0.0, keeping raw segments for reference

## 1.9.5 (36) — 2026-11-25

- 读取时间增加时区与本地时间显示
- EN: Show timezone and local time in read-time result

- getTime/getDeviceTime 结果弹窗保留 Unix 秒时间戳，新增本机时区(含UTC偏移)、转换后本地时间与UTC时间
  - EN: Read-time dialog keeps Unix seconds and adds device timezone with UTC offset, converted local time and UTC time

## 1.9.4 (35) — 2026-11-25

- 全量测试：UI编号一致性与状态图例换行修复
- EN: Full QA: unify UI section numbers and fix legend wrapping

- 二级页section标题编号与首页导航统一为01-09；状态图例分两行避免末项断字
  - EN: Align secondary-page section numbers with home navigation (01-09)
  - EN: wrap state legend into two lines to avoid broken text

## 1.9.3 (34) — 2026-11-25

- 补充 OSA 模块帮助文档
- EN: Complete OSA module help documentation

- help_entries 中进入/退出OSA、模式历史归入 OSA 分组，新增 OSA持续监测模块 使用说明并同步运行时与开发帮助文档
  - EN: Group OSA buttons and add module-level help entry, sync runtime and developer docs

## 1.9.2 (33) — 2026-11-25

- 新测量启动时清除旧图表与详情
- EN: Clear stale chart and detail when a new measurement starts

- startMeasure 统一入口先清空 WaveformChartView 缓冲并重置数据面板详情，演示波形同时停止
  - EN: startMeasure now clears chart buffer and resets dock detail before each new measurement, also stops demo waveform

## 1.9.1 (32) — 2026-11-25

- 修复全屏标题栏被状态栏遮挡
- EN: Fix fullscreen dock title bar hidden behind status bar

- 全屏模式将数据面板顶部内边距设置为状态栏/挖孔安全区高度，窗口/折叠按钮可点击
  - EN: Apply status-bar inset as data dock top padding in fullscreen so Window/collapse controls stay tappable

## 1.9.0 (31) — 2026-11-25

- OSA四色动态图表与全屏数据面板
- EN: Four-color OSA live chart and fullscreen data dock

- 动态图表按固件协议2.32绘制HR/SpO2/运动量/PI四条彩色曲线，各自量纲归一化并在图例显示当前值
  - EN: Live chart plots all four AA8500 fields (HR/SpO2/motion/PI) in distinct colors with per-unit normalization and value legend

## 1.8.1 (30) — 2026-11-25

- OSA实时数据面板补齐运动量与PI
- EN: Show all four OSA realtime fields in data dock

- 按固件协议2.32节，实时帧AA 85 00含心率/血氧/运动量/PI四项，Demo数据面板与图表数值区原只显示前两项，现补齐
- OSA说明弹窗与帮助文档同步
  - EN: Firmware protocol 2.32 defines four realtime fields (HR, SpO2, motion, PI)
  - EN: demo dock and chart showed only two, now all four are displayed
  - EN: Sync OSA guide and help docs

## 1.8.0 (29) — 2026-11-25

- 新增OSA独立监测模块并实测SDK能力
- EN: Add standalone OSA monitoring module exercising SDK capabilities

- 首页模块导航新增OSA监测独立模块，集中调用SDK现有enterOsahs/exitOsahs/getCurrentMode/getModeHistory/startOsaRealtime/stopOsaRealtime/状态读取
- 帮助文档与中英文标签同步
  - EN: Add standalone OSA monitoring module to home navigation calling existing SDK OSA methods
  - EN: sync help docs and i18n labels

## 1.7.0 (28) — 2026-11-25

- 睡眠云端上传与报告查询
- EN: Sleep cloud upload and report query

- 睡眠模块新增手机号/日期控件、0x35转type=4基础数据上传、业务后台sleep-data报告查询代理与结果弹窗
- 更新帮助文档与版本历史
  - EN: Sleep module adds phone/date controls, 0x35 to type=4 base-data upload, backend sleep-data query proxy and result dialog
  - EN: Sync help docs and version history

## 1.6.5 (27) — 2026-11-25

- 适配 SDK 0.3.4 历史帧头判断修复
- EN: Adapt SDK 0.3.4 history frame-header fix

- SDK 0.3.4：历史帧布局自动判断改为校验完整帧头AA61/AAEB，修复数据段含AA导致的误切分与PROTOCOL_ERROR；四端同步并补充回归用例。
  - EN: SDK 0.3.4: history layout detection now checks full AA61/AAEB frame header instead of single AA byte
  - EN: fixes mis-split when payload contains AA. Four-platform sync with regression test.

## 1.6.4 (26) — 2026-11-25

- 适配 SDK 0.3.3 历史分页修复
- EN: Adapt SDK 0.3.3 history pagination fix

- SDK 0.3.3：真机固件一次历史读取只回一包，SDK 自动续取分页并重置每页超时，上限count+3防死循环；四端同步并新增回归测试。Demo 引用更新。
  - EN: SDK 0.3.3: firmware returns one history packet per command
  - EN: SDK now auto-requests subsequent pages with per-page timeout and count+3 cap
  - EN: synced four platforms with regression test.

## 1.6.3 (25) — 2026-11-25

- 适配 SDK 0.3.2 历史帧兼容修复
- EN: Adapt SDK 0.3.2 history frame compatibility

- SDK 0.3.2：真机固件01.08.05睡眠历史帧为214字节(#6数据段长度+14字节头)，旧逻辑按+6切分导致尾部残留与PROTOCOL_ERROR；四端兼容两种布局，分片上限放宽至214，新增回归用例。Demo 构建引用更新。
  - EN: SDK 0.3.2: firmware 01.08.05 sleep history frame is 214 bytes (#6 data length + 14-byte header)
  - EN: legacy +6 split left residual bytes and raised PROTOCOL_ERROR. Both layouts now supported on all four platforms, framer limit raised to 214, regression test added.

## 1.6.2 (24) — 2026-11-25

- 修正 SDK 版本标签与拒绝原因展示
- EN: Fix SDK version label and rejection reason display

- 帮助文档重新同步使顶部SDK版本标签从0.3.0更新为0.3.1；RingManager包格式化增加errorName中文原因输出，设备拒绝帧不再只显示errorCode=254。
  - EN: Re-sync help docs so SDK label updates 0.3.0 to 0.3.1
  - EN: RingManager packet formatting now includes errorName so rejection frames show a readable reason instead of only errorCode=254.

## 1.6.1 (23) — 2026-11-25

- 正式版发布前全量验证修复
- EN: Pre-release full validation fixes

- SDK 升级 0.3.1：识别真机固件01.08.05对未开启/不支持功能返回的AA <cmd> FE拒绝帧，原先误判PROTOCOL_ERROR并软复位会话；四端同步（UTS真相源/Android AAR/Harmony派生/iOS Swift）并新增回归测试；测试基线连接默认值同步8000/1。Demo：版本展示改为私有命令AA6400优先、DIS固件字符串自动兜底（真机DIS读到01.08.05），两个来源在详情分别标注；SDK结构化日志同时输出logcat便于正式版现场取证；修复帮助文档与插件漂移。
  - EN: SDK 0.3.1: recognize AA <cmd> FE rejection frames returned by firmware 01.08.05 for disabled/unsupported features (previously misreported as PROTOCOL_ERROR causing session soft-reset)
  - EN: synced across UTS/Android/Harmony/iOS with regression test
  - EN: test baseline updated to 8000/1. Demo: version display prefers private AA6400 with DIS firmware string auto fallback (real device DIS reads 01.08.05), sources labeled separately in details
  - EN: SDK structured logs also emitted to logcat for field diagnostics.

## 1.6.0 (22) — 2026-11-25

- 适配 SDK 0.3.0：四维蓝牙优化
- EN: Adapt SDK 0.3.0: four-dimension Bluetooth optimization

- SDK 升级到 0.3.0(AAR 替换)：扫描兜底回写真相源修复副本漂移；连接超时分阶段(GATT/发现/订阅 60/20/20 各计各的)替代单一12s；connectTimeoutMs默认12000→8000、connectRetries默认2→1(最坏36s→16s)并在配置模板与Demo assets显式化；传输层写看门狗不再自行物理断连、延后2.5s让会话软复位先处理，新增 RingBle.cancelWrite() 由 RingSdk softFail/close 调用消除 COMMAND_TIMEOUT+GATT_TIMEOUT 互殴；AAR connect 回调新增 epoch 校验防止旧回调污染新会话；ring-config.json 显式化连接参数。Demo 构建引用改为 0.3.0 AAR
  - EN: Upgrade SDK to 0.3.0 (AAR replaced): scan fallback synced back to source of truth fixing copy drift
  - EN: staged connect timeout (GATT/discovery/subscribe 60/20/20) replaces single 12s
  - EN: connectTimeoutMs 12000→8000, connectRetries 2→1 (worst 36s→16s) explicit in config templates and Demo assets
  - EN: transport write watchdog no longer physically disconnects, delayed 2.5s so session soft-reset handles first, new RingBle.cancelWrite() called by RingSdk softFail/close eliminates COMMAND_TIMEOUT+GATT_TIMEOUT clash
  - EN: AAR connect callback adds epoch guard against stale callback polluting new session
  - EN: Demo build references 0.3.0 AAR

## 1.5.2 (21) — 2026-11-25

- 修复直连失败后自动重连抢占导致不回退扫描
- EN: Fix auto-reconnect stealing session after direct-connect failure

- 真机调试发现扫描/连接会话内直连失败时，SDK的disconnected回调触发自动重连抢占会话，导致回退扫描不执行且形成重连死循环(每轮3次超时共36秒)。新增suppressAutoReconnectForScanSession标志：会话直连失败时抑制自动重连，交给会话回退扫描处理；ready/主动断开/adb直连/扫描收尾时复位；相关状态日志可追溯
  - EN: Real-device debug found that within scan/connect session a failed direct-connect triggers SDK disconnected callback which starts auto-reconnect, stealing the session so scan fallback never runs and forms a reconnect loop. Add suppressAutoReconnectForScanSession flag to suppress auto-reconnect during that session and let it fall back to scan
  - EN: reset on ready/manual disconnect/adb connect/scan finish

## 1.5.1 (20) — 2026-11-25

- 优化扫描连接：有历史MAC优先直连，直连失败才回退扫描
- EN: Optimize scan/connect: direct-connect known MAC first, fall back to scan only on failure

- 修复扫描连接慢/扫不到戒指：扫描/连接按钮改为有历史MAC且未连接时立即直连(戒指固件常不广播但直连秒通)，不再空等30秒扫描窗口；直连失败才回退12秒扫描窗口；扫描发现首台设备后2秒提前收尾；统一finishScan保证连接决策只执行一次，增加会话直连标志避免重复直连；扫描窗口30s缩短为12s；更新排查指引、按钮文案(扫描/连接戒指)中英文标签与帮助文档
  - EN: Fix slow scan / ring not found: scan-connect button now direct-connects known MAC immediately (ring firmware often skips advertising but direct connect is fast) instead of waiting 30s
  - EN: falls back to a 12s scan window only if direct connect fails
  - EN: finish scan 2s after first device found
  - EN: unify finishScan to decide connection once and add session direct-connect flag to avoid duplicate tries
  - EN: update guide, bilingual label and help docs

## 1.5.0 (19) — 2026-11-25

- 新增睡眠监测模块（依据 V08 文档调用 SDK）
- EN: Add sleep monitoring module per V08 docs

- 新增睡眠监测二级页：睡眠历史条数(AA 62 00 sleep 字段)、睡眠原始体动+心率历史(AA 61 35)、睡眠检测开关读取(AA 66 00 第5位)与开/关(保留其余6位写回并复核)
- 结果弹窗增强 history 分包载荷展示
- 明确设备端原始历史与云端睡眠分期/报告的能力边界
- 补充中英文标签、6个按钮帮助条目与说明弹窗
- 分组编号顺延调整
  - EN: New sleep monitoring page: sleep history count (AA 62 00 sleep field), raw motion+HR history (AA 61 35), detection switch read (AA 66 00 bit5) and on/off (preserve other 6 bits, verify after write)
  - EN: history packet payload display in result dialog
  - EN: clarify device raw history vs cloud sleep staging/report boundary
  - EN: add bilingual labels, 6 help entries and guide dialog
  - EN: renumber sections

## 1.4.6 (18) — 2026-11-25

- 首页模块导航隐藏 04/05 并重新连续编号
- EN: Hide modules 04/05 on dashboard and renumber remaining cards

- 首页模块导航隐藏原 04 活动与历史、05 测量模式两张卡片
- 其余 6 张卡片按原顺序重新连续编号 02~07（数据流 04、设备动作 05、诊断工具 06、版本管理 07）
- 仅隐藏导航入口，二级页功能与模块索引映射保持不变
  - EN: Hide original module 04 (Activity & History) and 05 (Modes) cards on dashboard
  - EN: Remaining 6 cards renumbered consecutively 02-07 in original order
  - EN: Only dashboard entries hidden
  - EN: secondary pages and module index mapping unchanged

## 1.4.5 (17) — 2026-11-24

- 适配 V08 固件版本号（getFirmwareVersion / AA 64 00）
- EN: Adapt V08 firmware version via getFirmwareVersion (AA 64 00)

- 戒指固件数据源改用 SDK getFirmwareVersion()（私有命令 AA 64 00），替换旧的手工解析
- 按 V08 协议 2.14 第291行：应答 #19~#22 为 4 段固件版本号，取前 3 段各补零两位显示为 01.08.05，全 0 按无数据处理
- 帮助文档与运行时元数据同步更新为 getFirmwareVersion 来源说明
- SDK 解析位置经协议核对无误，无需改动 SDK/AAR
  - EN: Switch ring firmware source to SDK getFirmwareVersion() (private command AA 64 00), replacing manual parsing
  - EN: Per V08 protocol 2.14 line 291: response bytes #19-#22 are 4-segment firmware version
  - EN: display first 3 segments zero-padded as 01.08.05, all-zero means no data
  - EN: Help docs and runtime metadata updated to getFirmwareVersion source
  - EN: SDK parsing verified correct against protocol, no SDK/AAR change needed

## 1.4.4 (16) — 2026-11-24

- 扫描无广播时自动直连上次设备
- EN: Auto direct-connect last device when scan finds no advertisement

- 扫描 30 秒无结果且存在历史 MAC 且当前未连接时，自动直连上次设备（静默恢复），仅直连失败才弹排查指引；避免戒指不广播固件顽疾导致扫不到就没辙
- 修复扫描结束状态被回退覆盖：状态文案复位改在连接决策之前执行
- 新增中英文提示文案
- 扫描帮助条目与 README 同步自动直连说明
  - EN: When 30s scan finds nothing with a known MAC and not connected, silently direct-connect the last device
  - EN: only show troubleshooting if direct-connect also fails
  - EN: Fix scan-end status being overwritten by idle reset: move status reset before connection decision
  - EN: Add bilingual toast messages
  - EN: Sync scan help entry and README

## 1.4.3 (15) — 2026-11-24

- 走查优化：按钮低对比 tinted 风格与细节修整
- EN: UI review fixes: low-contrast tinted buttons and detail polish

- 会话控制与命令按钮改为 iOS tinted 风格（淡彩背景+语义文字），浅色/深色双主题低对比更克制
- 帮助弹窗分节标题改动态主文字色、代码块改柔和语义色、标题换行不再孤立
- 分组标题 MODULE NAVIGATION/DATA PANEL 改为中文模块导航/数据面板并修正英文对应
- 日志终端 macOS 三色圆点降低饱和度
- 保留图例饱和色点便于状态辨识
  - EN: Session/command buttons switched to iOS tinted style with soft tinted backgrounds and semantic text in both themes
  - EN: Help dialog section titles use dynamic label color, code blocks use soft semantic colors, title no longer wraps awkwardly
  - EN: Group titles localized (Modules/Data Panel), fixing missing Chinese
  - EN: Log terminal macOS dots desaturated
  - EN: Legend keeps saturated dots for state clarity

## 1.4.2 (14) — 2026-11-24

- 页面整体重构为 iOS HIG 磨砂玻璃风格
- EN: Rebuild UI in iOS HIG frosted glass style

- 以 iOS 原生 Material 为基准重构首页、二级页与弹窗：底层弥散色采样后做真实高斯近似模糊，叠加半透明磨砂填充；采用连续大圆角、系统动态文字色、低对比中性色，移除实线描边、浓重渐变和立体高光
- 按钮改为 iOS 语义色胶囊样式并支持浅色/深色双模式
- 图表与日志配色改为系统动态语义色
  - EN: Rebuild dashboard, module pages and dialogs with iOS-style material: sample ambient backdrop and apply real Gaussian-approx blur under translucent fill
  - EN: Use continuous large corners, dynamic text colors, low-contrast neutrals
  - EN: remove heavy strokes, gradients and emboss
  - EN: Buttons use iOS semantic capsule styles with light/dark modes
  - EN: Chart and log colors follow dynamic semantic resources

## 1.4.1 (13) — 2026-11-24

- 修复冷启动后直连上次设备按钮不显示
- EN: Fix connect-last-device button missing after cold start

- 扫描零结果弹窗的「直连上次设备」按钮原先只读本次会话的 lastConnectTarget，冷启动后为空导致按钮不显示；改为回退到持久化的 rememberedMac，重启后仍可一键直连最近戒指
  - EN: Scan no-result dialog now falls back to persisted rememberedMac when lastConnectTarget is null after cold start

## 1.4.0 (12) — 2026-11-24

- 会话控制首页化与扫描智能连接
- EN: Home session control and smart scan connect

- 会话控制（权限/扫描/断开/连接优先级+设备列表）从二级页移到首页常驻，首页模块导航改为8个卡片
- 二级页支持右→左滑动返回首页，首页禁用滑动防止误退
- 扫描结束智能连接：仅1台自动连、多台优先连最近用过的、全新设备列表手选；手动点设备先断开旧设备再连接新设备，历史MAC持久化
- SDK 0.2.9 与 Demo 对接文档整理为带版本号的总览文档
  - EN: Session control moved to home dashboard
  - EN: module nav reduced to 8 cards
  - EN: Swipe right-to-left to return on subpages, disabled on home
  - EN: Smart scan connect: auto-connect single device, prefer last-used among multiple, manual pick for all-new
  - EN: tap device switches after disconnecting old, MAC persisted
  - EN: Versioned SDK/Demo integration overview doc

## 1.3.1 (11) — 2026-11-24

- 自动重连失败后继续退避
- EN: Keep backoff after failed auto-reconnect

- 自动重连时若蓝牙暂未恢复或戒指未就绪（open/connect 失败），继续退避重试而非只试一次即放弃
  - EN: Auto-reconnect now keeps backing off when Bluetooth is temporarily off or connect fails

## 1.3.0 (10) — 2026-11-24

- 蓝牙连接稳定性专项修复
- EN: Bluetooth connection stability fixes

- SDK 升级到 0.2.9：呼吸率 0x5C 纳入长测量超时（修复测完必断连）；命令超时/脏包从物理断连改为会话软复位（保持 GATT 连接，可立即重试）
- SDK 扫描增加设备名前缀/ServiceData 兜底，缓解戒指广播不稳定导致的漏扫
- Demo 新增非主动断连自动重连（1s/2s/4s 退避，最多3次），主动断开/重建不触发
- 扫描零结果弹窗新增「直连上次设备」按钮，绕过不稳定的广播
  - EN: SDK 0.2.9: respiration 0x5C added to long timeout list
  - EN: timeout/dirty frames soft-reset instead of physical disconnect
  - EN: Scan fallback by device name/service data
  - EN: Demo auto-reconnect on passive disconnect with backoff
  - EN: Direct-connect-last-device button in scan no-result dialog

## 1.2.3 (9) — 2026-11-24

- 修复顶部导航被挖孔/灵动岛遮挡
- EN: Fix header occlusion by cutout/dynamic island

- 页眉安全区适配：主动 edge-to-edge + 状态栏/挖孔顶部 inset 叠加到首页与二级页页眉，深色渐变延伸到状态栏后、交互控件全部落在安全区
- 左右/底部 inset（横屏角切、手势条）叠加到根容器 padding
- 主题 windowLayoutInDisplayCutoutMode=shortEdges，兼容挖孔/刘海/灵动岛药丸与 Android 8~16
  - EN: Safe-area insets for both headers, gradient extends behind status bar
  - EN: Root padding for landscape cutouts and gesture bar
  - EN: shortEdges cutout mode, consistent across Android 8-16

## 1.2.2 (8) — 2026-11-24

- 修复真机测试反馈问题
- EN: Fix issues from real-device test

- 实时流 AA8501 超时断连后自动重连并提示改用 OSA 路径（已知固件行为）
- 测量失败弹窗显示错误码与语义（如 247=戒指被平放），不再只显示笼统失败
- 30 秒扫描零结果时弹出排查指引（充电盒/未佩戴/广播弱 + 诊断与直连建议）
  - EN: Auto-reconnect after realtime AA8501 timeout with OSA guidance
  - EN: Show error code and decoded meaning in measure failure dialog
  - EN: Scan no-result hint dialog with troubleshooting and direct-connect guidance

## 1.2.1 (7) — 2026-11-24

- 修复测量结束后误断连
- EN: Fix unwanted disconnect after measurement

- 单次测量 request 完成后不再自动补发 stopMeasurement：固件对结束后的 0x70 常不回 ACK，补发等满超时会触发 COMMAND_TIMEOUT 并被 SDK 物理断开 GATT
- 停止命令保留给两条中止路径（测量中关闭弹窗/停止当前测量），均走断开重连后补发，不影响连接恢复
  - EN: No auto stopMeasurement after request completion to avoid COMMAND_TIMEOUT disconnect
  - EN: Stop command reserved for abort paths which reconnect first

## 1.2.0 (6) — 2026-11-24

- 适配 SDK 0.2.7 新能力
- EN: Adapt to SDK 0.2.7 capabilities

- SDK 依赖升级到 v19-ring-sdk-0.2.7.aar
- 新增「连接优先级 setConnectionPriority」按钮：三档选择 HIGH/BALANCED/LOW_POWER
- 新增「DIS版本直读 getDeviceInfoStrings」按钮：直读 GATT 0x180A 版本字符串并写入版本弹窗
- 版本信息弹窗新增 DIS 段落与「读取DIS版本」按钮，断连时同步复位
  - EN: Upgraded SDK AAR to v19-ring-sdk-0.2.7
  - EN: Added connection priority button with HIGH/BALANCED/LOW_POWER chooser
  - EN: Added GATT DIS version strings reader writing into version dialog
  - EN: Version dialog gains DIS section, read button and reset handling

## 1.1.3 (5) — 2026-11-24

- 日志终端语义着色优化
- EN: Terminal log semantic coloring

- 日志窗口按命令类型分类着色（→命令青/←回包蓝/✓成功绿/✗错误红/○提示黄/[包]紫/[状态]亮白/[诊断]洋红）
- 行首符号与标签加粗提示色,HEX帧琥珀色高亮,MAC地址蓝色高亮
- 新增顶部颜色图例,支持长按选择复制
  - EN: Classified log coloring by command type (TX cyan, RX blue, success green, error red, notice yellow, packet violet, state bright, diag magenta)
  - EN: bold line prefixes, amber HEX frames and blue MAC highlights
  - EN: color legend header and text selection

## 1.1.2 (4) — 2026-11-24

- 首页页眉与入口整理
- EN: Dashboard header and entry cleanup

- 首页顶部新增与二级页同款页眉（标题+语言/日志图标+动态光影）
- 移除首页底部的中英文切换与日志文字按钮
- 悬浮日志终端按钮暂时隐藏
  - EN: Added module-style header with language/log icons and animated glow to dashboard
  - EN: removed bottom language/log text buttons
  - EN: floating log button temporarily hidden

## 1.1.1 (3) — 2026-11-24

- 页眉图标与动态光影优化
- EN: Header icon buttons and animated glow

- 右上角语言/日志按钮改为规范简洁图标，修复低对比度与不规则样式
- 页眉保持深蓝青绿配色不变，加入循环科技光影动画并按需启停
  - EN: Replaced header language/log controls with clean icons and fixed low-contrast irregular rendering
  - EN: added looping tech glow animation with unchanged deep-blue/teal palette

## 1.1.0 (2) — 2026-11-24

- 新增版本管理模块与自动递增机制
- EN: Version management module and automatic version bumping

- 首页新增「09 版本管理」模块，二级页集中展示 Demo / SDK / 戒指固件版本与版本历史。
- 根目录 version.json 成为版本号唯一真相源，构建时自动读取 versionName / versionCode。
- 新增 scripts/bump-version.cjs：按 patch/minor/major 递增版本，同步生成运行时版本目录与 docs/DEMO_CHANGELOG.md。
- 新增版本历史弹窗与刷新戒指固件按钮，补齐中英文文案和帮助文档。
  - EN: Added module 09 Version Management with current Demo/SDK/ring firmware versions and release history.
  - EN: Root version.json is now the single source of truth; Gradle reads versionName/versionCode from it.
  - EN: Added scripts/bump-version.cjs for patch/minor/major bumps, runtime asset sync and docs/DEMO_CHANGELOG.md generation.
  - EN: Added a version history dialog, a refresh-ring-firmware button, i18n labels and help entries.

## 1.0.0 (1) — 2026-11-24

- 首个可安装测试版
- EN: First installable test build

- 完成 BLE 扫描/连接、测量、历史、实时流与 OSA 持续监测等 SDK 能力验证。
- 科技/医疗风格模块导航、单次数据详情、动态图表、悬浮日志与中英文切换。
  - EN: Covered BLE scan/connect, measurement, history, realtime stream and OSA monitoring verification.
  - EN: Tech/medical module navigation, spot data details, live charts, floating log terminal and bilingual UI.
