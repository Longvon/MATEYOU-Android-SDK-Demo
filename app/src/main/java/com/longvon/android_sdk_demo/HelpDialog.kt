package com.longvon.android_sdk_demo

import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat

/**
 * 按钮帮助弹窗。
 *
 * 内容完全来自 HelpDocRepository（assets/help/ring_help.json），
 * 不在代码里硬编码功能说明，方便 SDK 调整后由同步脚本统一更新。
 */
class HelpDialog(context: Context) : Dialog(context, R.style.Theme_V19_IosDialog) {

    private lateinit var tvTitle: TextView
    private lateinit var tvMeta: TextView
    private lateinit var tvContent: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_help)
        setCanceledOnTouchOutside(true)
        window?.apply {
            attributes = attributes.apply { dimAmount = 0.4f }
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        tvTitle = findViewById(R.id.tvHelpTitle)
        tvMeta = findViewById(R.id.tvHelpMeta)
        tvContent = findViewById(R.id.tvHelpContent)
        findViewById<Button>(R.id.btnHelpClose).setOnClickListener { dismiss() }
    }

    override fun onStart() {
        super.onStart()
        window?.apply {
            val w = (context.resources.displayMetrics.widthPixels * 0.94f).toInt()
            val h = (context.resources.displayMetrics.heightPixels * 0.76f).toInt()
            setLayout(w, h)
            setGravity(Gravity.CENTER)
        }
    }

    /** 展示一条帮助；repo 未登记该按钮时显示兜底提示。 */
    fun show(entry: HelpEntry?, buttonLabel: String, sdkVersion: String) {
        if (!isShowing) show()
        if (entry == null) {
            tvTitle.text = "功能说明：$buttonLabel"
            tvMeta.text = "文档未登记此按钮 · SDK $sdkVersion"
            tvContent.text = SpannableStringBuilder().apply {
                append("该按钮尚未写入帮助目录。\n\n")
                append("补充方法：编辑 docs/help_entries.json 增加一条 id 为「$buttonLabel」的记录，\n")
                append("然后运行 node scripts/sync-help-docs.cjs 重新生成。\n")
            }
            return
        }

        tvTitle.text = entry.title
        tvMeta.text = "${entry.section}    ·    按钮：${entry.id}    ·    SDK $sdkVersion"

        val text = SpannableStringBuilder()
        if (!entry.resolved) {
            section(text, "⚠ 文档同步提示")
            body(text, "未能从 SDK 源码解析该按钮的调用，请重新运行帮助文档同步脚本。\n")
        }
        section(text, "功能介绍")
        body(text, entry.intro.ifEmpty { "（暂无说明）" } + "\n")
        section(text, "SDK 调用方法")
        code(text, entry.sdkSignature.ifEmpty { entry.sdkMethod })
        if (entry.command.isNotEmpty()) {
            section(text, "协议命令")
            code(text, entry.command)
        }
        if (entry.composedCommands.isNotEmpty()) {
            section(text, "组合命令")
            code(text, entry.composedCommands.joinToString("  →  "))
        }
        if (entry.params.isNotEmpty()) {
            section(text, "参数")
            body(text, entry.params + "\n")
        }
        if (entry.response.isNotEmpty()) {
            section(text, "返回 / 回包")
            body(text, entry.response + "\n")
        }
        if (entry.notes.isNotEmpty()) {
            section(text, "注意事项")
            entry.notes.forEach { body(text, "• $it\n") }
        }
        if (entry.tips.isNotEmpty()) {
            section(text, "使用建议")
            entry.tips.forEach { body(text, "• $it\n") }
        }
        section(text, "文档来源")
        body(text, "docs/help_entries.json → scripts/sync-help-docs.cjs → assets/help/ring_help.json\n")
        tvContent.text = text
    }

    private fun section(builder: SpannableStringBuilder, title: String) {
        val start = builder.length
        builder.append("\n$title\n")
        val end = builder.length
        builder.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        // iOS 风格：分节标题用动态主文字色，不用刺眼高饱和蓝。
        builder.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(context, R.color.ios_label)),
            start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }

    private fun body(builder: SpannableStringBuilder, value: String) {
        builder.append(value)
    }

    private fun code(builder: SpannableStringBuilder, value: String) {
        val start = builder.length
        builder.append("  $value  \n")
        val end = builder.length
        builder.setSpan(TypefaceSpan("monospace"), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        // 代码块用低对比语义色与淡背景，深浅模式自动适配。
        builder.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(context, R.color.ios_code_fg)),
            start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        builder.setSpan(
            BackgroundColorSpan(ContextCompat.getColor(context, R.color.ios_code_bg)),
            start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }
}
