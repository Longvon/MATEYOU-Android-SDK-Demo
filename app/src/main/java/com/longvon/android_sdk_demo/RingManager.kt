package com.longvon.android_sdk_demo

import android.content.Context
import com.v19.ring.RingConfig
import com.v19.ring.RingDeviceInfoStrings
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
    /** SDK 内部结构化日志：(scope, message)，由 Demo 终端窗口展示。 */
    var onSdkLog: ((String, String) -> Unit)? = null
    /** OSA 持续监测结束原因：auto / manual / disconnected。 */
    var onOsaRealtimeEnd: ((String) -> Unit)? = null

    // 当前正在等待进度的命令字（由 request 设置/清除）
    private var progressCommand: Int? = null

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
        sdk.onOsaRealtimeEnd = { reason ->
            log("[OSA持续监测] 结束：$reason")
            onOsaRealtimeEnd?.invoke(reason)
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
            if (p.command == progressCommand && isProgressPacket(p)) {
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

    /** 最终释放；之后需重建实例 */
    fun dispose(context: Context) {
        sdk.dispose()
        log("→ dispose() 已释放并立即重建实例（用于测试重新初始化）")
        sdk = newSdk(context)
        bindCallbacks()
    }

    /** 真正的最终释放：Activity onDestroy 必须调用，避免GATT与回调持有旧Activity。 */
    fun release() {
        progressCommand = null
        sdk.onDevice = null; sdk.onState = null; sdk.onError = null; sdk.onPacket = null; sdk.onLog = null; sdk.onOsaRealtimeEnd = null
        sdk.dispose()
        log("→ release()：SDK已最终释放")
        onLog = null; onDevice = null; onState = null; onPacket = null; onSdkLog = null; onOsaRealtimeEnd = null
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
        // 仅在调用方关心进度时开启进度包转发（第二字节为命令字）
        if (onProgress != null && bytes.size >= 2) progressCommand = bytes[1]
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
            progressCommand = null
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

    /** 判断是否为测量进行中的进度包（不是最终结果） */
    private fun isProgressPacket(p: RingPacket): Boolean = when {
        p.status == "noData" || p.status == "measuring" -> true
        // 体温：0 值是进度（电流/预热阶段），不是有效温度
        p.kind == "temperature" && (p.values["celsius"] ?: -1.0) == 0.0 -> true
        else -> false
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
