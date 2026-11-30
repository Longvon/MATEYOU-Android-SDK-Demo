package com.longvon.android_sdk_demo

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import com.v19.ring.RingPacket
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 普通命令结果弹窗。
 *
 * 设备信息/时间等非测量命令原本只在日志窗口输出结果，用户点击后看不到数值。
 * 本弹窗在 runCommand 完成时展示解析后的字段和原始帧；日志路径完全不变。
 */
class CommandResultDialog(context: Context) : Dialog(context, R.style.Theme_V19_IosDialog) {

    private lateinit var tvTitle: TextView
    private lateinit var tvMeta: TextView
    private lateinit var tvContent: TextView

    /** 首页已确认的戒指固件版本（getFirmwareVersion + DIS 兜底），由调用方传入。 */
    private var deviceFirmware: String? = null

    /** 被拒绝/失败命令的替代版本来源说明，由调用方传入，避免界面只显示裸 errorCode。 */
    private var versionHint: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_command_result)
        setCanceledOnTouchOutside(true)
        window?.apply {
            attributes = attributes.apply { dimAmount = 0.4f }
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        tvTitle = findViewById(R.id.tvResultTitle)
        tvMeta = findViewById(R.id.tvResultMeta)
        tvContent = findViewById(R.id.tvResultContent)
        findViewById<Button>(R.id.btnResultClose).setOnClickListener { dismiss() }
    }

    override fun onStart() {
        super.onStart()
        window?.apply {
            val w = (context.resources.displayMetrics.widthPixels * 0.94f).toInt()
            val h = (context.resources.displayMetrics.heightPixels * 0.72f).toInt()
            setLayout(w, h)
            setGravity(Gravity.CENTER)
        }
    }

    fun show(
        label: String,
        bytes: List<Int>,
        packets: List<RingPacket>?,
        failure: String?,
        firmware: String? = null,
        hint: String? = null
    ) {
        if (isShowing) dismiss()
        deviceFirmware = firmware
        versionHint = hint
        show()
        tvTitle.text = label
        tvMeta.text = buildString {
            append("命令  ${RingProtocolHex.hex(bytes)}")
            append("    ·    回包  ${packets?.size ?: 0} 个")
            if (!failure.isNullOrEmpty()) append("    ·    失败：$failure")
        }
        tvContent.text = buildContent(label, packets, failure)
    }

    /** 展示非命令类纯文本结果（如渠道算法数据查询的 JSON），复用同一弹窗外壳。 */
    fun showText(label: String, meta: String, text: String) {
        if (isShowing) dismiss()
        show()
        tvTitle.text = label
        tvMeta.text = meta
        tvContent.text = text
    }

    private fun buildContent(label: String, packets: List<RingPacket>?, failure: String?): String {
        if (!failure.isNullOrEmpty()) {
            return buildString {
                append("命令失败：$failure\n\n")
                // SDK_API对外接口文档.md：fwRevStr 是云端设备列表字段/上传 Header，不是 BLE 0x73 命令值。
                if (label.contains("版本")) {
                    append("说明：AA 73 00 是厂商软件版本命令，不等于云端固件版本 fwRevStr。\n")
                    append("fwRevStr 来自云端已绑定设备列表 data[].fwRevStr，用于上传 Header 与固件查询。\n")
                    append("当前真机固件对该命令返回拒绝帧 AA73FE（errorCode=254），属于设备侧限制，不是 SDK 解析错误；\n")
                    append("可用版本请以 GATT DIS 0x2A26/0x2A28 或 AA 64 00 为准。\n\n")
                }
                append("若是超时或 NOT_READY，请确认戒指已连接且当前没有其他命令/测量在执行，然后重试。")
                if (!versionHint.isNullOrBlank()) append("\n\n可用版本：\n$versionHint")
            }
        }
        if (packets.isNullOrEmpty()) return "设备未返回数据包，请重试。"

        val rejected = packets.firstOrNull { it.kind == "rejected" || it.values["errorCode"]?.toLong() == 254L }
        return buildString {
            packets.forEachIndexed { index, p ->
                if (packets.size > 1) append("第 ${index + 1} 包（cmd=${"%02X".format(p.command)} / seq=${"%02X".format(p.sequence)}）\n")
                append(format(label, p))
                if (p === rejected && !versionHint.isNullOrBlank()) {
                    append("\n\n可用版本（其他来源）：\n").append(versionHint)
                }
                append("\n\n原始帧：${RingProtocolHex.hex(p.raw)}")
                if (p.warning.isNotBlank()) append("\n注意：${p.warning}")
                if (index < packets.size - 1) append("\n\n────────────────\n\n")
            }
        }
    }

    /** 按包类型输出可读字段；未解析的类型展示 values + 原始载荷。 */
    private fun format(label: String, p: RingPacket): String = when (p.kind) {
        "battery" -> {
            val percent = p.values["percent"]?.toLong() ?: -1
            val voltage = p.values["voltageMv"]?.toLong() ?: 0
            val charge = p.values["chargeState"]?.toLong() ?: -1
            val chargeText = when {
                charge > 0 -> "充电中（原始值 $charge）"
                charge == 0L -> "未充电（原始值 0）"
                else -> "未知（原始值 $charge）"
            }
            "电量：$percent %\n电压：$voltage mV\n充电状态：$chargeText"
        }

        "time" -> formatDeviceTime(p.values["timestampSeconds"]?.toLong())

        "deviceInfo" -> buildString {
            append("固件版本：${effectiveFirmware(p)}\n")
            append("设备信息原始载荷：${RingProtocolHex.hex(p.payload)}\n")
            append("（与首页同口径：getFirmwareVersion 解析前 3 段，无效时取 GATT DIS）")
        }

        "historyCounts" -> p.values.entries.joinToString("\n") { (k, v) -> "$k  ${fmt(v)} 条" }

        "history" -> buildString {
            val count = p.values["packetCount"]?.toLong() ?: -1
            val index = p.values["packetIndex"]?.toLong() ?: -1
            val length = p.values["packetLength"]?.toLong() ?: -1
            append("历史分包：第 $index / $count 包，载荷长度 $length 字节\n")
            append("状态：${p.status}\n")
            if (p.status == "empty") append("设备无该类型历史记录。\n")
            if (p.payload.isNotEmpty()) {
                append("载荷（${p.payload.size} 字节）：${RingProtocolHex.hex(p.payload)}\n")
                append("说明：此处按 historyLayout=raw 展示原始载荷；「上传睡眠基础数据」按钮会按 14 字节业务头另行转换为 type=4。\n")
            }
        }

        "ack" -> "状态：${p.status}${if (p.status == "success") "（命令已执行）" else ""}"

        "rejected" -> buildString {
            val code = p.values["errorCode"]?.toLong()
            val reason = p.errorName.ifBlank { "设备拒绝或功能未开启（当前固件未支持该命令）" }
            append("结果：设备拒绝（未执行）\n")
            if (code != null) {
                append("errorCode：$code（0x${"%02X".format(code)}）· $reason\n")
            } else {
                append("原因：$reason\n")
            }
            append("说明：AA ${"%02X".format(p.command)} FE 是设备返回的拒绝帧，SDK 已识别为 rejected/failure；")
            append("这是设备侧行为，不是解析错误、超时或连接断开。\n")
            if (label.contains("版本")) {
                append("版本命令 AA 73 00 被拒绝时，请以 GATT DIS 0x2A26/0x2A28 或 AA 64 00 的版本为准；")
                append("云端 fwRevStr 仍需联网查询，不等同于 BLE 命令返回值。")
            }
        }

        "raw" -> buildString {
            append("命令字：${"%02X".format(p.command)}  序列：${"%02X".format(p.sequence)}")
            append("\n未解析到专用字段，按原始帧查看。")
            val payload = p.raw.drop(3)
            val ascii = payload.map { if (it in 32..126) it.toChar() else '.' }.joinToString("")
            append("\n可打印载荷：$ascii")
        }

        else -> buildString {
            append(p.values.entries.joinToString("\n") { (k, v) -> "$k  ${fmt(v)}" })
            if (p.errorName.isNotBlank()) append("\n原因：${p.errorName}")
        }.ifBlank { "收到数据帧，但无可展示字段（kind=${p.kind}）" }
    }

    /** 与首页摘要同源：优先用 Activity 已确认的固件版本，缺省时按原始段解析。 */
    private fun effectiveFirmware(p: RingPacket): String {
        val cached = deviceFirmware?.trim()
        if (!cached.isNullOrEmpty() && cached != "未读取" && cached != "无数据" &&
            !cached.startsWith("读取失败")
        ) return cached
        val segments = (0..2).map { p.values["firmware$it"]?.toLong() ?: -1L }
        return if (segments.all { it in 0..255 } && segments.any { it != 0L }) {
            segments.joinToString(".") { "%02d".format(it) }
        } else {
            "无数据"
        }
    }

    /**
     * AA 52 01 回包只有 u32 Unix 秒级时间戳，不含时区字段。
     * 保留原始秒数便于开发者核对，同时按本机时区与 UTC 各给出一份可读时间。
     */
    private fun formatDeviceTime(seconds: Long?): String {
        if (seconds == null || seconds <= 0 || seconds > 4_102_444_799L) {
            return "设备时间戳：${seconds?.toString() ?: "-"} 秒（Unix UTC）\n转换时间：-（时间戳为空或超出可转换范围）"
        }
        val instant = Instant.ofEpochSecond(seconds)
        val zone = ZoneId.systemDefault()
        val local = instant.atZone(zone)
        val offset = local.offset
        val offsetText = if (offset == ZoneOffset.UTC) "UTC" else buildString {
            append("UTC")
            append(if (offset.totalSeconds >= 0) "+" else "-")
            val total = Math.abs(offset.totalSeconds)
            append(String.format(Locale.US, "%02d:%02d", total / 3600, (total % 3600) / 60))
        }
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
        return buildString {
            append("设备时间戳：$seconds 秒（Unix UTC）\n")
            append("本机时区：${zone.id}（$offsetText）\n")
            append("转换时间：${formatter.format(local)}（$offsetText）\n")
            append("UTC 时间：${formatter.format(instant.atZone(ZoneOffset.UTC))}\n")
            append("说明：设备回包不含时区字段，按本机时区换算；Demo 校时写入 UTC+08:00。")
        }
    }

    private fun fmt(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value)
}
