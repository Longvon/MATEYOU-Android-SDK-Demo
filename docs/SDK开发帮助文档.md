# V19 戒指 SDK 开发帮助文档

> 由 `scripts/sync-help-docs.cjs` 自动生成，SDK 版本 **0.3.12**。请勿手工编辑本文件；修改 `docs/help_entries.json` 后重新运行同步脚本。

App 内每个操作按钮旁的「?」图标读取的是 `app/src/main/assets/help/ring_help.json`，内容由本脚本同步生成，与本文一致。

## 01 会话控制

### 申请蓝牙相关权限

- **按钮**：申请权限
- **SDK 调用**：`external:AndroidRuntimePermission`
- **功能**：向系统申请扫描/连接戒指所需的蓝牙与定位权限。Android 12 以上使用 BLUETOOTH_SCAN / CONNECT / ADVERTISE，Android 11 及以下需要 ACCESS_FINE_LOCATION。
- **参数**：无
- **返回/回包**：系统权限弹窗；授权后自动续做此前排队的动作（扫描或 adb 直连）。
- **注意**：未授权时扫描和连接都无法启动。
- **注意**：拒绝后再次点击可重新申请。
- **建议**：真机首次安装务必先点这里。

### 打开本机蓝牙

- **按钮**：Open 蓝牙
- **SDK 调用**：`RingSdk.open(done: (String) -> Unit)`
- **功能**：通过系统 API 打开手机蓝牙；已打开时直接回调成功。SDK 不代管蓝牙开关状态，仅负责 BLE 链路。
- **参数**：无
- **返回/回包**：回调 error 文本，空串表示打开成功。
- **注意**：部分机型会弹出系统确认框，需用户手动允许。
- **建议**：如果扫描不到戒指，先确认本机蓝牙确实处于开启状态。

### 扫描附近戒指

- **按钮**：扫描/连接戒指
- **SDK 调用**：`RingSdk.scan(durationMs: Long = 10000, done: (String) -> Unit)`
- **功能**：扫描/连接统一入口。有历史 MAC 且未连接时优先直连（戒指固件常不广播，直连秒通，避免扫描空等）；直连失败或无历史 MAC 才启动 BLE 扫描（12 秒窗口，发现首台设备后再给 2 秒收集即提前收尾）。按配置的 scanServiceUuid 做软件过滤，设备通过 onDevice 回传并生成连接按钮。
- **参数**：scan durationMs = 12000（脚本可覆盖；SDK 允许 1000～60000ms）；直连走 RingSdk.connect(mac)
- **返回/回包**：直连成功即进入 ready；扫描期间日志窗口持续输出设备，首台发现后约 2 秒提前结束窗口，再按结果自动决策连接。
- **注意**：优先直连：有历史 MAC 且未连接时，点本按钮立即直连，不再空等扫描窗口；这解决了「扫描很慢」与「戒指不广播扫不到」两个问题。
- **注意**：直连失败才回退扫描窗口（12 秒）；若本次会话已直连失败过，扫描 0 结果不再重复直连，直接弹排查指引。
- **注意**：扫描结束的智能连接：只发现 1 台自动连接；发现多台时优先自动连接「最近连接过」的那台；若多台都不是历史设备则列表等待手动点击。
- **注意**：手动点击设备会先断开当前已连接设备，再连接所点设备（设备切换）；历史连接 MAC 持久化保存。
- **注意**：SDK 0.3.0 将扫描兜底回写 UTS 真相源（修复 0.2.9 仅在 AAR 副本的漂移）：目标 ServiceUUID 未广播时，用设备名前缀（V19/Ring）与 ServiceData UUID 命中，缓解「戒指在旁边却扫不到」。
- **注意**：仍扫不到时可点「诊断:无过滤扫描12s」确认手机 BLE 是否正常。
- **建议**：真机验证：戒指广播不稳定时直连仍可 500ms 内就绪，故优先直连；扫描仅作无历史 MAC 时的发现手段。
- **建议**：首次使用可用 adb 启动参数 --es connect_mac <MAC> 直连。

### 停止扫描

- **按钮**：停止扫描
- **SDK 调用**：`RingSdk.stopScan(done: (String) -> Unit)`
- **功能**：提前结束当前扫描并取消扫描定时器（12 秒超时与提前收尾两个），避免扫描回调与后续连接串扰。
- **参数**：无
- **返回/回包**：回调 error 文本，空串表示停止成功。
- **注意**：扫描已自然结束时按钮已置灰，无需再点。

### 断开当前戒指

- **按钮**：断开连接
- **SDK 调用**：`RingSdk.disconnect(done: (String) -> Unit = {})`
- **功能**：关闭 GATT 连接并复位 SDK 会话队列、实时流状态与 OSA 持续监测定时器。
- **参数**：无
- **返回/回包**：回调 error 文本；UI 状态回到未连接，电量显示复位为 --。
- **注意**：主动断开不会向戒指发送解绑指令，戒指仍可被其他设备连接。
- **注意**：断连时 OSA 持续监测以 disconnected 原因结束。

### 释放并重建 SDK 实例

- **按钮**：重建 SDK 实例
- **SDK 调用**：`RingManager.dispose(context: Context)`
- **功能**：释放当前 RingSdk 实例（含定时器、回调、GATT），随后用 assets/ring-config.json 重新创建，用于从异常状态强制恢复。
- **参数**：无
- **返回/回包**：日志输出释放过程；顶部状态回到未初始化。
- **注意**：会清空所有会话状态和在途命令。
- **注意**：所有按钮 lambda 使用 sdk getter，重建后不会指向旧实例。
- **建议**：仅在连接反复异常时使用；正常重连用「断开连接」即可。

### 设置 BLE 连接优先级

- **按钮**：连接优先级 setConnectionPriority
- **SDK 调用**：`RingSdk.setConnectionPriority(level: Int, done: (String) -> Unit)`
- **功能**：SDK 0.2.7 新增：设置 BLE 连接优先级，底层走 Android BluetoothGatt.requestConnectionPriority()。三档：HIGH=0（高吞吐·低延迟，适合实时流/连续测量）、BALANCED=1（默认）、LOW_POWER=2（低功耗）。
- **参数**：level：0 / 1 / 2（对应 RingConnectionPriority.HIGH / BALANCED / LOW_POWER）
- **返回/回包**：回调 error 文本，空串表示请求已提交；生效时机由蓝牙控制器决定。
- **注意**：需已连接；设置结果受手机蓝牙栈与对端设备协商影响，不代表立即生效。
- **注意**：开启 OSA 持续监测/实时流前设为 HIGH 可降低丢包概率。
- **建议**：高频采集场景建议 HIGH；长时间闲置监测建议 LOW_POWER。

## 02 设备信息与时间

### 读取电池电量

- **按钮**：电量 getBattery
- **SDK 调用**：`RingCommands.getBattery()`
- **命令**：`AA 0D 00`
- **功能**：读取戒指当前电量、电压与充电状态。点击后弹窗显示数值；连接期间每 15 秒自动重读一次，顶部状态条会随电量/充电状态变化刷新。
- **参数**：无
- **返回/回包**：battery 包：percent（百分比）、voltageMv（毫伏）、chargeState（V08 语义未最终确认，Demo 按 >0 视为充电中并保留原始值）。
- **注意**：手动点击、定时轮询以及设备主动上报的 battery 包都会刷新顶部显示。
- **注意**：命令/测量在途时轮询会跳过本轮，避免占用串行会话。
- **建议**：电量长期不变化可检查戒指是否处于低功耗/关机状态。

### 查看戒指 / SDK / Demo 版本信息

