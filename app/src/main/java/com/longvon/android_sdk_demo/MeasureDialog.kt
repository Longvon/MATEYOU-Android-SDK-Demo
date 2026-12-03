package com.longvon.android_sdk_demo

import android.app.AlertDialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import com.v19.ring.RingPacket
import java.util.Locale

/**
 * 测量进度弹窗。
 *
 * SDK 不提供百分比进度：测量期间 onPacket 会持续回传 noData/measuring 进度包，
 * 其中 249(0xF9) 表示“功能正常、正在测量”，SDK 已过滤其读数，只保留 measurementStatus=249；
 * request 只在拿到最终结果（或 notWorn/failure）时完成。因此这里：
 *   - 每个进度包推进一小步进度条（上限 92%，留余量给最终结果）；
 *   - request 完成时跳到 100%，把结果包格式化成带单位的读数展示。
 *
 * 注意：本组件只负责 UI，不改变 RingManager 的任何日志输出。
 */
class MeasureDialog(private val context: Context) {

    private val view: View = LayoutInflater.from(context).inflate(R.layout.dialog_measure, null, false)
    private val tvTitle: TextView = view.findViewById(R.id.tvMeasureTitle)
    private val tvHint: TextView = view.findViewById(R.id.tvMeasureHint)
    private val pbMeasure: ProgressBar = view.findViewById(R.id.pbMeasure)
    private val tvPercent: TextView = view.findViewById(R.id.tvMeasurePercent)
    private val tvValue: TextView = view.findViewById(R.id.tvMeasureValue)
    private val btnClose: Button = view.findViewById(R.id.btnMeasureClose)

    private val dialog: AlertDialog = AlertDialog.Builder(context)
        .setView(view)
        .setCancelable(false) // 避免误触返回键关掉，导致看不到结果
        .create()

    private var progress = 0
    private var measuring = false

    /**
     * 关闭按钮回调：参数为关闭时是否仍在测量中。
     * true  → 需要 Activity 立即中止后台测量；
     * false → 结果已展示，只需关闭弹窗。
     */
    var onCloseRequest: ((Boolean) -> Unit)? = null

    init {
        btnClose.setOnClickListener {
            val wasMeasuring = measuring
            measuring = false
            onCloseRequest?.invoke(wasMeasuring)
            dialog.dismiss()
        }
    }

    val isShowing: Boolean get() = dialog.isShowing
    val isMeasuring: Boolean get() = measuring

    /** 点击测量按钮时调用：显示进度条，隐藏数值区 */
    fun showMeasuring(label: String) {
        progress = 6
        measuring = true
        tvTitle.text = label
        tvHint.text = "正在启动测量，请稍候…"
        pbMeasure.visibility = View.VISIBLE
        pbMeasure.progress = progress
        tvPercent.visibility = View.VISIBLE
        tvPercent.text = "$progress%"
        tvValue.visibility = View.GONE
        btnClose.text = "关闭并中止测量"
        dialog.show()
    }

    /** 收到进度包时调用：推进进度条并更新状态提示 */
    fun onProgress(packet: RingPacket) {
        if (!dialog.isShowing) return
        if (progress < 92) progress += 8
        pbMeasure.progress = progress
        tvPercent.text = "$progress%"
        // 249 = 功能正常、正在测量：明确显示状态码，但不把 249 当成读数。
        val progressCode = packet.values["measurementStatus"]?.toInt()
        tvHint.text = when {
            progressCode == 249 -> "测量进行中（249：功能正常），请保持静止…"
            packet.status == "notWorn" -> "⚠ 未检测到佩戴，请戴好戒指并保持静止"
            packet.status == "measuring" -> "测量进行中，请保持静止…"
            else -> "正在采集数据，请保持佩戴与静止…"
        }
    }

    /** request 完成时调用：进度拉满，展示最终数值 */
    fun showResult(label: String, packets: List<RingPacket>?, failure: String?) {
        val text = buildResultText(packets, failure)
        measuring = false
        progress = 100
        tvTitle.text = label
        tvHint.text = when {
            failure != null -> "测量失败"
            packets.isNullOrEmpty() -> "无返回数据"
            packets.any { it.kind == "rejected" } -> "设备拒绝（未开始测量）"
            packets.any { it.status == "failure" || it.status == "notWorn" || it.status == "noData" } -> "未取得读数"
            else -> "测量完成"
        }
        pbMeasure.visibility = View.VISIBLE
        pbMeasure.progress = 100
        tvPercent.visibility = View.VISIBLE
        tvPercent.text = "100%"
        tvValue.text = text
        tvValue.visibility = View.VISIBLE
        btnClose.text = "知道了"

        // 用户可能已手动关闭弹窗，此时用 Toast 兜底，避免结果丢失
        if (!dialog.isShowing) {
            Toast.makeText(context, "$label：$text", Toast.LENGTH_LONG).show()
        }
    }

    fun dismiss() {
        measuring = false
        if (dialog.isShowing) dialog.dismiss()
    }

    // ---------------------------------------------------------------------
    // 结果格式化
    // ---------------------------------------------------------------------

