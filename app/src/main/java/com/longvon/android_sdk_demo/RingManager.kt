package com.longvon.android_sdk_demo

import android.content.Context
import com.v19.ring.HistorySyncReport
import com.v19.ring.HistoryUploadKind
import com.v19.ring.RingCloud
import com.v19.ring.RingConfig
import com.v19.ring.RingDeviceInfoStrings
import com.v19.ring.RingLogEntry
import com.v19.ring.RingLogLevel
import com.v19.ring.RingHistoryUploader
import com.v19.ring.RingFirmwareInfo
import com.v19.ring.RingOsaRealtimeSample
import com.v19.ring.RingPacket
import com.v19.ring.RingSdk

/**
 * SDK 封装层：把 AAR 的回调式 API 包成更易用、可观察的测试接口。
 *
 * 几个关键点（来自 AAR 对接文档）：
 * 1. SDK 所有回调都在主线程，可直接更新 UI；
 * 2. 同一时刻只持有一个 RingSdk 实例，dispose 后必须重新 new；
 * 3. request 回调成功 != 业务成功，需要逐包检查 packet.status；
 * 4. 命令字节必须用 sdk.commands.* 生成，不要手写 AA...
 */
class RingManager(context: Context) {

    // UI 监听：由 Activity 注入，用于把 SDK 事件显示到界面
    var onLog: ((String) -> Unit)? = null          // 通用日志
    var onDevice: ((id: String, name: String, rssi: Int) -> Unit)? = null // 扫描到设备
    var onState: ((String) -> Unit)? = null        // 连接状态：scanning/ready/disconnected
    var onPacket: ((RingPacket) -> Unit)? = null   // 每一包设备数据
    var onProgress: ((RingPacket) -> Unit)? = null // 测量进度包（不改日志，仅供 UI 进度条）
    /** SDK 内部结构化日志（兼容通道）：(scope, message)。 */
    var onSdkLog: ((String, String) -> Unit)? = null
    /** SDK 结构化日志出口（SDK-API-2026-015）：带级别、时间戳，由 Demo 终端窗口展示。 */
    var onSdkLogEntry: ((RingLogEntry) -> Unit)? = null
    /** OSA 持续监测结束原因：auto / manual / disconnected。 */
    var onOsaRealtimeEnd: ((String) -> Unit)? = null
    /** OSA 实时数据逐秒样本：开启实时流后约每秒一条。 */
    var onOsaRealtimeData: ((RingOsaRealtimeSample) -> Unit)? = null
    /** SDK 内建自动重连状态：RECONNECTING / RECONNECTED / RECONNECT_EXHAUSTED（仅用于 UI 展示）。
     * 重连编排完全在 SDK 内，App 无需也不应自行实现断连重连。 */
    var onReconnectState: ((String) -> Unit)? = null

    // 正在等待进度的命令字集合。SDK 队列串行，但多个 request 可同时"在途"（一个执行+若干排队）；
    // 旧的单值 progressCommand 会被先完成的无进度请求清空，导致后执行的请求收不到进度包。
    private val progressCommands = mutableSetOf<Int>()

    // 实例持有：从 assets 读取配置（原生 SDK 不读 protocolProfile 字段）
    private var sdk: RingSdk = newSdk(context)

    private fun newSdk(context: Context): RingSdk {
        val json = context.assets.open("ring-config.json").bufferedReader().use { it.readText() }
        return RingSdk(context, RingConfig.fromJson(json))
    }

    init {
        bindCallbacks()
    }