- **按钮**：版本信息
- **SDK 调用**：`RingSdk.getFirmwareVersion()`
- **功能**：连接戒指后自动调用 SDK 的 getFirmwareVersion()（私有命令 AA 64 00），按 V08 协议解析应答 #19~#22 的 4 段固件版本号（取前 3 段各补零两位，如 01 08 05 → 01.08.05），顶部显示「戒指固件 / SDK / Demo」摘要；本按钮与顶部摘要都可打开详情弹窗，集中查看三类版本。
- **参数**：无
- **返回/回包**：弹窗显示戒指固件版本(0x64)、番号字段(15字节 HEX，非串码)、厂商软件版本(0x73，需手动检测)、云端 fwRevStr 来源说明、SDK 版本与 Demo 版本；首页设备行下方同步显示 MAC 与串码。
- **注意**：串码取自 BLE 广播名后缀，如 MATEYOU_3B410007 的串码为 3B410007；扫描阶段写入设备列表，连接后与 MAC 同页显示。
- **注意**：AA 64 00 应答的 15 字节字段是协议中的「番号字段」，字符集未定义，只在弹窗按原始 HEX 记录，不是设备串码；两者来源不同，不可互相冒充。
- **注意**：0x73 真机已知不回包，详情弹窗内手动检测前会二次确认，可能导致 COMMAND_TIMEOUT 并断连。
- **注意**：fwRevStr 属于云端设备列表字段，本 Demo 不含云端登录能力，不能从 BLE 读取。
- **注意**：SDK 版本来自 SDK package.json，经同步脚本写入运行时元数据；Demo 版本来自 AndroidManifest。
- **建议**：断连后戒指版本会清空，重新连接会自动读取；SDK 与 Demo 版本始终显示。

### 读取厂商软件版本（0x73，不等同 fwRevStr）

- **按钮**：版本 getVersion
- **SDK 调用**：`RingCommands.getVersion()`
- **命令**：`AA 73 00`
- **功能**：读取厂商命令 AA 73 00 的软件版本原始帧。根据 v19app《安卓源码功能对照与SDK缺口》：ringSoftWareVersion()（GATT DIS 0x2A28）对应的是本命令，但 SDK 无通用 GATT 特征读取，0x73 返回值不等于 DIS 软件版本字符串，也不等于云端固件版本 fwRevStr。
- **参数**：无
- **返回/回包**：raw 包，弹窗与日志同时显示原始帧；SDK 未解析该命令字段。
- **注意**：fwRevStr 出自云端已绑定设备列表接口 POST /api/system/sdk/devInfo/myDevList 的 data[].fwRevStr，作为数据上传请求 Header（服务端转换为 firmwareVersion），不是 BLE 命令返回值。
- **注意**：当前真机固件对 AA 73 00 不回包，会 COMMAND_TIMEOUT 并断连；这是文档已标注的「设备 DIS 直读缺失」现状，不是 App 取值错误。
- **注意**：固件查询请走云端 queryFirmware()，必须携带真实 fwRevStr，空版本号会触发服务端 TooManyResults(500)。
- **建议**：需要固件版本时，先在 v19app「刷新」拉取已绑定设备取得 fwRevStr，再用于固件地址查询与上传 Header。
- **建议**：本 Demo 是 BLE SDK 测试工具，不含云端登录/设备列表能力，因此无法在此展示 fwRevStr。

### 读取设备信息

- **按钮**：设备信息 getDeviceInfo
- **SDK 调用**：`RingCommands.getDeviceInfo()`
- **命令**：`AA 64 00`
- **功能**：读取设备型号、序列号等基本信息。
- **参数**：无
- **返回/回包**：deviceInfo 包；结果弹窗的固件版本与首页同口径（getFirmwareVersion 解析，无效时取 GATT DIS），并保留设备信息原始载荷。
- **注意**：原始 firmware0..3 段 SDK 未定义编码，真机可能全 0；弹窗不显示该原始段，仅展示已确认的固件版本。

### GATT DIS 版本字符串直读

- **按钮**：DIS版本直读 getDeviceInfoStrings
- **SDK 调用**：`RingSdk.getDeviceInfoStrings(done: (RingDeviceInfoStrings?, String?) -> Unit)`
- **功能**：SDK 0.2.7 新增：直读 GATT 标准 DIS 服务（0x180A）的三个版本字符串特征——0x2A26 固件修订 / 0x2A27 硬件修订 / 0x2A28 软件修订，不走私有命令协议。结果同步写入「版本信息」弹窗的 DIS 段落。
- **参数**：无
- **返回/回包**：RingDeviceInfoStrings(firmwareRevision, hardwareRevision, softwareRevision)；需已连接，三特征全失败时返回错误文本。
- **注意**：与 getFirmwareVersion()（私有命令 0x64 的 4 段整数）来源不同，二者不可互相冒充。
- **注意**：标准 GATT 读取不占用命令队列，但 Demo 仍统一走串行占用以防并发。
- **建议**：云端 fwRevStr 字段的 BLE 侧候选来源，真机取值待确认。

### 读取设备时间（原样）

- **按钮**：设备时间 getDeviceTime
- **SDK 调用**：`RingCommands.getDeviceTime()`
- **命令**：`AA 52 00`
- **功能**：以 sequence=0 读取戒指内部时间，返回设备原始时间字段。
- **参数**：无
- **返回/回包**：time 包；结果弹窗显示 Unix 秒级时间戳、本机时区、转换后的本地时间与 UTC 时间。
- **注意**：与「读取时间 getTime」使用同一命令码、不同 sequence。
- **注意**：AA 52 回包不含时区字段，转换时间按 App 所在设备的本机时区计算。

### 读取时间（标准）

- **按钮**：读取时间 getTime
- **SDK 调用**：`RingCommands.getTime()`
- **命令**：`AA 52 01`
- **功能**：以 sequence=1 读取戒指内部时间，供 App 校时前对比。
- **参数**：无
- **返回/回包**：time 包；结果弹窗显示 Unix 秒级时间戳、本机时区（含 UTC 偏移）、转换后的本地时间与 UTC 时间。
- **注意**：0x52 01 回包仅含 u32 Unix 秒级时间戳，不含时区；Demo 校时固定写入 UTC+08:00。
- **注意**：转换时间按 App 所在设备的本机时区计算，UTC 时间一并列供核对。
- **建议**：历史数据时间戳校准前建议先读取一次。

### 设置戒指时间

- **按钮**：设置时间 setTime
- **SDK 调用**：`RingCommands.setTime()`
- **命令**：`AA 01 01`
- **功能**：把一个 Unix 秒级时间戳和时区写入戒指，用于历史数据打点。Demo 固定写入当前系统时间和东八区。
- **参数**：seconds = System.currentTimeMillis()/1000，timezoneHours = 8（SDK 允许 -11～12）
- **返回/回包**：命令响应包；失败时日志显示错误。
- **注意**：写错时区会导致历史数据整体偏移。

### 读取各类历史条数

- **按钮**：历史条数 getHistoryCounts
- **SDK 调用**：`RingCommands.getHistoryCounts()`
- **命令**：`AA 62 00`
- **功能**：查询戒指内部心率、血氧、体温等历史记录数量，决定后续是否分页拉取。
- **参数**：无
- **返回/回包**：history 包，日志显示各类型计数。
- **建议**：条数为 0 时对应历史按钮会返回空数据，属正常现象。

## 03 实时测量（单次·弹窗显示进度与数值）

### 单次心率测量

- **按钮**：心率 getHeartRate
- **SDK 调用**：`RingCommands.getHeartRate()`
- **命令**：`AA 59 00`
- **功能**：发起一次心率测量。日志按原路径输出；界面弹窗显示进度条，读到结果后显示数值。
- **参数**：无
- **返回/回包**：measuring/noData 仅推进度；最终 data 包含 bpm。异常码 243～255 按《异常码.docx》解释，其中 249 表示功能正常/测量中，不当作读数。
- **注意**：测量过程中可点「停止当前测量」中止。
- **注意**：关闭结果弹窗会释放会话占用，可立即再次测量。
- **注意**：测量完成即保持连接，不再自动补发 stopMeasurement（固件对结束后的 0x70 常不回 ACK，补发会因超时触发断连）。
- **建议**：未佩戴或戒指平放时可能长时间 noData，属传感器状态问题。

