package com.longvon.android_sdk_demo

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

/**
 * 渠道服务端健康数据客户端（Demo 侧联调演示）。
 *
 * 职责边界（对齐 MATEYOU-SDK/server-sdk/index.cjs 与《SDK_API对外接口文档》§12–14）：
 * - 用渠道账号/密码（调用方给的 RSA 公钥加密）换取渠道 Token（内存持有，不落盘）；
 * - 携带渠道 Token + accessKey/accessSecret 查询九类算法清洗后的健康数据；
 * - 仅接受 HTTPS、禁止重定向（防止渠道凭证随重定向泄露到不可信域名）。
 *
 * 与单用户历史上传（SleepCloudClient / RingCloud）完全独立：
 * 该链路返回的是服务端算法结果，不读取戒指、不上传原始数据。
 *
 * 安全提示：生产环境的渠道密钥必须放在可信后台；本客户端仅用于联调演示，
 * 不自行持久化凭证、不写入日志。Demo 为方便联调，页面凭证由 CloudSession 保存在
 * 本机 SharedPreferences；生产集成必须移除该持久化并改为可信服务端注入。
 */
class ChannelDataClient(private val config: ChannelConfig) {

    /**
     * 渠道参数：全部由页面输入，仅存活于本对象与 UI 输入框。
     * 2026-11-15 契约：RSA 公钥按文档 §25 内置（CloudRsa.builtInPublicKey()），
     * 验证码 code/uuid 已移除；渠道 Token 由账号/密码 + accessKey/accessSecret 自动换取。
     */
    data class ChannelConfig(
        val apiBaseUrl: String,
        val accessKey: String,
        val accessSecret: String,
        val channelUsername: String,
        val channelPassword: String,
        val phoneNumber: String,
        val timeZone: String,
        val language: String
    )

    /** 九类查询的对外路径映射（文档 §12）。 */
    enum class Kind(val path: String, val byDay: Boolean = false) {
        HEART_RATE("hr-data"),
        TEMPERATURE("temp-data"),
        SPO2("spo2-data"),
        STEPS("step-data"),
        SLEEP("sleep-data", byDay = true),
        STRESS("stress-data"),
        OSA("osa-data", byDay = true),
        MOMENTUM("momentum-one-minute-data"),
        RRI("rri-ten-minute-data");

        companion object {
            fun fromLabel(label: String): Kind? = values().firstOrNull {
                it.name.equals(label, ignoreCase = true) || it.path.equals(label, ignoreCase = true)
            }
        }
    }

    /** 查询结果：records 为 JSONArray（data 数组原样保留），游标用字符串避免精度丢失。 */
    data class QueryResult(
        val kind: Kind,
        val records: JSONArray,
        val nextVersion: String?,
        val mayHaveMore: Boolean
    ) {
        fun summary(): String =
            "${kind.name}: ${records.length()} 条" +
                (if (mayHaveMore) "（满批，可继续增量）" else "") +
                (if (nextVersion != null) " · 游标=$nextVersion" else "")
    }

    class ApiException(message: String, val httpStatus: Int = 0, val businessCode: Int = 0) : Exception(message)

    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** 渠道 Token 只存内存；更换凭证或退出时清空。 */
    @Volatile
    private var channelToken: String = ""
    @Volatile
    private var tokenExpiresAtMs: Long = 0L

    fun hasValidToken(): Boolean = channelToken.isNotBlank() && System.currentTimeMillis() < tokenExpiresAtMs
    fun token(): String = channelToken

    fun clearToken() {
        channelToken = ""
        tokenExpiresAtMs = 0L
    }

