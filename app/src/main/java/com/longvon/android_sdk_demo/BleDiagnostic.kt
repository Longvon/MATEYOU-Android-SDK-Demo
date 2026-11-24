package com.longvon.android_sdk_demo

import android.Manifest
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * 诊断专用：无过滤 BLE 扫描器。
 *
 * 与 SDK 内部扫描的区别：
 * - SDK 用 ScanFilter.setServiceUuid(8ec9...) 做硬件过滤，只回传带该 UUID 的设备；
 * - 本类传 null 过滤器，扫描周围所有 BLE 设备，并打印每个设备广播里的 Service UUID。
 *
 * 用途：定位「戒指扫不到」到底是过滤条件不匹配，还是戒指根本没在广播。
 * 本类仅用于调试，不参与正式业务流程。所有回调在主线程。
 */
class BleDiagnostic(private val context: Context) {

    /** 一个设备的扫描结果快照 */
    data class DeviceInfo(
        val address: String,
        val name: String,
        val rssi: Int,
        val serviceUuids: List<String>
    ) {
        override fun toString(): String {
            val uuids = if (serviceUuids.isEmpty()) "无ServiceUUID" else serviceUuids.joinToString(",")
            return "$name [$address] ${rssi}dBm  广播UUID=[$uuids]"
        }
    }

    var onDevice: ((DeviceInfo) -> Unit)? = null      // 每发现/更新一个设备
    var onLog: ((String) -> Unit)? = null             // 过程日志
    var onDone: ((String) -> Unit)? = null            // 扫描结束：错误文本，空为正常

    private val handler = Handler(Looper.getMainLooper())
    private val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val found = LinkedHashMap<String, DeviceInfo>()
    private var scanning = false
    private var stopTask: Runnable? = null

    private val hasPermission: Boolean
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            handler.post {
                val record = result.scanRecord
                val name = record?.deviceName?.takeIf { it.isNotBlank() }
                    ?: try { result.device.name } catch (_: Exception) { null }
                    ?: "(未知设备)"
                val uuids = record?.serviceUuids?.map { it.uuid.toString() } ?: emptyList()
                val info = DeviceInfo(result.device.address, name, result.rssi, uuids)
                val previous = found[info.address]
                val isNew = previous == null
                val uuidChanged = previous?.serviceUuids?.toSet() != uuids.toSet()
                found[info.address] = info
                // 新设备或广播UUID变化才上报；老设备重复广播不刷屏。
                if (isNew || uuidChanged) onDevice?.invoke(info)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            handler.post {
                scanning = false
                val msg = "扫描失败 errorCode=$errorCode（1=已启动 2=系统忙 3=权限不足 4=内部错误）"
                log(msg)
                onDone?.invoke(msg)
            }
        }
    }

    /** 启动无过滤扫描，durationMs 后自动停止。回调在本线程发起，结果回调到主线程。 */
    fun start(durationMs: Long = 12000) {
        if (!hasPermission) {
            onDone?.invoke("权限不足：请先授予蓝牙/定位权限")
            return
        }
        val adapter = manager.adapter
        if (adapter == null || !adapter.isEnabled) {
            onDone?.invoke("蓝牙未开启")
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            onDone?.invoke("系统扫描器不可用")
            return
        }
        if (scanning) {
            onDone?.invoke("诊断扫描已在进行中")
            return
        }

        found.clear()
        scanning = true
        log("开始【无过滤】扫描 ${durationMs}ms —— 将列出周围所有 BLE 设备")
        try {
            // 关键：filter 传 null，不加任何 ServiceUuid 过滤
            scanner.startScan(
                null,
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                callback
            )
        } catch (e: Exception) {
            scanning = false
            onDone?.invoke("启动扫描异常：${e.message}")
            return
        }

        stopTask = Runnable { stop() }.also { handler.postDelayed(it, durationMs) }
    }

    /** 主动停止诊断扫描并清理定时器；Activity 销毁/释放SDK时也必须调用。 */
    fun stop() {
        if (!scanning) return
        scanning = false
        stopTask?.let { handler.removeCallbacks(it) }
        stopTask = null
        try { manager.adapter?.bluetoothLeScanner?.stopScan(callback) } catch (_: Exception) {}
        val count = found.size
        log("扫描结束，共发现 $count 个 BLE 设备")
        if (count == 0) {
            onDone?.invoke("周围未发现任何 BLE 设备——请确认戒指处于广播状态（很多戒指需长按功能键或刚从充电盒取出才会广播），且未被其他手机/App 连接")
        } else {
            onDone?.invoke("")
        }
    }

    /** 销毁前清理所有回调和定时器，避免持有Activity或重复回包。 */
    fun release() {
        stop()
        handler.removeCallbacksAndMessages(null)
        onDevice = null; onLog = null; onDone = null
    }

    private fun log(msg: String) { onLog?.invoke(msg) }
}