### 单次血氧测量

- **按钮**：血氧 getSpO2
- **SDK 调用**：`RingCommands.getSpO2()`
- **命令**：`AA 5A 00`
- **功能**：发起一次血氧饱和度测量，进度与数值同样通过弹窗展示。
- **参数**：无
- **返回/回包**：measuring/noData 仅推进度；最终 data 包含 spo2 及测量状态。
- **注意**：notWorn 状态的占位字节不会当作有效读数。

### 单次呼吸率测量

- **按钮**：呼吸率 getRespiration
- **SDK 调用**：`RingCommands.getRespiration()`
- **命令**：`AA 5C 00`
- **功能**：发起一次呼吸率测量，弹窗显示进度和结果。
- **参数**：无
- **返回/回包**：呼吸率数值与测量状态。
- **注意**：SDK 0.2.9 修复：呼吸率 0x5C 已纳入长测量超时（默认 75 秒），此前误用 10 秒超时导致测完必断连。
- **建议**：测量过程中可点「停止当前测量」中止；测量完成自动保持连接。

### 单次 HRV 测量

- **按钮**：HRV getHrv
- **SDK 调用**：`RingCommands.getHrv()`
- **命令**：`AA 53 00`
- **功能**：发起一次心率变异性（HRV）测量，弹窗显示进度和结果。
- **参数**：无
- **返回/回包**：HRV 数值与测量状态。

### 单次加速度测量

- **按钮**：加速度 getAcceleration
- **SDK 调用**：`RingCommands.getAcceleration()`
- **命令**：`AA 58 00`
- **功能**：读取三轴加速度数据，用于运动状态判断。
- **参数**：无
- **返回/回包**：加速度样本数组与测量状态。

### 单次触摸检测

- **按钮**：触摸 getTouch
- **SDK 调用**：`RingCommands.getTouch()`
- **命令**：`AA 57 00`
- **功能**：读取戒指触摸传感器状态，用于交互事件检测。
- **参数**：无
- **返回/回包**：触摸状态值与测量状态。

### 单次体温测量

- **按钮**：体温 getTemperature
- **SDK 调用**：`RingCommands.getTemperature()`
- **命令**：`AA 51 00`
- **功能**：发起一次体温测量。该命令码可从配置 temperatureCommand 覆盖（默认 0x51，可选 0x0F），SDK 使用长测量超时。
- **参数**：无
- **返回/回包**：体温数值与测量状态。
- **注意**：体温测量耗时较长，使用 measurementTimeoutMs（默认 75 秒）而非普通命令超时。

### 快速检测

- **按钮**：快检 quickCheck
- **SDK 调用**：`RingCommands.quickCheck()`
- **命令**：`AA D6 00`
- **功能**：执行固件内置快检流程，一次性返回多项健康指标。
- **参数**：无
- **返回/回包**：快检结果包；停止 ACK 可能是 3 字节或 4 字节，SDK 0.2.5 起均按成功处理。
- **建议**：旧版 3 字节 ACK 会超时断连，请确保使用 0.2.5 及以上 AAR。

### 中止测量 / 关闭结果页

- **按钮**：停止当前测量
- **SDK 调用**：`RingCommands.stopMeasurement()`
- **命令**：`AA 70 <type>`
- **功能**：测量进行中发送对应 stopMeasurement 指令并中止弹窗；结果页打开时直接关闭并释放会话占用。
- **参数**：stopType 由当前测量标签推导（心率 1、血氧 2、呼吸 3、HRV 4、加速度 5、触摸 6、体温 7）
- **返回/回包**：日志输出停止命令；按钮立即恢复可点击。
- **注意**：只占用停止命令在途标志，不阻塞普通测量按钮。
- **注意**：旧请求迟到回调会被 measurementToken 丢弃，不会覆盖新任务状态。
- **建议**：测量完成后不能再次点击时，优先用此按钮复位。

## 附A 活动与历史（首页隐藏）

### 读取活动数据

- **按钮**：活动数据 getActivity
- **SDK 调用**：`RingCommands.getActivity()`
- **命令**：`AA 0E 00`
- **功能**：读取戒指当前活动数据（步数、距离、卡路里等）。
- **参数**：无
- **返回/回包**：activity 包，日志显示解析值。

### 读取心率历史

- **按钮**：心率历史 0x11
- **SDK 调用**：`RingCommands.getHistory()`
- **命令**：`AA 61 <type>`
- **功能**：分页读取戒指内保存的心率历史记录。
- **参数**：type = 0x11
- **返回/回包**：history 包序列，SDK 按 packetCount/packetIndex 自动重组后一次性回调。
- **注意**：无历史时返回空集合。
- **建议**：先点「历史条数」确认是否有数据。

### 读取心率原始历史（RRI）

- **按钮**：心率原始历史 0x8A (RRI)
- **SDK 调用**：`RingCommands.getRriHistory()`
- **命令**：`AA 8A 00`
- **功能**：SDK 0.3.10 新增：发送 AA 8A 00 读取戒指内 RRI 原始历史。14 字节业务头后每 2 字节小端表示一个 RRI 样本，SDK 按 packetCount 自动收齐并分页续取。官方接口没有独立心率上传，RRI 按 baseDataRecord type=5 上报，由服务端异步计算心率/压力。
- **参数**：无
- **返回/回包**：history 包列表：packetCount / packetIndex / packetLength / timestampSeconds 与 payload；结果以弹窗和日志展示。
- **注意**：官方文档 §5.1 示例写逗号分隔多值，但真实服务端对 type=5 只接受单值；SDK 按渠道 App 口径每个 RRI 样本单独一条上传。
- **注意**：RRI 有效范围按渠道 App 为 300～2000 毫秒，范围外样本过滤。
- **注意**：本按钮只探测/查看原始历史；要写入云端请在「历史数据同步上传」中勾选「心率历史(RRI)」。
- **建议**：真机 01.08.05 读到 23 包 RRI：首轮上传 1479 条，1.10.12 正式包复验 1543 条，服务端均 code=200。

### 读取血氧历史

- **按钮**：血氧历史 0x21
- **SDK 调用**：`RingCommands.getHistory()`
- **命令**：`AA 61 <type>`
- **功能**：分页读取血氧历史记录。
- **参数**：type = 0x21
- **返回/回包**：history 包序列，自动重组。

### 读取体温历史

- **按钮**：温度历史 0x36
- **SDK 调用**：`RingCommands.getHistory()`
- **命令**：`AA 61 <type>`
- **功能**：分页读取体温历史记录。
- **参数**：type = 0x36
- **返回/回包**：history 包序列，自动重组。

### 清空模式/OSA 历史

- **按钮**：清空模式历史
- **SDK 调用**：`RingCommands.clearModeHistory()`
- **命令**：`AA EA 00`
- **功能**：删除戒指内保存的模式/OSA 历史记录。
- **参数**：无
- **返回/回包**：命令响应包。
- **注意**：删除不可恢复，操作前确认数据已上传。

## 05 OSA持续监测（SDK独立能力）

### 读取模式与 OSA 历史

- **按钮**：模式/OSA历史 getModeHistory
- **SDK 调用**：`RingCommands.getModeHistory()`
- **命令**：`AA EB 00`
- **功能**：读取戒指记录的测量模式/OSA 开关历史，供云端上传 OSA 数据使用。
- **参数**：无
- **返回/回包**：0xEB 历史包序列，SDK 按包序号重组并按时间窗校验。
- **注意**：App 侧上传前会对 detail 排序并校验时间窗。

### 进入 OSA 模式（底层）

- **按钮**：进入OSA enterOsahs
- **SDK 调用**：`RingCommands.enterOsahs()`
- **命令**：`AA EE 00`
- **功能**：仅下发 AA EE 00 让戒指进入 OSA 模式，不自动开启实时流、不带自动关闭定时器。
- **参数**：无
- **返回/回包**：命令响应包。
- **注意**：需要持续获取心率/血氧时，推荐使用「开启OSA持续监测(10h)」而不是本按钮。