    /** 把 SDK 的四个回调桥接到 UI 监听。重新创建实例后要重新绑定。 */
    private fun bindCallbacks() {
        sdk.onLog = { scope, message -> onSdkLog?.invoke(scope, message) }
        // Demo 订阅全部级别，由日志窗口自己过滤；SDK 不缓存历史，窗口打开前的日志不补发。
        sdk.setLogSink({ entry -> onSdkLogEntry?.invoke(entry) }, RingLogLevel.DEBUG)
        sdk.onReconnectState = { state ->
            log("[SDK内建重连] $state")
            onReconnectState?.invoke(state)
        }
        sdk.onOsaRealtimeEnd = { reason ->
            log("[OSA持续监测] 结束：$reason")
            onOsaRealtimeEnd?.invoke(reason)
        }
        sdk.onOsaRealtimeData = { s ->
            log("[OSA实时秒数据] 心率=${s.bpm.toInt()} 血氧=${s.spo2.toInt()} 运动=${s.motion.toInt()} PI=${"%.2f".format(s.perfusionIndex)} t=${s.receivedAtMs}")
            onOsaRealtimeData?.invoke(s)
        }
        sdk.onDevice = { id, name, rssi ->
            log("[设备] $name  $id  RSSI=$rssi")
            onDevice?.invoke(id, name, rssi)
        }
        sdk.onState = { state ->
            log("[状态] $state")
            onState?.invoke(state)
        }
        sdk.onError = { err ->
            // 会话级错误（超时/协议错误/断开）通常需要断开重连
            log("[会话错误] $err")
        }
        sdk.onPacket = { p ->
            // onPacket 会收到所有包，包括 request 正在等待的那一包
            val line = formatPacket(p)
            log(if (line.isEmpty()) "[包] ${p.kind}/${p.status} cmd=${hex(p.command)}" else "[包] $line")
            onPacket?.invoke(p)
            // 进度包只转发给 UI 进度条，不额外产生日志（日志输出保持不变）
            if (progressCommands.contains(p.command) && isProgressPacket(p)) {
                onProgress?.invoke(p)
            }
        }
    }

    // ---------------------------------------------------------------------
    // 会话控制
    // ---------------------------------------------------------------------

    /** 检查蓝牙适配器；出错文本为空表示成功 */
    fun open(done: (String) -> Unit) {
        log("→ open()")
        sdk.open { err ->
            log(if (err.isEmpty()) "✓ open 成功" else "✗ open 失败: $err")
            done(err)
        }
    }

    /** SDK-API-2026-016：查询系统蓝牙开关（on/off/unsupported/unknown）。 */
    fun bluetoothState(done: (String) -> Unit) {
        sdk.bluetoothState { state ->
            log("系统蓝牙状态: $state")
            done(state)
        }
    }

    /** SDK-API-2026-016：请求开启系统蓝牙；需前台 Activity，SDK 弹系统授权框。
     * 回调空值只表示请求已发出，最终结果由 bluetoothStateListener 广播上报。 */
    fun requestEnableBluetooth(activity: android.app.Activity, done: (String) -> Unit) {
        log("→ requestEnableBluetooth()")
        sdk.requestEnableBluetooth(activity) { err ->
            log(if (err.isEmpty()) "✓ 已发出开启蓝牙请求" else "✗ 请求开启蓝牙失败: $err")
            done(err)
        }
    }

    /** SDK-API-2026-016：订阅/取消系统蓝牙开关变化；返回四端统一词表。 */
    fun bluetoothStateListener(listen: Boolean, listener: (String) -> Unit) {
        sdk.onBluetoothStateChange(listen, listener)
    }

    /** 启动扫描；durationMs 需在 1000..60000，到时自动停止 */
    fun scan(durationMs: Long = 10000, done: (String) -> Unit) {
        log("→ scan($durationMs ms)")
        sdk.scan(durationMs) { err ->
            log(if (err.isEmpty()) "✓ 扫描已启动（设备通过 onDevice 持续回传）" else "✗ 扫描失败: $err")
            done(err)
        }
    }

    fun stopScan() {
        sdk.stopScan { err -> log(if (err.isEmpty()) "✓ 扫描已停止" else "✗ 停止扫描: $err") }
    }

    /** 连接设备；CCCD 写入确认后才算成功 */
    fun connect(deviceId: String, done: (String) -> Unit) {
        log("→ connect($deviceId)")
        sdk.connect(deviceId) { err ->
            log(if (err.isEmpty()) "✓ 已连接并订阅通知（ready）" else "✗ 连接失败: $err")
            done(err)
        }
    }

