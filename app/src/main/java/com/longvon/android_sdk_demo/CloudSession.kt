package com.longvon.android_sdk_demo

import android.content.Context
import android.content.SharedPreferences

/**
 * 云端登录会话的唯一入口。
 *
 * Token 与相关配置持久化在 `v19_sleep_cloud`，所有需要 Token 的云端能力
 * （绑定、解绑、上传、OTA 地址查询等）都通过 [snapshot] 获取配置，
 * 不再各自维护副本。退出登录只清除会话字段，保留 API 地址/查询网关等非身份配置。
 */
object CloudSession {
    private const val PREF_NAME = "v19_sleep_cloud"
    private const val KEY_PHONE = "phone"
    /** 用户唯一标识对应的密码：仅 Demo 联调落盘，生产 App 必须改用系统安全存储且不回显。 */
    private const val KEY_USER_PASSWORD = "userPassword"
    private const val KEY_TOKEN = "token"
    private const val KEY_TOKEN_MINUTES = "tokenMinutes"
    private const val KEY_APP_NAME = "appName"
    private const val KEY_TIME_ZONE = "timeZone"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_GATEWAY = "gateway"
    private const val KEY_API_BASE = "apiBase"
    private const val KEY_CHANNEL_API_BASE = "channelApiBase"
    private const val KEY_CHANNEL_ACCESS_KEY = "channelAccessKey"
    private const val KEY_CHANNEL_ACCESS_SECRET = "channelAccessSecret"
    private const val KEY_CHANNEL_USERNAME = "channelUsername"
    private const val KEY_CHANNEL_PASSWORD = "channelPassword"
    /** 渠道分组是否已由用户保存过；未保存时用联调默认密钥预填，保存后完全以用户值为准。 */
    private const val KEY_CHANNEL_SAVED = "channelConfigSaved"

    /**
     * OEM 租户归属标识：个人认证（get-token-sdk）已不再使用 appName，
     * 但 SDK 业务接口（绑定/上传）仍以其作为多租户防护必配键。
     * Demo 内部固定该值，UI 不再展示/编辑；生产接入由宿主按其租户分配值改写。
     */
    private const val DEFAULT_APP_NAME = "MATEYOU"
    private const val DEFAULT_TIME_ZONE = "Asia/Shanghai"
    private const val DEFAULT_LANGUAGE = "zh"
    private const val DEFAULT_API_BASE = "https://api.longvon.com"
    private const val DEFAULT_TOKEN_MINUTES = 10080

    /**
     * 渠道联调默认值：来自 MATEYOU-SDK/config/ring-channel.local.json（龙汾渠道）。
     *
     * 目的：让右上角齿轮「② 渠道用户认证」首次打开即带测试密钥，便于测试服务器对接；
     * 用户可在设置里改成任意测试地址/密钥，保存后以下述 SharedPreferences 值为准。
     * 注意：这些值只是 Demo 联调预填，生产 App 绝不可内置渠道密钥——必须由可信服务端保管。
     */
    private const val DEFAULT_CHANNEL_API_BASE = "https://api.longvon.com"
    private const val DEFAULT_CHANNEL_ACCESS_KEY = "e51e7bfacf65464dbb4f"
    private const val DEFAULT_CHANNEL_ACCESS_SECRET =
        "c3a9aa7412a2db4de378f17d0060434cca58ea29d09244dd40c957086eb23d97"
    private const val DEFAULT_CHANNEL_USERNAME = "LONVONG_API"
    private const val DEFAULT_CHANNEL_PASSWORD = "lf123lf"

    private lateinit var prefs: SharedPreferences