### 退出 OSA 模式（底层）

- **按钮**：退出OSA exitOsahs
- **SDK 调用**：`RingCommands.exitOsahs()`
- **命令**：`AA ED 00`
- **功能**：仅下发 AA ED 00 退出 OSA 模式，不处理实时流关闭。
- **参数**：无
- **返回/回包**：命令响应包。
- **注意**：若实时流仍开启，请先点「停止实时流」或「停止OSA持续监测」。

### 查询当前模式

- **按钮**：当前模式 getCurrentMode
- **SDK 调用**：`RingCommands.getCurrentMode()`
- **命令**：`AA EC 00`
- **功能**：读取戒指当前所处模式（普通/运动/OSA 等）。
- **参数**：无
- **返回/回包**：模式值。
- **注意**：真机固件 01.08.05 实测：AA EC 00 返回 4 字节 AA EC 01 00，SDK 协议层按 3 字节当前模式帧解析，报 INVALID_PACKET_LENGTH；该命令在本固件上暂不可用，等待固件/SDK 对齐帧格式。
- **建议**：验证 OSA 是否生效请以「进入/退出OSA」的 ACK 与「读取OSA监测状态」为准；本按钮在当前固件不可作为判据。

### 开启 OSA 持续监测

- **按钮**：开启OSA持续监测(10h)
- **SDK 调用**：`RingSdk.startOsaRealtime(durationMs: Long = 36_000_000L, done: (String) -> Unit)`
- **组合命令**：`AA EE 00` → `AA 85 01`
- **功能**：SDK 0.2.6 独立方法：一次调用完成「进入 OSA 模式 + 开启实时流」，并启动 10 小时自动关闭定时器。
- **参数**：durationMs = 36000000（可覆盖，范围 1000～43200000ms）
- **返回/回包**：持续输出协议 §2.32 定义的 4 项实时数据：心率 bpm、血氧 SpO₂、运动量 motion、PI 灌注指数；到点自动关闭并通过 onOsaRealtimeEnd(auto) 通知。
- **注意**：开启命令链：AA EE 00 → AA 85 01。
- **注意**：重复开启会被 SDK 拒绝，避免重复定时器。
- **注意**：结束原因：auto 到点、manual 手动、disconnected 断连。
- **注意**：实时帧 AA 85 00 含 4 项字段（心率/血氧/运动量/PI 4字节浮点）；数据面板与动态图表四色曲线完整展示，面板标题栏可切换全屏/窗口。
- **建议**：产品设计目标是用户超过 10 小时未手动关闭时戒指自行关闭。
- **建议**：按钮变为紫色表示会话进行中。

### 手动关闭 OSA 持续监测

- **按钮**：停止OSA持续监测
- **SDK 调用**：`RingSdk.stopOsaRealtime(done: (String) -> Unit)`
- **组合命令**：`AA 85 02` → `AA ED 00`
- **功能**：SDK 0.2.6 独立方法：关闭实时流并退出 OSA 模式，取消自动关闭定时器。
- **参数**：无
- **返回/回包**：onOsaRealtimeEnd(manual)；Demo 按钮复位、连接保持 READY。
- **注意**：关闭命令链：AA 85 02 → AA ED 00。
- **注意**：固件停止 realtime 后常不回 AA 85 02 ACK，因此 SDK 使用无 ACK 写入（writeControl / ble.write），不会 10 秒超时断连。
- **建议**：关闭耗时通常约 0.5 秒。

### 读取 OSA 监测状态

- **按钮**：读取OSA监测状态(同步)
- **SDK 调用**：`RingSdk.osaRealtimeRemainingMs(): Long`
- **功能**：同步读取当前 OSA 持续监测会话是否激活以及距离自动关闭的剩余时间。
- **参数**：无
- **返回/回包**：激活状态、剩余毫秒数及约多少小时多少分钟。
- **注意**：该状态是 SDK 门面编排的会话状态，与戒指底层模式位解耦。

### OSA 功能与 SDK 说明

- **按钮**：OSA功能与SDK说明
- **SDK 调用**：`RingCommands.getModeHistory()`
- **命令**：`AA EB 00`
- **功能**：本模块每个按钮均直接调用现有 SDK 已实现的 OSA 方法，SDK 负责会话编排（epoch 防串扰、10h 自动关、断连清理），Demo 仅触发与展示。
- **参数**：无
- **返回/回包**：弹窗列出本模块可调用的全部 SDK OSA 方法及职责边界。
- **注意**：SDK 不内置 OSA 医学算法与报告；历史字段投影在 App 侧，报告由云端计算。
- **注意**：结束原因 onOsaRealtimeEnd：auto（到点）/ manual（手动）/ disconnected（断连）。
- **注意**：OSA 持续监测期间实时包持续回传，本模块使用动态图表展示。
- **注意**：实时帧 AA 85 00 按固件协议 §2.32 输出 4 项：心率、血氧、运动量、PI 灌注指数；Demo 数据面板与动态图表全部展示，绿/橙/紫/青四色区分，按各自量纲归一化。
- **建议**：要稳定获取实时心率/血氧，优先使用「开启OSA持续监测(10h)」而非单独 AA 85 01。

### OSA 监测模块使用说明

- **按钮**：OSA持续监测模块
- **SDK 调用**：`RingSdk.startOsaRealtime(durationMs: Long = 36_000_000L, done: (String) -> Unit)`
- **组合命令**：`AA EE 00` → `AA 85 01`
- **功能**：模块入口位于首页「OSA监测」，所有按钮均调用 SDK 现有 OSA 能力（startOsaRealtime/stopOsaRealtime/enterOsahs/exitOsahs/getCurrentMode/getModeHistory），不新增协议命令。适合验证进入/退出 OSA、模式历史、10 小时持续监测与实时数据展示。
- **参数**：无
- **返回/回包**：数据面板展示 SDK 调用路径与四项实时数据；动态图表以绿/橙/紫/青四色绘制 HR、SpO₂、运动量、PI。
- **注意**：操作步骤：先连接戒指 → 进入 OSA 模块 → 点「开启OSA持续监测(10h)」；结束后点「停止OSA持续监测」。
- **注意**：底层按钮 enterOsahs/exitOsahs 只切模式，不自动开流、不带定时器；持续监测请用 startOsaRealtime。
- **注意**：实时帧 AA 85 00 四项字段按各自量纲归一化绘制，避免运动量/PI 被 HR/SpO₂ 量纲压制。
- **注意**：面板标题栏「全屏/窗口」可切换图表尺寸，返回键优先退出全屏。
- **注意**：结束原因 onOsaRealtimeEnd：auto（10h 到点）/ manual（手动停止）/ disconnected（断连）。
- **注意**：当前固件 01.08.05 上 getCurrentMode 返回 4 字节，SDK 按 3 字节解析会报 INVALID_PACKET_LENGTH；验证 OSA 生效请以进入/退出 ACK 与会话状态为准。
- **注意**：SDK 不内置 OSA 医学算法与报告；历史字段投影在 App 侧，报告由云端计算。
- **建议**：若只需长期实时数据，优先用 OSA 持续监测路径；单独 AA 85 01 在当前固件常不回 ACK。
- **建议**：开始新测量时数据面板会自动清除上次测量数据与旧图表，避免展示残留。

## 附B 测量模式与场景（首页隐藏）

### 读取测量模式开关

- **按钮**：读取测量模式
- **SDK 调用**：`RingCommands.getMeasurementModes()`
- **命令**：`AA 66 00`
- **功能**：读取戒指当前 7 个测量模式开关状态。
- **参数**：无
- **返回/回包**：7 位 0/1 标志。

### 设置测量模式全开

- **按钮**：设置模式(全开)
- **SDK 调用**：`RingCommands.setMeasurementModes()`
- **命令**：`AA 67 00`
- **功能**：一次性打开全部 7 个测量模式。
- **参数**：flags = [1,1,1,1,1,1,1]（SDK 要求长度 7 且每位是 0/1）
- **返回/回包**：命令响应包。
- **注意**：全开会提高功耗，按需使用。