    fun disconnect(done: ((String) -> Unit)? = null) {
        sdk.disconnect { err ->
            log(if (err.isEmpty()) "✓ 已断开" else "✗ 断开: $err")
            done?.invoke(err)
        }
    }

    /** 解除系统蓝牙配对（不等于云端解绑、不关闭 GATT）。 */
    fun removePairing(mac: String, done: (String) -> Unit) {
        log("→ removePairing($mac)")
        try {
            sdk.removePairing(mac) { err ->
                log(if (err.isEmpty()) "✓ 系统配对已清除：$mac" else "✗ 清除系统配对失败: $err")
                done(err)
            }
        } catch (e: Exception) {
            val err = e.message ?: "REMOVE_PAIRING_FAILED"
            log("✗ 清除系统配对失败: $err")
            done(err)
        }
    }

    /** 最终释放；之后需重建实例 */
    fun dispose(context: Context) {
        sdk.dispose()
        log("→ dispose() 已释放并立即重建实例（用于测试重新初始化）")
        sdk = newSdk(context)
        bindCallbacks()
    }

    /** 真正的最终释放：Activity onDestroy 必须调用，避免GATT与回调持有旧Activity。 */
    fun release() {
        progressCommands.clear()
        sdk.onDevice = null; sdk.onState = null; sdk.onError = null; sdk.onPacket = null; sdk.onLog = null; sdk.onOsaRealtimeEnd = null; sdk.onOsaRealtimeData = null; sdk.onReconnectState = null
        sdk.dispose()
        log("→ release()：SDK已最终释放")
        onLog = null; onDevice = null; onState = null; onPacket = null; onSdkLog = null; onSdkLogEntry = null; onOsaRealtimeEnd = null; onOsaRealtimeData = null; onReconnectState = null
    }

    // ---------------------------------------------------------------------
    // 命令执行
    // ---------------------------------------------------------------------

    /**
     * 发送一条命令并等待响应。
     * @param label 界面显示用的命令名
     * @param bytes 由 sdk.commands.* 生成的字节序列
     */
    fun request(
        label: String,
        bytes: List<Int>,
        done: ((List<RingPacket>?, String?) -> Unit)? = null,
        onProgress: ((RingPacket) -> Unit)? = null
    ) {
        log("→ $label  ${RingProtocolHex.hex(bytes)}")
        // 仅在调用方关心进度时开启进度包转发（第二字节为命令字）。
        // 按命令字登记为集合：多个测量请求可依次排队，任一请求完成只移除自己的命令字，
        // 不再把其他仍在执行/排队的请求进度门控一并清掉。
        val cmd = if (bytes.size >= 2) bytes[1] else null
        if (onProgress != null && cmd != null) progressCommands.add(cmd)
        sdk.request(bytes) { packets, failure ->
            if (failure != null) {
                log("✗ $label 失败: $failure")
            } else {
                val list = packets.orEmpty()
                if (list.isEmpty()) {
                    log("○ $label 无返回包")
                } else {
                    val badge = statusBadge(list)
                    list.forEach { p ->
                        val body = formatPacket(p)
                        log("← $label $badge ${if (body.isEmpty()) "cmd=${hex(p.command)}/${p.status}" else body}")
                    }
                }
            }
            if (cmd != null) progressCommands.remove(cmd)
            done?.invoke(packets, failure)
        }
    }

    /**
     * 同步读取实时流（0x85）最新一帧快照。开启 startRealtime 后随时可调，
     * 不发命令、不阻塞；未收到实时帧或已断连返回 null。
     */
    fun readRealtimeSnapshot() {
        val s = sdk.getRealtimeSnapshot()
        if (s == null) {
            log("○ 实时快照: 暂无数据（需先开启实时流并收到 0x85 回包）")
            return
        }
        val freshness = System.currentTimeMillis() - s.receivedAtMs
        val values = if (s.status == "stopped") {
            "已停止(最后值 bpm=${s.bpm.toInt()} spo2=${s.spo2.toInt()})"
        } else {
            "bpm=${s.bpm.toInt()} spo2=${s.spo2.toInt()} motion=${s.motion.toInt()} PI=${String.format("%.2f", s.perfusionIndex)}"
        }
        log("← 实时快照: $values status=${s.status} seq=${s.sequence} 距今=${freshness}ms raw=${RingProtocolHex.hex(s.raw)}")
    }