    private fun buildResultText(packets: List<RingPacket>?, failure: String?): String {
        if (failure != null) {
            return "失败原因：$failure\n\n若超时或未就绪，请确认戒指已佩戴、连接正常后重试。"
        }
        if (packets.isNullOrEmpty()) return "设备未返回数据包，请重试。"

        return buildString {
            packets.forEachIndexed { index, p ->
                if (packets.size > 1) append("第 ${index + 1} 包\n")
                append(when {
                    p.status == "notWorn" -> "未检测到佩戴\n请戴好戒指后重新测量"
                    p.status == "noData" -> "无有效数据\n请保持佩戴、静止后重试"
                    p.status == "failure" -> formatFailurePacket(p)
                    p.values["measurementStatus"]?.toInt() == 249 -> "收到 249（功能正常、测量中），未取得最终读数，请重新测量"
                    p.status == "measuring" -> "测量尚未完成，请重新测量"
                    else -> formatByKind(p)
                })
                if (index < packets.size - 1) append("\n\n")
            }
        }
    }

    /**
     * 失败包格式化：显示错误码与 SDK 解码的语义（如 247=戒指被平放），
     * 而不是笼统的「设备返回失败」——真机测试中 247 平放被误读为 App 故障。
     */
    private fun formatFailurePacket(p: RingPacket): String = buildString {
        append("设备返回失败\n")
        val code = p.values["errorCode"]?.toInt()
        if (code != null) append("错误码 $code")
        if (p.errorName.isNotBlank()) append(if (code != null) "：${p.errorName}" else p.errorName)
        if (code != null || p.errorName.isNotBlank()) append("\n")
        if (code == 254) {
            // 真机实测：拒绝帧后持续监听 75 秒只有电量包，无任何测量数据到达。
            append("设备已明确拒绝该命令，继续等待不会产生测量数据。\n")
            append("请确认固件是否已开启对应测量功能（如呼吸率），或升级固件后重试。")
        } else {
            append(p.warning.ifBlank { "请确认佩戴状态后重试" })
        }
    }

    /** 按 kind 转成带单位的读数；未知类型则退化成 values 列表 */
    private fun formatByKind(p: RingPacket): String {
        val v = p.values
        return when (p.kind) {
            "heartRate" -> listOfNotNull(
                v["bpm"]?.let { "心率  ${fmt(it)} 次/分" },
                v["confidence"]?.let { "置信度  ${fmt(it)}" }
            ).joinToString("\n")

            "spo2" -> listOfNotNull(
                v["percent"]?.let { "血氧  ${fmt(it)} %" },
                v["confidence"]?.let { "置信度  ${fmt(it)}" }
            ).joinToString("\n")

            "respiration" -> listOfNotNull(
                v["respirationsPerMinute"]?.let { "呼吸率  ${fmt(it)} 次/分" },
                v["reliability"]?.let { "可靠性  ${fmt(it)}" }
            ).joinToString("\n")

            "hrvRaw" -> listOfNotNull(
                v["hrv"]?.let { "HRV  ${fmt(it)} ms" },
                v["timeInterval"]?.let { "时间间隔  ${fmt(it)}" }
            ).joinToString("\n")

            "acceleration" -> listOfNotNull(
                v["xG"]?.let { "X  ${fmt(it, 3)} G" },
                v["yG"]?.let { "Y  ${fmt(it, 3)} G" },
                v["zG"]?.let { "Z  ${fmt(it, 3)} G" }
            ).joinToString("\n")

            "touch" -> listOfNotNull(
                v["touch"]?.let { "触摸值  ${fmt(it)}" },
                v["isWorn"]?.let { "佩戴状态  ${fmt(it)}" }
            ).joinToString("\n")

            "temperature" -> {
                // 真机 01.08.05 + Android AAR 0.4.4：celsius 实际为体表温度（皮温），
                // skinCelsius 实际为体温。字段名沿用 SDK 契约，这里按真机语义展示，不按字段名直译。
                val c = v["celsius"] ?: Double.NaN
                if (c <= 0.0) {
                    "温度为进度值（0℃），未取得有效读数，请重新测量"
                } else {
                    buildString {
                        append("体表温度  ${fmt(c, 1)} ℃")
                        v["skinCelsius"]?.let { append("\n体温  ${fmt(it, 1)} ℃") }
                    }
                }
            }

            "quickCheck" -> listOfNotNull(
                v["bpm"]?.let { "心率  ${fmt(it)} 次/分" },
                v["spo2"]?.let { "血氧  ${fmt(it)} %" },
                v["motion"]?.let { "运动  ${fmt(it)}" }
            ).joinToString("\n")

            else -> v.entries.joinToString("\n") { (k, value) -> "$k  ${fmt(value)}" }
                .ifBlank { "收到数据帧，但无可展示字段（cmd=${"%02X".format(p.command)}）" }
        }
    }

    private fun fmt(value: Double, digits: Int = 0): String =
        if (digits == 0) value.toLong().toString() else String.format(Locale.US, "%.${digits}f", value)
}