### 进入运动场景

- **按钮**：进入运动 enterSport
- **SDK 调用**：`RingCommands.enterSport()`
- **命令**：`AA EE 09`
- **功能**：以 sequence=9 下发进入运动模式，区别于 OSA 的 sequence=0。
- **参数**：无
- **返回/回包**：命令响应包。

### 退出运动场景

- **按钮**：退出运动 exitSport
- **SDK 调用**：`RingCommands.exitSport()`
- **命令**：`AA ED 09`
- **功能**：以 sequence=9 下发退出运动模式。
- **参数**：无
- **返回/回包**：命令响应包。

## 04 数据流（持续回包）

### 开启实时流

- **按钮**：开启实时流 startRealtime
- **SDK 调用**：`RingCommands.startRealtime()`
- **命令**：`AA 85 01`
- **功能**：开启 0x85 实时上报，戒指持续推送心率、血氧、运动量等数据帧。
- **参数**：无（AA 85 01）
- **返回/回包**：onPacket 收到 kind='realtime' 的包；SDK 内部同步更新实时快照。
- **注意**：实时流与普通单次测量共用会话，不能同时跑。
- **注意**：设备发全 255 停止帧时快照状态变为 stopped 并保留最后数值。
- **注意**：已知固件行为：单独发送 AA 85 01 不回 ACK；SDK 0.2.9 起命令超时改为会话软复位、不再物理断连（连接保持），Demo 提示改用 OSA 路径获取实时数据。
- **建议**：固件仅在 OSA 模式（AA EE 00 之后）才确认 0x85 命令；要稳定获取实时数据请用「开启OSA持续监测(10h)」。

### 读取实时快照

- **按钮**：读取实时快照(同步)
- **SDK 调用**：`RingSdk.getRealtimeSnapshot(): RingRealtimeSnapshot?`
- **功能**：同步读取 SDK 缓存的最新一帧 realtime 数据，无需在 onPacket 中自行缓存。
- **参数**：无
- **返回/回包**：bpm、spo2、motion、perfusionIndex、status、receivedAtMs、raw；未开启过实时流时返回 null。
- **注意**：断连后快照清空。

### 停止实时流

- **按钮**：停止实时流 stopRealtime
- **SDK 调用**：`RingCommands.stopRealtime()`
- **命令**：`AA 85 02`
- **功能**：下发 AA 85 02 停止 0x85 实时上报。
- **参数**：无
- **返回/回包**：停止响应/停止帧；SDK 保留最后一帧数值。
- **注意**：部分固件停止后不再回 ACK，OSA 持续监测的关闭流程使用无 ACK 写入规避该问题。

### 开启绿光流

- **按钮**：开启绿光流 50Hz
- **SDK 调用**：`RingManager.startGreenLight(hz: Int, done: (String) -> Unit)`
- **命令**：`AA DD <hz>`
- **功能**：开启 0xDD 绿光原始数据上报，频率 50Hz。该接口使用独立传输通道，不走 request 会话。
- **参数**：hz = 50（SDK 允许 25/50/100）
- **返回/回包**：onPacket 收到 kind='green' 的原始数据包。
- **注意**：绿光流占用会话互斥位，开启期间其他命令会返回 NOT_READY_OR_GREEN_STREAM_ACTIVE。
- **建议**：数据量大，测试完请及时停止。

### 停止绿光流

- **按钮**：停止绿光流
- **SDK 调用**：`RingManager.stopGreenLight(done: (String) -> Unit)`
- **功能**：停止 0xDD 绿光原始数据上报，释放会话互斥位。
- **参数**：无
- **返回/回包**：关闭后部分固件会主动断连，SDK 会自动自愈重连。
- **注意**：断连自愈属于已知行为，不等同于命令失败。

### 本地演示动态波形

- **按钮**：演示实时波形
- **SDK 调用**：`external:WaveformChartView`
- **功能**：本地生成模拟心率/血氧序列并驱动底部动态图表，不调用 SDK、不向戒指写命令。真实实时流需使用「开启实时流 startRealtime」或「开启OSA持续监测」。
- **参数**：无
- **返回/回包**：底部图表持续滚动，展示 HR（绿）/ SpO₂（橙）/ 运动量（紫）/ PI（青）四条彩色曲线，图例显示当前值；数据面板可切换全屏；再次点击停止。
- **注意**：演示数据不是 SDK 读数，不可用于功能验收。
- **注意**：真实实时流命令若超时断连，可先用此按钮验证图表渲染。

## 07 设备动作（谨慎）

### 进入飞行模式（危险）

- **按钮**：飞行模式 flightMode
- **SDK 调用**：`RingCommands.flightMode()`
- **命令**：`AA 6F 00`
- **功能**：让戒指进入低功耗飞行模式，期间无法通信。
- **参数**：无
- **返回/回包**：命令响应后连接可能断开。
- **注意**：需要现场物理操作或重启戒指才能恢复。
- **建议**：非必要不要点击。

### 解除绑定（危险）

- **按钮**：解除绑定 unbind
- **SDK 调用**：`RingCommands.unbind()`
- **命令**：`AA DE 00`
- **功能**：解除手机与戒指的绑定关系。
- **参数**：无
- **返回/回包**：命令响应包。
- **注意**：解绑后需要重新配对才能连接。

### 恢复出厂（危险）

- **按钮**：恢复出厂 factoryReset
- **SDK 调用**：`RingCommands.factoryReset()`
- **命令**：`AA 0C 00`
- **功能**：清除戒指所有配置与历史数据并恢复出厂设置。
- **参数**：无
- **返回/回包**：命令响应包，戒指可能重启。
- **注意**：数据不可恢复。

## 08 诊断工具（无过滤扫描）

### 无过滤 BLE 扫描诊断

- **按钮**：诊断:无过滤扫描12s
- **SDK 调用**：`BleDiagnostic.start(durationMs: Long = 12000)`
- **功能**：绕过 SDK 的 serviceUuid 过滤，扫描 12 秒内所有 BLE 广播设备，用于区分「手机 BLE 异常」与「戒指未广播」。
- **参数**：durationMs = 12000
- **返回/回包**：诊断日志输出全部发现设备（V19DIAG 标签），可搜索已知设备 MAC 前缀（如 DF:1D）或设备名。
- **注意**：扫描到大量设备但没有戒指，说明戒指侧未广播而非 SDK 过滤问题。
- **建议**：已知 MAC 可直接用 adb 参数 connect_mac 直连验证链路。

## 09 版本管理

### 查看戒指 / SDK / Demo 版本详情

- **按钮**：版本详情
- **SDK 调用**：`RingSdk.getFirmwareVersion()`
- **功能**：集中查看三类版本：戒指固件由 SDK 的 getFirmwareVersion()（AA 64 00）按 V08 协议 #19~#22 四段解析；SDK 版本来自 package.json 同步元数据；Demo 版本来自 version.json（构建时写入 versionName/versionCode）。
- **参数**：无
- **返回/回包**：弹窗显示固件字段、原始载荷、0x73 软件版本手动检测入口、fwRevStr 来源说明、SDK 版本与 Demo 版本。
- **注意**：0x73 真机已知不回包，手动检测可能导致 COMMAND_TIMEOUT 并断连。
- **注意**：fwRevStr 属于云端设备列表字段，BLE 侧无对应命令。
- **建议**：未连接戒指时仍可查看 SDK / Demo 版本与历史记录。

### 查看 Demo 版本历史与递增规则

