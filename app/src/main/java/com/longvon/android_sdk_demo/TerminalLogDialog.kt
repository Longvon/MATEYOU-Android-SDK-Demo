package com.longvon.android_sdk_demo

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * 独立终端风格日志窗口。
 *
 * 着色参照 macOS Terminal / Linux 控制台的 ANSI 语义色，按“命令类型”分类：
 * - 行首符号（→ ← ✓ ✗ ○）与 [标签] 使用加粗提示色，正文使用对应类别色；
 * - →命令=青  ←回包=蓝  ✓成功=亮绿  ✗错误=红  ○提示=黄  [包]=紫  [状态]=亮白
 *   [设备]=蓝  [诊断]=洋红  [SDK:x]=暗灰  警告=黄  其余=暗灰；
 * - 行内 HEX 帧（如 AA0D00 / AA 0D 00）琥珀色高亮，MAC 地址蓝色高亮；
 * - 顶部提供颜色图例，每次 show() 按当前语言重建。
 *
 * 实时流每包都会产生日志，因此追加采用“合并渲染 + 增量 Span”，避免 300 行文本
 * 在高频回包下被反复全量重建导致主线程卡顿。
 */
class TerminalLogDialog(context: Context) : Dialog(context) {

    private val tvLog: TextView
    private val scrollLog: ScrollView
    private val logLines = ArrayDeque<String>()
    private val pendingLines = ArrayDeque<String>()
    private val renderHandler = Handler(Looper.getMainLooper())
    private var renderScheduled = false
    private var rebuildAll = false

    /** 日志语义类别：决定行首提示色（加粗）与正文色。 */
    private enum class LogKind { ERROR, SUCCESS, TX, RX, NOTICE, PACKET, DEVICE, STATE, DIAG, SDK, WARN, DIM }

    /** SDK 结构化日志筛选：全部 / 仅问题（WARN+ERROR）/ 仅SDK。 */
    private enum class FilterMode { ALL, PROBLEMS, SDK_ONLY }
    private var filterMode: FilterMode = FilterMode.ALL
    private val sdkLevelRegex = Regex("\\[(DEBUG|INFO|WARN|ERROR)\\]")

    private val promptColor = HashMap<LogKind, Int>()
    private val bodyColor = HashMap<LogKind, Int>()
    private var hexColor = 0
    private var macColor = 0

    /** 连续或空格分隔的十六进制帧（≥3 字节且含 A-F），避开纯数字与 0x85 这类前缀。 */
    private val hexRegex = Regex("(?<![0-9A-Fa-f])(?=[0-9A-F ]*[A-F])[0-9A-F]{2}(?: ?[0-9A-F]){4,}(?![0-9A-Fa-f])")

