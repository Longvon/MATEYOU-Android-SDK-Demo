package com.longvon.android_sdk_demo

import android.app.AlertDialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * 快检专用弹窗：60 秒连续测量期间逐条追加结果。
 *
 * 与 MeasureDialog 的区别：快检协议（AA D6 00）是 60 秒流程，真机每次请求
 * 返回一组 bpm/spo2/motion，Demo 在 60 秒内连续请求并追加列表；用户可以
 * 随时点关闭，Activity 收到回调后中止在途请求。
 */
class QuickCheckDialog(private val context: Context) {

    private val view: View = LayoutInflater.from(context).inflate(R.layout.dialog_quick_check, null, false)
    private val tvTitle: TextView = view.findViewById(R.id.tvQuickTitle)
    private val tvStatus: TextView = view.findViewById(R.id.tvQuickStatus)
    private val tvHint: TextView = view.findViewById(R.id.tvQuickHint)
    private val scrollList: ScrollView = view.findViewById(R.id.svQuickCheckList)
    private val llRows: LinearLayout = view.findViewById(R.id.llQuickCheckRows)
    private val btnClose: Button = view.findViewById(R.id.btnQuickClose)

    private val dialog: AlertDialog = AlertDialog.Builder(context)
        .setView(view)
        .setCancelable(false)
        .create()

    private var running = false
    private var rowCount = 0

    /** true 表示关闭时仍在 60 秒测量中，需要 Activity 中止；false 表示结果已结束。 */
    var onCloseRequest: ((Boolean) -> Unit)? = null

    init {
        btnClose.setOnClickListener {
            val wasRunning = running
            running = false
            onCloseRequest?.invoke(wasRunning)
            dialog.dismiss()
        }
    }

    val isShowing: Boolean get() = dialog.isShowing
    val isRunning: Boolean get() = running

    fun show() {
        running = true
        rowCount = 0
        llRows.removeAllViews()
        tvTitle.text = "快检 · 60 秒连续测量"
        tvStatus.text = "正在启动快检…"
        tvHint.text = "每收到一组有效快检结果追加一行；可随时关闭。"
        btnClose.text = "关闭并停止快检"
        dialog.show()
    }

    /** 每秒刷新剩余时间与已收集条数。 */
    fun updateStatus(remainingSeconds: Int, count: Int) {
        if (!dialog.isShowing || !running) return
        tvStatus.text = "连续测量中：剩余 ${remainingSeconds.coerceAtLeast(0)} 秒 · 已收 $count 条"
    }

    /** 追加一条快检结果；列表自动滚动到底部。 */
    fun addRow(text: String) {
        if (!dialog.isShowing) return
        rowCount++
        val row = TextView(context).apply {
            this.text = "${String.format("%02d", rowCount)}  $text"
            textSize = 13f
            setPadding(4, 6, 4, 6)
        }
        llRows.addView(
            row,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        scrollList.post { scrollList.fullScroll(View.FOCUS_DOWN) }
    }

    fun markFinished() {
        running = false
        if (!dialog.isShowing) return
        tvStatus.text = "60 秒测量完成 · 共 $rowCount 条"
        btnClose.text = "关闭"
    }

    fun markStopped() {
        running = false
        if (!dialog.isShowing) return
        tvStatus.text = "已手动关闭 · 共 $rowCount 条"
        btnClose.text = "关闭"
    }

    fun dismiss() {
        running = false
        if (dialog.isShowing) dialog.dismiss()
    }
}