- **按钮**：版本历史
- **SDK 调用**：`external:VersionCatalog`
- **功能**：读取构建时生成的 assets/version/version-history.json，展示每次版本递增的版本号、日期、摘要与变更明细。数据由 scripts/bump-version.cjs 从根目录 version.json 生成，不经过 SDK。
- **参数**：无
- **返回/回包**：弹窗按版本从新到旧列出发布记录，并提示每次更新都要运行 bump-version.cjs。
- **注意**：版本目录在构建时固化进 APK，App 运行时不修改。
- **注意**：英文记录缺失时自动回退显示中文原文。
- **建议**：版本更新流程：修改 version.json 或运行 bump-version.cjs → 重新构建签名。

### 重新读取戒指固件版本

- **按钮**：刷新戒指固件
- **SDK 调用**：`RingSdk.getFirmwareVersion()`
- **功能**：重置一次性读取标志后重新调用 SDK 的 getFirmwareVersion()（AA 64 00），按 V08 协议解析 #19~#22 四段固件版本号，刷新顶部与详情弹窗中的戒指固件字段。
- **参数**：无
- **返回/回包**：命令回包写入版本信息快照；日志输出固件字段与原始载荷。
- **注意**：需要先连接戒指。
- **注意**：与其他命令共用 SDK 串行会话，已有命令执行中时需稍后重试。
- **建议**：戒指翻页/重启后可用本按钮确认固件字段是否变化。

## 06 睡眠监测（原始历史 · 检测开关）

### 读取睡眠历史条数

- **按钮**：睡眠历史条数
- **SDK 调用**：`RingManager.readSleepHistoryCount(done: (count: Int?, error: String?) -> Unit)`
- **组合命令**：`AA 62 00`
- **功能**：依据 V08 协议 AA 62 00（getHistoryCounts）读取历史计数包，取其 sleep 字段。该字段仅表示戒指内原始睡眠记录条数，不等于已分期的睡眠天数或报告。
- **参数**：无
- **返回/回包**：解析 historyCounts 包的 sleep 字段并以 Toast 与日志展示；应答缺少该字段时报 SLEEP_COUNT_UNAVAILABLE。
- **注意**：条数为 0 属正常，说明戒指尚未积累睡眠原始数据。
- **注意**：需先连接戒指。
- **建议**：睡眠分期与评分需上传 type=4 基础数据后由云端算法计算，本按钮不提供报告。

### 读取睡眠原始体动＋心率历史

- **按钮**：睡眠原始历史 0x35
- **SDK 调用**：`RingManager.readSleepRawHistory(done: (packets: List<RingPacket>?, error: String?) -> Unit)`
- **组合命令**：`AA 61 <type>`
- **功能**：依据 V08 协议 AA 61 35（getHistory(0x35)）读取 type=0x35 睡眠原始体动＋心率历史。SDK 的 RingHistoryFramer 按 packetCount 自动收齐全部分包，按 packetIndex 排序后一次性返回，缺包/序号冲突会报 PROTOCOL_ERROR。
- **参数**：type = 0x35
- **返回/回包**：结果弹窗逐包展示分包序号/数量/载荷长度、状态与原始载荷 HEX。
- **注意**：当前 ring-config.json 的 historyLayout=raw，原始载荷含义未最终确认，仅按原始字节展示，不推断睡眠分期或时长。
- **注意**：packetCount=0 时 SDK 返回 status=empty，表示无历史记录。
- **注意**：历史读取与其他命令共用串行会话，缺包超时后需断开重连。
- **建议**：上传云端时需要 byte-length 布局与共同起始时间/间隔；AAR 不含 sleepBaseFromContinuousHistory 转换工具，本 Demo 不伪造转换结果。

### 读取睡眠检测模式开关

- **按钮**：读取睡眠检测开关
- **SDK 调用**：`RingManager.readSleepMode(done: (enabled: Boolean?, error: String?) -> Unit)`
- **组合命令**：`AA 66 00`
- **功能**：依据 V08 协议 AA 66 00（getMeasurementModes）读取 7 位测量模式，第 5 位 sleep 表示睡眠检测是否开启。
- **参数**：无
- **返回/回包**：以 Toast 与日志展示「睡眠检测：已开启/已关闭」，并输出原始位值。
- **注意**：measurementModes 包必须包含全部 7 个字段，否则报 SLEEP_MODE_UNAVAILABLE。
- **注意**：需先连接戒指。
- **建议**：睡眠检测开关只控制设备端是否采集睡眠原始数据，不控制云端报告生成。

### 开启睡眠检测（保留其他模式）

- **按钮**：开启睡眠检测
- **SDK 调用**：`RingManager.setSleepMode(enabled: Boolean, done: (error: String?) -> Unit)`
- **组合命令**：`AA 66 00` → `AA 67 00`
- **功能**：先读回 AA 66 00 的 7 位模式，只把第 5 位 sleep 置 1、其余 6 位原样保留，再用 AA 67 00 写回；由于 V08 对 0x67 应答语义标注有歧义，写回后会再读一次复核。
- **参数**：enabled = true
- **返回/回包**：成功时 Toast 提示已开启；写回未生效报 SLEEP_MODE_WRITE_NOT_EFFECTIVE。
- **注意**：不能直接发全开命令，否则会误改心率/血氧/呼吸/体温/HRV 开关。
- **注意**：三步命令串行执行，执行期间其他命令按钮禁用。
- **建议**：开启后戒指才开始积累 type=0x35 原始睡眠数据。

### 关闭睡眠检测（保留其他模式）

- **按钮**：关闭睡眠检测
- **SDK 调用**：`RingManager.setSleepMode(enabled: Boolean, done: (error: String?) -> Unit)`
- **组合命令**：`AA 66 00` → `AA 67 00`
- **功能**：与开启流程相同，只把第 5 位 sleep 置 0、其余 6 位原样保留后写回并复核。
- **参数**：enabled = false
- **返回/回包**：成功时 Toast 提示已关闭；写回未生效报 SLEEP_MODE_WRITE_NOT_EFFECTIVE。
- **注意**：关闭只停止新增睡眠原始数据，已存历史不会被删除。
- **注意**：需先连接戒指。
- **建议**：删除历史属于 0x62 删除白名单命令，本模块不提供，避免误删。

### 睡眠数据与报告的能力边界

- **按钮**：睡眠数据与报告说明
- **SDK 调用**：`external:Documentation`
- **功能**：说明设备端与云端的职责边界：设备端只有原始体动+心率历史（0x35）、历史条数与检测开关；睡眠分期/评分/AI 报告由云端对 type=4 基础数据做异步计算。
- **参数**：无
- **返回/回包**：弹窗展示上传接口 batchInsert（type 固定 "4"，dataValue 高 8 位静息心率+低 24 位体动量）与报告接口 sleep-data 的字段说明。
- **注意**：Demo 现在提供 0x35 → type=4 转换与上传能力，但不在本地推算深睡/浅睡时长。
- **注意**：报告仍以云端 sleep-data 返回为准。
- **建议**：完整云端接入见 v19sdk/docs/SDK_API对外接口文档.md 第 5 节与第 19 节。

### 上传睡眠基础数据

- **按钮**：上传睡眠基础数据
- **SDK 调用**：`RingCloud.upload(RingUpload.BASE, mac, rows, firmware, true)`
- **功能**：读取 0x35 原始历史，按 14 字节业务头 + N×4 字节小端样本转换为 type=4 基础数据，再上传到 baseDataRecord/batchInsert。Token 决定用户，devMac 决定设备，不传手机号。
- **参数**：先读取 AA 61 35；dataValue 高 8 位静息心率、低 24 位体动量；isActive=1。
- **返回/回包**：上传成功仅表示服务端受理，睡眠算法异步执行。
- **注意**：需在上方输入有效用户 Token 与上传 API 地址。
- **注意**：上传前会调用 bindDevice(mac) 确认设备归属。
- **建议**：若原始历史不是 14 字节业务头布局，Demo 会明确报错，不会猜测字段含义。

### 查询某天睡眠报告

