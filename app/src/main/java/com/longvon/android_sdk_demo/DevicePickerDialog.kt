package com.longvon.android_sdk_demo

import android.Manifest
import android.app.Dialog
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * 设备选择弹窗（华为运动健康 / 小米穿戴风格的"扫描→点选连接"）。
 *
 * 设备列表带名称 / MAC / 实时信号强度，用户点选一台即回调 [onPick]，由宿主执行 SDK 连接。
 *
 * 【放开过滤限制（1.13.31）】真机调试发现戒指广播的 UUID / 名称与三端 SDK 规则不一致，
 * 严格过滤会把真机戒指拦在列表外。现改为：无硬件过滤扫描 + 不过滤任何广播，
 * 列出周围【所有】BLE 设备；仅用广播 UUID / serviceData / 名称前缀把疑似戒指
 * 标注出来并排在前面，其余设备（手环/耳机/手机等）也照常列出，由渠道开发自行点选。
 *
 * 保留与三端 SDK 对齐的两点：
 * 1) 扫描前先加入当前已连接戒指（老 Android 的 getConnectedRing / 新 iOS 的 retrieveConnectedPeripherals；
 *    戒指被系统连上时停止广播，扫不到但仍在列表里）。
 * 2) 不做硬件 ServiceUuid 过滤（华为/国产机型会漏报），与 SDK 0.4.4 的 Android/iOS RingBle 一致。
 *
 * 每条广播写入 V19DIAG 日志（PICKER_ADV），带命中判据，便于定位真机戒指的真实广播特征。
 */