    /**
     * 渠道 Token 仅内存持有：由 [login] 用渠道账号/密码 + accessKey/accessSecret 换取。
     * 不再接受外部手工注入或持久化，避免后台记录外泄。
     */
    fun login(done: (Boolean, String) -> Unit) {
        executor.execute {
            try {
                // 公钥按文档 §25 内置（客户端 SPKI）；账号/密码本地 RSA 加密，明文不落盘、不写日志。
                val encryptedUser = CloudRsa.encrypt(config.channelUsername.trim())
                val encryptedPass = CloudRsa.encrypt(config.channelPassword)
                val body = JSONObject()
                    .put("username", encryptedUser)
                    .put("password", encryptedPass)
                val reply = post("/api/auth/get-channel-token", body.toString(), auth = true, bearer = null)
                val data = reply.optJSONObject("data")
                    ?: throw ApiException("换取渠道 Token 响应缺少 data")
                val token = data.optString("access_token", "")
                if (token.isBlank() || token.any(Char::isWhitespace)) {
                    throw ApiException("换取渠道 Token 响应缺少有效 access_token")
                }
                val minutes = parseExpiresInMinutes(data.opt("expires_in")?.toString())
                channelToken = token
                tokenExpiresAtMs = System.currentTimeMillis() + minutes * 60_000L
                main.post { done(true, "渠道 Token 获取成功（有效期约 $minutes 分钟，仅内存保存）") }
            } catch (e: Exception) {
                main.post { done(false, friendly(e)) }
            }
        }
    }

    /**
     * 查询一类健康数据。
     *
     * @param kind 九类之一
     * @param startMillis/endMillis 13 位毫秒时间戳的区间；osa/sleep 用 dayMillis（当日 00:00）
     * @param lastVersion 增量游标（服务端入库时间 stamp 字符串）；osa 不支持
     */
    fun query(
        kind: Kind,
        startMillis: Long,
        endMillis: Long,
        dayMillis: Long,
        lastVersion: String?,
        done: (Boolean, String) -> Unit
    ) {
        queryRaw(kind, startMillis, endMillis, dayMillis, lastVersion) { ok, result, message ->
            val text = if (ok && result != null) result.summary() + "\n" + pretty(result.records) else message
            done(ok, text)
        }
    }

    /**
     * 查询一类健康数据，返回结构化 [QueryResult]（供单项结果区按文档字段逐项展示）。
     * 回调参数：(成功, 结果或null, 说明/错误文本)。与 [query] 共用同一请求与游标逻辑。
     */
    fun queryRaw(
        kind: Kind,
        startMillis: Long,
        endMillis: Long,
        dayMillis: Long,
        lastVersion: String?,
        done: (Boolean, QueryResult?, String) -> Unit
    ) {
        executor.execute {
            try {
                if (!hasValidToken()) throw ApiException("渠道 Token 缺失或已过期，请先获取渠道 Token")
                val phone = config.phoneNumber.trim()
                if (phone.isBlank()) throw ApiException("请输入用户唯一标识（手机号）")

                val body = JSONObject().put("phonenumber", phone)
                if (kind.byDay) {
                    body.put("devTime", timestampString(dayMillis))
                } else {
                    val start = timestampString(startMillis)
                    val end = timestampString(endMillis)
                    if (start > end) throw ApiException("起始时间不能晚于结束时间")
                    body.put("devTimeStart", start).put("devTimeEnd", end)
                    if (!lastVersion.isNullOrBlank() && kind != Kind.OSA) {
                        validateVersion(lastVersion)
                        body.put("lastVersion", lastVersion)
                    }
                }

                val reply = post(
                    "/api/system/v1/channel/health-data/${kind.path}",
                    body.toString(),
                    auth = false,
                    bearer = channelToken
                )
                val records = reply.optJSONArray("data")
                    ?: throw ApiException("查询响应缺少 data 数组：${reply.optString("msg")}")

                val result = if (kind == Kind.OSA) {
                    QueryResult(kind, records, null, false)
                } else {
                    var cursor = lastVersion?.takeIf { it.isNotBlank() }?.let { BigInteger(it) } ?: BigInteger.ZERO
                    for (i in 0 until records.length()) {
                        val stamp = records.optJSONObject(i)?.optString("stamp", "") ?: ""
                        if (stamp.isNotEmpty() && stamp.all(Char::isDigit)) {
                            val n = BigInteger(stamp)
                            if (n > cursor) cursor = n
                        }
                    }
                    val mayHaveMore = records.length() >= if (kind == Kind.SLEEP) 10 else 1000
                    QueryResult(kind, records, cursor.toString(), mayHaveMore)
                }
                val message = result.summary() + "\n" + pretty(records)
                main.post { done(true, result, message) }
            } catch (e: Exception) {
                main.post { done(false, null, friendly(e)) }
            }
        }
    }