    /**
     * 开启 OSA 持续监测：进入 OSA 模式 + 打开实时流，数据持续从 onPacket 输出，
     * 默认 10 小时到点后 SDK 自动下发关闭命令。durationMs 可覆盖（1000..43200000）。
     */
    fun startOsaRealtime(durationMs: Long = 36_000_000L, done: (String) -> Unit) {
        log("→ startOsaRealtime($durationMs ms)")
        sdk.startOsaRealtime(durationMs) { err ->
            log(if (err.isEmpty()) "✓ OSA持续监测已开启，10小时(或设定时长)后自动关闭" else "✗ OSA持续监测开启失败: $err")
            done(err)
        }
    }

    /** 手动关闭 OSA 持续监测：下发停止实时流 + 退出 OSA。 */
    fun stopOsaRealtime(done: (String) -> Unit) {
        log("→ stopOsaRealtime()")
        sdk.stopOsaRealtime { err ->
            log(if (err.isEmpty()) "✓ OSA持续监测已关闭" else "✗ OSA持续监测关闭失败: $err")
            done(err)
        }
    }

    /**
     * 只读查询戒指当前 OSA 模式（AA EC 00），返回设备真实态。
     * 与 [readOsaRealtimeStatus] 的 SDK 会话态不同：设备可能被其它主机改写模式，
     * 进入 OSA 页时应以本方法的设备真实态决定开启/停止按钮可用性。
     * done: (true/false, null) 成功；(null, 错误文本) 表示拒绝/超时/无此字段。
     */
    fun queryOsaMode(done: (Boolean?, String?) -> Unit) {
        sdk.queryOsaMode { on, error ->
            if (error == null) {
                log("← 设备 OSA 模式: ${if (on == true) "开启" else "未开启"}")
            } else {
                log("✗ 查询设备 OSA 模式失败: $error")
            }
            done(on, error)
        }
    }

    /** SDK 会话态的 OSA 是否活跃（不等于设备真实模式；真实态请用 queryOsaMode）。 */
    val osaSessionActive: Boolean get() = sdk.isOsaRealtimeActive

    /** 同步读取 OSA 持续监测状态与距离自动关闭的剩余时间。 */
    fun readOsaRealtimeStatus() {
        val active = sdk.isOsaRealtimeActive
        val remainMs = sdk.osaRealtimeRemainingMs()
        if (!active) {
            log("○ OSA持续监测：未开启")
        } else {
            val hours = remainMs / 3_600_000
            val minutes = (remainMs % 3_600_000) / 60_000
            log("○ OSA持续监测：进行中，剩余 ${remainMs}ms（约 ${hours}h${minutes}m）")
        }
    }

    // ---------------------------------------------------------------------
    // 睡眠功能（依据 MATEYOU-SDK 文档：设备端只提供原始历史与模式开关，分期/报告由云端算法计算）
    // ---------------------------------------------------------------------

    /**
     * 睡眠历史条数：AA 62 00 的 historyCounts 包中 sleep 字段（第 6 组 u16）。
     * 只做字段投影，不把条数当成已分期的睡眠记录数。
     */
    fun readSleepHistoryCount(done: (count: Int?, error: String?) -> Unit) {
        request("睡眠历史条数 getHistoryCounts", sdk.commands.getHistoryCounts(), done = { packets, failure ->
            if (failure != null) { log("✗ 睡眠历史条数读取失败: $failure"); done(null, failure); return@request }
            val count = packets?.firstOrNull { it.kind == "historyCounts" }?.values?.get("sleep")?.toInt()
            if (count == null) {
                log("✗ 睡眠历史条数：应答缺少 sleep 字段")
                done(null, "SLEEP_COUNT_UNAVAILABLE")
            } else {
                log("← 睡眠历史条数：$count 条")
                done(count, null)
            }
        })
    }