    /** 在 MainActivity.onCreate 中调用一次。 */
    fun init(context: Context) {
        if (!::prefs.isInitialized) {
            prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        }
    }

    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        check(::prefs.isInitialized) { "CloudSession 未初始化，请先调用 CloudSession.init(context)" }
        prefs.edit().apply(block).apply()
    }

    private fun string(key: String, default: String): String =
        prefs.getString(key, default)?.takeIf { it.isNotBlank() } ?: default

    /**
     * 睡眠页输入项统一落盘，避免各处直接读写 SharedPreferences。
     *
     * 2026-11-15 契约：个人认证改用「用户唯一标识 + 密码」调用 get-token-sdk，
     * 请求头带 accessKey/accessSecret 完成渠道认证，不再传 appName/tenantCode。
     * appName 仅为 SDK 业务接口（绑定/上传）的租户归属标识，由 Demo 内部固定，UI 不展示。
     */
    fun saveConfig(
        phone: String,
        userPassword: String,
        token: String,
        tokenMinutes: String,
        timeZone: String,
        language: String,
        gateway: String,
        apiBase: String
    ) = edit {
        putString(KEY_PHONE, phone.trim())
        // 密码仅用于 Demo 联调落盘；生产 App 必须改用系统安全存储且不回显。
        putString(KEY_USER_PASSWORD, userPassword)
        putString(KEY_TOKEN, token.trim())
        putString(KEY_TOKEN_MINUTES, tokenMinutes.trim())
        putString(KEY_APP_NAME, DEFAULT_APP_NAME)
        putString(KEY_TIME_ZONE, timeZone.trim())
        putString(KEY_LANGUAGE, language.trim())
        putString(KEY_GATEWAY, gateway.trim())
        putString(KEY_API_BASE, apiBase.trim())
    }

    /**
     * 渠道用户认证配置，与个人用户 Token 完全隔离。
     *
     * 2026-11-15 契约：渠道 Token 由「渠道账号 + 渠道密码 + accessKey/accessSecret」
     * 调用 `/api/auth/get-channel-token` 自动换取；验证码 code/uuid 与 RSA 公钥输入框均已移除
     * （公钥按文档 §25 内置）。渠道 Token 只在内存持有，不落盘、不在 UI 显示。
     * Demo 为方便联调把渠道账号/密码保存在本机；生产集成应把渠道密钥放在可信服务端。
     */
    fun saveChannelConfig(
        apiBase: String,
        accessKey: String,
        accessSecret: String,
        username: String,
        password: String
    ) = edit {
        putString(KEY_CHANNEL_API_BASE, apiBase.trim())
        putString(KEY_CHANNEL_ACCESS_KEY, accessKey.trim())
        putString(KEY_CHANNEL_ACCESS_SECRET, accessSecret.trim())
        putString(KEY_CHANNEL_USERNAME, username.trim())
        putString(KEY_CHANNEL_PASSWORD, password.trim())
        putBoolean(KEY_CHANNEL_SAVED, true)
    }

    /** 渠道 Token 仅内存持有，不再持久化（换取成功后由调用方直接注入客户端）。 */
    fun saveChannelToken(_token: String) = Unit

    /** 登录成功后调用：Token 立即持久化，其他云端模块可从 [snapshot] 直接取用。 */
    fun saveLogin(
        token: String,
        minutes: Int,
        timeZone: String,
        language: String,
        apiBase: String = ""
    ) = edit {
        putString(KEY_TOKEN, token.trim())
        putString(KEY_TOKEN_MINUTES, minutes.coerceIn(1, 100800).toString())
        putString(KEY_TIME_ZONE, timeZone.trim().ifBlank { DEFAULT_TIME_ZONE })
        putString(KEY_LANGUAGE, language.trim().ifBlank { DEFAULT_LANGUAGE })
        if (apiBase.isNotBlank()) putString(KEY_API_BASE, apiBase.trim())
    }

    /** 退出登录：只清 Token，保留 appName / 网关等非身份配置。 */
    fun clearLogin() = edit {
        remove(KEY_TOKEN)
    }

    fun token(): String = if (::prefs.isInitialized) string(KEY_TOKEN, "") else ""
    fun isLoggedIn(): Boolean = token().isNotBlank()
    /** Token 有效期由 Demo 内部固定：不读也不展示用户配置，避免过期判断被误改。 */
    fun tokenMinutes(): Int = DEFAULT_TOKEN_MINUTES
    /** 渠道商标识；未配置时返回空串，由 SDK 在云端操作时以 INVALID_CLOUD_CONFIG 拒绝。 */
    fun appName(): String = prefs.getString(KEY_APP_NAME, DEFAULT_APP_NAME)?.trim() ?: DEFAULT_APP_NAME
    fun timeZone(): String = string(KEY_TIME_ZONE, DEFAULT_TIME_ZONE)
    fun language(): String = string(KEY_LANGUAGE, DEFAULT_LANGUAGE)
    /** 上传 API 地址由 Demo 内部固定：不读也不展示用户配置。 */
    fun apiBase(): String = DEFAULT_API_BASE
    fun phone(): String = string(KEY_PHONE, "")
    /** 用户唯一标识对应的密码（Demo 联调用；生产应改用系统安全存储）。 */
    fun userPassword(): String = string(KEY_USER_PASSWORD, "")
    fun queryGateway(): String = string(KEY_GATEWAY, "")

    /** 渠道分组未被用户保存过时，密钥字段回退到联调默认值；保存后一律以用户值为准。 */
    private fun channelString(key: String, defaultWhenUnsaved: String): String =
        if (prefs.getBoolean(KEY_CHANNEL_SAVED, false)) string(key, "")
        else string(key, defaultWhenUnsaved)

    fun channelApiBase(): String = channelString(KEY_CHANNEL_API_BASE, DEFAULT_CHANNEL_API_BASE)
    fun channelAccessKey(): String = channelString(KEY_CHANNEL_ACCESS_KEY, DEFAULT_CHANNEL_ACCESS_KEY)
    fun channelAccessSecret(): String = channelString(KEY_CHANNEL_ACCESS_SECRET, DEFAULT_CHANNEL_ACCESS_SECRET)
    fun channelUsername(): String = channelString(KEY_CHANNEL_USERNAME, DEFAULT_CHANNEL_USERNAME)
    fun channelPassword(): String = channelString(KEY_CHANNEL_PASSWORD, DEFAULT_CHANNEL_PASSWORD)

    /** 供 SleepCloudClient / 云端设备管理调用的统一配置快照。 */
    fun snapshot(appVersion: String = ""): SleepCloudSettings = SleepCloudSettings(
        phonenumber = phone(),
        userToken = token(),
        queryGateway = queryGateway(),
        apiBaseUrl = apiBase(),
        appName = appName(),
        timeZone = timeZone(),
        // SDK 0.4.7 业务接口强制渠道公共头；与渠道查询共用同一组已保存凭证。
        accessKey = channelAccessKey(),
        accessSecret = channelAccessSecret(),
        tokenMinutes = tokenMinutes(),
        language = language(),
        appVersion = appVersion
    )
}