- **按钮**：查询睡眠报告
- **SDK 调用**：`external:POST {gateway}/api/sleep/query`
- **功能**：手机号手工输入，日期控件选择某天；App 调合作方业务后台代理，后台用渠道密钥调用 sleep-data，返回深睡/浅睡/REM、评分与分期明细。
- **参数**：phonenumber + devTime（所选日期 00:00:00.000 的 13 位毫秒串）；后台代理合并 lastVersion 分页。
- **返回/回包**：弹窗展示睡眠记录 JSON；无记录时提示算法可能尚未完成。
- **注意**：渠道 accessKey/accessSecret 不下发 App。
- **注意**：手机号/用户唯一标识必须与获取 Token 的 username 明文一致。
- **建议**：本地代理：node server/sleep-query-server.cjs，并 adb reverse tcp:8787 tcp:8787。

### 保存睡眠云端配置

- **按钮**：保存云端配置
- **SDK 调用**：`external:SharedPreferences`
- **功能**：把手机号、用户 Token、查询网关与上传 API 地址保存在本机 Demo 配置中，上传/查询按钮也会自动保存。
- **参数**：无
- **返回/回包**：Toast 提示已保存。
- **注意**：Token 属于敏感凭据，仅用于本机调试，请勿共享安装包或日志。
- **建议**：用户切换时必须重新输入新 Token 并清空旧值。

## 08 云端设备管理（复用睡眠云端配置）

### 账号密码登录（手动字段）

- **按钮**：账号密码登录
- **SDK 调用**：`external:POST /dev-api/auth/mLogin | POST /api/auth/get-token`
- **功能**：按参考 App 文档用账号+密码登录：App 推荐 mLogin（appName=MATEYOU、tenantCode=LF），SDK 兼容 get-token（appName=JM）；账号和密码由使用方自行输入，App 不内置演示凭据。
- **参数**：登录方式、登录地址、账号、密码、accessKey、accessSecret、appName、tenantCode、TimeZone、My-Language（账号密码均需手动填写）
- **返回/回包**：成功后把 access_token 与换算后的有效期（分钟）通过 CloudSession 持久化到本地，云端绑定/解绑/上传/OTA 查询等模块可直接调用；密码与渠道密钥不落盘。
- **注意**：正式版不预置任何账号或密码；密码只保存在当前输入框，不写入日志或 SharedPreferences，关闭弹窗即丢弃。
- **注意**：账号/密码在本机用内置公钥做 RSA/ECB/PKCS1Padding + Base64(NO_WRAP)，私钥只在服务端；密码不写日志。
- **注意**：参考文档 APP_API_DOC.md：App 登录 POST /dev-api/auth/mLogin，请求体 username/password 均为 RSA 密文。
- **注意**：SDK 兼容模式 POST /api/auth/get-token 的 appName 为 JM；官方 SDK 文档未读取 password，网关可能忽略该字段。
- **注意**：expires_in 两份文档分别为秒（604800）和分钟（10080）：大于等于 100000 按秒换算，否则按分钟。
- **注意**：登录接口须由服务端加入网关认证白名单；登录地址与绑定/上传 API 地址分别配置。
- **建议**：账号须为 1–50 位字母或数字（参考源码正则）；若使用含 +、-、空格的账号需先与服务端确认。
- **建议**：换用户或 Token 过期后先重新登录，再执行云端绑定。

### 退出登录（清除本机 Token）

- **按钮**：退出登录
- **SDK 调用**：`CloudSession.clearLogin()`
- **功能**：清除本机持久化的用户 Token 与有效期；不解除云端设备绑定、不操作戒指、不清除系统蓝牙配对。
- **参数**：无需输入；点击后弹窗确认，显示当前 Token 掩码。
- **返回/回包**：本机 Token 与有效期被清空，睡眠页 Token 输入框同步清空；后续需要 Token 的云端操作需重新登录。
- **注意**：所有云端能力统一从 CloudSession.snapshot() 读取 Token，退出后 snapshot().userToken 为空。
- **注意**：保留 API 地址、查询网关、手机号等非身份配置，方便下次登录复用。
- **注意**：云端解绑需单独执行「云端解绑戒指」，退出登录不会改变设备归属。
- **建议**：切换用户时先退出登录，再使用新账号登录，避免旧 Token 残留。

### 云端绑定戒指（手动核对字段）

- **按钮**：云端绑定戒指
- **SDK 调用**：`RingCloud.bindDevice()`
- **功能**：按官方文档 POST /api/system/sdk/devInfo/bindDevByMac 绑定设备；弹窗内所有请求相关字段均可手动修改并预览。
- **参数**：devMac、用户 Token、Token 有效期（分钟）、API 地址、appName、TimeZone、My-Language
- **返回/回包**：Toast/日志显示服务端返回结果；成功响应含 code 与 msg。
- **注意**：官方文档 §4：Body 仅 devMac，Token 决定用户，不传用户 ID。
- **注意**：Token 有效期只用于本地判断是否过期，不发送到服务端；文档 expires_in 单位为分钟。
- **注意**：appName 需与获取 Token 时一致；TimeZone 使用 Java 时区 ID（如 Asia/Shanghai）。
- **注意**：设备已录入系统；重复绑定不保证成功（设备不存在/被他人绑定/已有同产品设备）。
- **注意**：SDK 要求 https:// 地址；文档示例域名 http://api.longvon.com 需与服务端确认实际可用地址。
- **建议**：Token 决定用户，devMac 决定设备；不上传手机号。
- **建议**：绑定失败先核对弹窗请求预览，再对照服务端 msg 与官方文档 §4 常见失败。

### 历史数据同步上传（SDK 0.3.11）

- **按钮**：历史数据同步上传
- **SDK 调用**：`RingHistoryUploader.sync()`
- **功能**：SDK 层串行读取戒指历史并按《SDK_API对外接口文档》上传到服务器；复用登录 Token 与 devMac，不内置任何凭证。SDK 0.3.10 起新增第六类「心率历史(RRI)」。
- **参数**：在弹窗中勾选：睡眠基础数据 0x35、血氧 0x02、体温 0x21、步数/距离/卡路里 0x11+0x25+0x28、心率历史(RRI) 0x8A、OSA 0xEB
- **返回/回包**：日志逐项显示读取/上传结果，完成后汇总成功项、失败项与记录条数。
- **注意**：读取继续使用 SDK 的多包重组与分页续取；上传使用 RingCloud 六类接口，工作线程执行。
- **注意**：睡眠基础数据转 type=4；血氧每样本 1 字节；体温每样本 1 字节，255 为无效占位值过滤且不做客户端换算（遵循官方接口文档）。
- **注意**：运动历史按参考 App 的 2 字节小端布局解析，距离/卡路里除以 100；三类长度不一致时拒绝上传，避免错配。
- **注意**：心率历史(RRI) 读 0x8A：14 字节头 + N×2 字节小端 RRI，按 baseDataRecord type=5 每样本单值上报；官方文档示例的逗号分隔多值在真机服务端返回 code=500，故以真实服务端口径为准，心率由服务端异步计算。
- **注意**：OSA 按参考 App 的 4 字节样本投影：hr/mySpO2/sport/reserve，全 255 分段且仅保留长度大于 4 的有效段；0xEB 布局仍需厂商最终确认。
- **注意**：上传成功后不会自动删除戒指历史；超过 500 条时 SDK 0.3.9 起自动顺序分批，任一批失败即停止后续批次。
- **注意**：SDK 0.3.7 起云端 msg 会显示在失败原因中；若绑定提示“账号已绑定一个同样类型的设备”，会继续按 devMac 上传，最终归属以数据接口返回为准。
- **建议**：同步前先登录并确认当前 devMac 的云端归属；当前戒指需保持连接。
- **建议**：任一项失败不影响其余类型继续同步，失败原因以服务端 msg 和日志为准。

### 云端解绑戒指