    /**
     * 睡眠原始历史：AA 61 35（type=0x35 睡眠原始体动＋心率）。
     * SDK 一次请求自动收齐全部分包后返回；当前配置 historyLayout=raw，
     * 载荷含义未最终确认，按原始字节展示，不推断睡眠分期或时长。
     */
    fun readSleepRawHistory(done: (packets: List<RingPacket>?, error: String?) -> Unit) {
        request("睡眠原始历史 getHistory(0x35)", sdk.commands.getHistory(0x35), done = done)
    }

    /**
     * 心率原始数据（RRI）：AA 8A 00，14 字节头 + N×2 字节小端 RRI。
     * 官方接口无独立心率上传，采样后按 baseDataRecord type=5 上报由服务端异步算心率。
     */
    fun readRriHistory(done: (packets: List<RingPacket>?, error: String?) -> Unit) {
        request("心率原始历史 getRriHistory(0x8A)", sdk.commands.getRriHistory(), done = done)
    }

    /**
     * SDK 0.3.6 起提供、0.3.7 修复云端错误提示：历史数据读取 + 云端上传编排。
     * BLE 命令仍由本封装层打日志，读取/转换/上传由 AAR 的 RingHistoryUploader 串行执行。
     */
    fun syncHistory(
        cloud: RingCloud,
        mac: String,
        firmwareVersion: String,
        deviceName: String,
        kinds: List<HistoryUploadKind>,
        progress: (String) -> Unit,
        done: (HistorySyncReport) -> Unit
    ) {
        log("→ 历史数据同步 ${kinds.joinToString(",") { it.name }} devMac=$mac")
        RingHistoryUploader(sdk, cloud, mac, firmwareVersion, deviceName).sync(kinds, progress, done)
    }

    /**
     * 睡眠检测开关状态：AA 66 00 的 measurementModes 包第 5 位 sleep（1=开启）。
     */
    fun readSleepMode(done: (enabled: Boolean?, error: String?) -> Unit) {
        request("读取睡眠模式 getMeasurementModes", sdk.commands.getMeasurementModes(), done = { packets, failure ->
            if (failure != null) { log("✗ 睡眠模式读取失败: $failure"); done(null, failure); return@request }
            val flag = packets?.firstOrNull { it.kind == "measurementModes" }?.values?.get("sleep")
            if (flag == null) {
                log("✗ 睡眠模式：应答缺少 sleep 字段")
                done(null, "SLEEP_MODE_UNAVAILABLE")
            } else {
                val enabled = flag >= 1.0
                log("← 睡眠检测模式：${if (enabled) "已开启" else "已关闭"}（原始值 ${flag.toLong()}）")
                done(enabled, null)
            }
        })
    }

    /**
     * 开/关睡眠检测：先读回当前 7 位模式，只改写第 5 位 sleep，其余 6 位原样写回。
     * 不能直接发「全开/全关」，否则会误改心率、血氧、体温等测量开关。
     * 0x67 应答语义在 V08 中标注为有歧义，因此写回后再读一次确认。
     */
    fun setSleepMode(enabled: Boolean, done: (error: String?) -> Unit) {
        log("→ 设置睡眠检测：${if (enabled) "开启" else "关闭"}（保留其他 6 位）")
        request("读取当前模式 getMeasurementModes", sdk.commands.getMeasurementModes(), done = { packets, failure ->
            if (failure != null) { log("✗ 睡眠模式设置失败（读当前模式）: $failure"); done(failure); return@request }
            val p = packets?.firstOrNull { it.kind == "measurementModes" }
            val names = listOf("activity", "heartRate", "spo2", "respiration", "sleep", "temperature", "hrv")
            if (p == null || names.any { p.values[it] == null }) {
                log("✗ 睡眠模式设置失败：当前模式 7 位不完整")
                done("SLEEP_MODE_UNAVAILABLE")
                return@request
            }
            val flags = names.map { name ->
                if (name == "sleep") (if (enabled) 1 else 0) else p.values[name]!!.toInt()
            }
            log("  当前模式=${flags.joinToString("")}，写回 sleep=${if (enabled) 1 else 0}")
            request("设置睡眠模式 setMeasurementModes", sdk.commands.setMeasurementModes(flags), done = { _, writeErr ->
                if (writeErr != null) { log("✗ 睡眠模式写回失败: $writeErr"); done(writeErr); return@request }
                // 0x67 ACK 语义有歧义，读回确认最终状态
                request("复核睡眠模式 getMeasurementModes", sdk.commands.getMeasurementModes(), done = { checkPackets, checkErr ->
                    val actual = checkPackets?.firstOrNull { it.kind == "measurementModes" }?.values?.get("sleep")?.toInt()
                    if (checkErr != null || actual == null) {
                        log("✗ 睡眠模式复核失败: ${checkErr ?: "应答缺少 sleep 字段"}")
                        done(checkErr ?: "SLEEP_MODE_UNAVAILABLE")
                    } else if ((actual >= 1) != enabled) {
                        log("✗ 睡眠模式写回未生效：期望 ${if (enabled) 1 else 0}，实际 $actual")
                        done("SLEEP_MODE_WRITE_NOT_EFFECTIVE")
                    } else {
                        log("✓ 睡眠检测已${if (enabled) "开启" else "关闭"}，其他 6 位保持不变")
                        done(null)
                    }
                })
            })
        })
    }