    /** 只接受 HTTPS、不带内嵌凭证、禁止重定向；渠道密钥随每个请求发送。 */
    private fun post(path: String, body: String, auth: Boolean, bearer: String?): JSONObject {
        val base = normalizeHttpsBase(config.apiBaseUrl)
        val url = URL(base + path)
        var connection: HttpsURLConnection? = null
        try {
            connection = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("accessKey", config.accessKey.trim())
                setRequestProperty("accessSecret", config.accessSecret.trim())
                if (config.language.isNotBlank()) setRequestProperty("My-Language", config.language.trim())
                // TimeZone 只用于健康数据结果计算（文档建议 OSA 提供），换取 Token 时不带。
                if (!auth && config.timeZone.isNotBlank()) setRequestProperty("TimeZone", config.timeZone.trim())
                if (bearer != null) setRequestProperty("Authorization", "Bearer $bearer")
            }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else (connection.errorStream ?: connection.inputStream)
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (status !in 200..299) {
                throw ApiException("HTTP $status：$text", httpStatus = status)
            }
            val reply = runCatching { JSONObject(text) }.getOrElse {
                throw ApiException("响应不是 JSON：$text")
            }
            val code = reply.optInt("code", 0)
            if (code != 200) {
                throw ApiException("业务 code=$code：${reply.optString("msg")}", businessCode = code)
            }
            return reply
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        /** 大整数游标必须是纯数字字符串。 */
        fun validateVersion(value: String) {
            require(value.all(Char::isDigit)) { "游标必须是纯数字字符串" }
            BigInteger(value) // 触发格式校验
        }

        /** 13 位毫秒字符串：防止秒级/毫秒级混用。 */
        fun timestampString(millis: Long): String {
            require(millis in 1_000_000_000_000L..9_999_999_999_999L) { "时间必须是 13 位毫秒级时间戳" }
            return millis.toString()
        }

        /** expires_in 文档口径为分钟；按数值自动识别秒/分钟，避免单位歧义。 */
        private fun parseExpiresInMinutes(raw: String?): Int {
            val number = raw?.trim()?.toLongOrNull() ?: return 10080
            val minutes = if (number >= 100_000L) number / 60L else number
            return minutes.coerceIn(1L, 100_800L).toInt()
        }

        /** 仅接受 https，去掉末尾斜杠；拒绝内嵌账号/查询串/片段。 */
        private fun normalizeHttpsBase(value: String): String {
            val trimmed = value.trim()
            if (!trimmed.startsWith("https://")) throw ApiException("API 地址必须以 https:// 开头")
            val url = runCatching { URL(trimmed) }.getOrElse { throw ApiException("API 地址格式非法") }
            if (url.userInfo != null || url.query != null || url.ref != null) {
                throw ApiException("API 地址不能包含账号、查询串或片段")
            }
            return trimmed.trimEnd('/')
        }

        private fun pretty(array: JSONArray): String =
            runCatching { array.toString(2) }.getOrDefault(array.toString())

        private fun friendly(e: Exception): String = when (e) {
            is ApiException -> e.message ?: "渠道接口失败"
            is IllegalArgumentException -> "参数错误：${e.message}"
            is IOException -> "网络失败：${e.message ?: "无法连接"}"
            else -> "${e.javaClass.simpleName}: ${e.message ?: "未知错误"}"
        }
    }
}
