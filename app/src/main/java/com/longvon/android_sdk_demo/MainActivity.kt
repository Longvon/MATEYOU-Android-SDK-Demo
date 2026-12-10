package com.longvon.android_sdk_demo

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.method.ScrollingMovementMethod
import android.text.style.ForegroundColorSpan
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.DatePicker
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.v19.ring.HistorySyncReport
import com.v19.ring.HistoryUploadKind
import com.v19.ring.RingCloud
import com.v19.ring.RingPacket
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/**
 * 戒指 SDK 测试面板。
 *
 * 使用顺序：
 * 1) 点「申请权限」→ 2) 点「Open 蓝牙」→ 3) 点「扫描/连接戒指」弹出同类戒指列表 →
 * 4) 点选目标戒指连接（如需切换重新扫描/点选）→ 5) 点击下方任意命令按钮测试 →
 * 过程中所有回包和错误都会打印在独立的终端风格日志窗口。
 *
 * 按钮颜色约定：
 * 蓝=可操作，橙=进行中，绿=已连接/成功，灰=不可用，红=危险操作，紫=数据流中。
 */
class MainActivity : AppCompatActivity() {

    private lateinit var manager: RingManager
    private lateinit var diagnostic: BleDiagnostic
    private lateinit var measureDialog: MeasureDialog
    /** 快检专用：60 秒连续结果列表弹窗。 */
    private lateinit var quickCheckDialog: QuickCheckDialog
    private lateinit var terminalLog: TerminalLogDialog
    /** 设备信息/时间等普通命令的结果弹窗（日志路径不变）。 */
    private lateinit var commandResultDialog: CommandResultDialog
    /** 版本信息详情：戒指固件/软件版本、SDK 版本、Demo 版本集中展示。 */
    private lateinit var versionDialog: VersionInfoDialog
    private val versionInfo = VersionInfoDialog.Info()
    /** 版本目录：由 scripts/bump-version.cjs 生成的版本历史，供「版本管理」模块展示。 */
    private lateinit var versionCatalogRepo: VersionCatalogRepository
    private lateinit var versionHistoryDialog: VersionHistoryDialog
    /** 开发帮助文档：由 scripts/sync-help-docs.cjs 从 SDK 源码同步到 assets/help/ring_help.json。 */
    private lateinit var helpRepo: HelpDocRepository
    private lateinit var helpDialog: HelpDialog

    private lateinit var tvStatus: TextView
    private lateinit var tvDevice: TextView
    /** 串码行：AA 64 00 应答的 15 字节番号字段，与 MAC 同页展示。 */
    private lateinit var tvSerial: TextView
    private lateinit var tvLegend: TextView
    /** 连接成功后展示的当前设备电量（电压/充电状态一并按协议值显示）。 */
    private lateinit var tvBattery: TextView
    /** 版本摘要：戒指固件 / SDK / Demo，点击打开完整版本信息弹窗。 */
    private lateinit var tvVersion: TextView
    /** 悬浮日志入口：用 TextView 避免 MaterialButton 主题覆盖自定义圆角样式。 */
    private lateinit var btnOpenLog: TextView
    private lateinit var btnPermission: Button
    private lateinit var btnOpen: Button
    private lateinit var btnScan: Button
    private lateinit var btnStopScan: Button
    private lateinit var btnDisconnect: Button
    private lateinit var btnDispose: Button
    private lateinit var btnDiagnostic: Button

    // ---- 模块化 UI：首页导航 / 二级页面 / 数据面板 ----
    private lateinit var modulePage: LinearLayout
    private lateinit var dashboard: LinearLayout
    private lateinit var tvModuleTitle: TextView
    private lateinit var tvDockTitle: TextView
    private lateinit var tvDockSdk: TextView
    private lateinit var tvDockDetail: TextView
    private lateinit var dockBody: LinearLayout
    private lateinit var dataDock: LinearLayout
    private lateinit var chartView: WaveformChartView
    /** iOS 磨砂材质页眉：无需动态光影，由 AmbientBackgroundDrawable 提供底层弥散色。 */
    private lateinit var tvDashHeaderTitle: TextView
    private lateinit var tvDashSubtitle: TextView
    private lateinit var tvDashStatus: TextView
    private lateinit var tvDashDevice: TextView
    private lateinit var tvDashBattery: TextView
    private lateinit var tvDashVersion: TextView
    private lateinit var tvDashModulesLabel: TextView
    private lateinit var tvDashHint: TextView
    private lateinit var dashboardCards: LinearLayout
    private var currentModule = -1
    private var dockExpanded = true
    /** 数据面板全屏态：仅隐藏页眉/按钮区并放大图表，BLE 会话与其他 UI 状态保持不变。 */
    private var chartFullscreen = false
    private var savedDockHeight = 0
    private var savedDockMargins = intArrayOf(0, 0, 0, 0)
    private var savedDockPadding = intArrayOf(0, 0, 0, 0)
    private var savedChartHeight = 0
    private var savedDetailHeight = 0
    private var savedDetailWeight = 0f
    private var savedScrollVisibility = android.view.View.VISIBLE
    private var savedHeaderVisibility = android.view.View.VISIBLE
    private var lastStatusLabel = "未初始化"
    private var lastDockSdk = ""
    private var lastDockDetail = "等待命令数据…"
    /**
     * 当前仍待结果回写的按钮标签。
     * 命令/异步动作开始时置位，回包或失败时清理；finishBusy 用它做兜底收口，
     * 避免数据面板长期停在「新测量已开始，等待结果…」这类中间态。
     */
    private var dockPendingLabel: String? = null
    /** 诊断扫描发现的 BLE 设备行（与日志同源），用于在数据面板回显。 */
    private val diagDockLines = mutableListOf<String>()
    private var lastSdkLabel = ""
    private val sectionTitleViews = LinkedHashMap<String, TextView>()

    /** 首页模块导航的三大类归属：1=基础测量 2=渠道获取 3=用户上传。 */
    /**
     * 六个调试阶段分组（按工程人员使用 SDK 的实际动线排列）。
     * 编号、分组、功能定位一一对应：连接→识别→采集→历史→控制→平台。
     */
    private object ModuleGroup {
        const val PREPARE = 1   // 连接与准备
        const val IDENTIFY = 2  // 设备识别
        const val ACQUIRE = 3   // 实时采集
        const val HISTORY = 4   // 历史数据
        const val CONTROL = 5   // 设备控制
        const val PLATFORM = 6  // 平台对接
    }

    /** 阶段标题（按此顺序渲染，组内再列模块卡片；编号与模块 no、二级页 section 标题一致）。 */
    private data class NavGroup(val id: Int, val zh: String, val en: String, val descZh: String, val descEn: String)
    private val navGroups = listOf(
        NavGroup(ModuleGroup.PREPARE, "01 连接与准备", "01 Prepare",
            "权限 · 扫描 · 连接 · 诊断 · 版本", "Permissions, scan, connect, diagnostics, version"),
        NavGroup(ModuleGroup.IDENTIFY, "02 设备识别", "02 Identify",
            "设备信息 · 固件 · 电量 · 时间", "Device info, firmware, battery, time"),
        NavGroup(ModuleGroup.ACQUIRE, "03 实时采集", "03 Acquire",
            "单次测量 · 持续数据流 · OSA 监测", "Spot measurement, streams, OSA monitoring"),
        NavGroup(ModuleGroup.HISTORY, "04 历史数据", "04 History",
            "活动 · 生理历史 · 睡眠历史与报告", "Activity, physiological history, sleep"),
        NavGroup(ModuleGroup.CONTROL, "05 设备控制", "05 Control",
            "高级命令 · 设备动作", "Advanced commands, device actions"),
        NavGroup(ModuleGroup.PLATFORM, "06 平台对接", "06 Platform",
            "云端设备管理 · 渠道算法结果", "Cloud device management, channel algorithm results")
    )

    private data class ModuleDef(
        val zh: String, val en: String, val no: String,
        val descZh: String, val descEn: String,
        val sections: List<Int>, val stream: Boolean,
        /** true=功能已常驻首页，不再生成二级页入口卡片 */
        val onDashboard: Boolean = false,
        /** true=不在首页模块导航生成入口卡片（当前所有模块均可见，字段保留供后续按需收敛） */
        val hiddenOnDashboard: Boolean = false,
        /** 首页导航的六阶段归属，默认连接与准备 */
        val group: Int = ModuleGroup.PREPARE
    )

    // 会话控制 sectionSession/sectionDevices 已移到首页，不参与二级页显隐切换。
    private val allSectionIds = listOf(
        R.id.sectionBasic, R.id.sectionRealtime,
        R.id.sectionActivity, R.id.sectionMode, R.id.sectionStream, R.id.sectionOsa, R.id.sectionDanger, R.id.sectionDiag,
        R.id.sectionSleep, R.id.sectionVersion, R.id.sectionCloud, R.id.sectionChannel, R.id.sectionAdvanced
    )

    /**
     * 二级页模块清单：按六个调试阶段排序，no 与首页卡片编号、二级页 section 标题、帮助目录三处统一。
     * 会话控制常驻首页（onDashboard=true）；其余模块全部可从首页卡片进入，不再隐藏任何功能入口。
     */
    private val modules = listOf(
        // 01 连接与准备
        ModuleDef("会话控制", "Session Control", "01", "权限 · 扫描 · 连接 · 断开", "Permissions, scan, connect, disconnect", listOf(R.id.sectionSession, R.id.sectionDevices), false, true, group = ModuleGroup.PREPARE),
        ModuleDef("诊断工具", "Diagnostics", "02", "无过滤 BLE 扫描与日志", "Unfiltered BLE scan and logs", listOf(R.id.sectionDiag), false, group = ModuleGroup.PREPARE),
        ModuleDef("版本管理", "Version Management", "03", "版本详情 · 版本历史 · 递增规则", "Version details, history, bump rules", listOf(R.id.sectionVersion), false, group = ModuleGroup.PREPARE),
        // 02 设备识别
        ModuleDef("设备信息与版本", "Device & Versions", "04", "电量 · 固件 · 时间 · SDK 版本", "Battery, firmware, time, SDK versions", listOf(R.id.sectionBasic), false, group = ModuleGroup.IDENTIFY),
        // 03 实时采集
        ModuleDef("实时测量", "Spot Measurement", "05", "心率 · 血氧 · 体温 · 单次数据详情", "HR, SpO2, temperature, spot details", listOf(R.id.sectionRealtime), false, group = ModuleGroup.ACQUIRE),
        ModuleDef("数据流", "Data Streams", "06", "实时流 · 绿光流 · 红光/红外光 · 动态图表", "Realtime, green light, red/IR light, live chart", listOf(R.id.sectionStream), true, group = ModuleGroup.ACQUIRE),
        ModuleDef("OSA监测", "OSA Monitoring", "07", "持续监测 · 实时数据", "Continuous monitor, live data", listOf(R.id.sectionOsa), true, group = ModuleGroup.ACQUIRE),
        // 04 历史数据
        ModuleDef("活动与历史", "Activity & History", "08", "活动 · 心率/血氧/温度历史 · OSA", "Activity, history, OSA", listOf(R.id.sectionActivity), false, group = ModuleGroup.HISTORY),
        ModuleDef("睡眠监测", "Sleep Monitoring", "09", "睡眠历史 · 时段 · 检测开关 · 云端报告", "Sleep history, window, switch, cloud report", listOf(R.id.sectionSleep), false, group = ModuleGroup.HISTORY),
        // 05 设备控制：测量模式首页入口已移除，SDK 能力保留。
        ModuleDef("高级命令", "Advanced", "11", "删除历史 · 通讯检测 · PPG · 运动继承", "Delete history, comm test, PPG, activity inherit", listOf(R.id.sectionAdvanced), false, group = ModuleGroup.CONTROL),
        ModuleDef("设备动作", "Device Actions", "12", "飞行模式 · 解绑 · 恢复出厂（谨慎）", "Flight mode, unbind, factory reset (caution)", listOf(R.id.sectionDanger), false, group = ModuleGroup.CONTROL),
        // 06 平台对接
        ModuleDef("云端设备管理", "Cloud Device", "13", "绑定 · 同步 · 解绑 · OTA 地址", "Bind, sync, unbind, OTA path", listOf(R.id.sectionCloud), false, group = ModuleGroup.PLATFORM),
        ModuleDef("渠道数据获取", "Channel Data", "14", "渠道 Token · 九类算法结果查询", "Channel token, 9 algorithm results", listOf(R.id.sectionChannel), false, group = ModuleGroup.PLATFORM)
    )

    // 当前已连接设备 id，命令按钮依赖它
    private var connectedId: String? = null

    // 扫描发现的去重设备：id -> 按钮
    private val foundDevices = LinkedHashMap<String, String>()
    private val deviceButtons = LinkedHashMap<String, Button>()

    /**
     * 多戒指工程调试档案：每台戒指独立记录绑定/采集/上传进度，按 MAC 持久化。
     * 渠道开发在同一 App 内切换多台戒指测试时，用它区分「哪台已绑定、哪台传过数据」，
     * 切换只换连接对象，不清空其它戒指的档案。
     */
    private data class RingProfile(
        var name: String = "",
        var bound: Boolean = false,
        var measured: Int = 0,
        var uploaded: Int = 0,
        var lastUploadResult: String = ""
    )
    private val ringProfiles = LinkedHashMap<String, RingProfile>()

    /** 已连接过的设备 MAC 集合（含最近一次），用于「自动连最近设备」的判断。 */
    private lateinit var devicePrefs: SharedPreferences
    private val knownDevices = LinkedHashSet<String>()
    private var rememberedMac: String? = null

    // 睡眠云端接入：手机号仅用于结果查询；Token 与设备 MAC 用于上传。
    // Token 及云端配置统一由 CloudSession 持久化，其他模块调用 CloudSession.snapshot()。
    private lateinit var etSleepPhone: EditText
    private lateinit var etSleepToken: EditText
    private lateinit var etSleepTimeZone: EditText
    private lateinit var spSleepLanguage: Spinner
    private lateinit var etSleepGateway: EditText
    private lateinit var sleepDateButton: Button
    private lateinit var btnSleepQuery: Button
    private var sleepDate: LocalDate = LocalDate.now()
    private var sleepQueryBusy = false
    /** 历史数据同步（BLE 读取 + 云端上传）串行保护，避免与其他历史命令抢会话。 */
    private var historySyncBusy = false

    // 渠道数据获取（服务端算法结果）：与单用户历史上传完全独立，凭证仅存 UI 输入框与内存 Token。
    private lateinit var etChApiBase: EditText
    private lateinit var etChAccessKey: EditText
    private lateinit var etChAccessSecret: EditText
    private lateinit var etChUser: EditText
    private lateinit var etChPassword: EditText
    private lateinit var etChPhone: EditText
    private lateinit var etChTimeZone: EditText
    private lateinit var etChLanguage: EditText
    private lateinit var spChKind: Spinner
    private lateinit var etChStart: EditText
    private lateinit var etChEnd: EditText
    private lateinit var etChDay: EditText
    private lateinit var etChCursor: EditText
    private var channelClient: ChannelDataClient? = null
    private var channelDate: LocalDate = LocalDate.now()
    private lateinit var btnChLogin: Button
    private lateinit var btnChQuery: Button

    /** 九类单项查询：每类独立按钮 + 独立结果区，结果互不覆盖（文档 §15～§23）。 */
    private val channelResultViews = mutableMapOf<ChannelDataClient.Kind, TextView>()
    private val channelKindButtons = mutableMapOf<ChannelDataClient.Kind, Button>()

    // 命令按钮登记，便于统一按连接状态/忙碌状态着色
    private val commandButtons = mutableListOf<CommandButton>()
    /** 全部按钮（含普通按钮），语言切换时统一刷新显示文本。 */
    private val allButtons = mutableListOf<CommandButton>()

    /** 同一次电量读取在途标志，避免 ready 回调/轮询/手动点击重复占用 SDK 会话。 */
    private var batteryReadPending = false
    /** 电量轮询任务：连接期间定时刷新电量与充电状态，断开/重建时取消。 */
    private var batteryPollRunnable: Runnable? = null
    private val batteryPollIntervalMs = 15_000L
    /** 同一次固件版本读取在途标志；每次连接只自动读取一次，避免与电量轮询抢占串行会话。 */
    private var versionReadPending = false
    private var versionAutoReadStarted = false
    /** 悬浮日志按钮本次手势是否发生了拖拽，用于区分“点击”和“拖动”。 */
    private var logButtonMoved = false

    private var scanning = false
    private var connecting = false
    private var bluetoothOpen = false
    private var realtimeStreamOn = false
    private var greenStreamOn = false
    /** 当前绿光流频率（25/50/100），仅用于数据面板标注。 */
    private var greenStreamHz = 50
    /** SDK 0.5.0 红光/红外光裸流会话状态（固件 01.08.06+）。 */
    private var redInfraredStreamOn = false
    private var redInfraredSampleCount = 0L
    /**
     * 绿光 ADC 拆分口径（仅 Demo 展示层，不改 SDK samples 的 u32 契约）：
     * 0 = 原始 u32（协议 §2.42 口径）；1 = 小端高低16位（AC=低16有符号, DC=高16无符号）；
     * 2 = 大端前后2字节（AC=前2字节有符号, DC=后2字节无符号）。
     * 协议未定义 AC/DC，做成可切换由客户按固件实际口径自选。
     */
    private var greenSplitMode = 0
    /**
     * OSA 持续监测按钮态。进入 OSA 页且戒指连接时，先向戒指发 0xEC 查询设备真实模式再定：
     * 查询成功以设备真实态为准（避免外部主机改写模式后按钮失准）；查询失败降级到 SDK 会话态。
     * 由 SDK startOsaRealtime 开启，10 小时到点自动关闭。
     */
    private var osaRealtimeOn = false
    /** 设备真实 OSA 模式是否查询成功（true 表示 osaRealtimeOn 反映设备态；false 表示降级到会话态）。 */
    private var osaDeviceModeKnown = false
    private var activeCommand: String? = null
    /** 清理类命令（stopMeasurement/断开重连）也占用串行位，避免与下一条测量并发。 */
    private var cleanupInFlight = false
    /** 最近一次主动连接的设备；SDK自愈恢复到ready但connect回调未再次触发时用来自恢复UI。 */
    private var lastConnectTarget: String? = null
    /** 权限申请成功后要续做的动作（自动扫描/adb直连），避免首次安装授权后什么都不做。 */
    private var pendingAction: (() -> Unit)? = null

    // 当前测量任务的标识与清理类型；手动关闭弹窗时据此立即中止
    private var activeMeasurementLabel: String? = null
    private var activeMeasurementStopType: Int? = null
    /** 结果弹窗对应的上一次测量；关闭结果页时用它释放占用，避免按钮一直灰掉。 */
    private var lastMeasurementLabel: String? = null
    private var lastMeasurementStopType: Int? = null
    private var measurementToken = 0
    // 快检 60 秒会话：连续发起 AA D6 00，列表逐条回显；关闭可立即中止。
    private var quickCheckRunning = false
    private var quickCheckStartMs = 0L
    private var quickCheckCount = 0
    private var quickCheckNextRunnable: Runnable? = null
    private var quickCheckTickRunnable: Runnable? = null
    private var quickCheckMeasuredMac: String? = null
    /** 仅表示停止命令在途，不占用普通命令按钮，保证测量完成后可立即再次点击。 */
    private var stopCommandInFlight = false
    private val stopMeasurementButtonLabel = "停止当前测量"

    private val mainHandler = Handler(Looper.getMainLooper())
    private var scanStopRunnable: Runnable? = null
    /** 发现首台设备后提前结束扫描窗口的定时器，避免干等满时长。 */
    private var earlyFinishRunnable: Runnable? = null
    /** 本次扫描窗口的连接决策是否已执行；手动停止/提前收尾/超时三路共用，保证只决策一次。 */
    private var scanDecisionDone = false
    /** 本次「扫描/连接」会话是否已尝试过直连；避免直连失败→回退扫描→0结果又直连的重复循环。 */
    private var sessionDirectConnectAttempted = false
    /**
     * 当前连接由「扫描/连接」会话发起且失败后要走回退扫描时置 true。
     * 用于在该会话的 disconnected 回调里抑制自动重连，避免它抢占会话导致回退扫描不执行、
     * 甚至形成「自动重连失败→再重连」死循环。ready 或主动断开时复位。
     */
    private var suppressAutoReconnectForScanSession = false
    private val permissionRequestCode = 1001
    /** 用户同意开启蓝牙后要续做的动作；null 表示默认回到 doOpen。
     * SDK-API-2026-016：触发源改为 SDK 的蓝牙状态监听器，不再用 onActivityResult。 */
    private var pendingAfterBluetoothOn: (() -> Unit)? = null
    /** SDK-API-2026-016：系统蓝牙状态缓存（四端统一词表 on/off/unsupported/unknown），
     * 由 SDK 监听器维护，Open 蓝牙按钮按此着色。 */
    private var systemBluetoothState: String = "unknown"

    /** SDK-API-2026-016：系统蓝牙开关统一由 SDK 上报，下拉栏/系统设置里切蓝牙时按钮实时跟随。 */
    private val sdkBluetoothStateListener: (String) -> Unit = { state ->
        val wasOn = systemBluetoothState == "on"
        systemBluetoothState = state
        appendLog("[蓝牙状态] 系统蓝牙=$state")
        if (state == "on" && !wasOn) {
            val action = pendingAfterBluetoothOn
            pendingAfterBluetoothOn = null
            if (action != null) {
                appendLog("✓ 用户已开启系统蓝牙，继续后续动作")
                action.invoke()
            }
        }
        refreshUi()
    }

    /**
     * 顶部安全区适配（挖孔 / 刘海 / 灵动岛类遮挡）。
     *
     * 原理：targetSdk 35+ 系统强制 edge-to-edge，窗口从 y=0 开始绘制，
     * 页眉会被状态栏 / 前置摄像头区域遮挡。这里统一切到 edge-to-edge 并：
     * - 状态栏+挖孔 inset 顶部高度 → 叠加到两套页眉（首页/二级页）的 paddingTop，
     *   深色渐变继续延伸到状态栏后面，图标按钮等交互内容全部落在安全区内；
     * - 左右/底部 inset（横屏角切、手势条）→ 叠加到根容器 padding。
     * 该方案在直板挖孔、宽刘海、灵动岛药丸、曲面屏角切上行为一致，
     * 且兼容 Android 8~16（旧系统上由本方法主动制造同样的边到边效果）。
     */
    private fun applyEdgeToEdgeInsets() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val root = findViewById<FrameLayout>(R.id.rootContainer)
        val headers = listOf(
            findViewById<LinearLayout>(R.id.dashHeader),
            findViewById<LinearLayout>(R.id.moduleHeader)
        )
        // 记录 XML 里的基础 paddingTop（12dp），inset 变化时基于它重算，避免重复叠加。
        headers.forEach { h -> h?.let { it.tag = R.id.rootContainer to it.paddingTop } }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            headers.forEach { h ->
                h?.let {
                    val base = (it.tag as? Pair<*, *>)?.second as? Int ?: 0
                    it.setPadding(it.paddingLeft, base + bars.top, it.paddingRight, it.paddingBottom)
                }
            }
            v.setPadding(bars.left, 0, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    /**
     * 待重连目标：断连后自动恢复使用。
     * 保存最近一次成功连接的 MAC，非主动断连（超时/对端断开/信号丢失）时自动重连。
     */
    private var pendingAutoReconnect = false
    private var autoReconnectAttempts = 0
    private val autoReconnectHandler = Handler(Looper.getMainLooper())
    private var autoReconnectRunnable: Runnable? = null

    /** 记录主动断连：用户点“断开连接”/“重建实例”时抑制自动重连。 */
    private var manualDisconnect = false

    /** 二级页手势导航：右→左滑动返回首页；首页不处理，防止误滑退出。 */
    private lateinit var swipeDetector: GestureDetector

    /**
     * 安装页面滑动手势。仅二级页(currentModule>=0)监听 fling：
     * 手指由右向左滑(dx>阈值，水平位移为主)时返回首页；首页完全不消费滑动，
     * 避免误触把首页当二级页退出。通过 dispatchTouchEvent 观察事件但不拦截，
     * 因此按钮点击、垂直滚动、弹窗交互都不受影响。
     */
    private fun installSwipeNavigation() {
        swipeDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                if (currentModule < 0) return false // 首页禁用滑动返回
                val dx = e1.x - e2.x // 由右向左滑动为正
                val dy = e2.y - e1.y
                val minDist = dp(70)
                if (dx > minDist && abs(dx) > abs(dy) * 1.2f) {
                    appendLog("[手势] 二级页右→左滑动返回首页")
                    backToDashboard()
                    return true
                }
                return false
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // 只在二级页把手势交给检测器观察；首页不做任何滑动处理，防止误滑退出。
        if (currentModule >= 0 && ::swipeDetector.isInitialized) {
            try { swipeDetector.onTouchEvent(ev) } catch (_: Exception) { }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        applyEdgeToEdgeInsets()
        installSwipeNavigation()
        L10n.load(this)
        devicePrefs = getSharedPreferences("v19_ring_devices", MODE_PRIVATE)
        rememberedMac = devicePrefs.getString("last_mac", null)
        devicePrefs.getStringSet("known_devices", null)?.let { knownDevices.addAll(it) }
        rememberedMac?.let { knownDevices.add(it) }
        loadRingProfiles()
        CloudSession.init(this)

        tvStatus = findViewById(R.id.tvStatus)
        tvDevice = findViewById(R.id.tvDevice)
        tvSerial = findViewById(R.id.tvSerial)
        tvLegend = findViewById(R.id.tvLegend)
        tvBattery = findViewById(R.id.tvBattery)
        tvVersion = findViewById(R.id.tvVersion)
        btnOpenLog = findViewById(R.id.btnOpenLog)

        modulePage = findViewById(R.id.modulePage)
        dashboard = findViewById(R.id.dashboard)
        tvModuleTitle = findViewById(R.id.tvModuleTitle)
        tvDockTitle = findViewById(R.id.tvDockTitle)
        tvDockSdk = findViewById(R.id.tvDockSdk)
        tvDockDetail = findViewById(R.id.tvDockDetail)
        dockBody = findViewById(R.id.dockBody)
        dataDock = findViewById(R.id.dataDock)
        chartView = findViewById(R.id.chartView)
        tvDashHeaderTitle = findViewById(R.id.tvDashHeaderTitle)
        tvDashSubtitle = findViewById(R.id.tvDashSubtitle)
        tvDashStatus = findViewById(R.id.tvDashStatus)
        tvDashDevice = findViewById(R.id.tvDashDevice)
        tvDashBattery = findViewById(R.id.tvDashBattery)
        tvDashVersion = findViewById(R.id.tvDashVersion)
        tvDashModulesLabel = findViewById(R.id.tvDashModulesLabel)
        tvDashHint = findViewById(R.id.tvDashHint)
        dashboardCards = findViewById(R.id.dashboardCards)

        // 页面底层：iOS 原生材质需要的柔和弥散色斑。玻璃容器会采样该层并做真实高斯模糊。
        findViewById<android.view.View>(R.id.rootContainer).background =
            AmbientBackgroundDrawable(this)

        terminalLog = TerminalLogDialog(this)
        commandResultDialog = CommandResultDialog(this)
        versionDialog = VersionInfoDialog(this)
        DialogStyling.apply(versionDialog)
        versionCatalogRepo = VersionCatalogRepository(this)
        versionHistoryDialog = VersionHistoryDialog(this)
        DialogStyling.apply(versionHistoryDialog)
        helpRepo = HelpDocRepository(this)
        helpDialog = HelpDialog(this)
        DialogStyling.apply(helpDialog)
        appendLog("[帮助文档] 已加载 ${helpRepo.size} 条按钮说明，SDK ${helpRepo.sdkVersion}")

        // 版本信息：SDK 版本来自帮助文档元数据，Demo 版本从 PackageManager 读取。
        versionInfo.sdkVersion = helpRepo.sdkVersion
        versionInfo.demoVersion = demoVersionText()
        versionDialog.onRefreshFirmware = { refreshVersionInfo() }
        versionDialog.onCheckSoftware = { confirmCheckSoftwareVersion() }
        versionDialog.onReadDis = { readDisVersionFromDialog() }
        tvVersion.setOnClickListener { openVersionDialog() }
        renderVersionSummary()

        bindModuleNavigation()
        buildDashboardCards()
        applyLocalizedUi()

        setupFloatingLogButton()
        buildLegend()

        manager = RingManager(this)
        manager.onLog = {
            appendLog(it)
            android.util.Log.d(DIAG_TAG, "SDK $it")
        }
        // SDK 0.4.1+ 结构化日志（SDK-API-2026-015）：带级别与毫秒时间戳，直接进同一个终端窗口。
        // 与原 manager.onLog 兼容通道分开订阅，避免同一条日志重复输出。
        manager.onSdkLogEntry = { entry ->
            val stamp = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date(entry.timeMs))
            val line = "[$stamp][${entry.level.name}][SDK:${entry.scope}] ${entry.message}"
            appendLog(line)
            // 结构化日志同时进 logcat：正式版现场排障需要原始字节与协议失败原因，
            // 仅在应用内终端可见时无法通过 adb 取证。
            android.util.Log.d(DIAG_TAG, line)
        }
        // OSA持续监测结束（自动到点/手动/断连）：复位紫色流状态并刷新按钮。
        manager.onOsaRealtimeEnd = { reason ->
            appendLog("[OSA持续监测] 结束($reason)，按钮状态已复位")
            osaRealtimeOn = false
            refreshUi()
        }
        // SDK 内建自动重连状态：仅用于 UI 展示，重连编排完全在 SDK 内完成。
        manager.onReconnectState = { state ->
            when (state) {
                "RECONNECTING" -> {
                    appendLog("[自动重连] SDK 已接管，正在恢复连接")
                    lastStatusLabel = "连接断开，SDK 自动重连中"
                    renderStatusText()
                }
                "RECONNECTED" -> {
                    appendLog("[自动重连] SDK 已恢复连接")
                }
                "RECONNECT_EXHAUSTED" -> {
                    appendLog("[自动重连] SDK 重连次数已耗尽，请手动扫描")
                    toast(L10n.t("重连未成功，请重新扫描", "Reconnect failed, please scan again"))
                }
            }
        }
        // SDK 0.4.0 OSA 逐秒样本：SDK 侧按 800ms 最小间隔节流（约 1 秒 1 条），与 onPacket 原始帧并行。
        // 仅在数据面板呈现，不重复写入波形图（波形仍由 onPacket 的 realtime 分支驱动）。
        manager.onOsaRealtimeData = { s ->
            if (currentModule >= 0 && modules[currentModule].stream) {
                lastDockDetail = L10n.t(
                    "OSA逐秒：HR ${s.bpm.toInt()} bpm · SpO₂ ${s.spo2.toInt()}% · 运动 ${s.motion.toInt()} · PI ${"%.2f".format(s.perfusionIndex)} · seq ${s.sequence}",
                    "OSA/s：HR ${s.bpm.toInt()} bpm · SpO2 ${s.spo2.toInt()}% · Motion ${s.motion.toInt()} · PI ${"%.2f".format(s.perfusionIndex)} · seq ${s.sequence}"
                )
                tvDockDetail.text = lastDockDetail
            }
        }
        manager.onState = { state ->
            // 连接细分阶段转中文提示，其余状态原样显示；原始码仍由manager写入日志。
            val label = when {
                state == "scanning" -> "扫描中"
                state == "idle" -> "空闲"
                state == "connecting" || state == "CONNECTING" -> "连接中"
                state.startsWith("RETRY_WAIT") -> "连接失败，准备重试"
                state.startsWith("RETRY_") -> "重试连接中"
                state == "DISCOVERING_SERVICES" -> "发现服务中"
                state == "SUBSCRIBING" -> "订阅通知中"
                state == "ready" || state == "READY" -> "已连接"
                state == "disconnected" -> "已断开"
                state.startsWith("FAILED:") -> "连接失败：${state.removePrefix("FAILED:")}"
                else -> state
            }
            lastStatusLabel = label
            renderStatusText()
            handleSdkState(state)
        }
        measureDialog = MeasureDialog(this)
        // 关闭弹窗即收尾：测量中关闭 → 立即中止；结果页关闭 → 释放占用并允许继续测量。
        measureDialog.onCloseRequest = { wasMeasuring ->
            if (wasMeasuring) abortActiveMeasurement() else finishMeasurementResultClose()
        }
        quickCheckDialog = QuickCheckDialog(this)
        quickCheckDialog.onCloseRequest = { wasRunning ->
            if (wasRunning) stopQuickCheckSession(abort = true) else finishQuickCheckResultClose()
        }
        // 测量进度包 → 弹窗进度条（日志仍由 manager 内部照常输出）
        manager.onProgress = { packet -> measureDialog.onProgress(packet) }
        // 戒指主动上报或命令返回的 battery 包都刷新顶部显示，保证电量/充电状态变化可见。
        manager.onPacket = { packet ->
            if (connectedId != null && packet.kind == "battery" && packet.status == "data") {
                updateBatteryDisplay(packet)
            }
            // 绿光流（协议 §2.42）：4 字节小端 u32；协议未定义 AC/DC，按用户所选口径展示。
            // SDK samples 仍是原始 u32，拆分只在 Demo 展示层，不改变已交付契约。
            if (packet.kind == "greenLight" && packet.samples.isNotEmpty()) {
                val split = splitGreenAcDc(packet.raw, greenSplitMode)
                // 图表按当前口径画：原始模式画 u32，拆分模式画 AC 分量。
                val plot = if (greenSplitMode == 0) split.rawU32.map { it.toFloat() } else split.ac.map { it.toFloat() }
                plot.forEach { chartView.addGreenSample(it) }
                if (currentModule >= 0 && modules[currentModule].stream) {
                    lastDockDetail = when (greenSplitMode) {
                        0 -> {
                            val p = split.rawU32.take(4).joinToString(",")
                            L10n.t(
                                "绿光 ${greenStreamHz}Hz：本包 ${packet.samples.size} 样本 · 原始u32 [$p,…]（协议§2.42 小端口径，未拆AC/DC）",
                                "Green ${greenStreamHz}Hz: ${packet.samples.size} samples · raw u32 [$p,...] (protocol §2.42 LE, no AC/DC split)"
                            )
                        }
                        else -> {
                            val a = split.ac.take(6).joinToString(",")
                            val d = split.dc.take(6).joinToString(",")
                            L10n.t(
                                "绿光 ${greenStreamHz}Hz：本包 ${packet.samples.size} 样本 · 口径[${greenSplitName()}] · AC [$a,…] · DC [$d,…]",
                                "Green ${greenStreamHz}Hz: ${packet.samples.size} samples · mode[${greenSplitName()}] · AC [$a,...] · DC [$d,...]"
                            )
                        }
                    }
                    tvDockDetail.text = lastDockDetail
                }
            }
            // SDK 0.5.0 红光/红外光裸流：4字节小端u32样本，协议未给出通道语义，只展示原始值与计数。
            if (packet.kind == "redInfraredLight" && packet.samples.isNotEmpty()) {
                redInfraredSampleCount += packet.samples.size
                val preview = packet.samples.take(4).joinToString(",")
                if (currentModule >= 0 && modules[currentModule].stream) {
                    lastDockDetail = L10n.t(
                        "红光/红外光：累计 $redInfraredSampleCount 样本 · 本包 ${packet.samples.size} · u32 [$preview,…]（原始值，未拆通道）",
                        "Red/IR: $redInfraredSampleCount samples total · ${packet.samples.size} in packet · u32 [$preview,...] (raw, no channel split)"
                    )
                    tvDockDetail.text = lastDockDetail
                }
            }
            // 实时流 / OSA 持续监测：协议 §2.32 的 4 项数据全部展示，不打断日志输出
            if (packet.kind == "realtime" && packet.status != "stopped") {
                val bpm = packet.values["bpm"]?.toFloat()
                val spo2 = packet.values["spo2"]?.toFloat()
                val motion = packet.values["motion"]?.toFloat()
                val pi = packet.values["perfusionIndex"]?.toFloat()
                chartView.addSample(bpm, spo2, motion, pi)
                if (currentModule >= 0 && modules[currentModule].stream) {
                    // 数据面板完整输出文档定义的四项：心率、血氧、运动量、PI 灌注指数。
                    lastDockDetail = L10n.t(
                        "实时：HR ${bpm?.toInt() ?: "--"} bpm · SpO₂ ${spo2?.toInt() ?: "--"}% · " +
                            "运动量 ${motion?.toInt() ?: "--"} · PI ${pi?.let { "%.2f".format(it) } ?: "--"} · seq ${packet.sequence}",
                        "Live: HR ${bpm?.toInt() ?: "--"} bpm · SpO2 ${spo2?.toInt() ?: "--"}% · " +
                            "Motion ${motion?.toInt() ?: "--"} · PI ${pi?.let { "%.2f".format(it) } ?: "--"} · seq ${packet.sequence}"
                    )
                    tvDockDetail.text = lastDockDetail
                }
            }
        }
        manager.onDevice = { id, name, rssi ->
            android.util.Log.d(DIAG_TAG, "SDK_DEVICE $name [$id] ${rssi}dBm")
            if (id !in foundDevices) {
                foundDevices[id] = name
                if (id == connectedId) renderSerialLine()
                addDeviceButton(id, name, rssi)
                // 发现首台设备后再给 2s 收集其它设备，然后提前结束扫描窗口并决策，
                // 不再让用户干等满 12s；若期间又发现更多设备则顺延窗口。
                if (scanning && !scanDecisionDone && earlyFinishRunnable == null) {
                    earlyFinishRunnable = Runnable {
                        earlyFinishRunnable = null
                        appendLog("[扫描] 已发现 ${foundDevices.size} 台设备，提前结束扫描窗口")
                        finishScan()
                    }.also { mainHandler.postDelayed(it, EARLY_FINISH_DELAY_MS) }
                }
            }
        }

        // 诊断扫描器：无过滤，列出周围所有 BLE 设备
        diagnostic = BleDiagnostic(this)
        diagnostic.onLog = { msg ->
            appendLog("[诊断] $msg")
            android.util.Log.d(DIAG_TAG, msg)
            // 开始/失败是状态行，面板立即给出反馈，不再停留在「等待命令数据…」。
            if (msg.startsWith("开始") || msg.startsWith("扫描失败")) {
                diagDockLines.clear()
                renderDiagnosticDock(L10n.t("诊断：正在无过滤扫描…", "Diagnostics: unfiltered scan..."))
            }
        }
        diagnostic.onDevice = { info ->
            appendLog("[诊断/设备] $info")
            android.util.Log.d(DIAG_TAG, "DEVICE $info")
            // 与日志同源的设备数据同步到数据面板：名称/MAC/RSSI/广播 UUID。
            diagDockLines += info.toString()
            renderDiagnosticDock(
                L10n.t(
                    "诊断：无过滤扫描 · 已发现 ${diagDockLines.size} 台 BLE 设备",
                    "Diagnostics: unfiltered scan - ${diagDockLines.size} BLE devices"
                )
            )
        }
        diagnostic.onDone = { err ->
            if (err.isNotEmpty()) appendLog("[诊断] $err")
            android.util.Log.d(DIAG_TAG, "DONE ${if (err.isEmpty()) "OK" else err}")
            renderDiagnosticDock(
                if (err.isEmpty()) {
                    L10n.t(
                        "诊断完成：共 ${diagDockLines.size} 台 BLE 设备（完整列表见日志）",
                        "Diagnostics done: ${diagDockLines.size} BLE devices (full list in logs)"
                    )
                } else {
                    L10n.t("诊断失败：$err", "Diagnostics failed: $err")
                }
            )
        }

        // SDK-API-2026-016：蓝牙开关状态监听下沉到 SDK，App 只订阅统一词表。
        manager.bluetoothStateListener(true, sdkBluetoothStateListener)

        buildButtons()
        // 设备列表只来自「本次扫描发现 + 连接成功后补登记」，不在启动时恢复历史 MAC。
        // 用户要求：戒指按蓝牙扫描到的真实设备选择，不是永久固定的列表。
        refreshUi()

        // 支持 adb 自动触发：am start --ez auto_diag true
        if (intent.getBooleanExtra("auto_diag", false)) {
            appendLog("[诊断] 由 adb 自动触发无过滤扫描")
            diagnostic.start(15000)
        }

        // 支持 adb 自动触发 SDK 原生扫描：am start --ez auto_sdk_scan true
        // 复用与手动点击「扫描/连接戒指」完全相同的路径（含优先直连与设备列表添加逻辑）
        if (intent.getBooleanExtra("auto_sdk_scan", false)) {
            appendLog("[对比测试] 由 adb 触发 SDK 原生扫描")
            doScan()
        }

        // 验证连接优化：am start --es connect_mac DF:1D:22:39:6B:0B —— 跳过扫描直接连接，观察细分状态/自愈/重试
        val connectMac = intent.getStringExtra("connect_mac")
        if (!connectMac.isNullOrEmpty()) {
            appendLog("[连接验证] 直接连接 $connectMac（跳过扫描）")
            if (hasPermissions()) doConnectMac(connectMac)
            else requestBluetoothPermissions(afterGranted = { doConnectMac(connectMac) })
        }

        // UI 演示：am start --ez demo_dialog true —— 模拟进度包→数值，验证弹窗渲染
        if (intent.getBooleanExtra("demo_dialog", false)) {
            demoMeasureDialog()
        }
        // 异常码演示：am start --ez demo_error true —— 用 AAR 解析器解码 12 个异常码并打印结果
        if (intent.getBooleanExtra("demo_error", false)) {
            demoErrorCodes()
        }
        // 249 进度演示：am start --ez demo_249 true —— 连续 249 → 真实读数，验证过滤与弹窗
        if (intent.getBooleanExtra("demo_249", false)) {
            demo249Progress()
        }
        appendLog("提示：本 App 仅用于 SDK 功能验证，请按顺序操作。")
        appendLog("权限策略：Android 12+ 申请蓝牙扫描/连接；Android 11- 申请定位。")

        // 没有待续做动作时才单独申请权限；auto_sdk_scan / connect_mac 已登记续做动作，避免重复申请弹窗。
        if (pendingAction == null && !hasPermissions()) requestBluetoothPermissions()
    }

    /** 销毁时彻底回收SDK、GATT、扫描、Handler与弹窗，避免旧Activity被回调持有或戒指被占死。 */
    override fun onDestroy() {
        manager.bluetoothStateListener(false, sdkBluetoothStateListener)
        cancelScanTimers()
        cancelAutoReconnect()
        autoReconnectHandler.removeCallbacksAndMessages(null)
        mainHandler.removeCallbacksAndMessages(null)
        activeCommand = null
        cleanupInFlight = false
        stopCommandInFlight = false
        activeMeasurementLabel = null
        activeMeasurementStopType = null
        lastMeasurementLabel = null
        lastMeasurementStopType = null
        diagnostic.release()
        measureDialog.dismiss()
        quickCheckRunning = false
        quickCheckDialog.dismiss()
        terminalLog.dismiss()
        versionDialog.dismiss()
        versionHistoryDialog.dismiss()
        manager.release()
        super.onDestroy()
    }

    // ---------------------------------------------------------------------
    // 权限
    // ---------------------------------------------------------------------

    private fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        }