    /** 判断是否为测量进行中的进度包（不是最终结果） */
    private fun isProgressPacket(p: RingPacket): Boolean = when {
        p.status == "noData" || p.status == "measuring" -> true
        // 体温：0 值是进度（电流/预热阶段），不是有效温度
        p.kind == "temperature" && (p.values["celsius"] ?: -1.0) == 0.0 -> true
        else -> false
    }

    /**
     * 读取戒指固件版本：SDK 的 getFirmwareVersion() 发私有命令 AA 64 00，
     * 从设备信息应答第19～22字节解析 4 段版本号。替换旧版直接 getDeviceInfo() 后
     * 手工解析 firmware0-3 字段的做法，统一走 SDK 对外方法。
     * 需已连接；失败返回错误文本。
     */
    fun getFirmwareVersion(done: (info: RingFirmwareInfo?, error: String?) -> Unit) {
        log("→ getFirmwareVersion()（私有命令 AA 64 00）")
        sdk.getFirmwareVersion { info, err ->
            if (info != null) {
                log("← 戒指固件版本：${info.version}（原始字节 ${RingProtocolHex.hex(info.serial)}）")
            } else {
                log("✗ 戒指固件版本读取失败: $err")
            }
            done(info, err)
        }
    }

    /**
     * SDK 0.2.7 新增：直读 GATT 标准 DIS 服务（0x180A）的版本字符串特征
     * 0x2A26 固件修订 / 0x2A27 硬件修订 / 0x2A28 软件修订。
     * 与 getFirmwareVersion()（私有命令 0x64 的 4 段整数）来源不同，二者不可互相冒充。
     * 需已连接；三特征全失败时返回错误文本。
     */
    fun getDeviceInfoStrings(done: (info: RingDeviceInfoStrings?, error: String?) -> Unit) {
        log("→ getDeviceInfoStrings()（GATT DIS 0x180A 直读）")
        sdk.getDeviceInfoStrings { info, err ->
            if (info != null) {
                log("← DIS版本：固件=${info.firmwareRevision} 硬件=${info.hardwareRevision} 软件=${info.softwareRevision}")
            } else {
                log("✗ DIS版本直读失败: $err")
            }
            done(info, err)
        }
    }

    /**
     * SDK 0.2.7 新增：设置 BLE 连接优先级（对齐 Android BluetoothGatt 常量）。
     * level：0 HIGH（高吞吐低延迟）/ 1 BALANCED（默认）/ 2 LOW_POWER（低功耗）。
     */
    fun setConnectionPriority(level: Int, levelName: String, done: (String) -> Unit) {
        log("→ setConnectionPriority($levelName)")
        sdk.setConnectionPriority(level) { err ->
            log(if (err.isEmpty()) "✓ 连接优先级已设为 $levelName" else "✗ 设置连接优先级失败: $err")
            done(err)
        }
    }