- **按钮**：云端解绑戒指
- **SDK 调用**：`RingCloud.unbindDevice()`
- **功能**：渠道私有接口 POST /api/system/sdk/devInfo/removeDev，仅清云端归属；官方文档未列，需向服务方确认。
- **参数**：当前连接戒指 MAC
- **返回/回包**：Toast 显示解绑结果。
- **注意**：SDK_API对外接口文档（2026-11-15）全文没有解绑接口，本按钮仅演示渠道 SDK 调用。
- **注意**：执行前二次确认；不清系统配对、不断开当前 GATT。
- **建议**：云端解绑后需重新绑定才能上传数据。

### 清除系统蓝牙配对

- **按钮**：清除系统蓝牙配对
- **SDK 调用**：`RingSdk.removePairing()`
- **功能**：调用系统隐藏 API removeBond() 清除系统配对表；执行前二次确认。
- **参数**：当前连接戒指 MAC
- **返回/回包**：Toast 显示清除结果；部分机型返回 REMOVE_BOND_REJECTED。
- **注意**：仅作用于系统配对表，不等于云端解绑，也不关闭当前连接。
- **注意**：Android 12+ 需 BLUETOOTH_CONNECT 权限。
- **建议**：真机不支持时如实报失败，不伪造成功。

### OTA 固件升级包地址查询

- **按钮**：OTA固件地址查询
- **SDK 调用**：`RingCloud.getFirmwareDownloadPath()`
- **功能**：渠道私有接口 POST /api/system/sdk/devInfo/firmware-update，查升级包 URL；官方文档未列，需向服务方确认。
- **参数**：固件版本取首页已读取值，硬件版本传空串
- **返回/回包**：Toast 显示升级包 URL 或“无可用升级包”。
- **注意**：官方文档全文无 OTA/固件升级接口；固件为空表示无可用升级包。
- **注意**：SDK 不内置 DFU 烧录；Demo 只显示查询到的 URL，不伪造升级成功。
- **建议**：固件 URL 为空表示云端暂无对应升级包。

### 云端设备管理说明

- **按钮**：云端设备管理说明
- **SDK 调用**：`RingSdk.removePairing(mac: String, done: (String) -> Unit)`
- **功能**：按《SDK_API对外接口文档》(2026-11-15) 与参考 App 接口文档（APP_API_DOC.md）区分官方接口、登录方式与渠道私有接口。
- **参数**：无
- **返回/回包**：弹窗显示说明。
- **注意**：官方：get-token、bindDevByMac、5 类数据上传；渠道私有：removeDev、firmware-update。
- **注意**：登录参考 APP_API_DOC.md：App 用 mLogin 账号密码，SDK 兼容 get-token；Demo 提供手动输入弹窗，RSA 本地加密、密码不落盘。
- **注意**：Token 由 CloudSession 统一持久化，绑定/解绑/上传/OTA 查询从 CloudSession.snapshot() 读取；退出登录只清本机 Token。
- **注意**：云端绑定弹窗可核对 devMac / Token / 有效期 / appName / TimeZone / My-Language 并预览请求。
- **注意**：历史同步上传由 SDK RingHistoryUploader 编排：读取戒指历史 → 转换为官方字段 → 调 RingCloud 上传，不自动删除设备历史。
- **注意**：完整三段解绑：云端解绑（私有） → 设备解绑 AA DE → 清除系统配对。
- **建议**：完整解绑按云端 → 设备 → 系统三段执行。

## 09 高级命令（SDK 已实现）

### 删除心率历史

- **按钮**：删除心率历史
- **SDK 调用**：`RingCommands.deleteHistory()`
- **命令**：`AA 62 <type>`
- **功能**：发送 AA 62 01 删除设备侧心率历史。
- **参数**：type=0x01
- **返回/回包**：命令结果写入日志。
- **注意**：设备侧物理删除，不可恢复。
- **注意**：删除白名单 type 与读取 type 不同，勿混用。
- **建议**：操作前确认不再需要该历史数据。

### 删除血氧历史

- **按钮**：删除血氧历史
- **SDK 调用**：`RingCommands.deleteHistory()`
- **命令**：`AA 62 <type>`
- **功能**：发送 AA 62 02 删除设备侧血氧历史。
- **参数**：type=0x02
- **返回/回包**：命令结果写入日志。
- **注意**：设备侧物理删除，不可恢复。
- **建议**：操作前确认不再需要该历史数据。

### 血糖采集启动命令

- **按钮**：血糖:启动采集命令
- **SDK 调用**：`RingCommands.startBloodGlucose()`
- **命令**：`AA 54 00`
- **功能**：发送 AA 54 00 启动设备侧血糖原始特征采集。
- **参数**：无
- **返回/回包**：命令结果写入日志。
- **注意**：只发启动命令，不编排轮询；连续采集请用 SDK collectBloodGlucose()（UTS 层）。
- **注意**：仅返回原始特征，不输出血糖浓度。
- **建议**：采集期需自行管理停止与缓冲。

### 血糖样本条数查询

- **按钮**：血糖:查询条数
- **SDK 调用**：`RingCommands.getBloodGlucoseCount()`
- **命令**：`AA AA 00`
- **功能**：发送 AA AA 00 查询当前血糖样本条数。
- **参数**：无
- **返回/回包**：命令结果写入日志。
- **注意**：需先启动采集。
- **建议**：真机未开启血糖功能可能返回 FE 拒绝帧。

### 血糖样本读取

- **按钮**：血糖:取样本
- **SDK 调用**：`RingCommands.getBloodGlucoseSample()`
- **命令**：`AA AA 01`
- **功能**：发送 AA AA 01 拉取一条血糖原始样本。
- **参数**：无
- **返回/回包**：命令结果写入日志。
- **注意**：通常配合条数查询循环调用；本 Demo 只演示单条。
- **建议**：样本为原始特征，非浓度值。

### 停止 PPG 采集

- **按钮**：停止PPG stopPpg
- **SDK 调用**：`RingCommands.stopPpg()`
- **命令**：`AA DC 00`
- **功能**：发送 AA DC 00 关闭设备侧 PPG 采集。
- **参数**：无
- **返回/回包**：命令结果写入日志。
- **注意**：真机不支持时可能返回 FE 拒绝帧。
- **建议**：与绿光流 stopGreenLight 来源不同。

### PPG 文件列表

- **按钮**：PPG文件列表 getPpgFiles
- **SDK 调用**：`RingCommands.getPpgFiles()`
- **命令**：`AA DB 01`
- **功能**：发送 AA DB 01 列举设备上的 PPG 文件。
- **参数**：无
- **返回/回包**：命令结果写入日志/弹窗。
- **注意**：文本通知以 this is all 结束。
- **注意**：真机未开放 PPG 时可能返回 FE 拒绝帧。
- **建议**：列表容量护栏默认 4096。

### OTA 后运动数据继承

- **按钮**：OTA后运动数据继承
- **SDK 调用**：`RingCommands.inheritActivity()`
- **命令**：`AA 87 00`
- **功能**：发送 AA 87 写入 OTA 后的步数/公里/卡路里基线数据（Demo 示例值 100 步 / 0.5 km / 20 kcal）。
- **参数**：steps=100.0, km=0.5, kcal=20.0
- **返回/回包**：结果弹窗展示回包。
- **注意**：这是数据继承命令，不是固件升级传输。
- **注意**：参数须非负且乘 100 不溢出 u32。
- **建议**：实际使用应传入 OTA 前的真实运动累计值。

### 高级命令与 OTA 说明

- **按钮**：高级命令与OTA说明
- **SDK 调用**：`RingCommands.inheritActivity()`
- **命令**：`AA 87 00`
- **功能**：说明本区各命令的协议来源、边界与真机可能拒绝的情况。
- **参数**：无
- **返回/回包**：弹窗显示说明。
- **注意**：FE 拒绝帧表示设备侧功能未开启或固件不支持，不是 SDK 错误。
- **建议**：SDK 已实现但此前 Demo 未暴露，本区用于开发者验证。

## SDK 中尚未加入帮助目录的命令

> SDK 新增命令后会自动出现在这里，请按需在 `docs/help_entries.json` 补充说明并重新同步。

- `deleteRriHistory` → `AA 8C 00`
