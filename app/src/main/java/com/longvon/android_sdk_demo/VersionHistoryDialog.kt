package com.longvon.android_sdk_demo

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView

/** 版本历史弹窗：读取构建时生成的 version-history.json，展示 Demo 每次递增记录。 */
class VersionHistoryDialog(context: Context) : Dialog(context, R.style.Theme_V19_IosDialog) {

    private lateinit var tvTitle: TextView
    private lateinit var tvCurrent: TextView
    private lateinit var tvBody: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_version_history)
        setCanceledOnTouchOutside(true)
        window?.apply {
            attributes = attributes.apply { dimAmount = 0.4f }
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        tvTitle = findViewById(R.id.tvVersionHistoryTitle)
        tvCurrent = findViewById(R.id.tvVersionHistoryCurrent)
        tvBody = findViewById(R.id.tvVersionHistoryBody)
        findViewById<Button>(R.id.btnVersionHistoryClose).setOnClickListener { dismiss() }
    }

    override fun onStart() {
        super.onStart()
        window?.apply {
            val w = (context.resources.displayMetrics.widthPixels * 0.94f).toInt()
            val h = (context.resources.displayMetrics.heightPixels * 0.82f).toInt()
            setLayout(w, h)
            setGravity(Gravity.CENTER)
        }
    }

    fun show(catalog: VersionCatalog) {
        if (!isShowing) show()
        tvTitle.text = L10n.t("版本历史 / Version History", "Version History")
        tvCurrent.text = L10n.t(
            "当前：Demo ${catalog.currentVersion} (${catalog.currentCode}) · SDK ${catalog.sdkVersion} · 发布 ${catalog.releasedAt}\n规则：每次更新运行 scripts/bump-version.cjs 递增版本并记录变更。",
            "Current: Demo ${catalog.currentVersion} (${catalog.currentCode}) · SDK ${catalog.sdkVersion} · released ${catalog.releasedAt}\nRule: run scripts/bump-version.cjs on every update to bump the version and record changes."
        )
        tvBody.text = if (catalog.history.isEmpty()) {
            L10n.t("暂无版本记录。", "No version records.")
        } else {
            buildString {
                catalog.history.forEachIndexed { index, release ->
                    if (index > 0) append("\n\n")
                    append("● ${release.versionName} (${release.versionCode})  ${release.date}\n")
                    val summary = if (L10n.isEn && release.summaryEn.isNotBlank()) release.summaryEn else release.summary
                    if (summary.isNotBlank()) append("  $summary\n")
                    val changes = if (L10n.isEn && release.changesEn.isNotEmpty()) release.changesEn else release.changes
                    changes.forEach { append("  • $it\n") }
                }
            }
        }
    }
}
