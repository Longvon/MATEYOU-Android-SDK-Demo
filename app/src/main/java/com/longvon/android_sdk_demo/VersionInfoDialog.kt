package com.longvon.android_sdk_demo

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView

/**
 * 版本信息详情弹窗。
 *
 * 把三类版本集中到一处：
 * 1) 戒指版本：SDK 通过 0x64 读出的 firmware0..3，以及手动检测的 0x73 软件版本；
 * 2) SDK 版本：帮助文档元数据里由 SDK package.json 同步过来的版本号；
 * 3) 测试 Demo 版本：PackageManager 读取的 versionName / versionCode。
 *
 * fwRevStr 属于云端设备列表字段，BLE 侧无对应命令，这里只标注来源，避免误把它当作 0x73 的结果。
 */
class VersionInfoDialog(context: Context) : Dialog(context, R.style.Theme_V19_IosDialog) {

    /** 弹窗内容快照；Activity 持有同一实例，异步命令回包后更新并调用 update 重绘。 */
    data class Info(
        var firmware: String = "未读取",
        var firmwareRaw: String = "",
        var software: String = "未检测（0x73 可能返回 254 拒绝）",
        /** SDK 0.2.7：GATT DIS(0x180A) 直读的版本字符串（0x2A26/0x2A27/0x2A28）。 */
        var disFirmware: String = "未读取",
        var disHardware: String = "未读取",
        var disSoftware: String = "未读取",
        var sdkVersion: String = "",
        var demoVersion: String = "",
        var connected: Boolean = false
    )

    var onRefreshFirmware: (() -> Unit)? = null
    var onCheckSoftware: (() -> Unit)? = null
    var onReadDis: (() -> Unit)? = null

    private lateinit var tvTitle: TextView
    private lateinit var tvContent: TextView
    private lateinit var btnRefresh: Button
    private lateinit var btnCheck: Button
    private lateinit var btnReadDis: Button
    private var info = Info()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_version_info)
        setCanceledOnTouchOutside(true)
        window?.apply {
            attributes = attributes.apply { dimAmount = 0.4f }
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        tvTitle = findViewById(R.id.tvVersionTitle)
        tvContent = findViewById(R.id.tvVersionContent)
        btnRefresh = findViewById(R.id.btnRefreshFirmware)
        btnCheck = findViewById(R.id.btnCheckSoftware)
        btnReadDis = findViewById(R.id.btnReadDis)
        findViewById<Button>(R.id.btnVersionClose).setOnClickListener { dismiss() }
        btnRefresh.setOnClickListener { onRefreshFirmware?.invoke() }
        btnCheck.setOnClickListener { onCheckSoftware?.invoke() }
        btnReadDis.setOnClickListener { onReadDis?.invoke() }
    }

    override fun onStart() {
        super.onStart()
        window?.apply {
            val w = (context.resources.displayMetrics.widthPixels * 0.94f).toInt()
            val h = (context.resources.displayMetrics.heightPixels * 0.78f).toInt()
            setLayout(w, h)
            setGravity(Gravity.CENTER)
        }
    }

    /** 首次打开或重新打开时传入快照并立即展示。 */
    fun show(info: Info) {
        this.info = info
        if (!isShowing) show()
        render()
    }

    /** 异步读取完成后原地刷新，不打断用户查看。 */
    fun update(info: Info) {
        this.info = info
        if (isShowing) render()
    }

    private fun render() {
        tvTitle.text = if (info.connected) "版本信息" else "版本信息（未连接戒指）"
        tvContent.text = buildString {
            append("【戒指 · BLE 固件版本】\n")
            append("固件字段(AA 64 00)：${info.firmware}\n")
            if (info.firmwareRaw.isNotBlank()) append("番号字段(15字节，HEX，非设备串码)：${info.firmwareRaw}\n")
            append("说明：firmware0..3 是 0x64 设备信息包的 4 个原始字节，SDK 未定义其编码规则；番号字段字符集同样未定义，仅按原始 HEX 记录。设备串码取自 BLE 广播名 MATEYOU_<串码>（如 3B410007），与番号字段不同。\n")

            append("\n【戒指 · 厂商软件版本】\n")
            append("软件版本(AA 73 00)：${info.software}\n")
            append("说明：当前真机固件返回 AA73FE（errorCode=254），表示设备拒绝/未开启该命令，属于设备侧限制，非 SDK 解析错误，也不会超时断连。\n")
            append("此命令不等同云端固件版本 fwRevStr；被拒绝时请以 GATT DIS 0x2A28 或 AA 64 00 的版本为准。\n")

            append("\n【戒指 · GATT DIS 版本字符串（SDK 0.2.7）】\n")
            append("固件修订(0x2A26)：${info.disFirmware}\n")
            append("硬件修订(0x2A27)：${info.disHardware}\n")
            append("软件修订(0x2A28)：${info.disSoftware}\n")
            append("说明：直读 GATT 0x180A 标准特征，与 0x64 命令的 4 段整数来源不同，不可互相冒充。\n")

            append("\n【戒指 · 云端固件版本 fwRevStr】\n")
            append("本 Demo 是 BLE 测试工具，不含云端登录与设备列表能力，无法读取 fwRevStr。\n")
            append("该字段来自 POST /api/system/sdk/devInfo/myDevList 的 data[].fwRevStr，用于上传请求 Header。\n")

            append("\n【SDK 版本】\n")
            append("V19 Ring SDK：${info.sdkVersion.ifBlank { "未知" }}\n")
            append("来源：SDK package.json，由帮助文档同步脚本写入运行时元数据。\n")

            append("\n【测试 Demo 版本】\n")
            append("Android SDK Demo：${info.demoVersion}\n")
        }
        btnRefresh.isEnabled = info.connected
        btnCheck.isEnabled = info.connected
        btnReadDis.isEnabled = info.connected
    }
}
