package com.longvon.android_sdk_demo

import android.content.Context

/**
 * 应用内中英文切换。
 *
 * 不调用系统 locale 切换：那会触发 Activity recreate，导致正在进行的 BLE 会话断开。
 * 这里只切换文案层，命令标签仍以中文作为稳定 key（帮助文档按中文 id 索引）。
 */
object L10n {
    private const val PREF_NAME = "v19_demo_lang"
    private const val KEY_LANG = "lang"

    @Volatile
    var language: String = "zh"
        private set

    val isEn: Boolean get() = language == "en"

    fun load(context: Context) {
        language = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANG, "zh") ?: "zh"
    }

    fun setLanguage(context: Context, lang: String) {
        language = if (lang == "en") "en" else "zh"
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANG, language).apply()
    }

    /** 当前语言下显示的文案。 */
    fun t(zh: String, en: String): String = if (isEn) en else zh

    /** 按钮中文 key → 当前语言显示文本；未登记时原样返回。 */
    fun label(zhKey: String): String = if (isEn) (labels[zhKey] ?: zhKey) else zhKey

    /** 当前语言显示文本 → 中文 key，供帮助文档查找。 */
    fun key(display: String): String {
        if (!isEn) return display
        return labels.entries.firstOrNull { it.value == display }?.key ?: display
    }

    private val labels = mapOf(
        // 会话控制
        "申请权限" to "Grant Permissions",
        "Open 蓝牙" to "Open Bluetooth",
        "扫描/连接戒指" to "Scan / Connect Ring",
        "停止扫描" to "Stop Scan",
        "断开连接" to "Disconnect",
        "直连上次设备" to "Connect Last Device",
        "重建 SDK 实例" to "Reset SDK Instance",
        "连接优先级 setConnectionPriority" to "Connection Priority setConnectionPriority",
        // 设备信息
        "版本信息" to "Version Info",
        "电量 getBattery" to "Battery getBattery",
        "版本 getVersion" to "Software Ver getVersion",
        "设备信息 getDeviceInfo" to "Device Info getDeviceInfo",
        "DIS版本直读 getDeviceInfoStrings" to "DIS Version Strings getDeviceInfoStrings",
        "设备时间 getDeviceTime" to "Device Time getDeviceTime",
        "读取时间 getTime" to "Read Time getTime",
        "设置时间 setTime" to "Set Time setTime",
        "历史条数 getHistoryCounts" to "History Count getHistoryCounts",
        // 测量
        "心率 getHeartRate" to "Heart Rate getHeartRate",
        "血氧 getSpO2" to "SpO2 getSpO2",
        "加速度 getAcceleration" to "Acceleration getAcceleration",
        "体温 getTemperature" to "Temperature getTemperature",
        "快检 quickCheck" to "Quick Check quickCheck",
        "停止当前测量" to "Stop Measurement",
        // 活动与历史
        "活动数据 getActivity" to "Activity getActivity",
        "心率历史 0x11" to "HR History 0x11",
        "血氧历史 0x21" to "SpO2 History 0x21",
        "温度历史 0x36" to "Temp History 0x36",
        "模式/OSA历史 getModeHistory" to "Mode/OSA History",
        "清空模式历史" to "Clear Mode History",
        // 模式
        "读取测量模式" to "Get Measure Modes",
        "设置模式(全开)" to "Set Modes (All On)",
        "进入运动 enterSport" to "Enter Sport",
        "退出运动 exitSport" to "Exit Sport",
        "当前模式 getCurrentMode" to "Current Mode",
        // 数据流
        "开启实时流 startRealtime" to "Start Realtime",
        "读取实时快照(同步)" to "Read Realtime Snapshot",
        "停止实时流 stopRealtime" to "Stop Realtime",
        "开启绿光流 50Hz" to "Start Green Light 50Hz",
        "开启绿光流 100Hz" to "Start Green Light 100Hz",
        "停止绿光流" to "Stop Green Light",
        "开启红光/红外光流" to "Start Red/IR Light",
        "停止红光/红外光流" to "Stop Red/IR Light",
        "开启OSA持续监测(10h)" to "Start OSA Monitor (10h)",
        "停止OSA持续监测" to "Stop OSA Monitor",
        "OSA功能与SDK说明" to "OSA Features & SDK Notes",
        "演示实时波形" to "Demo Live Waveform",
        // 睡眠监测
        "睡眠历史条数" to "Sleep History Count",
        "睡眠原始历史 0x35" to "Sleep Raw History 0x35",
        "读取睡眠检测开关" to "Read Sleep Switch",
        "开启睡眠检测" to "Enable Sleep Detection",
        "关闭睡眠检测" to "Disable Sleep Detection",
        "上传睡眠基础数据" to "Upload Sleep Base Data",
        "查询睡眠报告" to "Query Sleep Report",
        "保存云端配置" to "Save Cloud Settings",
        "云端配置已保存" to "Cloud settings saved",
        "睡眠数据与报告说明" to "Sleep Data & Report Notes",
        // 云端设备管理
        "账号密码登录" to "Account/Password Login",
        "退出登录" to "Log Out",
        "云端绑定戒指" to "Cloud Bind Ring",
        "历史数据同步上传" to "Sync History to Cloud",
        "开始同步" to "Start Sync",
        "历史同步正在进行中" to "History sync is running",
        "请先登录后获取 Token" to "Sign in to get a token first",
        "请至少选择一项" to "Select at least one item",
        "历史同步完成" to "History Sync Complete",
        "历史同步存在失败，详见日志" to "History sync had failures; see log",
        "云端解绑戒指" to "Cloud Unbind Ring",
        "清除系统蓝牙配对" to "Clear System Pairing",
        "OTA固件地址查询" to "OTA Firmware URL",
        "云端设备管理说明" to "Cloud Device Notes",
        "删除心率历史" to "Delete HR History",
        "删除血氧历史" to "Delete SpO2 History",
        "停止PPG stopPpg" to "Stop PPG",
        "PPG文件列表 getPpgFiles" to "PPG File List",
        "OTA后运动数据继承" to "Activity Inherit After OTA",
        "高级命令与OTA说明" to "Advanced & OTA Notes",
        // 设备动作 / 诊断
        "飞行模式 flightMode" to "Flight Mode",
        "解除绑定 unbind" to "Unbind",
        "恢复出厂 factoryReset" to "Factory Reset",
        "诊断:无过滤扫描12s" to "Diag: Unfiltered Scan 12s",
        // 二级页 section 标题：编号与首页模块卡片、帮助目录统一为 01–14
        "01 会话控制" to "01 Session Control",
        "02 诊断工具（无过滤扫描）" to "02 Diagnostics (Unfiltered Scan)",
        "03 版本管理" to "03 Version Management",
        "04 设备信息与版本" to "04 Device Info & Versions",
        "05 实时测量（单次·弹窗显示数值）" to "05 Spot Measurement",
        "06 数据流（持续回包）" to "06 Data Streams",
        "07 OSA持续监测（SDK独立能力）" to "07 OSA Monitoring (SDK Capabilities)",
        "08 活动与历史" to "08 Activity & History",
        "09 睡眠监测（历史 · 时段 · 检测开关）" to "09 Sleep Monitoring (History · Window · Switch)",
        "10 测量模式与场景" to "10 Modes & Scenarios",
        "11 高级命令" to "11 Advanced Commands",
        "12 设备动作（谨慎）" to "12 Device Actions (Caution)",
        "13 云端设备管理" to "13 Cloud Device Management",
        "14 渠道数据获取（机构 App 算法结果）" to "14 Channel Data (Algorithm Results)",
        // 版本管理
        "版本详情" to "Version Details",
        "版本历史" to "Version History",
        "刷新戒指固件" to "Refresh Ring Firmware"
    )
}