    private fun hasPermissions(): Boolean = requiredPermissions().all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    /** 申请权限；afterGranted 用于授权后续做被中断的动作（自动扫描 / adb 直连）。 */
    private fun requestBluetoothPermissions(afterGranted: (() -> Unit)? = null) {
        if (hasPermissions()) {
            appendLog("✓ 蓝牙相关权限已就绪")
            afterGranted?.invoke()
            refreshUi()
            return
        }
        if (afterGranted != null) pendingAction = afterGranted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissions(requiredPermissions(), permissionRequestCode)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != permissionRequestCode) return
        if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            appendLog("✓ 权限申请成功，可以 Open 蓝牙了")
            val action = pendingAction
            pendingAction = null
            action?.invoke()
        } else {
            pendingAction = null
            appendLog("✗ 权限被拒绝，扫描/连接会返回 BLUETOOTH_PERMISSION_REQUIRED")
            toast("需要蓝牙/定位权限才能测试")
        }
        refreshUi()
    }

    /**
     * 确保系统蓝牙开启后再执行动作。
     * SDK-API-2026-016：查询、请求开启、状态监听全部走 SDK 统一 API（Android 内部弹系统授权框），
     * App 只登记续做动作；用户是否同意由 SDK 状态监听回调感知，不再依赖 onActivityResult。
     *
     * @param onReady 蓝牙就绪后继续的动作（如真正执行 manager.open）。
     */
    private fun ensureBluetoothEnabled(onReady: (() -> Unit)? = null) {
        manager.bluetoothState { state ->
            when (state) {
                "on" -> {
                    appendLog("✓ 系统蓝牙已开启")
                    onReady?.invoke()
                }
                "unsupported" -> {
                    toast("设备不支持蓝牙")
                    appendLog("✗ 设备不支持蓝牙")
                    refreshUi()
                }
                else -> {
                    appendLog("→ 系统蓝牙关闭（$state），请求开启…")
                    pendingAfterBluetoothOn = onReady
                    manager.requestEnableBluetooth(this) { err ->
                        if (err.isNotEmpty()) {
                            pendingAfterBluetoothOn = null
                            appendLog("✗ 请求开启蓝牙失败：$err")
                            toast("请求开启蓝牙失败：$err")
                            refreshUi()
                        }
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // 界面构建：按分组生成按钮
    // ---------------------------------------------------------------------

    private fun buildButtons() {
        // 按钮lambda在点击时才通过 sdk getter 取当前实例；"重建SDK"后不会指向已释放的旧命令工厂。
        // 会话控制
        section(R.id.sectionSession, "01 会话控制") {
            btnPermission = button("申请权限") { requestBluetoothPermissions() }
            btnOpen = button("Open 蓝牙") { doOpen() }
            btnScan = button("扫描/连接戒指") { openDevicePicker() }
            btnStopScan = button("停止扫描") { stopScan() }
            btnDisconnect = button("断开连接") { doDisconnect() }
            btnDispose = button("重建 SDK 实例") { doDispose() }
            // SDK 0.2.7 新增：设置 BLE 连接优先级（HIGH/BALANCED/LOW_POWER）
            command("连接优先级 setConnectionPriority") { btn -> chooseConnectionPriority(btn) }
        }

        // 设备信息 / 时间
        section(R.id.sectionBasic, "04 设备信息与版本") {
            // 集中查看戒指/SDK/Demo 三类版本；固件版本在连接成功后已自动读取。
            button("版本信息") { openVersionDialog() }
            // 手动读电量时同步刷新顶部电量显示（自动读取发生在连接成功时）
            cmdButton("电量 getBattery", showResult = true, onDone = { packets, failure ->
                if (failure == null) {
                    packets?.firstOrNull { it.kind == "battery" && it.status == "data" }
                        ?.let { updateBatteryDisplay(it) }
                }
            }) { sdk.getBattery() }
            cmdButton("版本 getVersion", showResult = true) { sdk.getVersion() }
            cmdButton("设备信息 getDeviceInfo", showResult = true) { sdk.getDeviceInfo() }
            // SDK 0.2.7 新增：GATT DIS(0x180A) 版本字符串直读，结果进入版本信息弹窗
            command("DIS版本直读 getDeviceInfoStrings") { btn -> readDisVersionStrings(btn) }
            // 真机固件不响应 AA 52 00，超时后自动回退 AA 52 01，避免按钮停在「命令失败」
            command("设备时间 getDeviceTime") { btn -> readDeviceTimeWithFallback(btn) }
            cmdButton("读取时间 getTime", showResult = true) { sdk.getTime() }
            cmdButton("设置时间 setTime", showResult = true) { sdk.setTime(System.currentTimeMillis() / 1000, 8) }
            cmdButton("历史条数 getHistoryCounts", showResult = true) { sdk.getHistoryCounts() }
        }

        // 实时测量：点击弹窗显示进度条，读到结果后显示数值
        section(R.id.sectionRealtime, "05 实时测量（单次·弹窗显示数值）") {
            measureButton("心率 getHeartRate") { sdk.getHeartRate() }
            measureButton("血氧 getSpO2") { sdk.getSpO2() }
            measureButton("加速度 getAcceleration") { sdk.getAcceleration() }
            measureButton("体温 getTemperature") { sdk.getTemperature() }
            // 快检是固件内置 60 秒流程：专用弹窗连续收集结果并支持随时关闭。
            command("快检 quickCheck") { btn -> startQuickCheckSession(btn) }
            // 主动停止：测量中直接中止；结果页打开时关闭并释放占用。
            button(stopMeasurementButtonLabel) { stopCurrentMeasurement() }
        }

        // 活动 / 历史
        section(R.id.sectionActivity, "08 活动与历史") {
            cmdButton("活动数据 getActivity") { sdk.getActivity() }
            cmdButton("心率历史 0x11") { sdk.getHistory(0x11) }
            command("心率原始历史 0x8A (RRI)") { btn ->
                runAsyncAction(btn, "心率原始历史 0x8A (RRI)") { finish ->
                    manager.readRriHistory { packets, error ->
                        showDataDetail("心率原始历史 0x8A (RRI)", packets, error)
                        commandResultDialog.show(
                            "心率原始历史 0x8A (RRI)",
                            listOf(0xAA, 0x8A, 0x00),
                            packets,
                            error
                        )
                        finish(error == null)
                    }
                }
            }
            cmdButton("血氧历史 0x21") { sdk.getHistory(0x21) }
            cmdButton("温度历史 0x36") { sdk.getHistory(0x36) }
            cmdButton("模式/OSA历史 getModeHistory") { sdk.getModeHistory() }
            cmdButton("清空模式历史") { sdk.clearModeHistory() }
        }

        // 测量模式 / 开关
        // 测量模式节保留模式配置、运动场景与当前模式查询；OSA 进入/退出/状态按钮已从 Demo 移除。
        section(R.id.sectionMode, "10 测量模式与场景") {
            cmdButton("读取测量模式") { sdk.getMeasurementModes() }
            cmdButton("设置模式(全开)") { sdk.setMeasurementModes(listOf(1, 1, 1, 1, 1, 1, 1)) }
            cmdButton("进入运动 enterSport") { sdk.enterSport() }
            cmdButton("退出运动 exitSport") { sdk.exitSport() }
            cmdButton("当前模式 getCurrentMode") { sdk.getCurrentMode() }
        }

        // 数据流
        section(R.id.sectionStream, "06 数据流（持续回包）") {
            // 真机固件 01.08.05：单独 AA 85 01 不回 ACK，必须先在 OSA 模式（AA EE 00）下才确认。
            // 因此这里走 SDK 已验证的 OSA 兼容会话（startOsaRealtime），按钮仍是“开启实时流”，
            // 日志与帮助里明确写出 AA EE 00 → AA 85 01，避免用户误以为是原始单条命令超时。
            command("开启实时流 startRealtime", streamKey = STREAM_REALTIME) { btn ->
                runAsyncAction(btn, "开启实时流 startRealtime") { finish ->
                    appendLog("[实时流] 固件兼容路径：先 AA EE 00 进入 OSA，再 AA 85 01 开启实时流")
                    manager.startOsaRealtime { err ->
                        realtimeStreamOn = err.isEmpty()
                        osaRealtimeOn = err.isEmpty()
                        markDockResolved("开启实时流 startRealtime")
                        setDockDetail(
                            if (err.isEmpty()) L10n.t(
                                "实时流已开启（AA EE 00 → AA 85 01），数据持续输出到图表/日志",
                                "Realtime started (AA EE 00 -> AA 85 01); frames streaming to chart/log"
                            ) else L10n.t("实时流开启失败：$err", "Realtime start failed: $err")
                        )
                        finish(err.isEmpty())
                    }
                }
            }
            command("停止实时流 stopRealtime", streamKey = STREAM_REALTIME) { btn ->
                runAsyncAction(btn, "停止实时流 stopRealtime") { finish ->
                    // 固件停止实时流后常不回 ACK，复用 OSA 关闭的无 ACK 写入 AA 85 02 → AA ED 00。
                    manager.stopOsaRealtime { err ->
                        if (err.isEmpty()) {
                            realtimeStreamOn = false
                            osaRealtimeOn = false
                        }
                        markDockResolved("停止实时流 stopRealtime")
                        setDockDetail(
                            if (err.isEmpty()) L10n.t(
                                "实时流已停止，并退出 OSA 模式（AA 85 02 → AA ED 00）",
                                "Realtime stopped, OSA exited (AA 85 02 -> AA ED 00)"
                            ) else L10n.t("实时流停止失败：$err", "Realtime stop failed: $err")
                        )
                        finish(err.isEmpty())
                    }
                }
            }
            command("开启绿光流 50Hz", streamKey = STREAM_GREEN) { btn ->
                runAsyncAction(btn, "开启绿光流 50Hz") { finish ->
                    manager.startGreenLight(50) { err ->
                        greenStreamOn = err.isEmpty()
                        if (err.isEmpty()) { greenStreamHz = 50; chartView.clear() }
                        finish(err.isEmpty())
                    }
                }
            }
            command("开启绿光流 100Hz", streamKey = STREAM_GREEN) { btn ->
                runAsyncAction(btn, "开启绿光流 100Hz") { finish ->
                    manager.startGreenLight(100) { err ->
                        greenStreamOn = err.isEmpty()
                        if (err.isEmpty()) { greenStreamHz = 100; chartView.clear() }
                        finish(err.isEmpty())
                    }
                }
            }
            command("停止绿光流", streamKey = STREAM_GREEN) { btn ->
                runAsyncAction(btn, "停止绿光流") { finish ->
                    manager.stopGreenLight { err ->
                        if (err.isEmpty()) {
                            greenStreamOn = false
                            // SDK 停止绿光流会主动断开 GATT（三端一致的设计约束），且主动断连
                            // 不触发 SDK 内建重连 → Demo 必须主动重连，否则后续测量全部 NOT_READY。
                            reconnectAfterGreenStop()
                        }
                        finish(err.isEmpty())
                    }
                }
            }
            // SDK 0.5.0 新增（SDK-API-2026-027）：红光/红外光流，固件 01.08.06+。
            // 固件版本取自已缓存的版本信息；未读取时先读一次，低版本由 SDK 门面在写命令前拒绝。
            command("开启红光/红外光流", streamKey = STREAM_RED_INFRARED) { btn ->
                runAsyncAction(btn, "开启红光/红外光流") { finish ->
                    val cached = versionInfo.firmware
                    val startStream = { version: String ->
                        manager.startRedInfraredLight(version) { err ->
                            redInfraredStreamOn = err.isEmpty()
                            if (err.isEmpty()) { redInfraredSampleCount = 0; chartView.clear() }
                            setDockDetail(if (err.isEmpty()) L10n.t(
                                "红光/红外光流已开启（AA DA 00，固件 $version），样本持续输出到数据面板",
                                "Red/IR stream started (AA DA 00, firmware $version); samples streaming to dock"
                            ) else L10n.t("红光/红外光流开启失败：$err", "Red/IR stream start failed: $err"))
                            finish(err.isEmpty())
                        }
                    }
                    if (cached.isNotBlank() && !cached.startsWith("读取失败") && cached != "无数据" && cached != "未读取") {
                        startStream(cached)
                    } else {
                        manager.getFirmwareVersion { info, failure ->
                            val version = info?.version ?: ""
                            if (version.isBlank()) {
                                setDockDetail(L10n.t("固件版本读取失败：$failure，无法校验红光/红外光协议门槛", "Firmware read failed: $failure; cannot check Red/IR protocol gate"))
                                finish(false)
                            } else startStream(version)
                        }
                    }
                }
            }
            command("停止红光/红外光流", streamKey = STREAM_RED_INFRARED) { btn ->
                runAsyncAction(btn, "停止红光/红外光流") { finish ->
                    manager.stopRedInfraredLight { err ->
                        if (err.isEmpty()) {
                            redInfraredStreamOn = false
                            reconnectAfterGreenStop() // 红光流停止同样主动断连，复用既有重连流程。
                        }
                        finish(err.isEmpty())
                    }
                }
            }
        }

        // OSA 独立监测模块：仅保留持续监测会话入口。
        // - 独立会话：startOsaRealtime（10h 自动关）/ stopOsaRealtime
        // - enterOsahs / exitOsahs / getCurrentMode / getModeHistory / 状态读取已从本页移除
        section(R.id.sectionOsa, "07 OSA持续监测（SDK独立能力）") {
            // —— SDK 独立 OSA 持续监测会话（进入 OSA + 开 0x85 实时流，10h 自动关）——
            command("开启OSA持续监测(10h)", streamKey = STREAM_OSA) { btn ->
                runAsyncAction(btn, "开启OSA持续监测(10h)") { finish ->
                    manager.startOsaRealtime { err ->
                        osaRealtimeOn = err.isEmpty()
                        // 开启成功即设备进入 OSA 模式，按钮态可视为设备真实态。
                        if (err.isEmpty()) osaDeviceModeKnown = true
                        finish(err.isEmpty())
                    }
                }
            }
            command("停止OSA持续监测", streamKey = STREAM_OSA) { btn ->
                runAsyncAction(btn, "停止OSA持续监测") { finish ->
                    manager.stopOsaRealtime { err ->
                        if (err.isEmpty()) {
                            osaRealtimeOn = false
                            osaDeviceModeKnown = true
                        }
                        finish(err.isEmpty())
                    }
                }
            }
            button("OSA功能与SDK说明") { showOsaSdkGuide() }
        }

        // 睡眠监测：设备端原始历史/开关 + Demo 侧基础数据转换上传 + 业务后台报告查询
        section(R.id.sectionSleep, "09 睡眠监测（历史 · 时段 · 检测开关）", { container ->
            addSleepCloudFields(container)
        }) {
            command("睡眠历史条数") { btn ->
                runAsyncAction(btn, "睡眠历史条数") { finish ->
                    manager.readSleepHistoryCount { count, error ->
                        if (error == null && count != null) {
                            val text = L10n.t("睡眠历史 $count 条", "Sleep history: $count records")
                            appendLog("[睡眠] 历史条数 $count 条")
                            setDockDetail(text)
                            toast(text)
                        } else {
                            val text = L10n.t("读取失败：${error ?: "无数据"}", "Read failed: ${error ?: "no data"}")
                            setDockDetail(text)
                            toast(text)
                        }
                        finish(error == null && count != null)
                    }
                }
            }
            command("睡眠原始历史 0x35") { btn ->
                runAsyncAction(btn, "睡眠原始历史 0x35") { finish ->
                    manager.readSleepRawHistory { packets, error ->
                        showDataDetail("睡眠原始历史 0x35", packets, error)
                        commandResultDialog.show(
                            "睡眠原始历史 0x35",
                            listOf(0xAA, 0x61, 0x35),
                            packets,
                            error
                        )
                        finish(error == null)
                    }
                }
            }
            command("读取睡眠检测开关") { btn ->
                runAsyncAction(btn, "读取睡眠检测开关") { finish ->
                    manager.readSleepMode { enabled, error ->
                        if (error == null && enabled != null) {
                            val text = if (enabled) L10n.t("睡眠检测：已开启", "Sleep detection: ON")
                            else L10n.t("睡眠检测：已关闭", "Sleep detection: OFF")
                            appendLog("[睡眠] $text")
                            setDockDetail(text)
                            toast(text)
                        } else {
                            val text = L10n.t("读取失败：${error ?: "无数据"}", "Read failed: ${error ?: "no data"}")
                            setDockDetail(text)
                            toast(text)
                        }
                        finish(error == null && enabled != null)
                    }
                }
            }
            command("开启睡眠检测") { btn ->
                runAsyncAction(btn, "开启睡眠检测") { finish ->
                    manager.setSleepMode(true) { error ->
                        val text = if (error == null) L10n.t("睡眠检测已开启", "Sleep detection enabled")
                        else L10n.t("开启失败：$error", "Enable failed: $error")
                        setDockDetail(text)
                        toast(text)
                        finish(error == null)
                    }
                }
            }
            command("关闭睡眠检测") { btn ->
                runAsyncAction(btn, "关闭睡眠检测") { finish ->
                    manager.setSleepMode(false) { error ->
                        val text = if (error == null) L10n.t("睡眠检测已关闭", "Sleep detection disabled")
                        else L10n.t("关闭失败：$error", "Disable failed: $error")
                        setDockDetail(text)
                        toast(text)
                        finish(error == null)
                    }
                }
            }
            // SDK 0.4.0 新增命令：睡眠时段读写（0x5D 设置 / 0x5F 读取），24 小时制。
            cmdButton("设置睡眠时段 setSleepWindow", showResult = true) { sdk.setSleepWindow(22, 7) }
            cmdButton("读取睡眠时段 getSleepWindow", showResult = true) { sdk.getSleepWindow() }
            command("上传睡眠基础数据") { btn -> uploadSleepBase(btn) }
            btnSleepQuery = button("查询睡眠报告") { querySleepReport() }
            button("保存云端配置") {
                saveSleepCloudConfigFromUi()
                toast(L10n.t("云端配置已保存", "Cloud settings saved"))
            }
            button("睡眠数据与报告说明") { showSleepDataGuide() }
        }

        // 危险操作
        section(R.id.sectionDanger, "12 设备动作（谨慎）") {
            cmdButton("飞行模式 flightMode", danger = true, bytes = { sdk.flightMode() })
            cmdButton("解除绑定 unbind", danger = true, bytes = { sdk.unbind() })
            cmdButton("恢复出厂 factoryReset", danger = true, bytes = { sdk.factoryReset() })
        }

        // 云端设备管理：复用全局常用配置（appName / Token / TimeZone / My-Language），API 地址内部固定。
        // 个人账户登录已并入右上角齿轮「常用配置」的个人用户认证分组，本节只保留云端业务操作。
        // 三段解绑：云端解绑（本节）→ 设备解绑 AA DE（设备动作节）→ 系统配对清除（本节）。
        section(R.id.sectionCloud, "13 云端设备管理") {
            button("退出登录") { logoutCloud() }
            button("云端绑定戒指") { cloudBindDevice() }
            button("历史数据同步上传") { showHistorySyncDialog() }
            button("云端解绑戒指") { cloudUnbindDevice() }
            button("清除系统蓝牙配对") { removeSystemPairing() }
            button("OTA固件地址查询") { queryFirmwarePath() }
            button("云端设备管理说明") { showCloudDeviceGuide() }
        }

        // 渠道数据获取：服务端算法清洗后的健康数据，与上方单用户历史上传（原始数据）完全独立。
        section(R.id.sectionChannel, "14 渠道数据获取（机构 App 算法结果）", { container ->
            addChannelFields(container)
            addChannelSingleQueryPanels(container)
        }) {
            btnChLogin = button("① 获取渠道Token") { channelLogin(btnChLogin) }
            btnChQuery = button("② 查询所选数据（下拉类型）") { channelQuery(btnChQuery) }
            button("清空渠道Token") { clearChannelToken() }
            button("渠道数据获取说明") { showChannelDataGuide() }
        }

        // 高级命令：SDK 已实现但此前 Demo 未暴露的设备侧能力。
        section(R.id.sectionAdvanced, "11 高级命令") {
            cmdButton("删除心率历史") { sdk.deleteHistory(0x01) }
            cmdButton("删除血氧历史") { sdk.deleteHistory(0x02) }
            // SDK 0.4.0：删除白名单补齐 0x35 睡眠基础 / 0x36 电量，历史同步读→传→删闭环可用。
            cmdButton("删除睡眠基础历史 0x35") { sdk.deleteHistory(0x35) }
            cmdButton("删除电量历史 0x36") { sdk.deleteHistory(0x36) }
            cmdButton("删除RRI历史 deleteRriHistory") { sdk.deleteRriHistory() }
            cmdButton("通讯检测 commTest", showResult = true) { sdk.commTest() }
            // 本版本按产品范围收敛，不暴露该类采集入口；SDK 命令能力保留，UI 层隐藏。
            cmdButton("停止PPG stopPpg") { sdk.stopPpg() }
            cmdButton("PPG文件列表 getPpgFiles") { sdk.getPpgFiles() }
            cmdButton("OTA后运动数据继承", showResult = true) { sdk.inheritActivity(100.0, 0.5, 20.0) }
            button("高级命令与OTA说明") { showAdvancedGuide() }
        }

        // 诊断：无过滤扫描，定位戒指扫不到的问题
        section(R.id.sectionDiag, "02 诊断工具（无过滤扫描）") {
            btnDiagnostic = button("诊断:无过滤扫描12s") {
                // 诊断不经过 SDK 命令回包，面板需要主动初始化，否则一直停在「等待命令数据…」。
                showSdkInfo("诊断:无过滤扫描12s")
                diagDockLines.clear()
                renderDiagnosticDock(L10n.t("诊断：正在启动无过滤扫描…", "Diagnostics: starting unfiltered scan..."))
                diagnostic.start(12000)
            }
        }

        // 版本管理：当前版本集中查看 + 构建时生成的版本历史 + 手动刷新戒指固件
        section(R.id.sectionVersion, "03 版本管理") {
            button("版本详情") { openVersionDialog() }
            button("版本历史") { openVersionHistoryDialog() }
            button("刷新戒指固件") { refreshVersionInfo() }
        }
    }

    // 通过 manager 暴露的 commands —— 这里用一个访问器，避免直接持有 sdk
    private val sdk get() = manager.commandsForTest()

    private fun doOpen() {
        if (!hasPermissions()) {
            toast("请先申请权限")
            requestBluetoothPermissions(afterGranted = ::doOpen)
            return
        }
        // 蓝牙关闭时先弹系统对话框请求开启；用户同意后再走真正的 SDK open。
        applyButtonState(btnOpen, ButtonState.BUSY)
        ensureBluetoothEnabled(onReady = {
            manager.open { err ->
                bluetoothOpen = err.isEmpty()
                if (!err.isEmpty()) toast("蓝牙未就绪：$err")
                refreshUi()
            }
        })
    }

    /** adb直连验证入口；权限就绪后由 onCreate 或 onRequestPermissionsResult 调用。 */
    private fun doConnectMac(
        mac: String,
        isAutoRetry: Boolean = false,
        onResult: ((Boolean) -> Unit)? = null
    ) {
        if (!isAutoRetry) suppressAutoReconnectForScanSession = false
        manager.open { err ->
            if (err.isEmpty()) {
                if (systemConnectedRing(mac)) {
                    appendLog("[连接验证] 系统蓝牙已连接该戒指；App 建立独立数据通道（非重复连接）")
                }
                manager.connect(mac) { connErr ->
                    appendLog("[连接验证] 连接结果：${if (connErr.isEmpty()) "成功" else connErr}")
                    if (connErr.isEmpty()) {
                        connectedId = mac
                        lastConnectTarget = mac
                        rememberConnectedDevice(mac)
                        tvDevice.text = "设备：已连接 ($mac)"
                        ensureDeviceInList(mac)
                        readBatteryAfterConnect()
                        readVersionInfoAfterConnect()
                        refreshUi()
                        onResult?.invoke(true)
                    } else if (isAutoRetry) {
                        // 自动重连失败（如蓝牙暂时关闭/戒指未就绪）：继续退避重试。
                        scheduleAutoReconnect()
                        onResult?.invoke(false)
                    } else {
                        appendLog("[连接验证] 失败提示：${connectFailureHint(connErr)}")
                        onResult?.invoke(false)
                    }
                }
            } else {
                appendLog("[连接验证] open 失败：$err")
                // 蓝牙尚未恢复等场景：自动重连上下文下继续退避，而不是只试一次就放弃。
                if (isAutoRetry) scheduleAutoReconnect()
                onResult?.invoke(false)
            }
        }
    }

    /**
     * 绿光 4 字节样本拆分（仅 Demo 展示层，SDK samples 仍是原始 u32）。
     * 协议 §2.42 只定义「4 字节小端 u32」，未定义 AC/DC，故提供三种口径由客户自选：
     * - mode 0 原始 u32：直接展示 4 字节小端组装值（协议原文口径）。
     * - mode 1 小端高低16位：AC=低16位有符号int16（raw[0]|raw[1]<<8），DC=高16位无符号uint16（raw[2]|raw[3]<<8）。
     * - mode 2 大端前后2字节：AC=前2字节有符号int16（raw[0]<<8|raw[1]），DC=后2字节无符号uint16（raw[2]<<8|raw[3]）。
     * 返回 Triple(原始u32列表, AC列表, DC列表)；原始/AC/DC 均为每样本一项。
     */
    private data class GreenSplit(val rawU32: List<Long>, val ac: List<Int>, val dc: List<Int>)

    private fun splitGreenAcDc(raw: List<Int>, mode: Int): GreenSplit {
        val u32s = mutableListOf<Long>()
        val acs = mutableListOf<Int>()
        val dcs = mutableListOf<Int>()
        var i = 0
        while (i + 3 < raw.size) {
            val b0 = raw[i]; val b1 = raw[i + 1]; val b2 = raw[i + 2]; val b3 = raw[i + 3]
            // 协议口径：4 字节小端 u32
            val u32 = (b0 + b1 * 256L + b2 * 65536L + b3 * 16777216L)
            u32s += u32
            val (ac, dc) = when (mode) {
                1 -> { // 小端：低16位=AC，高16位=DC
                    val lo = b0 + (b1 shl 8)
                    val hi = b2 + (b3 shl 8)
                    (if (lo and 0x8000 != 0) lo - 0x10000 else lo) to hi
                }
                2 -> { // 大端：前2字节=AC，后2字节=DC
                    val front = (b0 shl 8) or b1
                    val back = (b2 shl 8) or b3
                    (if (front and 0x8000 != 0) front - 0x10000 else front) to back
                }
                else -> 0 to 0 // 原始模式不拆 AC/DC
            }
            acs += ac
            dcs += dc
            i += 4
        }
        return GreenSplit(u32s, acs, dcs)
    }

    /** 当前拆分口径的简短名称，用于图表图例与数据面板。 */
    private fun greenSplitName(): String = when (greenSplitMode) {
        1 -> L10n.t("小端16位(AC低/DC高)", "LE 16-bit (AC low/DC high)")
        2 -> L10n.t("大端2字节(AC前/DC后)", "BE 2-byte (AC front/DC back)")
        else -> L10n.t("原始u32", "Raw u32")
    }

    /**
     * 停止绿光流后恢复会话。
     *
     * SDK 的 stopGreenLight 写完 AA 70 07 后会主动断开 GATT（Android/iOS/UTS 三端一致的设计约束，
     * SDK 文档明确写「停止绿光流并断开 GATT，之后需重新 connect」）。主动断连会被 SDK 标记为
     * manualDisconnect，因此不会触发内建自动重连；本 Demo 的 scheduleAutoReconnect() 又是空实现，
     * 若此处不主动重连，戒指断开后不会回来，后续任何测量都会 NOT_READY，表现为「无法再次测量」。
     *
     * 这里用最近连接目标重连并复用标准状态恢复（connectedId / 电量 / 版本 / UI），
     * 让用户停止绿光后可以直接继续其他测量，无需手动重连。不改动 SDK 行为。
     */
    private fun reconnectAfterGreenStop() {
        val target = lastConnectTarget
        if (target.isNullOrEmpty()) {
            appendLog("[绿光停流] 无最近连接目标，跳过自动重连（可手动点设备重连）")
            return
        }
        appendLog("[绿光停流] SDK 按设计断开 GATT，Demo 主动重连 $target 以恢复后续测量")
        setDockDetail(L10n.t(
            "绿光流已停止（SDK 按设计断开 GATT），正在自动重连以恢复后续测量…",
            "Green stream stopped (SDK disconnects by design); auto-reconnecting to resume measurements..."
        ))
        // done 回调先于 disconnected 状态回调触发；延迟到状态落定后的下一帧再 connect，
        // 避免 connect 与状态回调里的 connectedId=false 竞争。
        mainHandler.postDelayed({
            if (isFinishing || target.isEmpty()) return@postDelayed
            // connect 完成后统一走标准恢复流程，避免与 doConnectMac 逻辑分叉；
            // 面板文案在实际连接结果回调里回写，不用固定延时猜测重连耗时（真机约 1.1 秒）。
            doConnectMac(target, isAutoRetry = true) { ok ->
                if (ok) {
                    appendLog("[绿光停流] 已恢复连接，可继续其他测量")
                    setDockDetail(L10n.t(
                        "绿光流已停止并已自动重连，可以继续其他测量。",
                        "Green stream stopped and auto-reconnected; ready for further measurements."
                    ))
                } else {
                    appendLog("[绿光停流] 自动重连失败，需手动重连")
                    setDockDetail(L10n.t(
                        "绿光流已停止，自动重连失败；请点击已连接设备手动重连后再测量。",
                        "Green stream stopped; auto-reconnect failed. Tap the device to reconnect manually before measuring."
                    ))
                }
            }
        }, 250L)
    }

    /**
     * 直连上次设备：戒指固件偶发不广播（真机验证直连仍有效），直连是扫不到时最可靠的手段。
     * @param fallbackToScan 直连失败后是否回退到扫描窗口；扫描前直连为 true（扫描尚未真正尝试），
     *                       扫描 0 结果为 false（已等待过窗口，避免反复直连死循环）。
     */
    private fun autoDirectConnect(mac: String, fallbackToScan: Boolean = false) {
        appendLog("[直连] 按已知固件行为直连上次设备 $mac（绕过不稳定的广播）")
        toast(L10n.t("正在直连上次设备…", "Direct-connecting last device..."))
        manualDisconnect = false
        cancelAutoReconnect()
        // 会话直连失败要走回退扫描：抑制 disconnected 回调里的自动重连，避免抢占会话/死循环。
        suppressAutoReconnectForScanSession = fallbackToScan
        connecting = true
        refreshUi()
        manager.open { openErr ->
            if (openErr.isNotEmpty()) {
                connecting = false
                appendLog("[直连] open 失败：$openErr")
                if (fallbackToScan) startScanWindow() else showScanNoResultHint()
                return@open
            }
            manager.connect(mac) { connErr ->
                connecting = false
                if (connErr.isEmpty()) {
                    suppressAutoReconnectForScanSession = false
                    connectedId = mac
                    lastConnectTarget = mac
                    rememberConnectedDevice(mac)
                    tvDevice.text = "设备：已连接 ($mac)"
                    tvStatus.text = "状态：已连接"
                    ensureDeviceInList(mac)
                    readBatteryAfterConnect()
                    readVersionInfoAfterConnect()
                    refreshUi()
                    appendLog("[直连] 成功连接 $mac；戒指当前未广播，直连恢复了会话")
                    toast(L10n.t("已直连上次设备（戒指当前未广播）", "Connected to last device (ring not advertising)"))
                } else {
                    appendLog("[直连] 连接失败：$connErr${if (fallbackToScan) "，回退扫描（已抑制自动重连）" else "，弹出排查指引"}")
                    if (fallbackToScan) startScanWindow() else showScanNoResultHint()
                }
            }
        }
    }

    /**
     * 断连自动重连已内建到 SDK（RingSdk 监听被动断连 → 按退避策略自动重连最近设备）。
     * App 端不再编排重连，仅需通过 onReconnectState 展示状态；保留本方法名以兼容既有调用点，
     * 但为空实现——连接稳定性完全由 SDK 承担，渠道 App 集成时无需任何此类代码。
     */
    private fun scheduleAutoReconnect() {
        // no-op：SDK 内建重连已接管
    }

    /** 兼容既有调用点：SDK 内建重连由 SDK 自己取消，App 侧无需取消。 */
    private fun cancelAutoReconnect() {
        // no-op：SDK 内建重连已接管
    }

    // 单独 AA 85 01 的超时恢复已移除：SDK 0.4.4 命令超时为会话软复位（保持 GATT），
    // Demo 的数据流入口已改为 AA EE 00 → AA 85 01 固件兼容路径，不再产生该超时。

    /**
     * 扫描窗口结束后的连接决策（首页会话控制同样走这里）：
     * - 0 台：弹出排查指引；
     * - 1 台：自动连接；
     * - 多台且含最近连接过的设备：自动连接该设备（多设备里优先连熟悉的戒指）；
     * - 多台且都不是历史设备：保持列表，由用户手动点击切换。
     * 用户手动点击设备按钮时，会先断开当前设备再连接目标设备。
     */
    private fun decideScanConnection() {
        when {
            foundDevices.isEmpty() -> {
                // 扫描 0 结果：若本次会话还没直连过（首次使用、无历史 MAC 时不适用），
                // 才尝试最后一次直连；若已在扫描前直连失败过，直接弹指引避免重复直连。
                val last = lastConnectTarget ?: rememberedMac
                if (last != null && connectedId == null && !connecting && !sessionDirectConnectAttempted) {
                    sessionDirectConnectAttempted = true
                    autoDirectConnect(last)
                } else {
                    showScanNoResultHint()
                }
            }
            foundDevices.size == 1 -> {
                val (id, name) = foundDevices.entries.first()
                appendLog("[扫描] 仅发现 1 台设备，自动连接：$name [$id]")
                connectScannedDevice(id, name)
            }
            rememberedMac != null && rememberedMac in foundDevices && connectedId != rememberedMac -> {
                val name = foundDevices[rememberedMac!!] ?: rememberedMac!!
                appendLog("[扫描] 发现 ${foundDevices.size} 台设备，自动连接最近使用：$name [$rememberedMac]")
                connectScannedDevice(rememberedMac!!, name)
            }
            else -> {
                appendLog("[扫描] 发现 ${foundDevices.size} 台设备，等待手动点击列表选择连接/切换")
                toast("发现 ${foundDevices.size} 台设备，请点击下方设备连接")
            }
        }
    }

    /** 记住已成功连接的设备，供下次扫描优先自动连接。 */
    private fun rememberConnectedDevice(mac: String) {
        rememberedMac = mac
        knownDevices.add(mac)
        devicePrefs.edit()
            .putString("last_mac", mac)
            .putStringSet("known_devices", HashSet(knownDevices))
            .apply()
    }

    /**
     * 系统层是否已连上这台戒指（系统蓝牙设置里的「已连接」）。
     * 首次配对完成后系统常自行建立 GATT 连接；App 连接时只是各自独立的 GATT 客户端，
     * 物理链路仍是同一条。提前识别并写进日志，避免把「系统已连接 + App 已连接」
     * 误读成「戒指被连了两次」。
     */
    private fun systemConnectedRing(mac: String): Boolean {
        if (!hasPermissions()) return false
        return try {
            val bm = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return false
            bm.getConnectedDevices(BluetoothProfile.GATT).any { it.address.equals(mac, ignoreCase = true) }
        } catch (_: SecurityException) { false }
    }

    /**
     * 首次连接且系统尚未配对时，先说明配对弹窗是系统行为，用户确认后再真正发起连接。
     * 只弹一次（Preferences 持久化）；已配对设备与 adb 自动化直连路径直接继续。
     */
    private fun guideFirstPairIfNeeded(mac: String, after: () -> Unit) {
        if (devicePrefs.getBoolean("first_pair_guide_shown", false)) { after(); return }
        val unpaired = try {
            BluetoothAdapter.getDefaultAdapter()?.getRemoteDevice(mac)?.bondState == BluetoothDevice.BOND_NONE
        } catch (_: Exception) { false }
        if (!unpaired) { after(); return }
        devicePrefs.edit().putBoolean("first_pair_guide_shown", true).apply()
        appendLog("[首次连接] 戒指尚未系统配对，提示用户在系统弹窗中点「配对」")
        AlertDialog.Builder(this)
            .setTitle("首次连接戒指")
            .setMessage("手机会弹出系统蓝牙配对请求，请在弹窗中点「配对」。\n" +
                "配对完成后 App 会自动接入戒指数据，无需再点一次连接。")
            .setPositiveButton("知道了") { _, _ -> after() }
            .setNegativeButton("取消") { _, _ -> appendLog("[首次连接] 用户取消，未发起连接") }
            .setCancelable(false)
            .show()
    }

    /** 连接失败时按首次配对场景给出可操作提示，避免用户盲目重试。 */
    private fun connectFailureHint(err: String): String = when {
        err.contains("DISCONNECTED:8") || err.contains("DISCONNECTED:133") ||
            err.contains("CCCD_WRITE_FAILED") || err.contains("CONNECT_TIMEOUT") ->
            "（若系统刚弹出配对请求，请先在弹窗中点「配对」后重试）"
        else -> ""
    }

    /**
     * 连接扫描列表中的设备：若当前已连接其他设备，先断开再连接，实现设备切换。
     * 首次连接先给配对引导（不打断既有连接），确认后再走真正的连接流程。
     */
    private fun connectScannedDevice(id: String, name: String) {
        if (connectedId == id) {
            toast("已连接：$name")
            return
        }
        if (connecting) {
            appendLog("[连接] 已有连接/扫描在途，忽略本次点击")
            return
        }
        guideFirstPairIfNeeded(id) { connectScannedDeviceConfirmed(id, name) }
    }

    /**
     * 真正发起连接：若当前已连接其他设备，先断开再连接，实现设备切换。
     * 切换期间抑制自动重连，避免断开瞬间被旧目标拉回。
     */
    private fun connectScannedDeviceConfirmed(id: String, name: String) {
        manualDisconnect = true
        cancelAutoReconnect()
        // 切换戒指前清掉上一台的在途测量与结果展示，避免旧戒指的数据被误认为当前戒指的。
        if (activeMeasurementLabel != null) {
            measurementToken++
            activeMeasurementLabel = null
            activeMeasurementStopType = null
            if (activeCommand != null) activeCommand = null
            measureDialog.dismiss()
            if (quickCheckDialog.isShowing) cancelQuickCheckSession()
            appendLog("[设备切换] 已中止上一台戒指的在途测量")
        }
        clearPreviousMeasurementDisplay()
        val startConnect = {
            manager.connect(id) { err ->
                connecting = false
                if (err.isEmpty()) {
                    connectedId = id
                    rememberConnectedDevice(id)
                    manualDisconnect = false
                    profileOf(id).name = name
                    saveRingProfiles()
                    tvDevice.text = "设备：$name ($id)"
                    toast("已连接：$name")
                    readBatteryAfterConnect()
                    readVersionInfoAfterConnect()
                    refreshDeviceButtons()
                    appendLog("[设备切换] 已切到 $name [$id]；当前连接的档案：${profileSummary(id)}")
                } else {
                    val hint = connectFailureHint(err)
                    appendLog("✗ 连接失败：$err$hint")
                    toast("连接失败：$err$hint")
                    mainHandler.postDelayed({ refreshUi() }, 1200L)
                }
                refreshUi()
            }
        }
        if (systemConnectedRing(id)) {
            appendLog("[连接] 系统蓝牙已连接 $name [$id]；App 将建立独立数据通道（Android 每个 App 独立 GATT，非重复连接）")
        }
        connecting = true
        deviceButtons.values.forEach { applyButtonState(it, ButtonState.DISABLED) }
        tvStatus.text = "状态：连接中"
        if (connectedId != null) {
            appendLog("[设备切换] 断开当前 $connectedId → 连接 $name [$id]")
            manager.disconnect {
                connectedId = null
                resetBatteryDisplay()
                resetVersionDisplay()
                startConnect()
            }
        } else {
            startConnect()
        }
    }

    /**
     * 华为/小米穿戴风格的设备选择：先放入当前已连接戒指，再按老 Android/iOS SDK
     * 的同类设备规则（无硬件过滤 + 软件 UUID/名称过滤）扫描，弹出戒指列表。
     * 点选一台即切换连接；这是"按扫描到的真实设备选择"的唯一入口，不再提供手动输入 MAC。
     */
    private fun openDevicePicker() {
        if (!hasPermissions()) {
            toast("请先申请权限")
            requestBluetoothPermissions(afterGranted = ::openDevicePicker)
            return
        }
        if (connecting) {
            appendLog("[设备选择] 连接进行中，忽略本次点击")
            return
        }
        DevicePickerDialog(
            this,
            onPick = { mac, name ->
                appendLog("[设备选择] 选中 $name [$mac]，准备连接")
                ensureDeviceInList(mac)
                connectScannedDevice(mac, name)
            },
            connectedMac = connectedId,
            connectedName = connectedId?.let { foundDevices[it] ?: systemDeviceName(it) }
        ).show()
    }

    /**
     * 「扫描/连接」统一入口。按用户要求：戒指根据本次蓝牙扫描真实发现的设备选择，
     * 不是永久固定连某一台。始终走扫描窗口列出设备供点选；扫不到时由
     * decideScanConnection() 的 0 台分支兜底直连上次设备，
     * 既满足"扫描选择"，又保留戒指不广播时的快速重连能力。
     */
    private fun doScan() {
        if (!hasPermissions()) {
            toast("请先申请权限")
            requestBluetoothPermissions(afterGranted = ::doScan)
            return
        }
        // 蓝牙关闭时先请求系统开启（与「Open 蓝牙」同一路径），同意后重新进入本方法。
        // 放在扫描定时器启动之前，避免系统对话框停留期间 12s 窗口空转。
        if (BluetoothAdapter.getDefaultAdapter()?.isEnabled != true) {
            appendLog("→ 扫描/连接前检测蓝牙未开启，请求开启…")
            ensureBluetoothEnabled(onReady = ::doScan)
            return
        }
        // Android 11- 即使已授权定位权限，关闭系统定位开关仍会导致BLE扫描失败。
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                appendLog("✗ 系统定位开关未打开：Android 10/11 的BLE扫描依赖定位开关")
                toast("请先打开系统定位开关")
                return
            }
        }
        // 直连/扫描进行中再点会与在途 BLE 会话冲突（SDK connect 占用 GATT，scan 会 BLE_BUSY），直接拦截。
        if (connecting || scanning) {
            appendLog("[扫描/连接] 已有连接/扫描在途，忽略本次点击")
            return
        }
        cancelScanTimers()
        sessionDirectConnectAttempted = false
        // 扫描优先：戒指按本次扫描真实发现的设备选择，不再固定优先直连历史 MAC。
        // 扫不到时 decideScanConnection() 的 0 台分支仍会兜底直连上次设备，快速重连能力不丢。
        appendLog("[扫描/连接] 扫描优先：列出本次发现的戒指供选择，不固定连历史设备")
        startScanWindow()
    }

    /** 真正启动 BLE 扫描窗口（12s）；发现首台设备后提前收尾，不再干等满时长。 */
    private fun startScanWindow() {
        scanning = true
        scanDecisionDone = false
        applyButtonState(btnScan, ButtonState.BUSY)
        cancelScanTimers()
        scanStopRunnable = Runnable {
            appendLog("[扫描] ${SCAN_DURATION_MS / 1000} 秒扫描窗口已结束")
            finishScan()
        }.also { mainHandler.postDelayed(it, SCAN_DURATION_MS) }
        manager.open { err ->
            if (err.isEmpty()) {
                bluetoothOpen = true
                manager.scan(SCAN_DURATION_MS) { }
            } else {
                scanning = false
                cancelScanTimers()
                resetStatusToIdle()
                toast("蓝牙未就绪：$err")
                refreshUi()
            }
        }
    }

    /**
     * 扫描窗口统一收尾：超时 / 发现设备提前结束 两条路径都走这里，
     * 用 scanDecisionDone 保证 decideScanConnection 只执行一次（否则会重复连接/重复弹窗）。
     */
    private fun finishScan() {
        if (scanDecisionDone) return
        scanDecisionDone = true
        scanning = false
        suppressAutoReconnectForScanSession = false
        cancelScanTimers()
        manager.stopScan()
        // SDK 没有为扫描超时单独发 idle 状态：先复位状态标签，再执行连接决策，
        // 否则 decideScanConnection 内的自动直连/自动连接所设置的状态会被这里覆盖回 idle。
        resetStatusToIdle()
        decideScanConnection()
        refreshUi()
    }

    /** 取消扫描超时与提前收尾两个定时器（手动停止/重新扫描/重建时调用）。 */
    private fun cancelScanTimers() {
        scanStopRunnable?.let { mainHandler.removeCallbacks(it) }
        scanStopRunnable = null
        earlyFinishRunnable?.let { mainHandler.removeCallbacks(it) }
        earlyFinishRunnable = null
    }

    private fun stopScan() {
        scanning = false
        scanDecisionDone = true
        cancelScanTimers()
        manager.stopScan()
        resetStatusToIdle()
        refreshUi()
    }

    /**
     * 扫描零结果指引（真机验证 2026-11-24：5 轮扫描均无戒指广播，但直连秒通）。
     * 区分「手机 BLE 异常」与「戒指未广播」，并给出上次设备直连入口，
     * 避免用户反复点扫描却不知道下一步该做什么。
     */
    private fun showScanNoResultHint() {
        appendLog("[扫描] ${SCAN_DURATION_MS / 1000} 秒内未发现任何戒指广播，且直连未成功；可用「08 诊断工具」无过滤扫描区分手机BLE异常与戒指未广播")
        val builder = AlertDialog.Builder(this)
            .setTitle(L10n.t("未发现戒指", "No ring found"))
            .setMessage(
                L10n.t(
                    "本次扫描未发现戒指广播。戒指固件常态不广播是正常现象，不代表设备故障。\n\n" +
                        "选一台戒指的方式：\n" +
                        "① 让戒指进入广播态（刚开机/按过键/从充电盒取出），稍后重扫一次；\n" +
                        "② 有上次连接的设备，可点下方「直连上次设备」快速重连。\n\n" +
                        "排查：用「08 诊断工具」无过滤扫描确认手机 BLE 正常（能发现 20+ 台设备）。",
                    "No ring advertising found in this scan. Rings normally do not advertise - this is expected, not a fault.\n\n" +
                        "Ways to pick a ring:\n" +
                        "1) Put the ring into advertising mode (just powered on / button press / out of case), then scan again;\n" +
                        "2) Tap 'Connect Last Device' below for a quick reconnect.\n\n" +
                        "Use the unfiltered diagnostic scan to verify phone BLE (20+ devices = healthy)."
                )
            )
        // 兜底：有历史连接目标时提供一键直连（绕过不稳定的广播）。
        val last = lastConnectTarget ?: rememberedMac
        if (last != null) {
            builder.setNegativeButton(L10n.t("直连上次设备", "Connect Last Device")) { _, _ ->
                manualDisconnect = false
                cancelAutoReconnect()
                doConnectMac(last)
            }
        }
        builder.setPositiveButton(L10n.t("知道了", "OK"), null)
            .show()
    }

    private fun doDisconnect() {
        // 主动断开：抑制自动重连，避免用户刚断开又被拉回。
        manualDisconnect = true
        suppressAutoReconnectForScanSession = false
        cancelAutoReconnect()
        applyButtonState(btnDisconnect, ButtonState.BUSY)
        manager.disconnect { err ->
            if (err.isEmpty()) {
                connectedId = null
                lastConnectTarget = null
                realtimeStreamOn = false
                greenStreamOn = false
                redInfraredStreamOn = false
                osaRealtimeOn = false
                tvDevice.text = "设备：已断开"
                resetBatteryDisplay()
                resetVersionDisplay()
            } else {
                appendLog("✗ 断开失败：$err")
                toast("断开失败：$err")
            }
            refreshUi()
        }
    }

    private fun doDispose() {
        applyButtonState(btnDispose, ButtonState.BUSY)
        manager.dispose(this)
        connectedId = null
        scanning = false
        connecting = false
        bluetoothOpen = false
        realtimeStreamOn = false
        greenStreamOn = false
        redInfraredStreamOn = false
        osaRealtimeOn = false
        activeCommand = null
        cleanupInFlight = false
        stopCommandInFlight = false
        lastConnectTarget = null
        pendingAction = null
        measurementToken++
        activeMeasurementLabel = null
        activeMeasurementStopType = null
        lastMeasurementLabel = null
        lastMeasurementStopType = null
        measureDialog.dismiss()
        cancelQuickCheckSession()
        foundDevices.clear()
        deviceButtons.clear()
        findViewById<LinearLayout>(R.id.sectionDevices).apply {
            removeAllViews()
            visibility = android.view.View.GONE
        }
        tvStatus.text = "状态：已释放"
        tvDevice.text = "设备：未连接"
        resetBatteryDisplay()
        resetVersionDisplay()
        cancelScanTimers()
        refreshUi()
    }

    // ---------------------------------------------------------------------
    // 多戒指工程调试档案：按 MAC 记录每台戒指的绑定/采集/上传进度
    // ---------------------------------------------------------------------

    private fun loadRingProfiles() {
        val raw = devicePrefs.getString("ring_profiles", null) ?: return
        try {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val mac = o.optString("mac", "")
                if (mac.isEmpty()) continue
                ringProfiles[mac] = RingProfile(
                    name = o.optString("name", ""),
                    bound = o.optBoolean("bound", false),
                    measured = o.optInt("measured", 0),
                    uploaded = o.optInt("uploaded", 0),
                    lastUploadResult = o.optString("lastUploadResult", "")
                )
            }
        } catch (_: Exception) { }
    }

    private fun saveRingProfiles() {
        try {
            val arr = org.json.JSONArray()
            ringProfiles.forEach { (mac, p) ->
                arr.put(org.json.JSONObject().apply {
                    put("mac", mac)
                    put("name", p.name)
                    put("bound", p.bound)
                    put("measured", p.measured)
                    put("uploaded", p.uploaded)
                    put("lastUploadResult", p.lastUploadResult)
                })
            }
            devicePrefs.edit().putString("ring_profiles", arr.toString()).apply()
        } catch (_: Exception) { }
    }

    private fun profileOf(mac: String): RingProfile =
        ringProfiles.getOrPut(mac) { RingProfile(name = foundDevices[mac] ?: "") }

    /** 档案文本：显示在设备按钮上，渠道开发一眼看出每台戒指测到哪一步。 */
    private fun profileSummary(mac: String): String {
        val p = profileOf(mac)
        val marks = mutableListOf<String>()
        if (p.bound) marks += "已绑定"
        if (p.measured > 0) marks += "测${p.measured}次"
        if (p.uploaded > 0) marks += "传${p.uploaded}次"
        return if (marks.isEmpty()) "" else marks.joinToString(" · ")
    }

    private fun addDeviceButton(id: String, name: String, rssi: Int) {
        val container = findViewById<LinearLayout>(R.id.sectionDevices)
        android.util.Log.d(DIAG_TAG, "ADD_BUTTON $name [$id] 当前设备数=${foundDevices.size} 容器子View=${container.childCount}")
        // 只在第一次发现设备时插入标题；空列表阶段容器隐藏，避免出现空白玻璃卡片。
        if (foundDevices.size == 1) {
            container.visibility = android.view.View.VISIBLE
            addSectionTitle(container, "发现的设备（点击连接）")
        }
        // 设备按钮在垂直容器里，必须用 MATCH_PARENT 宽度；
        // 不能复用 makeButton 的 width=0+weight（那是给水平两列网格用的，会导致按钮宽度为 0 不可见）
        val btn = Button(this).apply {
            text = buildDeviceButtonText(id, name, rssi)
            textSize = 12f
            isAllCaps = false
            minHeight = dp(40)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(4, 4, 4, 4) }
        }
        applyButtonState(btn, ButtonState.IDLE)
        btn.setOnClickListener {
            // 手动点击：若已连接其他设备，先断开旧的再连接目标（设备切换）。
            connectScannedDevice(id, name)
        }
        deviceButtons[id] = btn
        container.addView(btn)
    }

    /**
     * 确保当前连接的戒指出现在设备列表里。兜底直连/自动重连不走扫描，
     * foundDevices 里没有该 MAC，连上后列表会是空的、无法切换。这里补登记，
     * 让"扫描选择"和"直连兜底"两条路径都能得到可用的多戒指切换列表。
     */
    private fun ensureDeviceInList(mac: String) {
        if (mac in deviceButtons) return
        val name = foundDevices[mac] ?: profileOf(mac).name.ifEmpty { systemDeviceName(mac) ?: mac }
        foundDevices[mac] = name
        addDeviceButton(mac, name, 0)
        refreshDeviceButtons()
    }

    /** 设备按钮文字 = 名称/MAC/RSSI + 该戒指的档案摘要（已绑定/测量次数/上传次数）。rssi=0 表示无信号数据不显示。 */
    private fun buildDeviceButtonText(id: String, name: String, rssi: Int): String {
        val suffix = profileSummary(id)
        val rssiPart = if (rssi == 0) "" else "  ${rssi}dBm"
        return "连接 $name  [$id]$rssiPart" + if (suffix.isEmpty()) "" else "\n$suffix"
    }

    /** 档案变化后刷新对应设备的按钮文字（保留原有 RSSI 行，不重建列表避免闪烁）。 */
    private fun refreshDeviceButtonText(mac: String) {
        val name = foundDevices[mac] ?: profileOf(mac).name ?: mac
        deviceButtons[mac]?.text = buildDeviceButtonText(mac, name, 0)
    }

    // ---------------------------------------------------------------------
    // 按钮辅助
    // ---------------------------------------------------------------------

    /** 按钮收集器：在 lambda 里声明按钮，最后按每行 2 个排布到容器 */
    private inner class ButtonCollector {
        val buttons = mutableListOf<CommandButton>()

        /** 普通按钮（无命令参数）。会话控制按钮不登记到 commandButtons（由 refreshUi 单独着色）；
         *  停止按钮是例外，需要参与命令按钮的统一着色（DANGER/DISABLED），单独登记。 */
        fun button(text: String, helpKey: String = text, onClick: () -> Unit): Button {
            val btn = makeButton(text).apply {
                setOnClickListener {
                    showSdkInfo(text)
                    // 普通按钮（弹窗/设置/连接动作）不走 runCommand 的回包回调：
                    // 先给出明确的已执行状态，后续异步结果可再次覆盖，避免上一次测量状态残留。
                    markDockResolved()
                    setDockDetail(
                        L10n.t("已执行：$text（详情见弹窗/日志）", "Executed: $text (see dialog/log)")
                    )
                    onClick()
                }
            }
            val entry = CommandButton(text, btn, helpKey = helpKey)
            buttons.add(entry)
            allButtons.add(entry)
            if (text == stopMeasurementButtonLabel) commandButtons.add(entry)
            return btn
        }

        /** 命令按钮：点击时用 lambda 生成命令字节并发送 */
        fun cmdButton(
            text: String,
            danger: Boolean = false,
            streamKey: String? = null,
            onDone: ((List<RingPacket>?, String?) -> Unit)? = null,
            /** 命令完成后是否弹窗展示结果；默认只写日志，设备信息类按钮设为 true。 */
            showResult: Boolean = false,
            bytes: () -> List<Int>
        ): Button = command(text, danger, streamKey) { btn ->
            val cmd = bytes()
            runCommand(btn, text, cmd, onDone = { packets, failure ->
                onDone?.invoke(packets, failure)
                // 设备信息弹窗与首页摘要共用同一固件版本来源（getFirmwareVersion + DIS 兜底）
                // 版本类命令被设备拒绝时，弹窗必须给出中文原因以外的可用版本，不能只留 errorCode=254。
                if (showResult) commandResultDialog.show(
                    text, cmd, packets, failure, versionInfo.firmware,
                    if (text.contains("版本")) versionHintText() else null
                )
            })
        }

        /** 需要连接后才能点、并可能额外处理回包的命令按钮 */
        fun command(
            text: String,
            danger: Boolean = false,
            streamKey: String? = null,
            action: (Button) -> Unit
        ): Button {
            val btn = makeButton(text)
            val entry = CommandButton(text, btn, danger, streamKey, helpKey = text)
            // 关键：登记到成员 commandButtons，refreshCommandButtons() 才能按会话/占用状态
            // 恢复按钮颜色。此前只加入局部 collector.buttons（仅用于排版），导致成员列表
            // 始终为空，测量按钮被 startMeasure 设为 BUSY 后永远无法恢复，卡在橙色。
            buttons.add(entry)
            allButtons.add(entry)
            commandButtons.add(entry)
            btn.setOnClickListener {
                showSdkInfo(text)
                showDockActionStart(text)
                if (connectedId == null) {
                    toast(L10n.t("请先连接戒指", "Connect a ring first"))
                    markDockResolved(text)
                    setDockDetail(
                        L10n.t("未执行：$text（请先连接戒指）", "Not executed: $text (connect a ring first)")
                    )
                } else {
                    action(btn)
                }
            }
            return btn
        }

        /**
         * 测量按钮：点击后弹窗显示进度条，读到结果后显示数值。
         * 日志路径与普通命令完全一致（manager.request 内部照常输出）。
         */
        fun measureButton(text: String, bytes: () -> List<Int>): Button =
            command(text) { btn -> startMeasure(btn, text, bytes) }
    }

    /**
     * 开始新测量前清掉上一次的展示残留：
     * - 图表缓冲区清空，回到实时/OSA 模块时不再看到上次测量的旧曲线；
     * - 数据面板详情改为“等待结果”，避免上次测量数值一直挂着；
     */
    private fun clearPreviousMeasurementDisplay() {
        chartView.clear()
        setDockDetail(L10n.t("新测量已开始，等待结果…", "New measurement started, waiting for result..."))
        appendLog("[数据面板] 已清除上次测量数据与旧图表")
    }

    /**
     * 发起一次测量：弹窗显示进度条 → 进度包推进 → 最终结果展示数值。
     *
     * 测量请求完成即代表设备已返回最终回包（进度包不会提前结束 request），
     * 此时固件测量已自然结束，**不再自动补发 stopMeasurement**：
     * 真机固件对测量结束后的 0x70 停止命令常不回 ACK，request 等满超时
     * 会触发 SDK 的 COMMAND_TIMEOUT 并物理断开 GATT，导致「每次测完就断连」。
     * 需要中止仍在进行的测量时，用「停止当前测量」或测量中关闭弹窗
     * （两条中止路径都会先断开重连再补发停止命令，不影响连接恢复）。
     */
    private fun startMeasure(button: Button, label: String, makeBytes: () -> List<Int>) {
        if (!beginBusy(label)) return
        clearPreviousMeasurementDisplay()
        val stopType = stopTypeForMeasure(label)
        val token = ++measurementToken
        // 捕获发起测量时的戒指：回调到达时用户可能已切换，档案要记到发起那台。
        val measuredMac = connectedId
        activeMeasurementLabel = label
        activeMeasurementStopType = stopType
        lastMeasurementLabel = label
        lastMeasurementStopType = stopType
        applyButtonState(button, ButtonState.BUSY)
        measureDialog.showMeasuring(label)
        manager.request(
            label = label,
            bytes = makeBytes(),
            done = { packets, failure ->
                // 手动关闭弹窗会断开会话，旧请求的迟到回调不能覆盖新任务状态。
                if (token != measurementToken || activeMeasurementLabel != label) return@request
                measureDialog.showResult(label, packets, failure)
                showDataDetail(label, packets, failure)
                activeMeasurementLabel = null
                activeMeasurementStopType = null
                // 采集成功记入当前戒指档案（结果归属发起测量时连接的设备）
                if (failure.isNullOrEmpty() && measuredMac != null) {
                    profileOf(measuredMac!!).measured += 1
                    saveRingProfiles()
                    runOnUiThread { refreshDeviceButtonText(measuredMac!!) }
                }
                finishBusy(button, label, failure)
                // 测量已随最终回包自然结束：保持连接，不自动补发 stopMeasurement。
                appendLog(
                    "[测量清理] $label 测量已随结果返回结束，保持连接" +
                        (if (stopType != null) "（如需中止可用「停止当前测量」）" else "（无专用 stopMeasurement 类型）")
                )
            },
            // 进度包由 manager.onProgress 统一驱动弹窗；这里保留非空回调以开启进度包转发。
            onProgress = { }
        )
    }

    // ---------------------------------------------------------------------
    // 快检 60 秒连续测量：AA D6 00 每次返回一组 bpm/spo2/motion，
    // Demo 在 60 秒内连续请求并逐行回显；弹窗关闭按钮可随时终止会话。
    // ---------------------------------------------------------------------

    private fun startQuickCheckSession(button: Button) {
        val label = "快检 quickCheck"
        if (!beginBusy(label)) return
        clearPreviousMeasurementDisplay()
        val token = ++measurementToken
        quickCheckMeasuredMac = connectedId
        quickCheckRunning = true
        quickCheckCount = 0
        quickCheckStartMs = android.os.SystemClock.elapsedRealtime()
        activeMeasurementLabel = label
        activeMeasurementStopType = 6 // stopMeasurement type=6：快检
        lastMeasurementLabel = label
        lastMeasurementStopType = 6
        applyButtonState(button, ButtonState.BUSY)
        quickCheckDialog.show()
        setDockDetail(L10n.t("快检连续测量已启动，正在收集第 1 组数据…", "Quick check started, collecting sample 1..."))
        appendLog("[快检] 启动 60 秒连续测量（AA D6 00）")
        refreshUi()
        scheduleQuickCheckRequest(label, button, token)
        scheduleQuickCheckTick(token)
    }

    private fun scheduleQuickCheckRequest(label: String, button: Button, token: Int) {
        if (!quickCheckRunning || token != measurementToken) return
        quickCheckNextRunnable?.let { mainHandler.removeCallbacks(it) }
        quickCheckNextRunnable = Runnable { requestQuickCheckOnce(label, button, token) }
            .also { mainHandler.post(it) }
    }

    private fun requestQuickCheckOnce(label: String, button: Button, token: Int) {
        if (!quickCheckRunning || token != measurementToken) return
        if (connectedId == null) {
            setDockDetail(L10n.t("快检已停止：设备未连接", "Quick check stopped: device not connected"))
            finishQuickCheckSession(button, label, token)
            return
        }
        manager.request(
            label = label,
            bytes = sdk.quickCheck(),
            done = { packets, failure ->
                if (token != measurementToken || !quickCheckRunning) return@request
                quickCheckCount++
                val row = formatQuickCheckRow(packets, failure)
                quickCheckDialog.addRow(row)
                appendLog("[快检] 第 $quickCheckCount 组：$row")
                setDockDetail(
                    L10n.t("快检连续测量 · 第 $quickCheckCount 条\n", "Quick check · sample $quickCheckCount\n") + row
                )
                val rejected = packets?.any { p ->
                    p.kind == "rejected" || p.values["errorCode"]?.toLong() == 254L
                } == true
                if (rejected) {
                    setDockDetail(L10n.t("快检被设备拒绝（254），已停止连续测量", "Quick check rejected by device (254); session stopped"))
                    finishQuickCheckSession(button, label, token)
                    return@request
                }
                val elapsed = android.os.SystemClock.elapsedRealtime() - quickCheckStartMs
                if (quickCheckRunning && elapsed < QUICK_CHECK_DURATION_MS) {
                    quickCheckNextRunnable = Runnable { requestQuickCheckOnce(label, button, token) }
                        .also { mainHandler.postDelayed(it, QUICK_CHECK_NEXT_DELAY_MS) }
                } else {
                    finishQuickCheckSession(button, label, token)
                }
            },
            onProgress = { }
        )
    }

    /** 每秒刷新一次剩余时间；不改变已收集的数据行。 */
    private fun scheduleQuickCheckTick(token: Int) {
        quickCheckTickRunnable?.let { mainHandler.removeCallbacks(it) }
        val tick = object : Runnable {
            override fun run() {
                if (!quickCheckRunning || token != measurementToken) return
                val elapsed = android.os.SystemClock.elapsedRealtime() - quickCheckStartMs
                val remain = ((QUICK_CHECK_DURATION_MS - elapsed) / 1000).toInt()
                quickCheckDialog.updateStatus(remain, quickCheckCount)
                if (remain > 0) mainHandler.postDelayed(this, 1000L)
            }
        }
        quickCheckTickRunnable = tick
        mainHandler.post(tick)
    }

    private fun formatQuickCheckRow(packets: List<RingPacket>?, failure: String?): String {
        val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        if (!failure.isNullOrEmpty()) return "$time  失败：$failure"
        val p = packets?.firstOrNull { it.kind == "quickCheck" && it.status == "measurement" }
            ?: packets?.lastOrNull()
            ?: return "$time  无回包"
        if (p.kind == "rejected" || p.status == "failure") {
            val reason = p.errorName.ifBlank { p.values["errorCode"]?.toString() ?: "未知错误" }
            return "$time  设备拒绝/失败：$reason"
        }
        if (p.values["measurementStatus"]?.toInt() == 249 || p.status == "measuring") {
            return "$time  测量中（249），未取得读数"
        }
        val bpm = p.values["bpm"]?.toLong()?.toString() ?: "--"
        val spo2 = p.values["spo2"]?.toLong()?.toString() ?: "--"
        val motion = p.values["motion"]?.toLong()?.toString() ?: "--"
        return "$time  心率 $bpm bpm · 血氧 $spo2 % · 运动 $motion"
    }

    private fun finishQuickCheckSession(button: Button, label: String, token: Int) {
        if (token != measurementToken) return
        quickCheckRunning = false
        quickCheckNextRunnable?.let { mainHandler.removeCallbacks(it) }
        quickCheckTickRunnable?.let { mainHandler.removeCallbacks(it) }
        quickCheckNextRunnable = null
        quickCheckTickRunnable = null
        activeMeasurementLabel = null
        activeMeasurementStopType = null
        quickCheckDialog.markFinished()
        finishBusy(button, label, null)
        setDockDetail(
            L10n.t("快检 60 秒完成：共 $quickCheckCount 条结果（完整列表见弹窗）",
                "Quick check finished in 60s: $quickCheckCount samples (see dialog)")
        )
        appendLog("[快检] 60 秒会话完成，共 $quickCheckCount 条")
        val mac = quickCheckMeasuredMac
        if (quickCheckCount > 0 && mac != null) {
            profileOf(mac).measured += 1
            saveRingProfiles()
            runOnUiThread { refreshDeviceButtonText(mac) }
        }
        quickCheckMeasuredMac = null
        refreshUi()
    }

    /** 快检弹窗关闭：running 时断开重连中止在途请求；已结束后只释放结果页占用。 */
    private fun stopQuickCheckSession(abort: Boolean) {
        val label = lastMeasurementLabel ?: "快检 quickCheck"
        quickCheckRunning = false
        measurementToken++
        quickCheckNextRunnable?.let { mainHandler.removeCallbacks(it) }
        quickCheckTickRunnable?.let { mainHandler.removeCallbacks(it) }
        quickCheckNextRunnable = null
        quickCheckTickRunnable = null
        if (abort) {
            abortActiveMeasurement()
        } else {
            activeMeasurementLabel = null
            activeMeasurementStopType = null
            if (activeCommand == label) activeCommand = null
            refreshUi()
        }
        quickCheckDialog.markStopped()
        setDockDetail(L10n.t("快检已关闭：共 $quickCheckCount 条", "Quick check closed: $quickCheckCount samples"))
        appendLog("[快检] 用户关闭弹窗，连续测量已停止")
    }

    private fun finishQuickCheckResultClose() {
        val label = lastMeasurementLabel
        if (label != null && activeCommand == label) activeCommand = null
        activeMeasurementLabel = null
        activeMeasurementStopType = null
        lastMeasurementLabel = null
        lastMeasurementStopType = null
        quickCheckMeasuredMac = null
        refreshUi()
    }

    /** 设备切换/释放时静默取消快检会话，不走断连重连。 */
    private fun cancelQuickCheckSession() {
        quickCheckRunning = false
        measurementToken++
        quickCheckNextRunnable?.let { mainHandler.removeCallbacks(it) }
        quickCheckTickRunnable?.let { mainHandler.removeCallbacks(it) }
        quickCheckNextRunnable = null
        quickCheckTickRunnable = null
        quickCheckDialog.dismiss()
        quickCheckMeasuredMac = null
    }

    /**
     * 测量中手动关闭弹窗：stopMeasurement 是排队命令，无法打断在途请求，
     * 因此先断开连接立即取消当前会话，再重连并补发可支持的停止测量命令。
     */
    private fun abortActiveMeasurement() {
        val label = activeMeasurementLabel ?: return
        val deviceId = connectedId ?: run {
            measurementToken++
            activeMeasurementLabel = null
            activeMeasurementStopType = null
            if (activeCommand == label) activeCommand = null
            markDockResolved(label)
            setDockDetail(L10n.t("$label：已中止（设备未连接）", "$label: aborted (device not connected)"))
            refreshUi()
            return
        }
        val stopType = activeMeasurementStopType
        val deviceName = foundDevices[deviceId] ?: deviceId

        measurementToken++
        activeMeasurementLabel = null
        activeMeasurementStopType = null
        // 无条件释放测量占用：中止即代表该测量已作废，不能因为 activeCommand 的
        // 文本与 label 不一致（例如被清理命令短暂覆盖）而残留 BUSY 卡死按钮。
        activeCommand = null
        connectedId = null
        // 锁定设备按钮和命令按钮，防止中止/重连期间用户发起第二次连接或测量。
        connecting = true
        cleanupInFlight = true
        lastConnectTarget = deviceId
        tvDevice.text = "设备：中止测量中…"
        tvStatus.text = "状态：中止测量，重连中"
        refreshUi()
        markDockResolved(label)
        setDockDetail(L10n.t("$label：已中止，正在重连并重放停止命令…", "$label: aborted, reconnecting to send stop command..."))
        appendLog("[测量中止] 关闭弹窗，立即断开并重新连接：$label")

        manager.disconnect { err ->
            if (err.isNotEmpty()) appendLog("[测量中止] 断开返回：$err，继续尝试重连")
            manager.connect(deviceId) { connErr ->
                connecting = false
                cleanupInFlight = false
                // 重连结束即视为中止收尾，再次兜底释放占用，确保任意按钮立即可点。
                if (activeCommand == label) activeCommand = null
                if (connErr.isEmpty()) {
                    connectedId = deviceId
                    lastConnectTarget = deviceId
                    tvDevice.text = "设备：$deviceName ($deviceId)"
                    tvStatus.text = "状态：已连接"
                    readBatteryAfterConnect()
                    readVersionInfoAfterConnect()
                    if (stopType != null) {
                        sendStopMeasurement(label, stopType)
                    } else {
                        appendLog("[测量中止] $label 无专用停止类型，已通过重连终止会话")
                    }
                } else {
                    connectedId = null
                    tvDevice.text = "设备：已断开"
                    tvStatus.text = "状态：重连失败"
                    toast("中止测量后重连失败：$connErr")
                }
                deviceButtons[deviceId]?.let { btn ->
                    applyButtonState(btn, if (connErr.isEmpty()) ButtonState.SUCCESS else ButtonState.DANGER)
                }
                refreshUi()
                // 终极兜底：重连成功后若没有新命令占用，显式把被中止的测量按钮恢复为可操作，
                // 避免任何异步回调残留导致该按钮永久停在 BUSY（橙色）、无法再次测量。
                if (connErr.isEmpty() && activeCommand == null) {
                    commandButtons.firstOrNull { it.label == label }?.button?.let { btn ->
                        applyButtonState(btn, ButtonState.IDLE)
                    }
                }
            }
        }
    }

    /** stopMeasurement 的 type 约定：1 心率、2 血氧、3 呼吸率、4 RRI/HRV、6 快检。 */
    private fun stopTypeForMeasure(label: String): Int? = when {
        label.startsWith("心率") -> 1
        label.startsWith("血氧") -> 2
        label.startsWith("呼吸率") -> 3
        label.startsWith("HRV") -> 4
        label.startsWith("快检") -> 6
        else -> null // 加速度、触摸、体温：SDK 未提供对应 stopMeasurement 类型
    }

    private fun stopTypeName(type: Int): String = when (type) {
        1 -> "心率"
        2 -> "血氧"
        3 -> "呼吸率"
        4 -> "RRI/HRV"
        6 -> "快检"
        else -> "type=$type"
    }

    /**
     * 发送普通排队的中止命令。停止命令只占用 stopCommandInFlight，
     * 不再把所有命令按钮锁住；SDK 请求队列本身会保证写入串行。
     */
    private fun sendStopMeasurement(label: String, type: Int) {
        if (connectedId == null) {
            appendLog("[测量清理] $label 停止命令未发送：设备未连接")
            return
        }
        stopCommandInFlight = true
        refreshCommandButtons()
        manager.request(
            label = "停止测量-${stopTypeName(type)}",
            bytes = sdk.stopMeasurement(type),
            done = { _, failure ->
                stopCommandInFlight = false
                // 兜底：中止路径下 startMeasure 的迟到回调会被 token 拦截而直接 return，
                // 不会走 finishBusy。若 activeCommand 仍停留在被中止的测量标签上，
                // 必须在这里释放，否则该测量按钮会永久 BUSY、无法再次点击。
                activeCommand = null
                val result = if (failure.isNullOrEmpty()) "成功" else "失败/$failure"
                appendLog("[测量清理] $label 已发送 stopMeasurement($type)：$result")
                refreshUi()
            }
        )
    }

    /** 关闭结果页：清掉测量占用，保证任意按钮可以立即再次点击。 */
    private fun finishMeasurementResultClose() {
        val label = lastMeasurementLabel
        if (label != null && activeCommand == label) activeCommand = null
        activeMeasurementLabel = null
        activeMeasurementStopType = null
        lastMeasurementLabel = null
        lastMeasurementStopType = null
        cleanupInFlight = false
        appendLog("[测量清理] ${label ?: "结果页"} 已关闭，命令按钮已释放")
        refreshUi()
    }

    /** 主动停止：测量中立即中止并弹窗关闭；结果页打开时直接关闭并释放按钮。 */
    private fun stopCurrentMeasurement() {
        when {
            quickCheckDialog.isShowing -> {
                appendLog("[停止测量] 快检弹窗关闭")
                if (quickCheckDialog.isRunning) {
                    quickCheckDialog.dismiss()
                    stopQuickCheckSession(abort = true)
                } else {
                    quickCheckDialog.dismiss()
                    finishQuickCheckResultClose()
                }
            }
            activeMeasurementLabel != null -> {
                appendLog("[停止测量] 主动中止：${activeMeasurementLabel}")
                measureDialog.dismiss()
                abortActiveMeasurement()
            }
            measureDialog.isShowing -> {
                appendLog("[停止测量] 结果页关闭并释放按钮")
                measureDialog.dismiss()
                finishMeasurementResultClose()
            }
            else -> toast("当前没有正在进行的测量")
        }
    }

    /** 执行普通命令，并按结果恢复按钮状态。 */
    private fun runCommand(
        button: Button,
        label: String,
        bytes: List<Int>,
        onDone: ((List<RingPacket>?, String?) -> Unit)? = null
    ) {
        if (!beginBusy(label)) return
        applyButtonState(button, ButtonState.BUSY)
        manager.request(label, bytes, done = { packets, failure ->
            onDone?.invoke(packets, failure)
            showDataDetail(label, packets, failure, if (label.contains("版本")) versionHintText() else null)
            finishBusy(button, label, failure)
        })
    }

    /** 执行不经过 request 的异步动作（例如绿光流）。 */
    private fun runAsyncAction(button: Button, label: String, action: ((Boolean) -> Unit) -> Unit) {
        if (!beginBusy(label)) return
        applyButtonState(button, ButtonState.BUSY)
        action { success ->
            if (success) {
                finishBusy(button, label, null)
            } else {
                finishBusy(button, label, "ACTION_FAILED")
            }
        }
    }

    private fun beginBusy(label: String): Boolean {
        if (cleanupInFlight) {
            toast("测量清理命令执行中，请稍候")
            return false
        }
        if (activeCommand != null) {
            toast("已有命令执行中：${activeCommand}")
            return false
        }
        activeCommand = label
        refreshCommandButtons()
        return true
    }

    private fun finishBusy(button: Button, label: String, failure: String?) {
        // 异步动作没有专用结果文本时，在这里兜底收口；showDataDetail 等已回写的动作不会二次覆盖。
        showDockActionDone(
            label,
            failure == null,
            failure?.let { L10n.t("错误：", "Error: ") + it }
        )
        if (activeCommand == label) activeCommand = null
        refreshUi()
        if (failure != null) {
            // 失败短暂标红，随后恢复正常配色；危险操作本身保持红色。
            applyButtonState(button, ButtonState.DANGER)
            mainHandler.postDelayed({ refreshUi() }, 1200L)
        }
    }

    /** 创建一个分组容器，加入标题和按行排布的按钮 */
    private fun section(containerId: Int, title: String, body: ButtonCollector.() -> Unit) {
        section(containerId, title, {}, body)
    }

    /** 支持在标题与按钮之间插入自定义控件（例如睡眠模块的云端配置行）。 */
    private fun section(
        containerId: Int,
        title: String,
        headerExtras: (LinearLayout) -> Unit,
        body: ButtonCollector.() -> Unit
    ) {
        val container = findViewById<LinearLayout>(containerId)
        addSectionTitle(container, title)
        headerExtras(container)
        val collector = ButtonCollector().apply(body)
        var row: LinearLayout? = null
        collector.buttons.forEachIndexed { index, entry ->
            if (index % 2 == 0) {
                row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                container.addView(row)
            }
            row?.addView(wrapButtonWithHelp(entry))
        }
    }

    /**
     * 每个操作按钮右侧附加一个「?」图标：点击弹出帮助文档。
     * 图标与按钮同处一个等权重的水平容器，保证原有每行 2 个按钮的排布不变。
     */
    private fun wrapButtonWithHelp(entry: CommandButton): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(4, 4, 4, 4)
            }
            entry.button.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(entry.button)
            addView(TextView(this@MainActivity).apply {
                text = "?"
                contentDescription = "查看${entry.label}说明"
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { setMargins(4, 0, 0, 0) }
                gravity = Gravity.CENTER
                textSize = 11f
                setTextColor(ContextCompat.getColor(context, R.color.ios_tint))
                setTypeface(null, Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_help_icon)
                isClickable = true
                isFocusable = true
                setOnClickListener { showHelp(entry.helpKey) }
            })
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /** 打开按钮对应的开发帮助；文档由独立脚本从 SDK 源码同步，App 不硬编码说明。 */
    private fun showHelp(buttonLabel: String) {
        val key = L10n.key(buttonLabel)
        val entry = helpRepo.find(key)
        if (entry == null) appendLog("[帮助文档] 未找到「$key」的说明，请运行 scripts/sync-help-docs.cjs")
        helpDialog.show(entry, buttonLabel, helpRepo.sdkVersion)
    }

    /**
     * 工程风格 section 标题：把开头的两位编号染成 tint 色并加粗，
     * 便于按编号快速定位（与首页模块卡片、帮助目录编号一致）。
     */
    private fun styledSectionTitle(title: String): CharSequence {
        val text = L10n.label(title)
        val prefixLen = text.indexOf(' ') // "04 设备信息与版本" 的编号部分
        if (prefixLen <= 0 || prefixLen > 3) return text
        return android.text.SpannableString(text).apply {
            setSpan(android.text.style.ForegroundColorSpan(
                ContextCompat.getColor(this@MainActivity, R.color.ios_tint)), 0, prefixLen,
                android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(android.text.style.StyleSpan(Typeface.BOLD), 0, prefixLen,
                android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun addSectionTitle(container: LinearLayout, title: String) {
        container.addView(TextView(this).apply {
            text = styledSectionTitle(title)
            sectionTitleViews[title] = this
            textSize = 13f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 14, 0, 8)
        })
    }

    private fun makeButton(text: String): Button = Button(this).apply {
        this.text = L10n.label(text)
        textSize = 12f
        isAllCaps = false
        minHeight = dp(40)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(4, 4, 4, 4)
        }
    }

    // ---------------------------------------------------------------------
    // 按钮着色 / 状态
    // ---------------------------------------------------------------------

    // WARN：系统蓝牙关闭、等待用户开启（橙色警示，仍可点击；区别于危险的红色 DANGER）
    private enum class ButtonState { IDLE, BUSY, SUCCESS, DISABLED, DANGER, STREAMING, WARN }

    private data class CommandButton(
        val label: String,
        val button: Button,
        val danger: Boolean = false,
        val streamKey: String? = null,
        /** 帮助文档查找键，默认与按钮文字一致。 */
        val helpKey: String = label
    )

    private fun applyButtonState(button: Button, state: ButtonState) {
        val bgRes: Int
        val fgRes: Int
        when (state) {
            ButtonState.IDLE -> { bgRes = R.color.state_idle_bg; fgRes = R.color.state_idle_fg }
            ButtonState.BUSY -> { bgRes = R.color.state_busy_bg; fgRes = R.color.state_busy_fg }
            ButtonState.SUCCESS -> { bgRes = R.color.state_success_bg; fgRes = R.color.state_success_fg }
            ButtonState.DISABLED -> { bgRes = R.color.state_disabled_bg; fgRes = R.color.state_disabled_fg }
            ButtonState.DANGER -> { bgRes = R.color.state_danger_bg; fgRes = R.color.state_danger_fg }
            ButtonState.STREAMING -> { bgRes = R.color.state_streaming_bg; fgRes = R.color.state_streaming_fg }
            ButtonState.WARN -> { bgRes = R.color.state_busy_bg; fgRes = R.color.state_busy_fg }
        }
        button.isEnabled = state != ButtonState.BUSY && state != ButtonState.DISABLED
        // iOS tinted 按钮：淡彩背景 + 语义前景 + 连续圆角，多个按钮同屏也不刺眼。
        IosButtonStyle.apply(
            button,
            ContextCompat.getColor(this, bgRes),
            ContextCompat.getColor(this, fgRes),
            radiusDp = 16f
        )
    }

    private fun buildLegend() {
        val builder = SpannableStringBuilder()
        fun addDot(colorRes: Int, text: String) {
            val start = builder.length
            builder.append("● $text  ")
            builder.setSpan(
                ForegroundColorSpan(ContextCompat.getColor(this, colorRes)),
                start, start + 1, SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        builder.append(L10n.t("按钮状态：", "States: "))
        addDot(R.color.state_idle, L10n.t("可操作", "Ready"))
        addDot(R.color.state_busy, L10n.t("进行中", "Busy"))
        addDot(R.color.state_success, L10n.t("已连接/成功", "Connected/OK"))
        // 窄屏上 6 项一字排开会把末项「数据流中」拆断，改为两行各组三项。
        builder.append("\n  ")
        addDot(R.color.state_disabled, L10n.t("不可用", "Disabled"))
        addDot(R.color.state_danger, L10n.t("危险操作", "Danger"))
        addDot(R.color.state_streaming, L10n.t("数据流中", "Streaming"))
        tvLegend.text = builder
    }

    /** SDK 状态变化时同步刷新按钮颜色。 */
    private fun handleSdkState(state: String) {
        when {
            state == "scanning" -> scanning = true
            state == "idle" -> scanning = false
            state == "connecting" || state == "CONNECTING" ||
                state.startsWith("RETRY") || state == "DISCOVERING_SERVICES" ||
                state == "SUBSCRIBING" -> connecting = true

            state == "ready" || state == "READY" -> {
                connecting = false
                cancelAutoReconnect()
                manualDisconnect = false
                // SDK可能在传输层自愈重试后直接恢复到ready，不再走connect(done)；
                // 此时用最近一次连接目标恢复UI，避免命令按钮永久置灰。
                if (connectedId == null && lastConnectTarget != null) {
                    connectedId = lastConnectTarget
                    tvDevice.text = "设备：${foundDevices[connectedId] ?: connectedId} ($connectedId)"
                    ensureDeviceInList(connectedId!!)
                    readBatteryAfterConnect()
                    readVersionInfoAfterConnect()
                }
            }
            state == "disconnected" -> {
                connecting = false
                val wasConnected = connectedId != null
                connectedId = null
                // GATT断开后数据流必然停止，不能保留紫色「流已开启」假象。
                realtimeStreamOn = false
                greenStreamOn = false
                redInfraredStreamOn = false
                osaRealtimeOn = false
                tvDevice.text = "设备：已断开"
                resetBatteryDisplay()
                resetVersionDisplay()
                deviceButtons.values.forEach { applyButtonState(it, ButtonState.IDLE) }
                // 非主动断连（对端断开/信号丢失/GATT异常）自动重连最近目标，
                // 恢复连接稳定性；命令超时/脏包已在 SDK 0.2.9 软复位、不再走到这里。
                // 扫描/连接会话内的直连失败由该会话自己回退扫描处理，抑制自动重连避免抢占/死循环。
                if (suppressAutoReconnectForScanSession) {
                    appendLog("[自动重连] 扫描/连接会话内断开，交给会话回退逻辑处理，不触发自动重连")
                } else if (wasConnected && !manualDisconnect) {
                    scheduleAutoReconnect()
                }
            }

            state.startsWith("FAILED:") -> connecting = false
        }
        refreshUi()
    }

    /** 扫描结束、蓝牙未就绪等没有 SDK 状态回调的场景，按当前会话状态回退顶部文案。 */
    private fun idleStatusText(): String = when {
        connectedId != null -> "状态：已连接"
        bluetoothOpen -> "状态：蓝牙已开启"
        else -> "状态：未初始化"
    }

    /**
     * 扫描收尾后把状态标签复位为闲置态。必须走这里而不是直接给 tvStatus 赋值：
     * SDK 扫描结束不发 idle 回调，onState("scanning") 写入的 lastStatusLabel 会残留，
     * 之后任何 renderStatusText() 又把"扫描中"写回来（表现为按钮已灰但状态卡在扫描中）。
     */
    private fun resetStatusToIdle() {
        lastStatusLabel = when {
            connectedId != null -> "已连接"
            bluetoothOpen -> "蓝牙已开启"
            else -> "未初始化"
        }
        renderStatusText()
    }

    /**
     * 首页串码行：与 MAC 同页展示。
     * 串码来自 BLE 广播名后缀（如 MATEYOU_3B410007 → 3B410007），不是 AA 64 00 应答的
     * 15 字节番号字段（后者字符集未定义，仅作协议原始载荷记录在日志中）。
     * 广播名优先取扫描阶段写入 foundDevices 的名字；直连/自动重连不走扫描，
     * 兜底从系统 BluetoothDevice.name 读缓存名（真机日志可见 MATEYOU_3B410007）。
     */
    private fun deviceSerialFromName(name: String?): String {
        if (name.isNullOrBlank()) return ""
        val idx = name.lastIndexOf('_')
        if (idx < 0 || idx == name.length - 1) return ""
        val tail = name.substring(idx + 1)
        // 真机广播名格式为 MATEYOU_<8位HEX串码>；只接受 6 位以上 HEX，避免把 MAC 或裸名称误当串码。
        return if (tail.matches(Regex("[0-9A-Fa-f]{6,}"))) tail else ""
    }

    /** 系统侧设备名兜底：直连/自动重连不经扫描时，foundDevices 无记录，改读 BluetoothDevice.name。 */
    private fun systemDeviceName(mac: String): String? = try {
        if (hasPermissions()) BluetoothAdapter.getDefaultAdapter()?.getRemoteDevice(mac)?.name else null
    } catch (_: Exception) { null }

    private fun renderSerialLine() {
        val mac = connectedId
        val name = mac?.let { foundDevices[it] ?: systemDeviceName(it) }
        val serial = deviceSerialFromName(name)
        val value = if (mac != null && serial.isNotBlank()) serial else "--"
        tvSerial.text = L10n.t("串码：$value", "Serial: $value")
    }

    /** SDK-API-2026-016：系统蓝牙状态由 SDK 监听维护，Open 蓝牙按钮按此着色。 */
    private fun systemBluetoothOn(): Boolean = systemBluetoothState == "on"

    private fun refreshUi() {
        // connectedId 在连接回调里赋值后统一经此处刷新状态卡（含新增的设备名+MAC 行）。
        // onState ready 回调早于 connectedId 赋值，单靠它会导致设备行停留在「未连接」。
        renderStatusText()
        renderSerialLine()
        applyButtonState(btnPermission, if (hasPermissions()) ButtonState.SUCCESS else ButtonState.IDLE)
        // 按系统蓝牙实际开关着色：开启=绿色(SUCCESS)，关闭=橙色(WARN，可点击请求开启)。
        applyButtonState(btnOpen, if (systemBluetoothOn()) ButtonState.SUCCESS else ButtonState.WARN)
        applyButtonState(btnScan, if (!hasPermissions()) ButtonState.DISABLED else if (scanning || connecting) ButtonState.BUSY else ButtonState.IDLE)
        applyButtonState(btnStopScan, if (scanning) ButtonState.DANGER else ButtonState.DISABLED)
        applyButtonState(btnDisconnect, if (connectedId != null) ButtonState.IDLE else ButtonState.DISABLED)
        applyButtonState(btnDispose, ButtonState.IDLE)
        applyButtonState(btnDiagnostic, if (hasPermissions()) ButtonState.IDLE else ButtonState.DISABLED)
        // 日志终端是悬浮按钮，使用独立样式，不参与命令按钮的状态着色
        refreshCommandButtons()
        refreshDeviceButtons()
    }

    private fun refreshCommandButtons() {
        commandButtons.forEach { entry ->
            // 停止按钮在测量期间必须始终可点，不走普通命令的 activeCommand 占用规则。
            if (entry.label == stopMeasurementButtonLabel) {
                val canStop = !cleanupInFlight && connectedId != null &&
                    (activeMeasurementLabel != null || measureDialog.isShowing || quickCheckDialog.isShowing)
                applyButtonState(entry.button, if (canStop) ButtonState.DANGER else ButtonState.DISABLED)
                return@forEach
            }
            val streamActive = when (entry.streamKey) {
                STREAM_REALTIME -> realtimeStreamOn
                STREAM_GREEN -> greenStreamOn
                STREAM_OSA -> osaRealtimeOn
                STREAM_RED_INFRARED -> redInfraredStreamOn
                else -> false
            }
            val state = when {
                // OSA 开启按钮：设备已处于 OSA 模式时必须真正禁用（STREAMING 仍可点会导致重复开启）。
                entry.streamKey == STREAM_OSA && entry.label.startsWith("开启") && streamActive -> ButtonState.DISABLED
                entry.streamKey != null && entry.label.startsWith("开启") && streamActive -> ButtonState.STREAMING
                entry.streamKey != null && entry.label.startsWith("停止") && !streamActive -> ButtonState.DISABLED
                connectedId == null || !hasPermissions() -> ButtonState.DISABLED
                cleanupInFlight -> ButtonState.DISABLED
                activeCommand == entry.label -> ButtonState.BUSY
                activeCommand != null -> ButtonState.DISABLED
                entry.danger -> ButtonState.DANGER
                else -> ButtonState.IDLE
            }
            applyButtonState(entry.button, state)
        }
    }

    private fun refreshDeviceButtons() {
        deviceButtons.forEach { (id, button) ->
            val state = when {
                connecting -> ButtonState.DISABLED
                id == connectedId -> ButtonState.SUCCESS
                else -> ButtonState.IDLE
            }
            applyButtonState(button, state)
        }
    }

    // ---------------------------------------------------------------------
    // 设备电量显示
    // ---------------------------------------------------------------------

    /** 连接成功后自动读取当前设备电量，并启动周期性刷新。 */
    private fun readBatteryAfterConnect() {
        if (connectedId == null || batteryReadPending) return
        batteryReadPending = true
        manager.request("电量 getBattery(自动)", sdk.getBattery(), done = { packets, failure ->
            batteryReadPending = false
            // 断连/重建可能发生在请求在途时，旧结果不再代表当前设备
            if (connectedId == null) return@request
            if (!failure.isNullOrEmpty()) {
                tvBattery.text = "电量：读取失败"
                scheduleBatteryPoll()
                return@request
            }
            val packet = packets?.firstOrNull { it.kind == "battery" && it.status == "data" }
            if (packet == null) {
                tvBattery.text = "电量：无数据"
                scheduleBatteryPoll()
                return@request
            }
            updateBatteryDisplay(packet)
            scheduleBatteryPoll()
        })
    }

    /**
     * 连接期间定时重读电量：电量百分比或充电状态发生变化时能及时反映到顶部。
     * 命令/测量在途时跳过本轮，避免占用 SDK 串行会话；无论成败都会安排下一轮。
     */
    private fun scheduleBatteryPoll() {
        batteryPollRunnable?.let { mainHandler.removeCallbacks(it) }
        batteryPollRunnable = Runnable {
            batteryPollRunnable = null
            if (connectedId == null) return@Runnable
            if (activeCommand != null || activeMeasurementLabel != null || cleanupInFlight || stopCommandInFlight) {
                scheduleBatteryPoll()
                return@Runnable
            }
            batteryReadPending = true
            manager.request("电量 getBattery(轮询)", sdk.getBattery(), done = { packets, failure ->
                batteryReadPending = false
                if (connectedId == null) return@request
                if (failure.isNullOrEmpty()) {
                    packets?.firstOrNull { it.kind == "battery" && it.status == "data" }
                        ?.let { updateBatteryDisplay(it) }
                }
                scheduleBatteryPoll()
            })
        }.also { mainHandler.postDelayed(it, batteryPollIntervalMs) }
    }

    /** 按协议 battery 包刷新顶部电量：percent / voltageMv / chargeState。 */
    private fun updateBatteryDisplay(p: RingPacket) {
        val percent = p.values["percent"]?.toInt() ?: -1
        val voltageMv = p.values["voltageMv"]?.toInt() ?: 0
        // V08 的 chargeState 语义未最终确认：App 侧按 >0 视为充电中，并保留原始值便于核对。
        val chargeState = p.values["chargeState"]?.toInt() ?: -1
        if (percent !in 0..100) {
            tvBattery.text = "电量：异常($percent)"
            return
        }
        val chargeText = when {
            chargeState > 0 -> L10n.t("充电中", "Charging")
            chargeState == 0 -> L10n.t("未充电", "Not charging")
            else -> L10n.t("状态?", "Unknown")
        }
        val detail = buildString {
            if (voltageMv > 0) append(" · ${voltageMv}mV")
            append(" · $chargeText")
        }
        val text = L10n.t("电量：$percent%$detail", "Battery: $percent%$detail")
        tvBattery.text = text
        tvDashBattery.text = text
    }

    /** 断开/重建时清空电量并停止轮询，避免显示上一台戒指的旧值。 */
    private fun resetBatteryDisplay() {
        batteryReadPending = false
        batteryPollRunnable?.let { mainHandler.removeCallbacks(it) }
        batteryPollRunnable = null
        val text = L10n.t("电量：--", "Battery: --")
        tvBattery.text = text
        tvDashBattery.text = text
    }

    // ---------------------------------------------------------------------
    // 版本信息：戒指固件(0x64) / 软件版本(0x73) / SDK / Demo
    // ---------------------------------------------------------------------

    /** 从 AndroidManifest 读取测试 Demo 的 versionName / versionCode。 */
    private fun demoVersionText(): String = try {
        val info = packageManager.getPackageInfo(packageName, 0)
        "${info.versionName ?: "-"} (${info.longVersionCode})"
    } catch (e: Exception) {
        "-"
    }

    /**
     * 连接成功后只自动读取一次固件版本。
     * 走 SDK 对外方法 getFirmwareVersion()（私有命令 AA 64 00），替换旧版手工解析。
     * 0x73 真机已知不回包、会超时断连，因此不进入自动流程，只在详情弹窗内手动检测。
     */
    private fun readVersionInfoAfterConnect(notifyDock: Boolean = false) {
        if (connectedId == null || versionAutoReadStarted || versionReadPending) return
        versionAutoReadStarted = true
        versionReadPending = true
        manager.getFirmwareVersion { info, failure ->
            versionReadPending = false
            // 断连/重建可能发生在请求在途时，旧结果不再代表当前设备
            if (connectedId == null) {
                if (notifyDock) {
                    setDockDetail(L10n.t("固件版本读取中止：设备已断开", "Firmware read aborted: device disconnected"))
                }
                return@getFirmwareVersion
            }
            if (info != null && failure.isNullOrEmpty()) {
                // V08 协议 2.14：应答 #19~#22 为 4 段固件版本号（getFirmwareVersion 的 segments）。
                // 按 xx.xx.xx 三段展示（取前 3 段、各补零两位，如 01 08 05 xx → 01.08.05）；
                // 前 3 段全 0 说明戒指未写入有效版本（旧固件），按“无数据”处理，不显示 00.00.00。
                val seg = info.segments
                val display = seg.take(3)
                versionInfo.firmware = if (display.isEmpty() || display.all { it == 0 }) "无数据"
                    else display.joinToString(".") { "%02d".format(it) }
                // 番号字段是协议原始载荷（字符集未定义），仅作诊断记录；设备串码另取 BLE 广播名后缀。
                versionInfo.firmwareRaw = RingProtocolHex.hex(info.serial)
                appendLog("[版本信息] 戒指固件版本(AA 64 00, getFirmwareVersion)：${versionInfo.firmware} · 原始4段 ${seg.joinToString(".")} · 番号字段(非串码) ${versionInfo.firmwareRaw}")
            } else {
                versionInfo.firmware = if (failure.isNullOrEmpty()) "无数据" else "读取失败：$failure"
                appendLog("[版本信息] 固件版本读取失败：$failure")
            }
            versionInfo.connected = true
            renderVersionSummary()
            versionDialog.update(versionInfo)
            if (notifyDock) {
                setDockDetail(L10n.t(
                    "戒指固件版本：${versionInfo.firmware}\n番号字段(非串码)：${versionInfo.firmwareRaw}",
                    "Ring firmware: ${versionInfo.firmware}\nSerial field (not device serial): ${versionInfo.firmwareRaw}"
                ))
            }
            // 真机验证：部分固件 AA 64 00 的版本段全 0，但 GATT DIS 0x2A26 返回正确版本
            // （如 01.08.05）。连接后自动补读 DIS；仅当私有命令无有效值时用它兜底摘要展示，
            // 两个来源在详情弹窗中仍分别标注，避免互相冒充。
            fetchDisVersions(auto = true)
            // 直连不经扫描时系统设备名缓存可能晚于连接就绪，延时补绘一次串码行。
            mainHandler.postDelayed({ renderSerialLine() }, 800L)
        }
    }

    /**
     * 读取 GATT DIS 版本字符串。auto=true 为连接后的自动兜底读取，
     * 只在私有命令未给出有效固件版本时更新顶部摘要；手动点击时只写详情段落。
     */
    private fun fetchDisVersions(auto: Boolean, onDone: ((String?) -> Unit)? = null) {
        manager.getDeviceInfoStrings { info, err ->
            if (connectedId == null) { onDone?.invoke("DISCONNECTED"); return@getDeviceInfoStrings }
            if (info != null) {
                versionInfo.disFirmware = info.firmwareRevision
                versionInfo.disHardware = info.hardwareRevision
                versionInfo.disSoftware = info.softwareRevision
                appendLog("[版本信息] DIS直读：固件=${info.firmwareRevision} 硬件=${info.hardwareRevision} 软件=${info.softwareRevision}")
                val privateInvalid = versionInfo.firmware.isBlank() || versionInfo.firmware == "未读取" ||
                    versionInfo.firmware == "无数据" || versionInfo.firmware.startsWith("读取失败")
                if (auto && privateInvalid && info.firmwareRevision.isNotBlank()) {
                    versionInfo.firmware = info.firmwareRevision
                    appendLog("[版本信息] AA 64 00 版本段无效，摘要改显示 DIS 固件 ${info.firmwareRevision}（来源已在详情标注）")
                }
            } else {
                appendLog("[版本信息] DIS直读失败：$err")
                if (!auto) toast("DIS版本直读失败：$err")
            }
            renderVersionSummary()
            versionDialog.update(versionInfo)
            onDone?.invoke(if (info != null) null else ((err ?: "").ifBlank { "DIS读取失败" }))
        }
    }

    /** 弹窗内手动刷新固件版本：重置一次性标志后复用自动读取路径。 */
    private fun refreshVersionInfo() {
        if (connectedId == null) { toast("请先连接戒指"); return }
        if (versionReadPending) { toast("固件版本读取中，请稍候"); return }
        if (activeCommand != null || cleanupInFlight) { toast("已有命令执行中，请稍候"); return }
        versionAutoReadStarted = false
        setDockDetail(L10n.t("戒指固件版本读取中…", "Reading ring firmware version..."))
        readVersionInfoAfterConnect(notifyDock = true)
    }

    /** 0x73 真机不回包，先二次确认再执行，避免误触导致连接断开。 */
    private fun confirmCheckSoftwareVersion() {
        if (connectedId == null) { toast("请先连接戒指"); return }
        if (activeCommand != null || cleanupInFlight) { toast("已有命令执行中，请稍候"); return }
        AlertDialog.Builder(this)
            .setTitle("检测戒指软件版本 AA 73 00")
            .setMessage("当前真机固件对该命令返回拒绝帧 AA73FE（errorCode=254），表示设备未开启/不支持；不会超时断连。界面会同时显示已取得的固件与 DIS 版本。是否继续？")
            .setPositiveButton("继续检测") { _, _ -> checkSoftwareVersion() }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun checkSoftwareVersion() {
        val label = "软件版本 getVersion(手动)"
        if (!beginBusy(label)) return
        showDockActionStart(label)
        val linkedButton = commandButtons.firstOrNull { it.label == "版本 getVersion" }?.button
        manager.request(label, sdk.getVersion(), done = { packets, failure ->
            val rejected = packets?.firstOrNull { it.kind == "rejected" || it.values["errorCode"]?.toLong() == 254L }
            val reason = rejected?.errorName?.ifBlank { "设备拒绝或功能未开启（0xFE）" }
                ?: "设备拒绝或功能未开启（0xFE）"
            versionInfo.software = when {
                !failure.isNullOrEmpty() -> "检测失败：$failure"
                rejected != null -> "设备拒绝(errorCode=254)：$reason；改用 DIS 软件修订 ${versionInfo.disSoftware}"
                packets.isNullOrEmpty() -> "设备未返回数据"
                else -> packets.joinToString(" | ") { p -> "status=${p.status} raw=${RingProtocolHex.hex(p.raw)}" }
            }
            appendLog("[版本信息] 戒指软件版本(AA 73 00)：${versionInfo.software} · 原始帧 ${packets?.joinToString { RingProtocolHex.hex(it.raw) }}")
            renderVersionSummary()
            versionDialog.update(versionInfo)
            showDataDetail(label, packets, failure, footer = versionHintText())
            if (linkedButton != null) finishBusy(linkedButton, label, failure)
            else {
                if (activeCommand == label) activeCommand = null
                refreshUi()
            }
        })
    }

    /**
     * SDK 0.2.7：GATT DIS(0x180A) 版本字符串直读。
     * 0x2A26 固件修订 / 0x2A27 硬件修订 / 0x2A28 软件修订；与 0x64 的 4 段整数来源不同。
     * 结果写入版本信息弹窗的 DIS 段落。
     */
    private fun readDisVersionStrings(button: Button) {
        val label = "DIS版本直读 getDeviceInfoStrings"
        if (!beginBusy(label)) return
        applyButtonState(button, ButtonState.BUSY)
        fetchDisVersions(auto = false) { error ->
            // 手动点击不改变摘要来源，只把 DIS 三段写入详情；数据面板同步显示三段结果。
            val detail = if (error == null) {
                L10n.t(
                    "固件：${versionInfo.disFirmware}\n硬件：${versionInfo.disHardware}\n软件：${versionInfo.disSoftware}",
                    "FW: ${versionInfo.disFirmware}\nHW: ${versionInfo.disHardware}\nSW: ${versionInfo.disSoftware}"
                )
            } else {
                L10n.t("失败：$error", "Failed: $error")
            }
            showDockActionDone(label, error == null, detail)
            finishBusy(button, label, error)
        }
    }

    /** 弹窗内「读取DIS版本」：复用模块按钮的占用与着色逻辑。 */
    private fun readDisVersionFromDialog() {
        val linked = commandButtons.firstOrNull { it.label == "DIS版本直读 getDeviceInfoStrings" }?.button
        if (linked != null) readDisVersionStrings(linked)
        else toast("按钮尚未初始化")
    }

    /** SDK 0.2.7：选择并设置 BLE 连接优先级（0 HIGH / 1 BALANCED / 2 LOW_POWER）。 */
    private fun chooseConnectionPriority(button: Button) {
        val levels = arrayOf("高 HIGH（高吞吐·低延迟）", "平衡 BALANCED（默认）", "低功耗 LOW_POWER")
        AlertDialog.Builder(this)
            .setTitle("设置 BLE 连接优先级")
            .setItems(levels) { _, which ->
                val label = "连接优先级 setConnectionPriority"
                if (!beginBusy(label)) return@setItems
                applyButtonState(button, ButtonState.BUSY)
                manager.setConnectionPriority(which, levels[which]) { err ->
                    if (err.isEmpty()) appendLog("[连接优先级] ${levels[which]}：已生效")
                    else { appendLog("[连接优先级] ${levels[which]} 失败：$err"); toast("设置连接优先级失败：$err") }
                    finishBusy(button, label, if (err.isEmpty()) null else err)
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    /**
     * 命令被拒绝时的替代版本来源。AA 73 00 在当前固件返回 AA73FE（254），
     * 版本信息仍可从 AA 64 00 与 GATT DIS 直读取得，不能让界面停在裸 errorCode。
     */
    private fun versionHintText(): String = buildString {
        append("BLE 固件（AA 64 00 / DIS 0x2A26）：${versionInfo.firmware}\n")
        append("DIS 软件修订（0x2A28）：${versionInfo.disSoftware}\n")
        append("DIS 硬件修订（0x2A27）：${versionInfo.disHardware}\n")
        append("SDK ${versionInfo.sdkVersion.ifBlank { helpRepo.sdkVersion }} · Demo ${demoVersionText()}")
    }

    /**
     * 真机固件只响应 AA 52 01（getTime），AA 52 00（getDeviceTime）必然 COMMAND_TIMEOUT。
     * 先按 SDK 原命令请求，超时后（SDK 软复位保持 GATT 连接）自动回退到 getTime，
     * 弹窗与数据面板注明超时原因、实际命令与回退来源，不让按钮停在裸「命令失败」。
     */
    private fun readDeviceTimeWithFallback(button: Button) {
        val label = "设备时间 getDeviceTime"
        if (!beginBusy(label)) return
        applyButtonState(button, ButtonState.BUSY)
        manager.request(label, sdk.getDeviceTime(), done = { packets, failure ->
            if (failure?.contains("COMMAND_TIMEOUT") == true && packets.isNullOrEmpty()) {
                appendLog("[设备时间] AA 52 00 超时（真机固件仅响应 seq=1），自动回退 AA 52 01；连接保持")
                setDockDetail(L10n.t(
                    "$label：AA 52 00 超时，自动回退 AA 52 01…",
                    "$label: AA 52 00 timed out, falling back to AA 52 01..."
                ))
                manager.request("读取时间 getTime（自动回退）", sdk.getTime(), done = { fbPackets, fbFailure ->
                    val footer = buildString {
                        append("AA 52 00：设备未响应（COMMAND_TIMEOUT，已知设备侧限制）\n")
                        append("AA 52 01：${if (fbFailure.isNullOrEmpty()) "读取成功" else "失败：$fbFailure"}")
                    }
                    showDataDetail(label, fbPackets, fbFailure, footer = footer)
                    commandResultDialog.show(
                        "$label（自动回退 AA 52 01）",
                        listOf(0xAA, 0x52, 0x01),
                        fbPackets,
                        fbFailure
                    )
                    finishBusy(button, label, fbFailure)
                })
                return@request
            }
            showDataDetail(label, packets, failure)
            commandResultDialog.show(label, sdk.getDeviceTime(), packets, failure)
            finishBusy(button, label, failure)
        })
    }

    /** 打开详情弹窗时刷新 SDK / Demo 版本与连接状态。 */
    private fun openVersionDialog() {
        versionInfo.sdkVersion = helpRepo.sdkVersion
        versionInfo.demoVersion = demoVersionText()
        versionInfo.connected = connectedId != null
        versionDialog.show(versionInfo)
    }

    /** 打开版本历史：数据来自构建时生成的 assets/version/version-history.json，不在 App 内硬编码。 */
    private fun openVersionHistoryDialog() {
        val catalog = versionCatalogRepo.load()
        versionHistoryDialog.show(catalog)
        appendLog("[版本管理] 版本历史 ${catalog.currentVersion} (${catalog.currentCode})，共 ${catalog.history.size} 条记录")
    }

    /** 顶部摘要：只显示已读取到的戒指固件版本，SDK 与 Demo 版本始终可见。 */
    private fun renderVersionSummary() {
        val firmwareRaw = versionInfo.firmware.ifBlank { "未读取" }
        val firmware = when (firmwareRaw) {
            "未读取" -> L10n.t("未读取", "Not read")
            "无数据" -> L10n.t("无数据", "No data")
            else -> firmwareRaw
        }
        val sdkText = versionInfo.sdkVersion.ifBlank { "--" }
        val core = L10n.t(
            "戒指固件：$firmware · SDK $sdkText · Demo ${versionInfo.demoVersion}",
            "Ring FW: $firmware · SDK $sdkText · Demo ${versionInfo.demoVersion}"
        )
        tvVersion.text = if (L10n.isEn) "$core · tap for details" else "$core · 点击查看详情"
        tvDashVersion.text = core
    }

    /** 断连/重建时清空戒指版本，SDK 与 Demo 版本保留。 */
    private fun resetVersionDisplay() {
        versionAutoReadStarted = false
        versionReadPending = false
        versionInfo.firmware = "未读取"
        versionInfo.firmwareRaw = ""
        versionInfo.software = "未检测（0x73 可能返回 254 拒绝）"
        versionInfo.disFirmware = "未读取"
        versionInfo.disHardware = "未读取"
        versionInfo.disSoftware = "未读取"
        versionInfo.connected = false
        renderVersionSummary()
        renderSerialLine()
        versionDialog.update(versionInfo)
    }

    // ---------------------------------------------------------------------
    // 睡眠云端接入：配置 / 上传 / 查询
    // ---------------------------------------------------------------------

    /** 在睡眠分组标题与按钮之间插入云端配置和日期选择控件。 */
    private fun addSleepCloudFields(container: LinearLayout) {
        container.addView(TextView(this).apply {
            text = L10n.t(
                "云端接入：手机号只用于查询；绑定/上传使用用户 Token + 设备 MAC。渠道商标识 appName 在右上角齿轮「常用配置」中填写并本机保存，留空 SDK 会拒绝。",
                "Cloud: phone is only for query; bind/upload use user token + device MAC. Set the tenant appName in the gear icon (Common settings) at the top right; blank values are rejected by the SDK."
            )
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 4, 0, 8)
        })

        etSleepPhone = makeSleepEdit(
            container,
            L10n.t("手机号 / 用户唯一标识", "Phone / user ID"),
            L10n.t("与获取用户 Token 的 username 明文一致", "Must match the Token username"),
            CloudSession.phone(),
            InputType.TYPE_CLASS_TEXT
        )
        etSleepToken = makeSleepEdit(
            container,
            L10n.t("用户 Token", "User token"),
            L10n.t("由合作方后台换取，仅保存在本机", "Issued by your backend; stored locally"),
            CloudSession.token(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )
        etSleepTimeZone = makeSleepEdit(
            container,
            L10n.t("TimeZone（Java 时区 ID）", "TimeZone (Java zone ID)"),
            L10n.t("例如 Asia/Shanghai", "e.g. Asia/Shanghai"),
            CloudSession.timeZone(),
            InputType.TYPE_CLASS_TEXT
        )
        spSleepLanguage = languageSpinner(container, CloudSession.language())
        etSleepGateway = makeSleepEdit(
            container,
            L10n.t("查询网关地址", "Query gateway"),
            L10n.t("例如 http://127.0.0.1:8787", "e.g. http://127.0.0.1:8787"),
            CloudSession.queryGateway(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        )

        val dateRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        dateRow.addView(TextView(this).apply {
            text = L10n.t("查询日期", "Date")
            textSize = 13f
            setTextColor(ContextCompat.getColor(context, R.color.ios_label))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        sleepDateButton = makeButton("").apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.6f)
            setOnClickListener { showSleepDatePicker() }
        }
        dateRow.addView(sleepDateButton)
        container.addView(dateRow)
        updateSleepDateButton()
    }

    private fun makeSleepEdit(
        container: LinearLayout,
        label: String,
        hint: String,
        value: String,
        inputType: Int
    ): EditText {
        container.addView(TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 4, 0, 2)
        })
        return EditText(this).apply {
            this.hint = hint
            setText(value)
            this.inputType = inputType
            textSize = 13f
            setTextColor(ContextCompat.getColor(context, R.color.ios_label))
            setHintTextColor(ContextCompat.getColor(context, R.color.ios_tertiary_label))
            setBackgroundResource(R.drawable.bg_input)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 6) }
            container.addView(this)
        }
    }

    private fun updateSleepDateButton() {
        if (!::sleepDateButton.isInitialized) return
        sleepDateButton.text = L10n.t("日期", "Date") + " " + sleepDate.toString()
    }

    private fun showSleepDatePicker() {
        DatePickerDialog(
            this,
            { _: DatePicker, year: Int, month: Int, day: Int ->
                sleepDate = LocalDate.of(year, month + 1, day)
                updateSleepDateButton()
                appendLog("[睡眠云] 选择日期：$sleepDate，devTime=${SleepCloudClient.devTimeMillis(sleepDate)}")
            },
            sleepDate.year, sleepDate.monthValue - 1, sleepDate.dayOfMonth
        ).show()
    }

    private fun saveSleepCloudConfigFromUi() {
        if (!::etSleepPhone.isInitialized) return
        CloudSession.saveConfig(
            phone = etSleepPhone.text.toString(),
            userPassword = CloudSession.userPassword(),
            token = etSleepToken.text.toString(),
            tokenMinutes = CloudSession.tokenMinutes().toString(),
            timeZone = etSleepTimeZone.text.toString(),
            language = languageValue(spSleepLanguage),
            gateway = etSleepGateway.text.toString(),
            apiBase = CloudSession.apiBase()
        )
    }

    /** 所有云端能力的统一配置入口：先同步 UI 输入，再从 CloudSession 读取持久化快照。 */
    private fun sleepCloudSettings(): SleepCloudSettings {
        saveSleepCloudConfigFromUi()
        return CloudSession.snapshot(appVersion = demoVersionText())
    }

    /**
     * 右上角齿轮「常用配置」：按两套认证体系分组。
     *
     * ① 个人用户：SDK 用户认证、设备绑定、健康数据上传，使用 /api/auth/get-token 获取的 Token。
     * ② 渠道用户：渠道 App 通过 SDK 获取平台健康数据结果，使用 /api/auth/get-channel-token 获取的 Token。
     * 两组 Token 分开持久化，业务侧按用途取用，互不覆盖。
     */
    private fun showCommonConfigDialog() {
        val settings = CloudSession.snapshot(appVersion = demoVersionText())
        // 登录入口点击时先保存当前分组，再复用同一份账号密码登录弹窗；避免未点「保存」导致 appName 仍是旧值。
        var configDialog: androidx.appcompat.app.AlertDialog? = null
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        container.addView(TextView(this).apply {
            text = L10n.t(
                "两套认证独立：个人 Token 用于 SDK 绑定与数据上传；渠道 Token 用于渠道 App 查询平台健康数据结果。保存后本机回显，渠道页默认读取这里的值。",
                "Two independent auth scopes: the personal token is for SDK binding and data upload; the channel token is for platform health-data queries. Values are saved locally and reused by the channel page."
            )
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 4, 0, 8)
        })

        addConfigGroupTitle(
            container,
            L10n.t(
                "① 个人用户认证 · SDK 用户认证 / 设备绑定 / 健康数据上传",
                "① Personal user · SDK auth / device binding / health data upload"
            )
        )
        // appName 已从个人认证 UI 移除：get-token-sdk 不要求 appName（契约 2026-11-15）；
        // 绑定/上传所需的租户归属标识由 Demo 内部固定（CloudSession.appName()），不在此展示。
        val etPhone = cloudDialogInput(
            container, L10n.t("用户唯一标识", "User ID"),
            L10n.t("调试默认 13994265662；对应 §3 的 username 明文", "Debug default 13994265662; plaintext username in §3"),
            settings.phonenumber.ifBlank { DEBUG_USER_ID }, InputType.TYPE_CLASS_TEXT
        )
        val etUserPassword = cloudDialogInput(
            container, L10n.t("密码（用户唯一标识）", "Password (for user ID)"),
            L10n.t("与用户唯一标识一起换取 Token，本地 RSA 加密", "Used with user ID to get token; RSA-encrypted locally"),
            CloudSession.userPassword(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )
        val etToken = cloudDialogInput(
            container, L10n.t("个人用户 Token", "Personal user token"),
            L10n.t("§3 get-token-sdk 返回的 access_token，用于绑定/上传", "access_token from §3 get-token-sdk; used for bind/upload"),
            settings.userToken, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )
        val etZone = cloudDialogInput(
            container, L10n.t("TimeZone（Java 时区 ID）", "TimeZone (Java zone ID)"),
            "Asia/Shanghai", settings.timeZone, InputType.TYPE_CLASS_TEXT
        )
        val spLang = languageSpinner(container, settings.language)
        val etGateway = cloudDialogInput(
            container, L10n.t("查询网关地址（可选）", "Query gateway (optional)"),
            "http://127.0.0.1:8787", settings.queryGateway,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        )

        // 个人登录按钮在 UI 上属于 ① 分组，但实现上要等全部字段声明完才能复用保存逻辑，
        // 这里先记住插入位置，构造完成后按该下标插回 ② 分组标题之前。
        val personalLoginInsertIndex = container.childCount

        addConfigGroupTitle(
            container,
            L10n.t(
                "② 渠道用户认证 · 渠道 App 获取平台健康数据结果",
                "② Channel user · channel App queries platform health-data results"
            )
        )
        val etChannelApiBase = cloudDialogInput(
            container, L10n.t("渠道 API 地址", "Channel API base URL"),
            "https://api.longvon.com", CloudSession.channelApiBase(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        )
        val etChannelAccessKey = cloudDialogInput(
            container, L10n.t("accessKey（渠道访问标识）", "accessKey (channel ID)"),
            L10n.t("§14 请求头", "Header in §14"), CloudSession.channelAccessKey(), InputType.TYPE_CLASS_TEXT
        )
        val etChannelAccessSecret = cloudDialogInput(
            container, L10n.t("accessSecret（渠道访问密钥）", "accessSecret (channel secret)"),
            L10n.t("§14 请求头", "Header in §14"), CloudSession.channelAccessSecret(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )
        val etChannelUser = cloudDialogInput(
            container, L10n.t("渠道账号", "Channel account"),
            L10n.t("换取渠道 Token，将 RSA 加密", "RSA-encrypted for channel token"), CloudSession.channelUsername(),
            InputType.TYPE_CLASS_TEXT
        )
        val etChannelPassword = cloudDialogInput(
            container, L10n.t("渠道密码", "Channel password"),
            L10n.t("本地联调保存；生产应放可信服务端", "Local demo only; production keeps it server-side"),
            CloudSession.channelPassword(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )
        // 验证码 code/uuid 与 RSA 公钥输入框已移除（契约 2026-11-15）：
        // 公钥按 §25 内置，渠道 Token 由账号/密码 + accessKey/accessSecret 登录后内存换取，不落盘不显示。
        container.addView(TextView(this).apply {
            text = L10n.t(
                "渠道 Token 由「渠道账号 + 渠道密码 + accessKey/accessSecret」认证后自动获取，仅内存持有，不在此显示。",
                "The channel token is acquired via channel account/password + accessKey/accessSecret and held in memory only."
            )
            textSize = 11f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 4, 0, 4)
        })

        // 设置内「获取渠道 Token」按钮：用渠道账号/密码 + accessKey/accessSecret 换取，Token 仅内存持有。
        // 验证码 code/uuid 与 RSA 公钥已移除，公钥按文档 §25 内置。
        val btnFetchChannelToken = Button(this).apply {
            text = L10n.t("获取渠道 Token（渠道账号 / 渠道密码）", "Get channel token (account / password)")
            isAllCaps = false
            textSize = 12f
            minHeight = dp(40)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 4, 0, 2) }
        }
        applyButtonState(btnFetchChannelToken, ButtonState.IDLE)
        btnFetchChannelToken.setOnClickListener {
            val apiBase = etChannelApiBase.text.toString().trim()
            val accessKey = etChannelAccessKey.text.toString().trim()
            val accessSecret = etChannelAccessSecret.text.toString().trim()
            val user = etChannelUser.text.toString().trim()
            val password = etChannelPassword.text.toString().trim()
            if (apiBase.isBlank() || accessKey.isBlank() || accessSecret.isBlank() ||
                user.isBlank() || password.isBlank()) {
                toast(L10n.t("请填写 API 地址、accessKey/accessSecret、渠道账号与密码", "Fill in API base, accessKey/secret, channel account and password"))
                return@setOnClickListener
            }
            // 先落盘当前分组，保证换取成功前配置不丢；公钥内置，Token 不落盘。
            CloudSession.saveChannelConfig(apiBase, accessKey, accessSecret, user, password)
            val cfg = ChannelDataClient.ChannelConfig(
                apiBaseUrl = apiBase,
                accessKey = accessKey,
                accessSecret = accessSecret,
                channelUsername = user,
                channelPassword = password,
                phoneNumber = CloudSession.phone(),
                timeZone = CloudSession.timeZone(),
                language = CloudSession.language()
            )
            applyButtonState(btnFetchChannelToken, ButtonState.BUSY)
            val client = ChannelDataClient(cfg)
            client.login { ok, message ->
                appendLog("[渠道·设置] $message")
                if (ok) {
                    channelClient = client
                    applyButtonState(btnFetchChannelToken, ButtonState.SUCCESS)
                    toast(L10n.t("渠道 Token 已获取（仅内存），用于渠道查询", "Channel token acquired in memory; for channel queries only"))
                } else {
                    applyButtonState(btnFetchChannelToken, ButtonState.DANGER)
                    toast(L10n.t("获取失败：$message", "Failed: $message"))
                }
            }
        }
        container.addView(btnFetchChannelToken)

        /** 保存两组配置；登录入口与「保存」按钮共用。appName 已内部固定，不再由 UI 配置。 */
        fun saveCommonConfig(): Boolean {
            val zone = etZone.text.toString().trim().ifBlank { "Asia/Shanghai" }
            if (runCatching { ZoneId.of(zone) }.isFailure) {
                toast(L10n.t("TimeZone 不是合法 Java 时区 ID", "TimeZone is not a valid Java zone ID"))
                return false
            }
            val phone = etPhone.text.toString().trim()
            val password = etUserPassword.text.toString()
            val token = etToken.text.toString().trim()
            val language = languageValue(spLang)
            val gateway = etGateway.text.toString().trim()
            // Token 有效期与上传 API 地址固定使用内部默认值，不进入 UI、不允许用户修改。
            CloudSession.saveConfig(
                phone, password, token, CloudSession.tokenMinutes().toString(),
                zone, language, gateway, CloudSession.apiBase()
            )
            CloudSession.saveChannelConfig(
                apiBase = etChannelApiBase.text.toString(),
                accessKey = etChannelAccessKey.text.toString(),
                accessSecret = etChannelAccessSecret.text.toString(),
                username = etChannelUser.text.toString(),
                password = etChannelPassword.text.toString()
            )
            syncSleepCloudFieldsFromSession()
            syncChannelFieldsFromSession()
            appendLog("[配置] 已保存 · 个人Token与渠道认证分组隔离 · TimeZone=$zone（appName 内部固定）")
            toast(L10n.t("配置已保存，下次打开自动显示", "Settings saved and will be shown next time"))
            return true
        }

        // 个人账号登录入口：与设置中的个人 Token 共用 showAccountLoginDialog()，不再在云端设备管理重复放置。
        val btnPersonalLogin = Button(this).apply {
            text = L10n.t("账号密码登录", "Account/password login")
            isAllCaps = false
            textSize = 12f
            minHeight = dp(40)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 4, 0, 2) }
        }
        applyButtonState(btnPersonalLogin, ButtonState.IDLE)
        btnPersonalLogin.setOnClickListener {
            if (saveCommonConfig()) {
                configDialog?.dismiss()
                showAccountLoginDialog()
            }
        }
        container.addView(TextView(this).apply {
            text = L10n.t(
                "获取个人用户 Token（SDK 绑定 / 数据上传）；成功只更新个人 Token，不影响渠道 Token。",
                "Gets the personal user token for SDK binding / data upload; only the personal token is updated."
            )
            textSize = 11f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 6, 0, 2)
        }, personalLoginInsertIndex)
        container.addView(btnPersonalLogin, personalLoginInsertIndex + 1)

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("常用配置（本机保存）", "Common settings (saved locally)"))
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton(L10n.t("取消", "Cancel"), null)
            .setPositiveButton(L10n.t("保存", "Save"), null)
            .create()
        configDialog = dialog
        dialog.setOnShowListener {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (saveCommonConfig()) dialog.dismiss()
            }
        }
        dialog.show()
    }

    /** 齿轮配置保存后，同步睡眠页已有输入框，避免两处显示不一致。 */
    private fun syncSleepCloudFieldsFromSession() {
        if (!::etSleepPhone.isInitialized) return
        etSleepPhone.setText(CloudSession.phone())
        etSleepToken.setText(CloudSession.token())
        etSleepTimeZone.setText(CloudSession.timeZone())
        spSleepLanguage.setSelection(if (CloudSession.language() == "en") 1 else 0)
        etSleepGateway.setText(CloudSession.queryGateway())
    }

    /** 齿轮配置保存后，同步渠道页字段；渠道 Token 仅内存持有，不再回显。 */
    private fun syncChannelFieldsFromSession() {
        if (!::etChApiBase.isInitialized) return
        etChApiBase.setText(CloudSession.channelApiBase())
        etChAccessKey.setText(CloudSession.channelAccessKey())
        etChAccessSecret.setText(CloudSession.channelAccessSecret())
        etChUser.setText(CloudSession.channelUsername())
        etChPassword.setText(CloudSession.channelPassword())
        etChPhone.setText(CloudSession.phone().ifBlank { DEBUG_USER_ID })
        etChTimeZone.setText(CloudSession.timeZone())
        etChLanguage.setText(CloudSession.language())
    }

    // ---------------------------------------------------------------------
    // 渠道数据获取：渠道 Token + 九类服务端算法结果（与单用户历史上传独立）
    // ---------------------------------------------------------------------

    /** 在渠道分组标题与按钮之间插入完整参数输入区。字段默认从齿轮「常用配置」读取。 */
    private fun addChannelFields(container: LinearLayout) {
        container.addView(TextView(this).apply {
            text = L10n.t(
                "渠道 App 视角：使用渠道 Token 查询服务端算法清洗后的九类健康数据。这里的所有字段默认读取右上角齿轮「常用配置 → ② 渠道用户认证」；渠道 Token 与个人用户 Token 分开使用。Demo 为联调把配置保存在本机，生产环境渠道密钥应放可信服务端，且任何凭证都不写日志。",
                "Channel App view: use a channel token to query 9 server-computed health datasets. All fields default from the gear icon → ② Channel user; the channel token is separate from the personal token. The demo stores settings locally for debugging; production must keep channel secrets server-side and never log credentials."
            )
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 4, 0, 8)
        })

        etChApiBase = makeSleepEdit(container,
            L10n.t("渠道 API 地址", "Channel API base URL"),
            L10n.t("默认读取设置页", "Default from settings"),
            CloudSession.channelApiBase(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        etChAccessKey = makeSleepEdit(container,
            L10n.t("accessKey", "accessKey"),
            L10n.t("§14 渠道访问标识", "Channel ID in §14"),
            CloudSession.channelAccessKey(), InputType.TYPE_CLASS_TEXT)
        etChAccessSecret = makeSleepEdit(container,
            L10n.t("accessSecret", "accessSecret"),
            L10n.t("§14 渠道访问密钥", "Channel secret in §14"),
            CloudSession.channelAccessSecret(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        etChUser = makeSleepEdit(container,
            L10n.t("渠道账号", "Channel account"),
            L10n.t("换取渠道 Token 的账号（将 RSA 加密）", "Account for channel token (RSA encrypted)"),
            CloudSession.channelUsername(), InputType.TYPE_CLASS_TEXT)
        etChPassword = makeSleepEdit(container,
            L10n.t("渠道密码", "Channel password"),
            L10n.t("换取渠道 Token，将 RSA 加密", "RSA-encrypted for channel token"),
            CloudSession.channelPassword(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        // RSA 公钥内置（文档 §25），渠道 Token 由登录后内存持有：两者均不再在 UI 展示。
        etChPhone = makeSleepEdit(container,
            L10n.t("用户唯一标识", "User ID"),
            L10n.t("与获取用户 Token 的 username 明文一致", "Same as the Token username"),
            CloudSession.phone().ifBlank { DEBUG_USER_ID }, InputType.TYPE_CLASS_TEXT)
        etChTimeZone = makeSleepEdit(container,
            L10n.t("TimeZone", "TimeZone"),
            L10n.t("Asia/Shanghai", "Asia/Shanghai"), CloudSession.timeZone(), InputType.TYPE_CLASS_TEXT)
        etChLanguage = makeSleepEdit(container,
            L10n.t("My-Language", "My-Language"),
            L10n.t("zh 或 en", "zh or en"), CloudSession.language(), InputType.TYPE_CLASS_TEXT)

        // 数据类型下拉
        container.addView(TextView(this).apply {
            text = L10n.t("查询数据类型", "Dataset")
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 4, 0, 2)
        })
        spChKind = Spinner(this).apply {
            val kinds = ChannelDataClient.Kind.values().map { it.name }
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, kinds)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 6) }
        }
        container.addView(spChKind)

        // 区间（列表类）与单日（osa/sleep）
        etChStart = makeSleepEdit(container,
            L10n.t("起始时间(ms)", "Start (ms)"),
            L10n.t("13 位毫秒，留空取 7 天前", "13-digit ms; blank = 7 days ago"), "", InputType.TYPE_CLASS_NUMBER)
        etChEnd = makeSleepEdit(container,
            L10n.t("结束时间(ms)", "End (ms)"),
            L10n.t("13 位毫秒，留空取现在", "13-digit ms; blank = now"), "", InputType.TYPE_CLASS_NUMBER)
        etChDay = makeSleepEdit(container,
            L10n.t("查询日期(osa/sleep)", "Date (osa/sleep)"),
            L10n.t("yyyy-MM-dd，留空取今天", "yyyy-MM-dd; blank = today"), "", InputType.TYPE_CLASS_TEXT)
        etChCursor = makeSleepEdit(container,
            L10n.t("增量游标 lastVersion", "lastVersion cursor"),
            L10n.t("留空从头查；满批后用返回的游标续查", "Blank = from start; use returned cursor to continue"),
            "", InputType.TYPE_CLASS_NUMBER)
    }

    /**
     * 九类单项查询面板：每类一个「查询」按钮 + 一个独立结果框，点击只查该类、只写自己的结果框。
     * 对应文档 §15～§23，字段按各类主字段单项列出（不是混合 JSON）。
     */
    private fun addChannelSingleQueryPanels(container: LinearLayout) {
        container.addView(TextView(this).apply {
            text = L10n.t(
                "单项查询（文档 §15～§23）· 每类独立查询、结果互不覆盖；列表类用上方起始/结束时间，睡眠/OSA 用查询日期；增量游标取上方 lastVersion。",
                "Per-dataset queries (doc §15–§23) · each dataset queries independently with its own result box; list datasets use start/end above, sleep/OSA use the date; cursor uses lastVersion."
            )
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 10, 0, 4)
        })
        for (kind in ChannelDataClient.Kind.values()) {
            val label = channelKindLabel(kind).first
            // 结果框
            val resultView = TextView(this).apply {
                text = L10n.t("未查询", "Not queried")
                textSize = 12f
                setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
                setBackgroundColor(ContextCompat.getColor(context, R.color.ios_code_bg))
                setPadding(dp(10), dp(8), dp(10), dp(8))
                // 结果框限高并可内部滚动，避免大结果撑满屏幕、遮蔽后续类别按钮
                maxHeight = dp(200)
                movementMethod = ScrollingMovementMethod.getInstance()
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 4) }
            }
            // 查询按钮：点击后只查该类，写入自己的结果框
            val btn = Button(this).apply {
                text = "$label · ${L10n.t("单项查询", "Query")}"
                isAllCaps = false
                textSize = 12f
                minHeight = dp(40)
                applyButtonState(this, ButtonState.IDLE)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 2, 0, 2) }
                setOnClickListener { channelQuerySingle(kind, this, resultView) }
            }
            channelKindButtons[kind] = btn
            channelResultViews[kind] = resultView
            container.addView(btn)
            container.addView(resultView)
        }
    }

    /** 九类单项中文/英文标签与结果主字段（文档 §15～§23）。 */
    private fun channelKindLabel(kind: ChannelDataClient.Kind): Pair<String, String> = when (kind) {
        ChannelDataClient.Kind.HEART_RATE -> "心率 hr" to "hr"
        ChannelDataClient.Kind.TEMPERATURE -> "体温 temp" to "ctmp"
        ChannelDataClient.Kind.SPO2 -> "血氧 spo2" to "mySpo2"
        ChannelDataClient.Kind.STEPS -> "步数 step" to "walk"
        ChannelDataClient.Kind.SLEEP -> "睡眠 sleep" to "sleepScore"
        ChannelDataClient.Kind.STRESS -> "压力 stress" to "stress"
        ChannelDataClient.Kind.OSA -> "OSA" to "ahi"
        ChannelDataClient.Kind.MOMENTUM -> "体动量 momentum" to "momentum"
        ChannelDataClient.Kind.RRI -> "RRI" to "rris"
    }

    /** 每类结果的主字段集合，按文档表格顺序；睡眠/OSA 字段多，取核心字段。 */
    private fun channelKindMainFields(kind: ChannelDataClient.Kind): List<String> = when (kind) {
        ChannelDataClient.Kind.HEART_RATE -> listOf("hr", "devTime", "devTimezone", "stamp", "macAddress", "phonenumber")
        ChannelDataClient.Kind.TEMPERATURE -> listOf("ctmp", "devTime", "devTimezone", "stamp", "macAddress", "phonenumber")
        ChannelDataClient.Kind.SPO2 -> listOf("mySpo2", "devTime", "devTimezone", "stamp", "macAddress", "phonenumber")
        ChannelDataClient.Kind.STEPS -> listOf("walk", "kilometre", "calorie", "devTime", "stamp", "macAddress")
        ChannelDataClient.Kind.SLEEP -> listOf("goToBedTime", "fallAsleep", "wake", "outOfBedTime", "total", "deepSleep", "lightSleep", "soberTime", "eyeMoveTime", "sleepScore", "sleepEfficiency", "sleepAvgCtmp", "devTime", "stamp")
        ChannelDataClient.Kind.STRESS -> listOf("stress", "stressStatus", "rmssd", "lf", "hf", "lfHfRate", "sdnn", "devTime", "stamp")
        ChannelDataClient.Kind.OSA -> listOf("ahi", "ahiLevel", "odi", "odiScore", "minSpo2", "maxSpo2", "avgSpo2", "minHr", "maxHr", "avgHr", "minRri", "maxRri", "avgRri", "startTime", "endTime", "totalTime")
        ChannelDataClient.Kind.MOMENTUM -> listOf("momentum", "devTime", "devTimezone", "stamp", "macAddress")
        ChannelDataClient.Kind.RRI -> listOf("rris", "devTime", "devTimezone", "stamp", "macAddress")
    }

    /** 从输入框装配渠道参数；公钥按文档 §25 内置，无验证码字段。 */
    private fun channelConfig(): ChannelConfigLike = ChannelConfigLike(
        apiBaseUrl = etChApiBase.text.toString(),
        accessKey = etChAccessKey.text.toString(),
        accessSecret = etChAccessSecret.text.toString(),
        channelUsername = etChUser.text.toString(),
        channelPassword = etChPassword.text.toString(),
        phoneNumber = etChPhone.text.toString(),
        timeZone = etChTimeZone.text.toString().ifBlank { "Asia/Shanghai" },
        language = etChLanguage.text.toString().ifBlank { "zh" }
    )

    /** 把 UI 参数转成客户端配置；RSA 公钥内置于 CloudRsa，Token 由登录后内存持有。 */
    private data class ChannelConfigLike(
        val apiBaseUrl: String, val accessKey: String, val accessSecret: String,
        val channelUsername: String, val channelPassword: String,
        val phoneNumber: String, val timeZone: String, val language: String
    ) {
        fun toClientConfig(): ChannelDataClient.ChannelConfig = ChannelDataClient.ChannelConfig(
            apiBaseUrl, accessKey, accessSecret, channelUsername, channelPassword,
            phoneNumber, timeZone, language
        )
    }

    private fun channelLogin(button: Button) {
        val cfg = channelConfig()
        if (cfg.apiBaseUrl.isBlank() || cfg.accessKey.isBlank() || cfg.accessSecret.isBlank() ||
            cfg.channelUsername.isBlank() || cfg.channelPassword.isBlank()) {
            toast(L10n.t("请填写 API 地址、accessKey/accessSecret、渠道账号与密码", "Fill in API base, accessKey/secret, channel account and password"))
            return
        }
        channelClient = ChannelDataClient(cfg.toClientConfig())
        runAsyncAction(button, "渠道Token") { finish ->
            channelClient!!.login { ok, message ->
                appendLog("[渠道] $message")
                if (ok) {
                    // Token 仅存 ChannelDataClient 内存，不落盘、不回显。
                    val text = L10n.t("渠道 Token 已获取（仅内存）并用于渠道查询", "Channel token acquired in memory for channel queries")
                    setDockDetail(text)
                    toast(text)
                } else {
                    val text = L10n.t("获取失败：$message", "Failed: $message")
                    setDockDetail(text)
                    toast(text)
                }
                finish(ok)
            }
        }
    }

    private fun channelQuery(button: Button) {
        val cfg = channelConfig()
        if (cfg.phoneNumber.isBlank()) {
            toast(L10n.t("请输入用户唯一标识", "Enter the user ID"))
            return
        }
        val client = channelClient ?: ChannelDataClient(cfg.toClientConfig()).also { channelClient = it }
        // 渠道 Token 只能由「渠道账号 + 渠道密码 + accessKey/accessSecret」登录后内存换取，不再手填/落盘。
        if (!client.hasValidToken()) {
            toast(L10n.t("请先点击「获取渠道 Token」完成渠道认证", "Get the channel token first via channel auth"))
            return
        }
        val kind = ChannelDataClient.Kind.values()[spChKind.selectedItemPosition]
        val now = System.currentTimeMillis()
        val weekMs = 7L * 24 * 60 * 60 * 1000
        val start = etChStart.text.toString().trim().toLongOrNull() ?: (now - weekMs)
        val end = etChEnd.text.toString().trim().toLongOrNull() ?: now
        val dayText = etChDay.text.toString().trim()
        val day = if (dayText.isEmpty()) channelDate
                  else runCatching { LocalDate.parse(dayText) }.getOrElse {
                      toast(L10n.t("日期格式应为 yyyy-MM-dd", "Date must be yyyy-MM-dd"))
                      return
                  }
        val dayMillis = day.atStartOfDay(ZoneId.of(cfg.timeZone)).toInstant().toEpochMilli()
        val cursor = etChCursor.text.toString().trim().ifBlank { null }

        runAsyncAction(button, "渠道查询") { finish ->
            client.query(kind, start, end, dayMillis, cursor) { ok, text ->
                appendLog("[渠道查询] $text")
                if (ok) {
                    showChannelResult(kind.name, text)
                    // 满批时把新游标回填，便于一键续查
                    val next = Regex("游标=(\\d+)").find(text)?.groupValues?.get(1)
                    if (next != null) etChCursor.setText(next)
                } else {
                    val fail = L10n.t("查询失败：$text", "Query failed: $text")
                    setDockDetail(fail)
                    toast(fail)
                }
                finish(ok)
            }
        }
    }

    /**
     * 单项查询：只查 [kind]，结果按文档主字段逐项列出，写入该类的独立结果框，互不覆盖。
     * 列表类用起始/结束时间，睡眠/OSA 用查询日期，游标取上方 lastVersion（与下拉查询共用口径）。
     */
    private fun channelQuerySingle(
        kind: ChannelDataClient.Kind,
        button: Button,
        resultView: TextView
    ) {
        val cfg = channelConfig()
        if (cfg.phoneNumber.isBlank()) {
            toast(L10n.t("请输入用户唯一标识", "Enter the user ID"))
            return
        }
        val client = channelClient ?: ChannelDataClient(cfg.toClientConfig()).also { channelClient = it }
        if (!client.hasValidToken()) {
            val msg = L10n.t("失败：请先完成渠道认证获取 Token", "Failed: complete channel auth first")
            resultView.text = msg
            toast(msg)
            return
        }
        val now = System.currentTimeMillis()
        val weekMs = 7L * 24 * 60 * 60 * 1000
        val start = etChStart.text.toString().trim().toLongOrNull() ?: (now - weekMs)
        val end = etChEnd.text.toString().trim().toLongOrNull() ?: now
        val dayText = etChDay.text.toString().trim()
        val day = if (dayText.isEmpty()) channelDate else runCatching { LocalDate.parse(dayText) }.getOrElse {
            resultView.text = L10n.t("失败：日期应为 yyyy-MM-dd", "Failed: date must be yyyy-MM-dd")
            return
        }
        val dayMillis = day.atStartOfDay(ZoneId.of(cfg.timeZone)).toInstant().toEpochMilli()
        val cursor = etChCursor.text.toString().trim().ifBlank { null }

        val label = channelKindLabel(kind).first
        resultView.text = L10n.t("查询中…", "Querying…")
        runAsyncAction(button, "渠道查询·${label}") { finish ->
            client.queryRaw(kind, start, end, dayMillis, cursor) { ok, result, message ->
                appendLog("[渠道单项·$label] $message")
                if (ok && result != null) {
                    val detail = formatChannelSingleResult(result)
                    resultView.text = detail
                    setDockDetail("${L10n.t("渠道单项", "Channel single")}·$label\n${detail.take(600)}")
                    val next = Regex("游标=(\\d+)").find(message)?.groupValues?.get(1)
                    if (next != null) etChCursor.setText(next)
                } else {
                    val detail = L10n.t("失败：", "Failed: ") + message
                    resultView.text = detail
                    setDockDetail(detail)
                    toast(L10n.t("查询失败：$message", "Query failed: $message"))
                }
                finish(ok)
            }
        }
    }

    /** 按文档主字段把一类结果逐条、逐字段列出（单条一行「字段: 值」，多条空行分隔）。 */
    private fun formatChannelSingleResult(result: ChannelDataClient.QueryResult): String {
        val fields = channelKindMainFields(result.kind)
        val label = channelKindLabel(result.kind).first
        val sb = StringBuilder()
        sb.append(label).append(" · ").append(result.records.length()).append(L10n.t(" 条", " rows"))
        if (result.mayHaveMore) sb.append(L10n.t("（满批，可续查）", " (full page, can continue)"))
        if (!result.nextVersion.isNullOrBlank()) sb.append(" · ").append(L10n.t("游标", "cursor")).append("=").append(result.nextVersion)
        // 单项结果框只预览前若干条，避免大结果撑满屏幕；完整数据用下方「查询所选数据」查看原始 JSON
        val previewLimit = 20
        val total = result.records.length()
        val shown = minOf(total, previewLimit)
        for (i in 0 until shown) {
            val obj = result.records.optJSONObject(i)
            sb.append("\n\n").append("#").append(i + 1)
            if (obj == null) {
                sb.append(" ").append(result.records.opt(i))
                continue
            }
            var first = true
            for (field in fields) {
                if (!obj.has(field)) continue
                if (first) { sb.append("\n"); first = false } else sb.append("\n")
                sb.append(field).append(": ").append(obj.opt(field))
            }
            // 文档未列出的其他字段也保留，避免信息丢失
            val extra = obj.keys().asSequence().filter { it !in fields }.toList()
            if (extra.isNotEmpty()) {
                sb.append("\n").append(L10n.t("其他", "other")).append(": ")
                sb.append(extra.joinToString(", ") { "$it=${obj.opt(it)}" })
            }
        }
        if (total > shown) {
            sb.append("\n\n").append(L10n.t("…仅预览前 $shown 条（共 $total 条）；完整数据请用下方「查询所选数据」查看原始 JSON",
                "…previewing first $shown of $total rows; use Query Selected Data below for full JSON"))
        }
        if (total == 0) sb.append("\n").append(L10n.t("（无数据）", "(no data)"))
        return sb.toString()
    }

    /** 用结果弹窗展示渠道查询的 JSON。 */
    private fun showChannelResult(label: String, text: String) {
        setDockDetail(L10n.t(
            "渠道查询（$label）：结果已返回，详情见弹窗/日志",
            "Channel query ($label): result returned, see dialog/log"
        ))
        commandResultDialog.showText(
            L10n.t("渠道查询结果", "Channel query result"),
            label,
            text
        )
    }

    private fun clearChannelToken() {
        channelClient?.clearToken()
        etChCursor.setText("")
        appendLog("[渠道] 已清空渠道 Token 与游标；个人用户 Token 不受影响")
        val text = L10n.t("渠道 Token 已清空，个人 Token 不受影响", "Channel token cleared; personal token unchanged")
        setDockDetail(text)
        toast(text)
    }

    private fun showChannelDataGuide() {
        val body = L10n.t(
            "【两套认证互不混用】\n" +
                "· ① 个人用户：POST /api/auth/get-token-sdk，用「用户唯一标识 + 密码」RSA 加密换取 Token，请求头带 accessKey/accessSecret 做渠道认证；仅用于 SDK 绑定、设备绑定与健康数据上传。\n" +
                "· ② 渠道用户：POST /api/auth/get-channel-token，用「渠道账号 + 渠道密码」RSA 加密 + accessKey/accessSecret 换取 Token，仅用于查询平台健康数据结果。\n" +
                "· 右上角齿轮「常用配置」已按这两套体系分组；验证码 code/uuid 与 RSA 公钥已移除（公钥按 §25 内置），渠道 Token 由登录后内存持有、不落盘不显示。\n\n" +
                "【调用顺序】\n" +
                "· ① 在设置中填渠道 API 地址、accessKey、accessSecret、渠道账号/密码；本页字段自动回显，也可临时覆盖。\n" +
                "· ② 点「获取渠道 Token」完成渠道认证（Token 仅内存），再选数据类型、填用户唯一标识（与获取个人 Token 的 username 明文一致）与时间，点「查询所选数据」。列表类用起始/结束时间（13 位毫秒，留空=近 7 天）；osa/sleep 用查询日期（留空=今天）。rri 查询区间上限 24 小时。\n\n" +
                "【九类接口】\n" +
                "心率 hr-data、体温 temp-data、血氧 spo2-data、步数 step-data、睡眠 sleep-data、压力 stress-data、OSA osa-data、体动量 momentum-one-minute-data、RRI rri-ten-minute-data。\n\n" +
                "【游标】\n" +
                "返回满批（列表 1000 条 / 睡眠 10 条）时把结果里的游标回填到 lastVersion，可继续增量；osa 无游标。游标是服务端入库时间 stamp，按字符串比较避免精度丢失。\n\n" +
                "【安全】\n" +
                "Demo 为联调把设置保存在本机，但任何 Token、密钥、账号密码都不写日志。生产环境必须把渠道凭证放在可信服务端，由宿主渠道 App 获取 Token 后传给 SDK。",
            "【Two independent auth scopes】\n" +
                "· ① Personal user: POST /api/auth/get-token-sdk encrypts the user ID + password and sends accessKey/accessSecret as headers for channel auth; the token is only for SDK auth, device binding and raw health-data upload.\n" +
                "· ② Channel user: POST /api/auth/get-channel-token encrypts the channel account/password plus accessKey/accessSecret; the token is only for platform health-data result queries.\n" +
                "· The gear icon → Common settings groups these two scopes. Captcha code/uuid and the RSA public key are removed (key built in per §25); the channel token is held in memory after login, never stored or shown.\n\n" +
                "【Flow】\n" +
                "· ① Fill channel API base, accessKey/secret and channel account/password in settings; this page pre-fills them and allows temporary overrides.\n" +
                "· ② Tap Get channel token to complete channel auth (memory only), then pick a dataset, enter the user ID (same plaintext as the personal Token username) and time, then tap Query. List datasets use start/end (13-digit ms, blank = last 7 days); osa/sleep use a date (blank = today). rri is capped at 24 hours.\n\n" +
                "【Nine datasets】\n" +
                "hr, temp, spo2, step, sleep, stress, osa, momentum-one-minute, rri-ten-minute.\n\n" +
                "【Cursor】\n" +
                "On a full page (1000 rows / sleep 10), copy the returned cursor into lastVersion to continue; osa has no cursor. The cursor is the server stamp, compared as a string to avoid precision loss.\n\n" +
                "【Security】\n" +
                "The demo stores settings locally for debugging but never logs tokens, secrets or passwords. In production, keep channel credentials on a trusted backend and have the host App pass the channel token to the SDK."
        )
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("渠道数据获取说明", "Channel data access"))
            .setMessage(body)
            .setPositiveButton(L10n.t("知道了", "OK"), null)
            .show()
    }

    // ---------------------------------------------------------------------
    // 云端设备管理：复用 sleepCloudSettings()，不单独持有渠道密钥
    // ---------------------------------------------------------------------

    private fun requireCloudMac(): String? {
        val mac = connectedId
        if (mac == null) toast(L10n.t("请先连接戒指", "Connect a ring first"))
        return mac
    }

    private fun cloudBindDevice() = showCloudBindDialog()

    /** 云端绑定请求字段全部可手动修改，避免隐式使用睡眠页缓存或错误的有效期。 */
    private fun showCloudBindDialog() {
        val settings = sleepCloudSettings()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        val etMac = cloudDialogInput(
            container, L10n.t("devMac（设备 MAC，可手动修改）", "devMac (editable)"),
            "AA:BB:CC:DD:EE:FF", connectedId ?: "", InputType.TYPE_CLASS_TEXT
        )
        val etToken = cloudDialogInput(
            container, L10n.t("用户 Token", "User token"),
            L10n.t("Bearer 后面的完整 token", "Full token after Bearer"),
            settings.userToken, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )
        // appName 不再由 UI 配置：SDK 业务接口的租户归属标识由 Demo 内部固定。
        val effectiveAppName = settings.appName
        val etZone = cloudDialogInput(
            container, L10n.t("TimeZone（Java 时区 ID）", "TimeZone (Java zone ID)"),
            "Asia/Shanghai", settings.timeZone, InputType.TYPE_CLASS_TEXT
        )
        val spLang = languageSpinner(container, settings.language)
        val preview = TextView(this).apply {
            textSize = 11f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, dp(8), 0, 0)
        }
        container.addView(preview)

        fun refreshPreview() {
            preview.text = L10n.t(
                "请求：POST ${settings.apiBaseUrl}/api/system/sdk/devInfo/bindDevByMac\n" +
                    "Headers：Content-Type: application/json · Authorization: Bearer **** · TimeZone: ${etZone.text.toString().trim()} · My-Language: ${languageValue(spLang)}\n" +
                    "Body：{\"devMac\":\"${etMac.text.toString().trim().uppercase()}\"}\n" +
                    "上传 API 地址与 Token 有效期由 Demo 内部固定，界面不可见。",
                "POST ${settings.apiBaseUrl}/api/system/sdk/devInfo/bindDevByMac\n" +
                    "Headers: Content-Type: application/json · Authorization: Bearer **** · TimeZone: ${etZone.text.toString().trim()} · My-Language: ${languageValue(spLang)}\n" +
                    "Body: {\"devMac\":\"${etMac.text.toString().trim().uppercase()}\"}\n" +
                    "Upload API base and token validity are fixed internally and hidden from the UI."
            )
        }
        listOf(etMac, etZone).forEach { edit ->
            edit.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = refreshPreview()
                override fun afterTextChanged(s: android.text.Editable?) = Unit
            })
        }
        refreshPreview()

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("云端绑定戒指（手动核对字段）", "Cloud bind ring (verify fields)"))
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton(L10n.t("取消", "Cancel"), null)
            .setPositiveButton(L10n.t("确认绑定", "Bind"), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val mac = etMac.text.toString().trim().uppercase()
                if (!Regex("(?:[0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}").matches(mac)) {
                    toast(L10n.t("devMac 格式应为 AA:BB:CC:DD:EE:FF", "devMac must be AA:BB:CC:DD:EE:FF"))
                    return@setOnClickListener
                }
                val token = etToken.text.toString().trim()
                if (token.isEmpty() || token.any(Char::isWhitespace)) {
                    toast(L10n.t("请输入完整且无空格的用户 Token", "Enter a complete token without spaces"))
                    return@setOnClickListener
                }
                val zone = etZone.text.toString().trim().ifBlank { "Asia/Shanghai" }
                val validZone = runCatching { ZoneId.of(zone) }.isSuccess
                if (!validZone) {
                    toast(L10n.t("TimeZone 不是合法 Java 时区 ID", "TimeZone is not a valid Java zone ID"))
                    return@setOnClickListener
                }
                val edited = settings.copy(
                    userToken = token,
                    appName = effectiveAppName,
                    timeZone = zone,
                    language = languageValue(spLang)
                )
                saveSleepCloudConfigFromUi()
                CloudSession.saveLogin(token, settings.tokenMinutes, zone, edited.language, settings.apiBaseUrl)
                etSleepToken.setText(token)
                etSleepTimeZone.setText(zone)
                spSleepLanguage.setSelection(if (edited.language == "en") 1 else 0)
                dialog.dismiss()
                appendLog("[云端设备] 绑定 $mac · appName=${effectiveAppName}（内部固定）· TimeZone=$zone")
                SleepCloudClient(edited).bindDevice(mac) { ok, message ->
                    appendLog("[云端设备] $message")
                    profileOf(mac).bound = ok || profileOf(mac).bound
                    profileOf(mac).name = foundDevices[mac] ?: profileOf(mac).name
                    saveRingProfiles()
                    runOnUiThread { refreshDeviceButtonText(mac) }
                    toast(if (ok) message else L10n.t("绑定失败：$message", "Bind failed: $message"))
                }
            }
        }
        dialog.show()
    }

    /** My-Language 仅允许 zh / en 两个参数，分别对应中文与英文。 */
    private fun languageSpinner(container: LinearLayout, current: String): Spinner {
        container.addView(TextView(this).apply {
            text = "My-Language"
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 6, 0, 2)
        })
        val labels = arrayOf(
            L10n.t("zh（中文）", "zh (Chinese)"),
            L10n.t("en（英文）", "en (English)")
        )
        return Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, labels)
            setSelection(if (current.trim().equals("en", ignoreCase = true)) 1 else 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 4) }
            container.addView(this)
        }
    }

    private fun languageValue(spinner: Spinner): String =
        if (spinner.selectedItemPosition == 1) "en" else "zh"

    /** 常用配置分组标题：个人用户认证与渠道用户认证必须视觉上明确分开。 */
    private fun addConfigGroupTitle(container: LinearLayout, title: String) {
        container.addView(TextView(this).apply {
            text = title
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.ios_tint))
            setPadding(0, 12, 0, 4)
        })
    }

    private fun cloudDialogInput(
        container: LinearLayout,
        label: String,
        hint: String,
        value: String,
        inputType: Int
    ): EditText {
        container.addView(TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 6, 0, 2)
        })
        return EditText(this).apply {
            this.hint = hint
            setText(value)
            this.inputType = inputType
            textSize = 13f
            setTextColor(ContextCompat.getColor(context, R.color.ios_label))
            setHintTextColor(ContextCompat.getColor(context, R.color.ios_tertiary_label))
            setBackgroundResource(R.drawable.bg_input)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 4) }
            container.addView(this)
        }
    }

    /** 获取用户 Token：POST /api/auth/get-token-sdk，用户唯一标识 + 密码 + accessKey/accessSecret 渠道认证。 */
    private fun showAccountLoginDialog() {
        // 正式版不内置任何账号/密码，凭据由用户在输入框中自行填写；不写日志/SharedPreferences。
        val settings = sleepCloudSettings()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        container.addView(TextView(this).apply {
            text = L10n.t(
                "个人用户认证：POST /api/auth/get-token-sdk，用户唯一标识 + 密码换取 Token；请求头带 accessKey/accessSecret 完成渠道认证。",
                "Personal auth: POST /api/auth/get-token-sdk; user ID + password get a token, with accessKey/accessSecret headers for channel auth."
            )
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, 6, 0, 2)
        })

        val etLoginUrl = cloudDialogInput(
            container, L10n.t("认证地址", "Auth URL"),
            "https://api.longvon.com/api/auth/get-token-sdk",
            "https://api.longvon.com/api/auth/get-token-sdk",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        )
        val etUser = cloudDialogInput(
            container, L10n.t("用户唯一标识", "User ID"),
            L10n.t("与查询时的 username 明文一致", "Same plaintext as the query username"),
            CloudSession.phone(), InputType.TYPE_CLASS_TEXT
        )
        val etPass = cloudDialogInput(
            container, L10n.t("密码（用户唯一标识）", "Password (for user ID)"),
            L10n.t("本地 RSA 加密后发送，不写日志", "RSA encrypted locally; never logged"),
            CloudSession.userPassword(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )
        val etKey = cloudDialogInput(
            container, "accessKey", L10n.t("渠道访问标识，必填", "Channel ID, required"),
            CloudSession.channelAccessKey(), InputType.TYPE_CLASS_TEXT
        )
        val etSecret = cloudDialogInput(
            container, "accessSecret", L10n.t("渠道访问密钥，必填", "Channel secret, required"),
            CloudSession.channelAccessSecret(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )
        val etZone = cloudDialogInput(
            container, L10n.t("TimeZone（Java 时区 ID）", "TimeZone (Java zone ID)"),
            "Asia/Shanghai", settings.timeZone, InputType.TYPE_CLASS_TEXT
        )
        val spLang = languageSpinner(container, settings.language)
        container.addView(TextView(this).apply {
            text = L10n.t(
                "用户唯一标识与密码在本机用内置公钥做 RSA/ECB/PKCS1Padding 加密后发送，私钥只在服务端；不写入日志或偏好。\n" +
                    "accessKey/accessSecret 作为请求头做渠道认证；本接口不再需要 appName、tenantCode、验证码。\n" +
                    "expires_in 单位为分钟（10080 = 7 天）；绑定/上传 API 地址由 Demo 内部固定，不对外展示。",
                "User ID and password are encrypted locally with RSA/ECB/PKCS1Padding; the private key stays on the server. " +
                    "Never logged or persisted.\n" +
                    "accessKey/accessSecret are sent as headers for channel auth; appName, tenantCode and captcha are no longer needed.\n" +
                    "expires_in is in minutes (10080 = 7 days). Bind/upload API base is fixed internally and hidden from the UI."
            )
            textSize = 11f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, dp(8), 0, 0)
        })

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("账号密码登录（手动字段）", "Account/password login (manual fields)"))
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton(L10n.t("取消", "Cancel"), null)
            .setPositiveButton(L10n.t("登录并保存", "Login and save"), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val url = etLoginUrl.text.toString().trim()
                if (!url.startsWith("https://")) {
                    toast(L10n.t("登录地址必须以 https:// 开头", "Login URL must start with https://"))
                    return@setOnClickListener
                }
                val user = etUser.text.toString().trim()
                if (user.isEmpty()) {
                    toast(L10n.t("请输入用户唯一标识", "Enter the user ID"))
                    return@setOnClickListener
                }
                val password = etPass.text.toString()
                if (password.isEmpty()) {
                    toast(L10n.t("请输入密码", "Enter the password"))
                    return@setOnClickListener
                }
                val key = etKey.text.toString().trim()
                val secret = etSecret.text.toString().trim()
                if (key.isBlank() || secret.isBlank()) {
                    toast(L10n.t("请输入 accessKey 和 accessSecret", "Enter accessKey and accessSecret"))
                    return@setOnClickListener
                }
                val zone = etZone.text.toString().trim().ifBlank { "Asia/Shanghai" }
                if (runCatching { ZoneId.of(zone) }.isFailure) {
                    toast(L10n.t("TimeZone 不是合法 Java 时区 ID", "TimeZone is not a valid Java zone ID"))
                    return@setOnClickListener
                }
                val language = languageValue(spLang)
                dialog.dismiss()
                appendLog("[云端设备] 获取用户 Token · $url · accessKey=$key（密码不写日志）")
                SleepCloudClient(settings).getUserToken(
                    url, user, password, key, secret, zone, language
                ) { ok, message, minutes, detail ->
                    if (!ok) {
                        appendLog("[云端设备] 获取 Token 失败：$message")
                        toast(L10n.t("获取 Token 失败：$message", "Failed to get token: $message"))
                        return@getUserToken
                    }
                    val ttl = minutes ?: 10080
                    val masked = if (message.length <= 10) message else message.take(6) + "****" + message.takeLast(4)
                    CloudSession.saveLogin(message, ttl, zone, language, settings.apiBaseUrl)
                    if (::etSleepToken.isInitialized) etSleepToken.setText(message)
                    if (::etSleepTimeZone.isInitialized) etSleepTimeZone.setText(zone)
                    if (::spSleepLanguage.isInitialized) spSleepLanguage.setSelection(if (language == "en") 1 else 0)
                    val success = L10n.t(
                        "登录成功：$masked\n$detail\nToken 已保存到本机；上传地址由 Demo 内部固定。",
                        "Login succeeded: $masked\n$detail\nToken saved locally; upload API base is fixed internally."
                    )
                    appendLog("[云端设备] $success")
                    appendLog("[云端设备] Token 已写回云端绑定/上传配置，可继续执行云端绑定、解绑与数据上传")
                    androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle(L10n.t("登录成功", "Login succeeded"))
                        .setMessage(success)
                        .setPositiveButton(L10n.t("知道了", "OK"), null)
                        .show()
                }
            }
        }
        dialog.show()
    }

    /** 退出登录：只清本机 Token 会话，不解绑云端设备、不操作戒指。 */
    private fun logoutCloud() {
        val token = CloudSession.token()
        if (token.isBlank()) {
            toast(L10n.t("当前未登录，无需退出", "Not logged in"))
            return
        }
        val masked = if (token.length <= 10) token else token.take(6) + "****" + token.takeLast(4)
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("退出登录确认", "Confirm logout"))
            .setMessage(L10n.t(
                "将清除本机 Token（$masked）；云端设备绑定与戒指连接保持不变。其他需要 Token 的云端操作需重新登录。",
                "Clear local token ($masked). Cloud device binding and ring connection remain unchanged. Sign in again before other cloud operations."
            ))
            .setNegativeButton(L10n.t("取消", "Cancel"), null)
            .setPositiveButton(L10n.t("退出登录", "Log out")) { _, _ ->
                CloudSession.clearLogin()
                if (::etSleepToken.isInitialized) etSleepToken.setText("")
                appendLog("[云端设备] 已退出登录，本机 Token 已清除；云端设备绑定保持不变")
                toast(L10n.t("已退出登录，本机 Token 已清除", "Logged out; local token cleared"))
            }
            .show()
    }

    private fun cloudUnbindDevice() {
        val mac = requireCloudMac() ?: return
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("云端解绑确认", "Confirm cloud unbind"))
            .setMessage(L10n.t(
                "解除 $mac 的云端绑定？只清云端归属，不会断开戒指，也不会清除系统配对。",
                "Unbind $mac from cloud? Only clears cloud ownership; ring stays connected and system pairing remains."
            ))
            .setNegativeButton(L10n.t("取消", "Cancel"), null)
            .setPositiveButton(L10n.t("确认解绑", "Unbind")) { _, _ ->
                appendLog("[云端设备] 云端解绑 $mac")
                SleepCloudClient(sleepCloudSettings()).unbindDevice(mac) { ok, message ->
                    appendLog("[云端设备] $message")
                    val text = if (ok) message else L10n.t("解绑失败：$message", "Unbind failed: $message")
                    setDockDetail(text)
                    toast(text)
                }
            }.show()
    }

    /**
     * SDK 0.3.6 起提供、0.3.7 修复云端错误提示：从戒指读取历史并上传官方云端接口。
     * 选用项默认全开；任一类型失败不影响其余类型继续同步，结果统一汇总。
     */
    private fun showHistorySyncDialog() {
        val mac = requireCloudMac() ?: return
        if (historySyncBusy) {
            toast(L10n.t("历史同步正在进行中", "History sync is running"))
            return
        }
        val settings = sleepCloudSettings()
        if (settings.userToken.isBlank()) {
            toast(L10n.t("请先登录后获取 Token", "Sign in to get a token first"))
            return
        }
        val kinds = HistoryUploadKind.values()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(4), dp(20), dp(4))
        }
        val boxes = kinds.map { kind ->
            CheckBox(this).apply {
                text = L10n.t("${kind.label}\n${kind.description}", "${kind.label}\n${kind.description}")
                isChecked = true
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.ios_label))
                setPadding(0, dp(4), 0, dp(4))
            }.also { container.addView(it) }
        }
        container.addView(TextView(this).apply {
            text = L10n.t(
                "从戒指逐类读取历史并按官方接口上传。上传成功后不会自动删除戒指历史；单批超过 500 条会中止并提示分批。",
                "Read each history type from the ring and upload via the official API. Device history is never deleted automatically; batches over 500 rows are rejected."
            )
            textSize = 11f
            setTextColor(ContextCompat.getColor(context, R.color.ios_secondary_label))
            setPadding(0, dp(8), 0, 0)
        })
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("历史数据同步上传", "Sync ring history"))
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton(L10n.t("取消", "Cancel"), null)
            .setPositiveButton(L10n.t("开始同步", "Start sync")) { _, _ ->
                val selected = kinds.filterIndexed { index, _ -> boxes[index].isChecked }
                if (selected.isEmpty()) {
                    toast(L10n.t("请至少选择一项", "Select at least one item"))
                    return@setPositiveButton
                }
                startHistorySync(mac, settings, selected)
            }
            .show()
    }

    private fun startHistorySync(
        mac: String,
        settings: SleepCloudSettings,
        kinds: List<HistoryUploadKind>
    ) {
        val cloud = try {
            RingCloud(
                settings.apiBaseUrl.trim(),
                settings.appName.trim(),
                settings.timeZone.trim().ifBlank { "Asia/Shanghai" },
                settings.accessKey.trim(), settings.accessSecret.trim(),
                settings.appVersion,
                settings.language.trim().ifBlank { "zh" },
                15000
            ).also {
                it.setUserToken(settings.userToken.trim(), settings.tokenMinutes.coerceIn(1, 10080 * 10))
            }
        } catch (e: Exception) {
            toast(L10n.t("云端配置无效：${e.message}", "Invalid cloud settings: ${e.message}"))
            return
        }
        val name = foundDevices[mac] ?: ""
        historySyncBusy = true
        appendLog("[历史同步] 开始：${kinds.joinToString("、") { it.label }} · devMac=$mac")
        setDockDetail(L10n.t(
            "历史同步中：${kinds.joinToString("、") { it.label }} · devMac=$mac",
            "Syncing history: ${kinds.joinToString(", ") { it.label }} · devMac=$mac"
        ))
        manager.syncHistory(
            cloud = cloud,
            mac = mac,
            firmwareVersion = versionInfo.firmware,
            deviceName = name,
            kinds = kinds,
            progress = { message ->
                appendLog("[历史同步] $message")
                setDockDetail(L10n.t("历史同步：$message", "History sync: $message"))
            },
            done = { report ->
                profileOf(mac).uploaded += 1
                profileOf(mac).lastUploadResult = if (report.success) "OK" else "FAIL"
                profileOf(mac).bound = true
                saveRingProfiles()
                runOnUiThread { refreshDeviceButtonText(mac) }
                onHistorySyncDone(report)
            }
        )
    }

    private fun onHistorySyncDone(report: HistorySyncReport) {
        historySyncBusy = false
        val detail = "${report.summary()}\n合计 ${report.totalRows} 条上传记录"
        appendLog("[历史同步] 完成：${if (report.success) "全部成功" else "存在失败"}\n$detail")
        setDockDetail(L10n.t(
            "历史同步完成：${if (report.success) "全部成功" else "存在失败"}\n$detail",
            "History sync finished: ${if (report.success) "all succeeded" else "with failures"}\n$detail"
        ))
        if (report.success) {
            showSleepCloudResult(L10n.t("历史同步完成", "History sync complete"), detail)
        } else {
            toast(L10n.t("历史同步存在失败，详见日志", "History sync had failures; see log"))
        }
    }

    private fun removeSystemPairing() {
        val mac = requireCloudMac() ?: return
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("清除系统配对确认", "Confirm remove pairing"))
            .setMessage(L10n.t(
                "清除 $mac 的系统蓝牙配对？仅作用于系统配对表，不断开当前连接、不影响云端绑定。部分机型会拒绝该操作。",
                "Remove system Bluetooth pairing for $mac? Only affects the OS pairing table; does not disconnect or unbind in cloud. Some devices reject this."
            ))
            .setNegativeButton(L10n.t("取消", "Cancel"), null)
            .setPositiveButton(L10n.t("确认清除", "Remove")) { _, _ ->
                appendLog("[云端设备] 清除系统配对 $mac")
                manager.removePairing(mac) { err ->
                    val ok = err.isEmpty()
                    val message = if (ok) "系统配对已清除：$mac" else "清除失败：$err"
                    appendLog("[云端设备] $message")
                    setDockDetail(message)
                    toast(message)
                }
            }.show()
    }

    private fun queryFirmwarePath() {
        val version = versionInfo.firmware
            .takeIf { it !in listOf("", "未读取", "无数据") && !it.startsWith("读取失败") }
        if (version == null) {
            toast(L10n.t("请先读取戒指固件版本", "Read ring firmware version first"))
            return
        }
        val mac = requireCloudMac() ?: return
        appendLog("[云端设备] 查询固件升级包路径 version=$version devMac=$mac")
        SleepCloudClient(sleepCloudSettings()).queryFirmwarePath(mac, version) { ok, message ->
            appendLog("[云端设备] $message")
            val text = if (ok) message else L10n.t("查询失败：$message", "Query failed: $message")
            setDockDetail(text)
            toast(text)
        }
    }

    private fun showCloudDeviceGuide() {
        val body = L10n.t(
                "【官方接口（SDK_API对外接口文档 2026-11-15）】\n" +
                    "· 账号密码登录（参考 APP_API_DOC.md）：App 推荐 POST /dev-api/auth/mLogin（appName=MATEYOU、tenantCode=LF），" +
                    "SDK 兼容 POST /api/auth/get-token（appName=JM）。账号/密码在本机用内置公钥 RSA 加密后发送，密码不保存。\n" +
                    "· 个人账户登录入口在首页右上角齿轮「常用配置」的「① 个人用户认证」分组，点击「账号密码登录」；" +
                    "弹窗可手填登录地址、账号、密码、accessKey/accessSecret、appName、tenantCode、TimeZone；" +
                    "expires_in 按秒/分钟自动识别后写回个人配置。接口需服务端加入网关认证白名单。\n" +
                    "· 渠道商标识 appName：首页右上角齿轮「常用配置」中手动录入并保存在本机，绑定/上传共用；留空 SDK 直接拒绝。" +
                    "登录弹窗的 appName 默认取该配置，切换登录模式不再改写租户归属。\n" +
                    "· Token 持久化：登录后由 CloudSession 统一保存到本机，绑定/解绑/上传/OTA 查询均从 CloudSession.snapshot() 读取；" +
                    "「退出登录」只清本机 Token 与有效期，不解绑云端设备。\n" +
                    "· 绑定戒指：POST /api/system/sdk/devInfo/bindDevByMac，Body 仅 devMac；" +
                    "重复绑定不保证成功。Demo「云端绑定戒指」弹窗可手动核对 devMac、Token、有效期、appName、TimeZone、My-Language，并显示实际请求预览。\n" +
                    "· 健康数据上传：baseDataRecord/batchInsert（type=4 睡眠 / type=5 RRI）、" +
                    "血氧/体温/步数/OSA 五类，见睡眠监测模块。\n\n" +
                    "【渠道私有接口（官方文档未列，需向服务方确认后再用）】\n" +
                    "· 云端解绑：POST /api/system/sdk/devInfo/removeDev（渠道 SDK 专有路径）。\n" +
                    "· OTA 固件地址查询：POST /api/system/sdk/devInfo/firmware-update（渠道 SDK 专有路径），Header 带 devMac、Body 仅 versionNum。\n" +
                    "官方文档全文未包含解绑与固件升级接口；这两个按钮仅演示渠道 SDK 的调用方式，" +
                    "不保证在官方环境可用。SDK 不内置 DFU 烧录，Demo 不伪造升级成功。\n\n" +
                    "【本地操作】\n" +
                    "· 设备解绑：AA DE（设备动作模块）。\n" +
                    "· 清除系统配对：SDK removePairing() 走系统隐藏 API，仅清配对表，部分机型会拒绝。\n" +
                    "完整三段解绑：云端解绑（渠道私有） → 设备解绑 AA DE → 清除系统配对。",
                "【Official API (SDK_API doc 2026-11-15)】\n" +
                    "· Account/password login (per APP_API_DOC.md): App uses POST /dev-api/auth/mLogin " +
                    "(appName=MATEYOU, tenantCode=LF); SDK-compatible mode uses POST /api/auth/get-token (appName=JM). " +
                    "Account/password are RSA-encrypted locally with the built-in public key; password is never stored.\n" +
                    "· The personal login entry is in the gear icon (Common settings) -> \"① Personal user\" group. " +
                    "The dialog lets you edit login URL, account, password, accessKey/accessSecret, appName, " +
                    "tenantCode and TimeZone. expires_in is auto-detected as seconds/minutes and written back. " +
                    "The endpoint must be whitelisted on the gateway.\n" +
                    "· Tenant appName: enter it in the gear icon (Common settings) at the top right; it is saved locally and " +
                    "shared by bind/upload. Blank values are rejected by the SDK. The login dialog defaults to this config; " +
                    "switching login mode no longer overwrites the tenant identity.\n" +
                    "· Token persistence: login stores the token via CloudSession; bind/unbind/upload/OTA query all read " +
                    "CloudSession.snapshot(). Log out clears only the local token and TTL, not the cloud binding.\n" +
                    "· Cloud bind: POST /api/system/sdk/devInfo/bindDevByMac, body only devMac; " +
                    "repeated binding is not guaranteed to succeed. The bind dialog lets you edit devMac, token, TTL, " +
                    "appName, TimeZone and My-Language, and previews the exact request.\n" +
                    "· Health uploads: baseDataRecord/batchInsert (type=4 sleep / type=5 RRI) plus " +
                    "SpO2/temperature/steps/OSA; see the Sleep Monitoring module.\n\n" +
                    "【Channel-private endpoints (NOT in the official doc; confirm with the vendor)】\n" +
                    "· Cloud unbind: POST /api/system/sdk/devInfo/removeDev (channel SDK only).\n" +
                    "· OTA path query: POST /api/system/sdk/devInfo/firmware-update (channel SDK only).\n" +
                    "The official document contains no unbind or firmware-upgrade endpoint; these two buttons " +
                    "only demonstrate the channel SDK call and are not guaranteed to work on the official environment. " +
                    "The SDK has no DFU engine and the demo never fakes an upgrade.\n\n" +
                    "【Local actions】\n" +
                    "· Device unbind: AA DE (Device Actions module).\n" +
                    "· Remove system pairing: SDK removePairing() uses a hidden OS API; some devices reject it.\n" +
                    "Full three-step unbind: cloud unbind (private) -> device unbind AA DE -> remove system pairing."
        )
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("云端设备管理说明", "Cloud Device Management"))
            .setMessage(body)
            .setPositiveButton(L10n.t("知道了", "OK"), null)
            .show()
    }

    private fun showAdvancedGuide() {
        val body = L10n.t(
                "这些命令是 SDK 已实现、此前 Demo 未暴露的设备侧能力：\n" +
                    "· 删除历史：AA 62 + 类型，设备侧物理删除，不可恢复。\n" +
                    "· 停止 PPG：AA DC，关闭 PPG 采集。\n" +
                    "· PPG 文件列表：AA DB 01，真机可能返回 FE 拒绝帧。\n" +
                    "· OTA 后运动数据继承：AA 87，写入步数/公里/卡路里，不是固件升级传输。\n\n" +
                    "部分命令在真机上返回 FE 拒绝帧（功能未开启或固件不支持），属设备侧限制，不是 SDK 错误。",
                "Commands already implemented in the SDK but not previously exposed in the demo:\n" +
                    "· Delete history: AA 62 + type; irreversible on-device deletion.\n" +
                    "· Stop PPG: AA DC.\n" +
                    "· PPG file list: AA DB 01; may return FE rejected on real hardware.\n" +
                    "· Activity inherit after OTA: AA 87; writes steps/km/kcal, not firmware flashing.\n\n" +
                    "Some commands return FE rejected on real hardware (feature disabled or unsupported firmware); " +
                    "that is a device-side limitation, not an SDK error."
        )
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("高级命令说明", "Advanced Commands"))
            .setMessage(body)
            .setPositiveButton(L10n.t("知道了", "OK"), null)
            .show()
    }

    /** 读取 0x35 → 转换 type=4 → RingCloud 上传；网络动作在工作线程，按钮占用由 runAsyncAction 管理。 */
    private fun uploadSleepBase(button: Button) {
        val label = "上传睡眠基础数据"
        runAsyncAction(button, label) { finish ->
            val mac = connectedId
            if (mac == null) {
                toast(L10n.t("请先连接戒指", "Connect a ring first"))
                finish(false)
                return@runAsyncAction
            }
            val settings = sleepCloudSettings()
            manager.readSleepRawHistory { packets, error ->
                if (error != null || packets.isNullOrEmpty()) {
                    appendLog("[睡眠云] 读取睡眠原始历史失败：${error ?: "无数据"}")
                    toast(L10n.t("读取睡眠历史失败：$error", "Sleep history read failed: $error"))
                    finish(false)
                    return@readSleepRawHistory
                }
                appendLog("[睡眠云] 读取 ${packets.size} 包 0x35 历史，转换为 type=4 后上传")
                SleepCloudClient(settings).uploadBase(mac, packets, versionInfo.firmware) { ok, message ->
                    appendLog("[睡眠云] $message")
                    profileOf(mac).uploaded += 1
                    profileOf(mac).lastUploadResult = if (ok) "OK" else "FAIL"
                    profileOf(mac).bound = true
                    saveRingProfiles()
                    runOnUiThread { refreshDeviceButtonText(mac) }
                    if (ok) showSleepCloudResult(L10n.t("上传成功", "Upload OK"), message)
                    else toast(L10n.t("上传失败：$message", "Upload failed: $message"))
                    finish(ok)
                }
            }
        }
    }

    /** 通过业务后台代理查询指定日期睡眠报告；手机号来自输入框，渠道密钥不下发 App。 */
    private fun querySleepReport() {
        if (sleepQueryBusy) return
        val settings = sleepCloudSettings()
        val day = sleepDate
        val maskedPhone = if (settings.phonenumber.length > 4) {
            settings.phonenumber.take(2) + "****" + settings.phonenumber.takeLast(2)
        } else "****"
        appendLog(
            "[睡眠云] 查询 ${day} devTime=${SleepCloudClient.devTimeMillis(day)} " +
                "phone=$maskedPhone gateway=${settings.queryGateway}"
        )
        sleepQueryBusy = true
        btnSleepQuery.isEnabled = false
        SleepCloudClient(settings).querySleep(day) { ok, message ->
            sleepQueryBusy = false
            btnSleepQuery.isEnabled = true
            appendLog("[睡眠云] $message")
            if (ok) {
                showSleepCloudResult(L10n.t("睡眠报告", "Sleep Report"), message)
            } else {
                val text = L10n.t("查询失败：$message", "Query failed: $message")
                setDockDetail(text)
                toast(text)
            }
        }
    }

    private fun showSleepCloudResult(title: String, message: String) {
        setDockDetail("$title：${message.take(800)}")
        val textView = TextView(this).apply {
            text = message
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.ios_label))
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val scroll = ScrollView(this).apply { addView(textView) }
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(title)
            .setView(scroll)
            .setPositiveButton(L10n.t("知道了", "OK"), null)
            .create()
        DialogStyling.apply(dialog)
        dialog.show()
    }

    /**
     * OSA 独立监测模块说明：本模块每个按钮都直接调用现有 SDK 已实现的方法，
     * SDK 负责会话编排（epoch 防串扰、10h 自动关、断连清理），Demo 只做触发与展示。
     * 医学算法/报告不在 SDK，历史字段投影在 App 侧，报告由云端计算。
     */
    private fun showOsaSdkGuide() {
        val body = L10n.t(
            "【本模块可调的 SDK 方法（均为现有能力）】\n" +
                "· 开启OSA持续监测(10h)：SDK startOsaRealtime，内部组合 AA EE 00 + AA 85 01，" +
                "数据经实时包持续输出，默认 10 小时到点由 SDK 自动下发关闭。\n" +
                "· 停止OSA持续监测：SDK stopOsaRealtime，AA 85 02 + AA ED 00。\n\n" +
                "【结束原因回调】\n" +
                "· onOsaRealtimeEnd 回传 auto（到点自动关）/ manual（主动关）/ disconnected（断连）。\n\n" +
                "【实时输出字段（固件协议 §2.32，AA 85 00）】\n" +
                "· 共 4 项：心率 bpm、血氧 SpO₂、运动量 motion、PI 灌注指数（4 字节浮点）。\n" +
                "· 数据面板与动态图表完整显示 4 项：绿=HR、橙=SpO₂、紫=运动量、青=PI，各自按量纲归一化。\n" +
                "· 面板标题栏「全屏/窗口」可切换图表尺寸，便于实时查看；返回键先退出全屏。\n\n" +
                "【边界】\n" +
                "· SDK 不内置 OSA 医学算法与报告；历史字段投影在 App 侧，报告由云端计算。" +
                "OSA 持续监测期间实时包会持续回传，故本模块使用动态图表展示。",
            "【SDK methods callable here (all existing capabilities)】\n" +
                "· Start OSA monitor (10h): SDK startOsaRealtime, internally AA EE 00 + AA 85 01," +
                " data streams continuously via realtime packets, auto-stopped by SDK after 10 hours.\n" +
                "· Stop OSA monitor: SDK stopOsaRealtime, AA 85 02 + AA ED 00.\n\n" +
                "【End-reason callback】\n" +
                "· onOsaRealtimeEnd returns auto (timeout) / manual (stopped) / disconnected.\n\n" +
                "【Realtime fields (firmware protocol §2.32, AA 85 00)】\n" +
                "· Four values: HR bpm, SpO2, motion, and PI (perfusion index, 4-byte float).\n" +
                "· The data dock and live chart show all four: green=HR, orange=SpO2, purple=motion, cyan=PI, each normalized by its own unit.\n" +
                "· Use Full/Window in the dock title bar to resize the chart; Back exits fullscreen first.\n\n" +
                "【Boundary】\n" +
                "· The SDK has no built-in OSA medical algorithm or report; history field projection is app-side," +
                " reports are computed in the cloud. Realtime packets stream continuously during OSA monitoring," +
                " so this module uses the live chart."
        )
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("OSA功能与SDK说明", "OSA Features & SDK Notes"))
            .setMessage(body)
            .setPositiveButton(L10n.t("知道了", "OK"), null)
            .create()
        DialogStyling.apply(dialog)
        dialog.show()
    }

    /**
     * 睡眠数据与报告说明：设备端只给原始历史，Demo 负责转换为 type=4 并上传，
     * 分期/评分/AI 报告由云端算法异步生成后再通过业务后台查询。
     */
    private fun showSleepDataGuide() {
        val body = L10n.t(
            "【设备端】\n" +
                "· 睡眠历史条数：AA 62 00 应答的 sleep 字段，仅表示原始记录条数。\n" +
                "· 睡眠原始历史：AA 61 35 读取 type=0x35 原始体动＋心率，SDK 多包收齐后一次性返回。\n" +
                "· 检测开关：AA 66 00 读取第 5 位 sleep；开启/关闭保留其余 6 位后写回并复核。\n\n" +
                "【Demo 上传】\n" +
                "· 把 0x35 的 14 字节业务头 + N×4 字节小端样本转换为 type=4 基础数据；" +
                "dataValue 高 8 位静息心率、低 24 位体动量。\n" +
                "· POST /api/system/baseDataRecord/batchInsert；Token 决定用户，devMac 决定设备，不传手机号。\n" +
                "· 上传成功仅代表受理，云端算法异步完成，不立即生成报告。\n\n" +
                "【报告查询】\n" +
                "· 手机号手工输入，日期控件选择某天；查询条件为 phonenumber + devTime（当天 00:00 的 13 位毫秒串）。\n" +
                "· App 调业务后台代理，后台用渠道密钥调 sleep-data；渠道密钥不下发 App。\n" +
                "· 单次最多 10 条，后台代理已用 lastVersion 合并分页。\n\n" +
                "【边界】\n" +
                "Demo 不本地推算深睡/浅睡时长；所有健康结论以云端 sleep-data 返回为准。",
            "【On-device】\n" +
                "· Sleep history count: the sleep field of AA 62 00, raw record count only.\n" +
                "· Sleep raw history: AA 61 35 reads type=0x35 raw motion + heart rate; SDK reassembles all packets.\n" +
                "· Detection switch: AA 66 00 reads the 5th bit (sleep); on/off preserves the other 6 bits and verifies.\n\n" +
                "【Demo upload】\n" +
                "· Converts the 14-byte header + N×4-byte little-endian samples into type=4 rows; " +
                "dataValue packs resting HR in the high 8 bits and motion in the low 24 bits.\n" +
                "· POST /api/system/baseDataRecord/batchInsert; token identifies the user, devMac the device; no phone number.\n" +
                "· Upload success only means accepted; cloud computation is asynchronous.\n\n" +
                "【Report query】\n" +
                "· Enter the phone manually and pick a date; query uses phonenumber + devTime (13-digit ms at local 00:00).\n" +
                "· The app calls your backend proxy; the backend holds channel keys and calls sleep-data.\n" +
                "· The API returns at most 10 rows per page; the proxy merges pages by lastVersion.\n\n" +
                "【Boundary】\n" +
                "The Demo never infers sleep stages locally; health results come only from cloud sleep-data."
        )
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(L10n.t("睡眠数据与报告说明", "Sleep Data & Report Notes"))
            .setMessage(body)
            .setPositiveButton(L10n.t("知道了", "OK"), null)
            .show()
    }

    // ---------------------------------------------------------------------
    // 悬浮日志终端按钮
    // ---------------------------------------------------------------------

    /**
     * 日志按钮作为 FrameLayout 覆盖层固定在屏幕上，不随 ScrollView 滚动。
     * 手势区分：位移小于阈值视为点击（打开日志窗口）；拖动时实时更新 translation，
     * 松手后水平方向吸附到最近的左右边缘，垂直方向靠近上下边缘时吸附，否则只做边界钳制。
     */
    private fun setupFloatingLogButton() {
        val root = findViewById<FrameLayout>(R.id.rootContainer)
        val edge = (12 * resources.displayMetrics.density).toFloat()
        val snapThreshold = 56 * resources.displayMetrics.density
        var downX = 0f
        var downY = 0f
        var startTx = 0f
        var startTy = 0f
        var baseX = 0f
        var baseY = 0f

        btnOpenLog.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    logButtonMoved = false
                    downX = event.rawX
                    downY = event.rawY
                    startTx = v.translationX
                    startTy = v.translationY
                    // 记录不带 translation 的原始位置，用于把目标坐标换算回 translation
                    baseX = v.x - startTx
                    baseY = v.y - startTy
                    v.animate().cancel()
                    v.alpha = 0.9f
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (abs(dx) > 6f || abs(dy) > 6f) logButtonMoved = true
                    if (logButtonMoved) {
                        val minTx = edge - baseX
                        val maxTx = root.width.toFloat() - edge - v.width - baseX
                        val minTy = edge - baseY
                        val maxTy = root.height.toFloat() - edge - v.height - baseY
                        // min/max 是 translation 的边界，这里必须换算成坐标差，不能直接把绝对坐标赋给 translation
                        val nextX = (baseX + startTx + dx).coerceIn(minTx, maxTx)
                        val nextY = (baseY + startTy + dy).coerceIn(minTy, maxTy)
                        v.translationX = nextX - baseX
                        v.translationY = nextY - baseY
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = 1f
                    if (event.actionMasked == MotionEvent.ACTION_UP && !logButtonMoved) {
                        terminalLog.show()
                    } else if (logButtonMoved) {
                        val centerX = v.x + v.width / 2f
                        val targetLeft = if (centerX < root.width / 2f) edge
                        else root.width.toFloat() - edge - v.width
                        val topLimit = edge
                        val bottomLimit = root.height.toFloat() - edge - v.height
                        val targetTop = when {
                            v.y - topLimit < snapThreshold -> topLimit
                            bottomLimit - v.y < snapThreshold -> bottomLimit
                            else -> v.y.coerceIn(topLimit, bottomLimit)
                        }
                        v.animate()
                            .translationX(targetLeft - baseX)
                            .translationY(targetTop - baseY)
                            .setDuration(180)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                    }
                    true
                }
                else -> false
            }
        }
    }

    // ---------------------------------------------------------------------
    // 日志与提示
    // ---------------------------------------------------------------------

    private fun appendLog(msg: String) {
        terminalLog.append(msg)
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    /** 纯 UI 演示：用模拟进度包验证弹窗渲染，不依赖真实戒指 */
    private fun demoMeasureDialog() {
        val label = "心率 getHeartRate（演示）"
        val handler = mainHandler
        measureDialog.showMeasuring(label)
        val progressPackets = listOf(
            com.v19.ring.RingPacket(0x59, 0, listOf(0xAA, 0x59), kind = "heartRate", status = "noData"),
            com.v19.ring.RingPacket(0x59, 0, listOf(0xAA, 0x59), kind = "heartRate", status = "noData"),
            com.v19.ring.RingPacket(0x59, 0, listOf(0xAA, 0x59), kind = "heartRate", status = "noData")
        )
        progressPackets.forEachIndexed { i, p ->
            handler.postDelayed({ measureDialog.onProgress(p) }, (i + 1) * 1500L)
        }
        handler.postDelayed({
            val result = com.v19.ring.RingPacket(
                0x59, 0, listOf(0xAA, 0x59, 0, 78, 95), kind = "heartRate", status = "measurement"
            ).apply {
                values["bpm"] = 78.0
                values["confidence"] = 95.0
            }
            measureDialog.showResult(label, listOf(result), null)
        }, 8000L)
    }

    /** 异常码演示：用 AAR 里的 RingProtocol 解析器解码 12 个异常码，验证 status/errorCode/errorName。 */
    private fun demoErrorCodes() {
        val codes = listOf(243, 244, 245, 246, 247, 248, 250, 251, 252, 253, 254, 255)
        val proto = com.v19.ring.RingProtocol
        val cfg = com.v19.ring.RingConfig.fromJson(assets.open("ring-config.json").bufferedReader().use { it.readText() })
        appendLog("[异常码演示] 用 AAR 解析器解码 12 个异常码：")
        codes.forEach { code ->
            // 心率回包：AA 59 00 <code> <confidence>，状态字节为 byte[3]
            val bytes = listOf(0xAA, 0x59, 0x00, code, 0x50)
            val p = proto.decode(bytes, cfg)
            appendLog("[异常码] code=$code status=${p.status} errorCode=${p.values["errorCode"]?.toInt()} errorName=${p.errorName} 含bpm=${p.values.containsKey("bpm")}")
        }
        val frames249 = mapOf(
            "心率" to listOf(0xAA, 0x59, 0x00, 0xF9, 0x50),
            "血氧" to listOf(0xAA, 0x5A, 0x00, 0xF9, 0x50),
            "呼吸率" to listOf(0xAA, 0x5C, 0x00, 0xF9, 0x50),
            "体温" to listOf(0xAA, 0x51, 0x00, 0x00, 0xF9),
            "快检" to listOf(0xAA, 0xD6, 0x00, 0xF9, 0x00, 0x00)
        )
        frames249.forEach { (name, bytes) ->
            val p = proto.decode(bytes, cfg)
            appendLog("[249] $name status=${p.status} measurementStatus=${p.values["measurementStatus"]?.toInt()} 含读数=${p.values.keys.filter { it != "measurementStatus" && it != "confidence" && it != "motion" }}")
        }
    }

    /** 249 进度演示：连续“功能正常、测量中”包只推进弹窗，不显示 249 读数；最后落到真实值。 */
    private fun demo249Progress() {
        val label = "心率 getHeartRate（249 进度演示）"
        val cfg = com.v19.ring.RingConfig.fromJson(assets.open("ring-config.json").bufferedReader().use { it.readText() })
        val progress = com.v19.ring.RingProtocol.decode(listOf(0xAA, 0x59, 0x00, 0xF9, 0x50), cfg)
        appendLog("[249演示] 解析结果 status=${progress.status} measurementStatus=${progress.values["measurementStatus"]?.toInt()} 含bpm=${progress.values.containsKey("bpm")}")
        val handler = mainHandler
        measureDialog.showMeasuring(label)
        repeat(4) { i -> handler.postDelayed({ measureDialog.onProgress(progress) }, (i + 1) * 1200L) }
        handler.postDelayed({
            val result = com.v19.ring.RingProtocol.decode(listOf(0xAA, 0x59, 0x00, 78, 0x50), cfg)
            measureDialog.showResult(label, listOf(result), null)
        }, 6500L)
    }

    // ---------------------------------------------------------------------
    // 模块化导航 / 数据面板 / 中英文切换
    // ---------------------------------------------------------------------

    private fun bindModuleNavigation() {
        findViewById<TextView>(R.id.btnBackDashboard).setOnClickListener { backToDashboard() }
        findViewById<ImageButton>(R.id.btnLanguage).setOnClickListener { toggleLanguage() }
        findViewById<ImageButton>(R.id.btnHeaderLog).setOnClickListener { terminalLog.show() }
        findViewById<ImageButton>(R.id.btnHeaderConfig).setOnClickListener { showCommonConfigDialog() }
        // 首页页眉右侧图标：与二级页同款语言/日志/配置入口（原首页底部文字按钮已移除）。
        findViewById<ImageButton>(R.id.btnDashLangIcon).setOnClickListener { toggleLanguage() }
        findViewById<ImageButton>(R.id.btnDashLogIcon).setOnClickListener { terminalLog.show() }
        findViewById<ImageButton>(R.id.btnDashConfigIcon).setOnClickListener { showCommonConfigDialog() }
        val dockToggle = findViewById<TextView>(R.id.btnDockToggle)
        dockToggle.setOnClickListener {
            // 折叠前先退出全屏，避免高度互相覆盖。
            if (chartFullscreen) exitChartFullscreen()
            dockExpanded = !dockExpanded
            dockBody.visibility = if (dockExpanded) android.view.View.VISIBLE else android.view.View.GONE
            val lp = dataDock.layoutParams
            lp.height = if (dockExpanded) dp(260) else dp(42)
            dataDock.layoutParams = lp
            dockToggle.text = if (dockExpanded) "▾" else "▴"
        }
        findViewById<TextView>(R.id.btnChartFullscreen).setOnClickListener {
            toggleChartFullscreen()
        }
    }

    /** 数据面板全屏/窗口切换：只改布局，不重建页面或触碰 BLE 会话。 */
    private fun toggleChartFullscreen() {
        if (chartFullscreen) exitChartFullscreen() else enterChartFullscreen()
    }

    private fun enterChartFullscreen() {
        val header = findViewById<android.view.View>(R.id.moduleHeader)
        val scroll = findViewById<ScrollView>(R.id.pageScroll)
        val dockLp = dataDock.layoutParams as LinearLayout.LayoutParams
        val chartLp = chartView.layoutParams as LinearLayout.LayoutParams
        val detailLp = tvDockDetail.layoutParams as LinearLayout.LayoutParams
        savedDockHeight = dockLp.height
        savedDockMargins = intArrayOf(dockLp.leftMargin, dockLp.topMargin, dockLp.rightMargin, dockLp.bottomMargin)
        savedDockPadding = intArrayOf(dataDock.paddingLeft, dataDock.paddingTop, dataDock.paddingRight, dataDock.paddingBottom)
        savedChartHeight = chartLp.height
        savedDetailHeight = detailLp.height
        savedDetailWeight = detailLp.weight
        savedScrollVisibility = scroll.visibility
        savedHeaderVisibility = header.visibility

        chartFullscreen = true
        dockExpanded = true
        dockBody.visibility = android.view.View.VISIBLE
        findViewById<TextView>(R.id.btnDockToggle).text = "▾"
        header.visibility = android.view.View.GONE
        scroll.visibility = android.view.View.GONE
        dockLp.height = LinearLayout.LayoutParams.MATCH_PARENT
        dockLp.setMargins(0, 0, 0, 0)
        dataDock.layoutParams = dockLp
        // 页眉隐藏后由面板顶替状态栏区域：把状态栏/挖孔高度转成面板上内边距，
        // 保证「数据面板 / 窗口 / 折叠」标题栏不被系统状态栏盖住。
        val topInset = (header.paddingTop - dp(12)).coerceAtLeast(0)
        dataDock.setPadding(
            savedDockPadding[0], topInset, savedDockPadding[2], savedDockPadding[3]
        )
        // 详情文本固定高度，剩余空间全部给图表。
        detailLp.height = LinearLayout.LayoutParams.WRAP_CONTENT
        detailLp.weight = 0f
        tvDockDetail.layoutParams = detailLp
        chartLp.height = 0
        chartLp.weight = 1f
        chartView.layoutParams = chartLp
        updateFullscreenButtonText()
        chartView.invalidate()
        appendLog("[数据面板] 已切换全屏图表，四色曲线：HR/SpO₂/运动量/PI")
    }

    private fun exitChartFullscreen() {
        if (!chartFullscreen) return
        val header = findViewById<android.view.View>(R.id.moduleHeader)
        val scroll = findViewById<ScrollView>(R.id.pageScroll)
        val dockLp = dataDock.layoutParams as LinearLayout.LayoutParams
        val chartLp = chartView.layoutParams as LinearLayout.LayoutParams
        val detailLp = tvDockDetail.layoutParams as LinearLayout.LayoutParams
        dockLp.height = savedDockHeight
        dockLp.setMargins(savedDockMargins[0], savedDockMargins[1], savedDockMargins[2], savedDockMargins[3])
        dataDock.layoutParams = dockLp
        dataDock.setPadding(
            savedDockPadding[0], savedDockPadding[1], savedDockPadding[2], savedDockPadding[3]
        )
        detailLp.height = savedDetailHeight
        detailLp.weight = savedDetailWeight
        tvDockDetail.layoutParams = detailLp
        chartLp.height = savedChartHeight
        chartLp.weight = 0f
        chartView.layoutParams = chartLp
        header.visibility = savedHeaderVisibility
        scroll.visibility = savedScrollVisibility
        chartFullscreen = false
        updateFullscreenButtonText()
        chartView.invalidate()
        appendLog("[数据面板] 已恢复窗口模式")
    }

    private fun updateFullscreenButtonText() {
        findViewById<TextView>(R.id.btnChartFullscreen).text =
            L10n.t(if (chartFullscreen) "窗口" else "全屏", if (chartFullscreen) "Window" else "Full")
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (chartFullscreen) exitChartFullscreen() else super.onBackPressed()
    }

    /** 首页模块卡片：按三大类分组，每组一个标题 + 组内模块卡片进入各自二级页面。 */
    private fun buildDashboardCards() {
        dashboardCards.removeAllViews()
        // 六个调试阶段分组；卡片编号直接取模块 no，与二级页 section 标题、帮助目录三处一致。
        navGroups.forEach { group ->
            val hasVisible = modules.any { it.group == group.id && !it.onDashboard && !it.hiddenOnDashboard }
            if (!hasVisible) return@forEach
            // 阶段标题：tint 色加粗，与模块卡片形成明确的层级，工程人员可按阶段顺序操作。
            val header = TextView(this).apply {
                text = "${L10n.t(group.zh, group.en)}\n${L10n.t(group.descZh, group.descEn)}"
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.ios_tint))
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(4), dp(14), dp(4), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            dashboardCards.addView(header)

            modules.forEachIndexed { index, m ->
                if (m.group != group.id) return@forEachIndexed
                // 会话控制已常驻首页，不在导航重复生成入口。
                if (m.onDashboard || m.hiddenOnDashboard) return@forEachIndexed
                val card = TextView(this).apply {
                    text = "%s  %s\n%s".format(m.no, L10n.t(m.zh, m.en), L10n.t(m.descZh, m.descEn))
                    textSize = 15f
                    setTextColor(ContextCompat.getColor(context, R.color.ios_label))
                    background = GlassMaterialDrawable(this, GlassVariant.CARD)
                    elevation = 2f * resources.displayMetrics.density
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { openModule(index) }
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(0, 0, 0, 10) }
                }
                dashboardCards.addView(card)
            }
        }
    }

    private fun openModule(index: Int) {
        if (index !in modules.indices) return
        // 会话控制常驻首页，不提供二级页
        if (modules[index].onDashboard) return
        exitChartFullscreen()
        currentModule = index
        val m = modules[index]
        dashboard.visibility = android.view.View.GONE
        modulePage.visibility = android.view.View.VISIBLE
        tvModuleTitle.text = L10n.t(m.zh, m.en)
        allSectionIds.forEach { id ->
            findViewById<LinearLayout>(id).visibility =
                if (id in m.sections) android.view.View.VISIBLE else android.view.View.GONE
        }
        // 连续数据模块显示动态图表；单次数据模块显示详情文本
        chartView.visibility = if (m.stream) android.view.View.VISIBLE else android.view.View.GONE
        findViewById<TextView>(R.id.btnChartFullscreen).visibility =
            if (m.stream) android.view.View.VISIBLE else android.view.View.GONE
        if (m.stream) tvDockDetail.text = lastDockDetail else chartView.clear()
        findViewById<android.widget.ScrollView>(R.id.pageScroll).scrollTo(0, 0)
        val sdkLabel = when {
            R.id.sectionOsa in m.sections -> "startOsaRealtime"
            m.stream -> "开启实时流 startRealtime"
            R.id.sectionVersion in m.sections -> "版本详情"
            else -> "设备信息 getDeviceInfo"
        }
        showSdkInfo(sdkLabel)
        appendLog("[模块] ${L10n.t(m.zh, m.en)}")
        // 进入 OSA 页且戒指连接时，先向戒指查真实 OSA 模式再定按钮可用性。
        // 不用 isOsaRealtimeActive 作唯一判据：设备可能被其它主机改写模式、或 App 重启后会话丢失。
        if (R.id.sectionOsa in m.sections) refreshOsaModeFromDevice()
    }

    /**
     * 进入 OSA 页时读取设备真实模式并据以设置按钮态。
     * 查询成功 → 以设备真实态为准；查询失败 → 降级到 SDK 会话态并如实记录，不把"查不到"当成"已关闭"。
     */
    private fun refreshOsaModeFromDevice() {
        if (connectedId == null || !hasPermissions()) {
            appendLog("[OSA] 未连接或无权限，跳过设备模式查询")
            osaDeviceModeKnown = false
            osaRealtimeOn = manager.osaSessionActive
            refreshCommandButtons()
            return
        }
        manager.queryOsaMode { on, error ->
            runOnUiThread {
                if (error == null && on != null) {
                    osaDeviceModeKnown = true
                    osaRealtimeOn = on
                    appendLog("[OSA] 设备真实模式=${if (on) "开启" else "未开启"}，按钮已按设备态刷新")
                } else {
                    osaDeviceModeKnown = false
                    osaRealtimeOn = manager.osaSessionActive
                    appendLog("[OSA] 设备模式查询失败(${error ?: "无结果"})，已降级到 SDK 会话态=${osaRealtimeOn}")
                }
                refreshCommandButtons()
            }
        }
    }

    private fun backToDashboard() {
        exitChartFullscreen()
        currentModule = -1
        findViewById<TextView>(R.id.btnChartFullscreen).visibility = android.view.View.GONE
        modulePage.visibility = android.view.View.GONE
        dashboard.visibility = android.view.View.VISIBLE
        renderStatusText()
        renderVersionSummary()
    }

    /** 不触发系统 locale 切换，避免 Activity recreate 断开 BLE 会话。 */
    private fun toggleLanguage() {
        L10n.setLanguage(this, if (L10n.isEn) "zh" else "en")
        applyLocalizedUi()
        toast(L10n.t("已切换为中文", "Switched to English"))
    }

    /** 切换语言后原地刷新所有可见文案，不重建按钮引用。 */
    private fun applyLocalizedUi() {
        tvDashHeaderTitle.text = L10n.t("MATEYOU · 开发者工作台", "MATEYOU · Developer Workbench")
        // SDK 版本从帮助文档资源（唯一真相源）动态读取，避免硬编码与发版版本脱节。
        val sdkLabel = helpRepo.sdkVersion.ifBlank { versionInfo.sdkVersion }.ifBlank { "--" }
        tvDashSubtitle.text = L10n.t(
            "SDK $sdkLabel · 六阶段调试流程 · 四端蓝牙开关 · 调用追踪",
            "SDK $sdkLabel · six-stage debug flow · cross-platform Bluetooth switch · call tracing"
        )
        tvDashModulesLabel.text = L10n.t("调试流程 · 按阶段顺序操作", "DEBUG FLOW · follow stage order")
        tvDashHint.text = L10n.t(
            "建议顺序：01 连接戒指 → 02 识别设备 → 03 采集数据 → 04 查历史 → 05 设备控制 → 06 平台对接。" +
                "每个按钮右侧「?」可查 SDK 调用与命令字；底部数据面板展示原始回包与图表。",
            "Suggested flow: 01 connect → 02 identify → 03 acquire → 04 history → 05 control → 06 platform. " +
                "Tap ? beside each button for SDK call & command bytes; the data panel shows raw packets and charts."
        )
        // 页眉图标按钮：语言状态通过内容描述告知读屏与无障碍用户（首页与二级页共用同一份描述）。
        findViewById<ImageButton>(R.id.btnLanguage).contentDescription = if (L10n.isEn) {
            "Switch language (current: English)"
        } else {
            "切换语言（当前中文）"
        }
        findViewById<ImageButton>(R.id.btnHeaderLog).contentDescription =
            L10n.t("打开日志终端", "Open log terminal")
        findViewById<ImageButton>(R.id.btnDashLangIcon).contentDescription =
            findViewById<ImageButton>(R.id.btnLanguage).contentDescription
        findViewById<ImageButton>(R.id.btnDashLogIcon).contentDescription =
            L10n.t("打开日志终端", "Open log terminal")
        val configDescription = L10n.t("常用配置", "Common settings")
        findViewById<ImageButton>(R.id.btnHeaderConfig).contentDescription = configDescription
        findViewById<ImageButton>(R.id.btnDashConfigIcon).contentDescription = configDescription
        tvDockTitle.text = L10n.t("数据面板", "DATA PANEL")
        btnOpenLog.text = L10n.t("日志终端", "Log Terminal")
        allButtons.forEach { it.button.text = L10n.label(it.label) }
        updateSleepDateButton()
        sectionTitleViews.forEach { (zh, tv) -> tv.text = styledSectionTitle(zh) }
        findViewById<TextView>(R.id.tvModuleHint).text = L10n.t(
            "每个按钮右侧「?」查看 SDK 调用说明；数据详情与动态图表显示在底部面板。",
            "Tap \"?\" beside each button for SDK call details; the bottom panel shows data and live charts."
        )
        buildDashboardCards()
        if (currentModule >= 0) {
            tvModuleTitle.text = L10n.t(modules[currentModule].zh, modules[currentModule].en)
        }
        renderStatusText()
        renderVersionSummary()
        renderSerialLine()
        localizeDeviceAndBattery()
        if (lastSdkLabel.isNotBlank()) showSdkInfo(lastSdkLabel)
        else tvDockSdk.text = L10n.t("SDK: --", "SDK: --")
        tvDockDetail.text = lastDockDetail
        chartView.emptyText = L10n.t("等待实时数据…", "Waiting for stream data...")
        chartView.motionLabel = L10n.t("运动量", "Motion")
        chartView.greenLabel = L10n.t("绿光 AC", "Green AC")
        updateFullscreenButtonText()
        chartView.invalidate()
        buildLegend()
    }

    /** 设备/电量文本由多处异步回调写入，切换语言时按前缀就地改写。 */
    private fun localizeDeviceAndBattery() {
        val dev = tvDevice.text.toString()
        var devSuffix = dev.removePrefix("设备：").removePrefix("Device: ")
        if (L10n.isEn) {
            devSuffix = devSuffix.replace("已连接", "Connected")
                .replace("未连接", "Not connected")
                .replace("中止测量中…", "Aborting measurement...")
        } else {
            devSuffix = devSuffix.replace("Not connected", "未连接")
                .replace("Connected", "已连接")
                .replace("Aborting measurement...", "中止测量中…")
        }
        tvDevice.text = L10n.t("设备：$devSuffix", "Device: $devSuffix")
        val bat = tvBattery.text.toString()
        var batSuffix = bat.removePrefix("电量：").removePrefix("Battery: ")
        if (L10n.isEn) {
            batSuffix = batSuffix.replace("充电中", "Charging")
                .replace("未充电", "Not charging").replace("状态?", "Unknown")
        } else {
            batSuffix = batSuffix.replace("Not charging", "未充电")
                .replace("Charging", "充电中").replace("Unknown", "状态?")
        }
        tvBattery.text = L10n.t("电量：$batSuffix", "Battery: $batSuffix")
        tvDashBattery.text = tvBattery.text
    }

    private fun renderStatusText() {
        val text = L10n.t("状态：$lastStatusLabel", "Status: ${statusEn(lastStatusLabel)}")
        tvStatus.text = text
        tvDashStatus.text = text
        // 状态栏增加已连接戒指的蓝牙名称 + MAC（与 tvDevice / 串码行同源取值）：
        // 蓝牙名优先本次扫描记录，其次系统 BluetoothDevice.name，最后回退 MAC。
        val mac = connectedId
        val deviceLine = if (mac != null) {
            val name = foundDevices[mac] ?: systemDeviceName(mac) ?: mac
            L10n.t("设备：$name [$mac]", "Device: $name [$mac]")
        } else {
            L10n.t("设备：未连接", "Device: Not connected")
        }
        tvDashDevice.text = deviceLine
    }

    private fun statusEn(zh: String): String = when (zh) {
        "已连接" -> "Connected"
        "未初始化" -> "Not initialized"
        "蓝牙已开启" -> "Bluetooth on"
        "扫描中" -> "Scanning"
        "空闲" -> "Idle"
        "连接中" -> "Connecting"
        "连接失败，准备重试" -> "Failed, retrying"
        "重试连接中" -> "Reconnecting"
        "发现服务中" -> "Discovering services"
        "订阅通知中" -> "Subscribing"
        "已断开" -> "Disconnected"
        else -> zh
    }

    /** 点击/执行按钮时展示其 SDK 调用路径、签名、命令字节与介绍。 */
    private fun showSdkInfo(label: String) {
        lastSdkLabel = label
        val entry = helpRepo.find(L10n.key(label))
        lastDockSdk = if (entry != null) buildString {
            append(L10n.t("SDK 调用：", "SDK call: ")).append(entry.sdkMethod).append("\n")
            append(entry.sdkSignature).append("\n")
            append(L10n.t("命令：", "Command: ")).append(entry.command.ifBlank { "-" }).append("\n")
            append(entry.intro)
        } else L10n.t("SDK 调用：--（未登记帮助）", "SDK call: -- (no help entry)")
        tvDockSdk.text = lastDockSdk
        appendLog("[SDK调用] ${entry?.sdkMethod ?: "--"}")
    }

    /** 统一写入数据面板详情，所有面板回显只走这里，避免状态与文本不同步。 */
    private fun setDockDetail(text: String) {
        lastDockDetail = text
        tvDockDetail.text = text
    }

    /** 命令/异步动作开始：显式进入等待结果态，替换上一次测量残留。 */
    private fun showDockActionStart(label: String) {
        dockPendingLabel = label
        setDockDetail(
            L10n.t("$label：已触发，正在等待结果…", "$label: triggered, waiting for result...")
        )
    }

    /** 标记某个动作已回写结果；finishBusy 只对未回写的动作做兜底收口。 */
    private fun markDockResolved(label: String? = null) {
        if (label == null || dockPendingLabel == label) dockPendingLabel = null
    }

    /** 异步动作完成但无专用结果文本时，由 finishBusy 调用形成闭环。 */
    private fun showDockActionDone(label: String, ok: Boolean, detail: String? = null) {
        if (dockPendingLabel != label) return
        markDockResolved(label)
        val status = if (ok) L10n.t("完成", "done") else L10n.t("失败", "failed")
        setDockDetail(buildString {
            append(label).append(" · ").append(status)
            if (!detail.isNullOrBlank()) append('\n').append(detail)
        })
    }

    /** 单次命令回包显示字段、原始帧与时间；日志窗口内容保持不变。 */
    private fun showDataDetail(label: String, packets: List<RingPacket>?, failure: String?, footer: String? = null) {
        markDockResolved(label)
        setDockDetail(buildString {
            append(L10n.label(label)).append("  ·  ")
            append(java.text.SimpleDateFormat("HH:mm:ss").format(java.util.Date())).append("\n")
            if (!failure.isNullOrEmpty()) append(L10n.t("失败：", "Failure: ")).append(failure).append("\n")
            if (packets.isNullOrEmpty()) {
                append(L10n.t("无回包", "No packets"))
            } else {
                packets.forEach { p ->
                    append("cmd=${"%02X".format(p.command)} seq=${"%02X".format(p.sequence)} ")
                    append("kind=${p.kind} status=${p.status}\n")
                    p.values.entries.take(10).forEach { (k, v) -> append("  $k=$v\n") }
                    if (p.kind == "rejected" || p.status == "failure") {
                        append("  原因：${p.errorName.ifBlank { "设备拒绝或功能未开启（0xFE）" }}\n")
                        append("  说明：设备拒绝帧，非 SDK 解析错误；已取得的版本见下方。\n")
                    }
                    append("  raw=${RingProtocolHex.hex(p.raw)}\n")
                }
            }
            if (!footer.isNullOrBlank()) append('\n').append(footer)
        })
    }

    /**
     * 诊断扫描结果回显到数据面板：与日志同源的名称/MAC/RSSI/广播 UUID。
     * 面板高度有限，只显示最近 3 台；完整列表继续写在日志窗口里。
     */
    private fun renderDiagnosticDock(header: String) {
        setDockDetail(buildString {
            append(header).append('\n')
            diagDockLines.takeLast(3).forEach { append(it).append('\n') }
        }.trimEnd())
    }

    companion object {
        const val DIAG_TAG = "V19DIAG"
        // 扫描窗口：真机验证戒指常不广播，30s 空等太久；缩短到 12s，
        // 且已知历史 MAC 时改走「优先直连」，不依赖这个窗口。
        const val SCAN_DURATION_MS = 12000L
        // 发现首台设备后，再给广播 2s 收集窗口以尽量覆盖多设备，然后提前结束扫描并决策。
        const val EARLY_FINISH_DELAY_MS = 2000L
        // 快检为固件内置 60 秒流程；每次请求拿到一组结果后短间隔再请求，凑满 60 秒列表。
        const val QUICK_CHECK_DURATION_MS = 60_000L
        const val QUICK_CHECK_NEXT_DELAY_MS = 800L
        const val STREAM_REALTIME = "realtime"
        const val STREAM_GREEN = "green"
        const val STREAM_OSA = "osaRealtime"
        const val STREAM_RED_INFRARED = "redInfrared"

        // 调试阶段固定值：仅用于常用配置首次打开时预填，仍以本机保存值为准且可修改。
        const val DEBUG_APP_NAME = "MATEYOU"
        const val DEBUG_USER_ID = "13994265662"
    }
}