class DevicePickerDialog(
    context: Context,
    private val onPick: (mac: String, name: String) -> Unit,
    private val connectedMac: String? = null,
    private val connectedName: String? = null
) : Dialog(context, R.style.Theme_V19_IosDialog) {

    companion object {
        /**
         * 扫描过滤 UUID = 广播态 DEV_UUID，取自老 Android SDK RingConstance.DEV_UUID
         * 与老 iOS SDK LVMATEYOUSDKMacros.kUUID（注释「检索」），两端一致；
         * 老 SDK 扫描时 setServiceUuids / scanServiceArray 都用这一个。
         * 注意区别于 8653000a-...（RING_SERVICE/kServiceUUID）——那是连接后的 GATT 服务 UUID，
         * 不是扫描过滤用的，不能混用。
         */
        private const val RING_SCAN_UUID = "8ec9000a-f315-4f60-9fb8-838830daea50"
        private const val TAG = "V19DIAG"
        /** 扫描期间列表 UI 刷新间隔：广播每秒几十条，逐条重建会闪烁到点不中。 */
        private const val REFRESH_INTERVAL_MS = 1200L
    }

    /** 一条扫描结果；connected=true 表示来自当前系统连接而非本次广播。
     *  order = 首次发现序号，用于稳定排序（RSSI 只显示、不参与排序，避免条目跳动）。 */
    private data class Row(
        val address: String,
        var name: String,
        var rssi: Int,
        var ring: Boolean,
        var connected: Boolean = false,
        val order: Int = 0
    )

    private val handler = Handler(Looper.getMainLooper())
    private val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val rows = LinkedHashMap<String, Row>()
    private var scanning = false
    private var stopTask: Runnable? = null
    private var refreshTask: Runnable? = null
    private var orderCounter = 0
    private var scanDurationMs = 15000L

    private lateinit var tvStatus: TextView
    private lateinit var listBox: LinearLayout
    private lateinit var btnRescan: Button

    private val hasPermission: Boolean
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }

    /**
     * 扫描前先放入当前已连接戒指。老 Android SDK scan() 先回调 getConnectedRing()；
     * 新 iOS SDK 也用 retrieveConnectedPeripherals 找回系统已连接外设——戒指被系统连上时
     * 停止广播，单纯 scanForPeripherals 必然 0 台。
     */
    private fun seedConnectedDevices() {
        connectedMac?.takeIf { it.isNotBlank() }?.let { mac ->
            rows[mac] = Row(
                mac,
                connectedName?.takeIf { it.isNotBlank() } ?: "(已连接戒指)",
                -1, true, true, orderCounter++
            )
        }
        if (!hasPermission) return
        try {
            bm.getConnectedDevices(BluetoothProfile.GATT).forEach { device ->
                val name = try { device.name } catch (_: Exception) { null }.orEmpty()
                val looksLikeRing = name.contains("V19", true) || name.contains("Ring", true) ||
                    name.contains("MATEYOU", true)
                if (!looksLikeRing) return@forEach
                val address = device.address
                if (address !in rows) {
                    rows[address] = Row(address, name.ifBlank { "(已连接戒指)" }, -1, true, true, orderCounter++)
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "PICKER_CONNECTED_PERMISSION_DENIED ${e.message}")
        }
    }

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            handler.post {
                val record = result.scanRecord
                val advName = record?.deviceName?.takeIf { it.isNotBlank() }
                    ?: try { result.device.name } catch (_: Exception) { null }
                    ?: ""
                val name = advName.ifBlank { "(未命名设备)" }
                val uuids = record?.serviceUuids?.map { it.uuid.toString() } ?: emptyList()
                val serviceDataKeys = record?.serviceData?.keys?.map { it.toString() } ?: emptyList()
                val uuidMatch = uuids.any { it.equals(RING_SCAN_UUID, true) }
                val dataMatch = serviceDataKeys.any { it.equals(RING_SCAN_UUID, true) }
                // 与 SDK 0.4.4 Android/iOS RingBle 的名称兜底一致，取两端规则并集：
                // Android 用 V19/Ring 前缀 + V19_HRV，iOS 额外包含 MATEYOU。
                val nameMatch = advName.startsWith("V19", true) ||
                    advName.startsWith("Ring", true) ||
                    advName.contains("V19_HRV", true) ||
                    advName.contains("MATEYOU", true)
                val isRing = uuidMatch || dataMatch || nameMatch
                val address = result.device.address
                Log.d(
                    TAG,
                    "PICKER_ADV name=$name addr=$address rssi=${result.rssi} " +
                        "uuids=$uuids serviceData=$serviceDataKeys match=$isRing"
                )
                // 放开过滤：所有 BLE 广播都进列表，疑似戒指仅用于标注和排序，不再拦截。
                // 只更新数据、不逐条重建 UI：广播每秒几十条，逐条 renderList 会闪烁到点不中。
                // 保留首次发现序号，稳定排序（信号强度只显示、不驱动位置跳动）。
                val existing = rows[address]
                val alreadyConnected = existing?.connected == true || address == connectedMac
                rows[address] = Row(
                    address, name, result.rssi, isRing, alreadyConnected,
                    existing?.order ?: orderCounter++
                )
                // 新设备首次出现时立即刷新一次，让戒指尽早出现在列表里；
                // 之后由 refreshTask 定时刷新，避免高频重建。
                if (existing == null) renderList()
            }
        }

        override fun onScanFailed(errorCode: Int) {
            handler.post {
                scanning = false
                tvStatus.text = "扫描失败（$errorCode）· 请检查蓝牙后重新扫描"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(buildContent())
        setCanceledOnTouchOutside(true)
        window?.apply {
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            attributes = attributes.apply { dimAmount = 0.45f }
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        seedConnectedDevices()
        renderList()
        startScan()
    }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()

    private fun buildContent(): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(16))
        }

        root.addView(TextView(context).apply {
            text = "选择戒指"
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.ios_label))
            setPadding(0, 0, 0, dp(4))
        })
        root.addView(TextView(context).apply {
            text = "点选戒指连接；首次连接请在系统配对弹窗中点「配对」，App 会自动完成接入"
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 0, 0, dp(10))
        })

        tvStatus = TextView(context).apply {
            text = "正在扫描…"
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_tint))
            setPadding(0, 0, 0, dp(6))
        }
        root.addView(tvStatus)

        listBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(context).apply {
            addView(listBox)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { minimumHeight = dp(160) }
        })

        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(10), 0, 0)
        }
        btnRescan = Button(context).apply {
            text = "重新扫描"
            textSize = 12f
            isAllCaps = false
            setOnClickListener { startScan() }
        }
        actions.addView(btnRescan)
        root.addView(actions)
        return root
    }

    /** 渲染设备列表：已连接在前、疑似戒指其次、其余按首次发现顺序（稳定不跳动）；任何设备点选即连接。 */
    private fun renderList() {
        Log.d(TAG, "PICKER_RENDER rows=${rows.size} scanning=$scanning")
        listBox.removeAllViews()
        val sorted = rows.values.sortedWith(
            compareByDescending<Row> { it.connected }
                .thenByDescending { it.ring }
                .thenBy { it.order }
        )
        if (sorted.isEmpty()) {
            listBox.addView(TextView(context).apply {
                text = "周围未发现任何蓝牙广播设备。\n\n" +
                    "戒指常态不广播属正常现象——请让戒指进入广播态（刚开机 / 长按功能键 / 从充电盒取出）后「重新扫描」；" +
                    "同时确认手机蓝牙已开启、定位权限已授予。"
                textSize = 12f
                setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
                setPadding(0, dp(16), 0, dp(16))
            })
            return
        }
        sorted.forEach { row ->
            val item = TextView(context).apply {
                val signal = if (row.connected) "系统已连接（点选后 App 接入数据）" else "${row.rssi} dBm"
                // 疑似戒指标注「戒指」，其余标注「设备」，都允许点选连接。
                val tag = if (row.ring) "戒指" else "设备"
                text = "$tag  ${row.name}\n${row.address}   $signal"
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.ios_label))
                setBackgroundResource(R.drawable.bg_input)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setOnClickListener {
                    // 先停扫描定格列表，再回调连接：避免点击瞬间被定时刷新重建打断。
                    stopScan()
                    onPick(row.address, row.name)
                    dismiss()
                }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.setMargins(0, 0, 0, dp(6))
            item.layoutParams = lp
            listBox.addView(item)
        }
        val ringCount = sorted.count { it.ring }
        tvStatus.text = "发现 ${sorted.size} 台设备（疑似戒指 $ringCount）· 点选一台连接"
    }

    private fun startScan() {
        if (!hasPermission) {
            tvStatus.text = "权限不足：请先授予蓝牙/定位权限"
            return
        }
        val adapter = bm.adapter
        if (adapter == null || !adapter.isEnabled) {
            tvStatus.text = "蓝牙未开启：请先打开系统蓝牙"
            return
        }
        rows.clear()
        orderCounter = 0
        // 重扫只清本次广播结果，已连接戒指要保留（与老 SDK scan 行为一致）。
        seedConnectedDevices()
        renderList()
        stopTask?.let { handler.removeCallbacks(it) }
        refreshTask?.let { handler.removeCallbacks(it) }
        scanning = true
        tvStatus.text = "正在扫描…"
        try {
            adapter.bluetoothLeScanner.startScan(
                null,
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                callback
            )
            stopTask = Runnable { stopScan() }.also { handler.postDelayed(it, scanDurationMs) }
            // 定时刷新：每 1.2s 重建一次列表（新设备首次出现仍会立即插入一次，
            // 保证戒指早点可见），其余广播只更新数据不刷新 UI，避免闪烁点不中。
            refreshTask = object : Runnable {
                override fun run() {
                    if (!scanning) return
                    renderList()
                    handler.postDelayed(this, REFRESH_INTERVAL_MS)
                }
            }.also { handler.postDelayed(it, REFRESH_INTERVAL_MS) }
        } catch (e: Exception) {
            scanning = false
            tvStatus.text = "扫描启动失败：${e.message}"
        }
    }

    private fun stopScan() {
        if (!scanning) return
        scanning = false
        stopTask?.let { handler.removeCallbacks(it) }
        stopTask = null
        refreshTask?.let { handler.removeCallbacks(it) }
        refreshTask = null
        try { bm.adapter?.bluetoothLeScanner?.stopScan(callback) } catch (_: Exception) {}
        // 停止扫描后立即定格最终列表，之后不再重建，方便用户从容点选。
        renderList()
        tvStatus.text = if (rows.isEmpty()) "未发现蓝牙设备 · 请让戒指进入广播态后重新扫描" else "扫描结束 · 共 ${rows.size} 台设备，点选连接"
    }

    override fun onStop() {
        super.onStop()
        stopScan()
    }
}