    /** BLE MAC 地址（DF:1D:22:39:6B:0B 形式）。 */
    private val macRegex = Regex("\\b(?:[0-9A-F]{2}:){5}[0-9A-F]{2}\\b")

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_terminal)
        // 日志窗口只通过右上角 × 关闭，避免查看日志时误触外部导致窗口消失。
        setCanceledOnTouchOutside(false)

        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = 0.45f }
        }

        tvLog = findViewById(R.id.tvTerminalLog)
        scrollLog = findViewById(R.id.scrollTerminal)
        // 控制台习惯：长按可选中复制片段；工具栏 copy 仍复制全部。
        tvLog.setTextIsSelectable(true)

        findViewById<Button>(R.id.btnTerminalClose).setOnClickListener { dismiss() }
        findViewById<Button>(R.id.btnTerminalCopy).setOnClickListener { copyLog() }
        findViewById<Button>(R.id.btnTerminalClear).setOnClickListener { clear() }
        findViewById<Button>(R.id.btnTerminalFilter).setOnClickListener {
            filterMode = when (filterMode) {
                FilterMode.ALL -> FilterMode.PROBLEMS
                FilterMode.PROBLEMS -> FilterMode.SDK_ONLY
                FilterMode.SDK_ONLY -> FilterMode.ALL
            }
            updateFilterButton()
            rebuildAll = true
            renderHandler.removeCallbacksAndMessages(null)
            renderScheduled = false
            renderAll()
        }
        updateFilterButton()

        val cError = ContextCompat.getColor(context, R.color.terminal_error)
        val cSuccess = ContextCompat.getColor(context, R.color.terminal_text)
        val cTx = ContextCompat.getColor(context, R.color.terminal_info)
        val cRx = ContextCompat.getColor(context, R.color.terminal_rx)
        val cNotice = ContextCompat.getColor(context, R.color.terminal_warn)
        val cPacket = ContextCompat.getColor(context, R.color.terminal_packet)
        val cState = ContextCompat.getColor(context, R.color.terminal_state)
        val cDiag = ContextCompat.getColor(context, R.color.terminal_diag)
        val cDim = ContextCompat.getColor(context, R.color.terminal_text_dim)
        hexColor = ContextCompat.getColor(context, R.color.terminal_hex)
        macColor = cRx

        promptColor[LogKind.ERROR] = cError; bodyColor[LogKind.ERROR] = cError
        promptColor[LogKind.SUCCESS] = cSuccess; bodyColor[LogKind.SUCCESS] = cSuccess
        promptColor[LogKind.TX] = cTx; bodyColor[LogKind.TX] = cTx
        promptColor[LogKind.RX] = cRx; bodyColor[LogKind.RX] = cRx
        promptColor[LogKind.NOTICE] = cNotice; bodyColor[LogKind.NOTICE] = cNotice
        promptColor[LogKind.PACKET] = cPacket; bodyColor[LogKind.PACKET] = cPacket
        promptColor[LogKind.DEVICE] = cRx; bodyColor[LogKind.DEVICE] = cRx
        promptColor[LogKind.STATE] = cState; bodyColor[LogKind.STATE] = cState
        promptColor[LogKind.DIAG] = cDiag; bodyColor[LogKind.DIAG] = cDiag
        promptColor[LogKind.SDK] = cDim; bodyColor[LogKind.SDK] = cDim
        promptColor[LogKind.WARN] = cNotice; bodyColor[LogKind.WARN] = cNotice
        promptColor[LogKind.DIM] = cDim; bodyColor[LogKind.DIM] = cDim

        renderAll()
    }

    override fun onStart() {
        super.onStart()
        window?.apply {
            val height = (context.resources.displayMetrics.heightPixels * 0.78f).toInt()
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, height)
            setGravity(Gravity.BOTTOM)
        }
        renderLegend()
        scrollToBottom()
    }

    override fun dismiss() {
        renderHandler.removeCallbacksAndMessages(null)
        renderScheduled = false
        super.dismiss()
    }

    /** 追加一行原始日志；保留原文本，仅按内容着色。高频日志由Handler合并为一次渲染。 */
    fun append(message: String) {
        logLines.addLast(message)
        if (logLines.size > MAX_LINES) {
            logLines.removeFirst()
            rebuildAll = true // 裁剪队首后需要整段重绘，否则旧行无法移除。
        }
        if (matchesFilter(message)) pendingLines.addLast(message)
        scheduleRender()
    }

    /** 筛选只影响显示与复制以外的视图；原始 logLines 始终保留，切换筛选可回看。 */
    private fun matchesFilter(line: String): Boolean = when (filterMode) {
        FilterMode.ALL -> true
        FilterMode.PROBLEMS -> line.contains("[WARN]") || line.contains("[ERROR]") ||
            line.startsWith("✗") || line.contains("FAILED") || line.contains("PROTOCOL_ERROR")
        FilterMode.SDK_ONLY -> sdkLevelRegex.containsMatchIn(line) || line.contains("[SDK:")
    }

    private fun updateFilterButton() {
        val button = findViewById<Button>(R.id.btnTerminalFilter) ?: return
        button.text = when (filterMode) {
            FilterMode.ALL -> L10n.t("全部", "all")
            FilterMode.PROBLEMS -> L10n.t("问题", "warn+err")
            FilterMode.SDK_ONLY -> L10n.t("仅SDK", "sdk")
        }
    }

    fun clear() {
        logLines.clear()
        pendingLines.clear()
        renderHandler.removeCallbacksAndMessages(null)
        renderScheduled = false
        rebuildAll = false
        tvLog.text = ""
        Toast.makeText(context, "日志已清空，等待新的 SDK 输出…", Toast.LENGTH_SHORT).show()
    }

    /** 当前保留的日志行数，供测试/诊断读取。 */
    fun lineCount(): Int = logLines.size

    private fun copyLog() {
        val text = if (logLines.isEmpty()) "(empty log)" else logLines.joinToString("\n")
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("v19-ring-sdk-log", text))
        Toast.makeText(context, "已复制 ${logLines.size} 行日志", Toast.LENGTH_SHORT).show()
    }

    private fun scheduleRender() {
        if (renderScheduled) return
        renderScheduled = true
        renderHandler.post {
            renderScheduled = false
            if (rebuildAll || pendingLines.size > 32) {
                rebuildAll = false
                pendingLines.clear()
                renderAll()
            } else {
                appendPending()
            }
        }
    }

    private fun appendPending() {
        if (pendingLines.isEmpty()) return
        val builder = SpannableStringBuilder(tvLog.text)
        while (!pendingLines.isEmpty()) {
            val line = pendingLines.removeFirst()
            if (builder.isNotEmpty()) builder.append('\n')
            styleLine(builder, line)
        }
        tvLog.text = builder
        scrollToBottom()
    }

    private fun renderAll() {
        val builder = SpannableStringBuilder()
        logLines.filter { matchesFilter(it) }.forEachIndexed { index, line ->
            if (index > 0) builder.append('\n')
            styleLine(builder, line)
        }
        tvLog.text = builder
        scrollToBottom()
    }

    /**
     * 单行着色：正文铺类别色；行首符号 / [标签] 用加粗提示色；
     * 行内 HEX 帧与 MAC 地址叠加高亮色（后设的 Span 覆盖先设的正文色）。
     */
    private fun styleLine(builder: SpannableStringBuilder, line: String) {
        if (line.isEmpty()) {
            builder.append(' ')
            return
        }
        val start = builder.length
        builder.append(line)
        val kind = kindFor(line)
        bodyColor[kind]?.let { builder.setSpan(ForegroundColorSpan(it), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }

        val prefixEnd = start + prefixLength(line)
        if (prefixEnd > start) {
            promptColor[kind]?.let { builder.setSpan(ForegroundColorSpan(it), start, prefixEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
            builder.setSpan(StyleSpan(Typeface.BOLD), start, prefixEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        hexRegex.findAll(line).forEach { m ->
            builder.setSpan(ForegroundColorSpan(hexColor), start + m.range.first, start + m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        macRegex.findAll(line).forEach { m ->
            builder.setSpan(ForegroundColorSpan(macColor), start + m.range.first, start + m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    /**
     * 日志分类：行首符号（→ ← ○ ✓ ✗）优先——回包内容含“成功”不应被染绿；
     * 标签行内容含明确错误语义时保持红色（避免 errorCode=249 这类正常诊断误判）。
     */
    private fun kindFor(line: String): LogKind = when (line.firstOrNull()) {
        '→' -> LogKind.TX
        '←' -> LogKind.RX
        '○' -> LogKind.NOTICE
        '✗' -> LogKind.ERROR
        '✓' -> LogKind.SUCCESS
        else -> when {
            // SDK 0.4.1 结构化日志：级别标记优先于正文关键词，避免普通正文里的 "errorCode" 误染红。
            line.contains("[ERROR]") -> LogKind.ERROR
            line.contains("[WARN]") -> LogKind.WARN
            line.contains("[DEBUG]") -> LogKind.DIM
            line.contains("✗") || line.contains("失败") || line.contains("FAILED") ||
                line.contains("[会话错误]") || line.contains("PROTOCOL_ERROR") ||
                line.contains("COMMAND_TIMEOUT") || line.contains("error:") -> LogKind.ERROR

            line.contains("✓") || line.contains("成功") -> LogKind.SUCCESS

            line.startsWith("[包]") -> LogKind.PACKET
            line.startsWith("[设备]") -> LogKind.DEVICE
            line.startsWith("[状态]") -> LogKind.STATE
            line.startsWith("[SDK:") -> LogKind.SDK

            line.startsWith("[诊断") || line.startsWith("[对比测试") || line.startsWith("[连接验证") ||
                line.startsWith("[扫描") -> LogKind.DIAG

            line.contains("警告") || line.contains("WARN") -> LogKind.WARN

            else -> LogKind.DIM
        }
    }

    /** 行首提示（符号或 [标签]）长度：加粗显示，模拟 shell 提示符。 */
    private fun prefixLength(line: String): Int {
        val first = line.firstOrNull() ?: return 0
        if (first in "→←✓✗○") return 1
        if (first == '[') {
            val end = line.indexOf(']')
            if (end > 0) return end + 1
        }
        return 0
    }

    /** 顶部颜色图例：按当前语言重建，形如 `# →cmd ←rx ✓ok ✗err ○info [pkt] hex`。 */
    private fun renderLegend() {
        val tv = findViewById<TextView>(R.id.tvTerminalLegend) ?: return
        val builder = SpannableStringBuilder()
        fun chip(zh: String, en: String, color: Int) {
            val text = L10n.t(zh, en)
            val s = builder.length
            builder.append(text)
            builder.setSpan(ForegroundColorSpan(color), s, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            builder.append("  ")
        }
        builder.append("# ")
        chip("→命令", "→cmd", promptColor[LogKind.TX] ?: 0)
        chip("←回包", "←rx", promptColor[LogKind.RX] ?: 0)
        chip("✓成功", "✓ok", promptColor[LogKind.SUCCESS] ?: 0)
        chip("✗错误", "✗err", promptColor[LogKind.ERROR] ?: 0)
        chip("○提示", "○info", promptColor[LogKind.NOTICE] ?: 0)
        chip("[包]", "[pkt]", promptColor[LogKind.PACKET] ?: 0)
        chip("[状态]", "[state]", promptColor[LogKind.STATE] ?: 0)
        chip("[诊断]", "[diag]", promptColor[LogKind.DIAG] ?: 0)
        chip("[SDK]", "[sdk]", promptColor[LogKind.SDK] ?: 0)
        chip("[ERR]", "[err]", promptColor[LogKind.ERROR] ?: 0)
        chip("[WARN]", "[warn]", promptColor[LogKind.WARN] ?: 0)
        chip("HEX帧", "HEX", hexColor)
        tv.text = builder
    }

    private fun scrollToBottom() {
        scrollLog.post { scrollLog.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private companion object {
        const val MAX_LINES = 300
    }
}
