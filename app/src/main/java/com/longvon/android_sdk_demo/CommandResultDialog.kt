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

    fun show(label: String, bytes: List<Int>, packets: List<RingPacket>?, failure: String?) {
        if (isShowing) dismiss()
        show()
        tvTitle.text = label
        tvMeta.text = buildString {
            append("命令  ${RingProtocolHex.hex(bytes)}")
            append("    ·    回包  ${packets?.size ?: 0} 个")
            if (!failure.isNullOrEmpty()) append("    ·    失败：$failure")
        }
        tvContent.text = buildContent(label, packets, failure)
    }

    private fun buildContent(label: String, packets: List<RingPacket>?, failure: String?): String {
        if (!failure.isNullOrEmpty()) {
            return buildString {
                append("命令失败：$failure\n\n")
                // SDK_API对外接口文档.md：fwRevStr 是云端设备列表字段/上传 Header，不是 BLE 0x73 命令值。
                if (label.contains("版本")) {
                    append("说明：AA 73 00 是厂商软件版本命令，不等于云端固件版本 fwRevStr。\n")
                    append("fwRevStr 来自云端已绑定设备列表 data[].fwRevStr，用于上传 Header 与固件查询；\n")
                    append("当前真机固件不响应该命令，超时后连接会断开（文档已标注 DIS 直读缺失）。\n\n")
                }
                append("若是超时或 NOT_READY，请确认戒指已连接且当前没有其他命令/测量在执行，然后重试。")
            }
        }
        if (packets.isNullOrEmpty()) return "设备未返回数据包，请重试。"

        return buildString {
            packets.forEachIndexed { index, p ->
                if (packets.size > 1) append("第 ${index + 1} 包（cmd=${"%02X".format(p.command)} / seq=${"%02X".format(p.sequence)}）\n")
                append(format(p))
                append("\n\n原始帧：${RingProtocolHex.hex(p.raw)}")
                if (p.warning.isNotBlank()) append("\n注意：${p.warning}")
                if (index < packets.size - 1) append("\n\n────────────────\n\n")
            }
        }
    }

    /** 按包类型输出可读字段；未解析的类型展示 values + 原始载荷。 */
    private fun format(p: RingPacket): String = when (p.kind) {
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

        "time" -> "设备时间戳：${p.values["timestampSeconds"]?.toLong() ?: "-"} 秒"

        "deviceInfo" -> buildString {
            append("固件版本字段：")
            append((0..3).map { p.values["firmware$it"]?.toLong()?.toString() ?: "-" }.joinToString("."))
            append("\n设备信息原始载荷：${RingProtocolHex.hex(p.payload)}")
            append("\n（序列号编码固件未最终定义，请以原始字节为准）")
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
                append("说明：当前 historyLayout=raw，载荷含义未最终确认；按原始字节展示，不推断睡眠分期或时长。\n")
            }
        }

        "ack" -> "状态：${p.status}${if (p.status == "success") "（命令已执行）" else ""}"

        "raw" -> buildString {
            append("命令字：${"%02X".format(p.command)}  序列：${"%02X".format(p.sequence)}")
            append("\n未解析到专用字段，按原始帧查看。")
            val payload = p.raw.drop(3)
            val ascii = payload.map { if (it in 32..126) it.toChar() else '.' }.joinToString("")
            append("\n可打印载荷：$ascii")
        }

        else -> p.values.entries.joinToString("\n") { (k, v) -> "$k  ${fmt(v)}" }
            .ifBlank { "收到数据帧，但无可展示字段（kind=${p.kind}）" }
    }

    private fun fmt(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value)
}