    /** 绿光流是独立 API，不走 request（request 会拒绝第二字节 0xDD 的绿光命令） */
    fun startGreenLight(hz: Int, done: (String) -> Unit) {
        log("→ 开启绿光流 ${hz}Hz")
        sdk.startGreenLight(hz) { err ->
            log(if (err.isEmpty()) "✓ 绿光流已开启，数据从 onPacket.samples 读取" else "✗ 绿光流开启失败: $err")
            done(err)
        }
    }

    fun stopGreenLight(done: (String) -> Unit) {
        log("→ 停止绿光流")
        sdk.stopGreenLight { err ->
            log(if (err.isEmpty()) "✓ 绿光流已停止（GATT 已断开）" else "✗ 停止绿光流: $err")
            done(err)
        }
    }

    /**
     * SDK 0.5.0 新增（SDK-API-2026-027）：红光/红外光原始流 AA DA 00，固件需 ≥ 01.08.06。
     * 固件版本由调用方从 getFirmwareVersion() 读取后传入；SDK 在写命令前校验，旧固件直接拒绝。
     */
    fun startRedInfraredLight(firmwareVersion: String, done: (String) -> Unit) {
        log("→ 开启红光/红外光流（固件 $firmwareVersion，门槛 01.08.06）")
        sdk.startRedInfraredLight(firmwareVersion) { err ->
            log(if (err.isEmpty()) "✓ 红光/红外光流已开启，数据从 onPacket(kind=redInfraredLight).samples 读取"
                else "✗ 红光/红外光流开启失败: $err")
            done(err)
        }
    }

    fun stopRedInfraredLight(done: (String) -> Unit) {
        log("→ 停止红光/红外光流")
        sdk.stopRedInfraredLight { err ->
            log(if (err.isEmpty()) "✓ 红光/红外光流已停止（GATT 已断开，需重连）" else "✗ 停止红光/红外光流: $err")
            done(err)
        }
    }

    // ---------------------------------------------------------------------
    // 工具方法
    // ---------------------------------------------------------------------

    /** 把数据包的 values / samples 拼成可读文本 */
    private fun formatPacket(p: RingPacket): String {
        val parts = mutableListOf<String>()
        p.values.forEach { (k, v) ->
            parts += if (v == v.toLong().toDouble()) "$k=${v.toLong()}" else "$k=$v"
        }
        if (p.samples.isNotEmpty()) {
            val preview = p.samples.take(8).joinToString(",")
            parts += "samples=[${preview}${if (p.samples.size > 8) ",…共${p.samples.size}" else ""}]"
        }
        // 异常码/设备拒绝帧的中文原因必须可见，否则只看到 errorCode=254 无法判断业务含义。
        if (p.errorName.isNotBlank()) parts += "原因:${p.errorName}"
        if (p.warning.isNotBlank()) parts += "注意:${p.warning.take(40)}"
        return parts.joinToString("  ")
    }

    /** 把一包列表整体状态概括为角标，提醒「回调成功不等于业务成功」 */
    private fun statusBadge(list: List<RingPacket>): String {
        val statuses = list.map { it.status }.toSet()
        return when {
            "failure" in statuses -> "[failure]"
            "notWorn" in statuses -> "[未佩戴]"
            "noData" in statuses -> "[无数据]"
            "measuring" in statuses || "measurement" in statuses -> "[测量中-进度]"
            "stopped" in statuses -> "[已停止]"
            "empty" in statuses -> "[空]"
            statuses.all { it == "data" || it == "success" || it == "received" } -> "[OK]"
            else -> "[${statuses.joinToString("/")}]"
        }
    }

    /** 暴露命令工厂给 UI，便于生成命令字节（second byte 0xDD 的绿光命令请走 startGreenLight） */
    fun commandsForTest() = sdk.commands

    private fun hex(value: Int) = "%02X".format(value)
    private fun log(msg: String) { onLog?.invoke(msg) }
}

/** 仅用于日志展示的 hex 转换（避免依赖 RingProtocol 的公开性） */
object RingProtocolHex {
    fun hex(bytes: List<Int>) = bytes.joinToString("") { "%02X".format(it) }
}
