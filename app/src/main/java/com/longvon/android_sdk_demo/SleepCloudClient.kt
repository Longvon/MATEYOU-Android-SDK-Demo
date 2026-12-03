package com.longvon.android_sdk_demo

import android.os.Handler
import android.os.Looper
import com.v19.ring.RingCloud
import com.v19.ring.RingPacket
import com.v19.ring.RingUpload
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors

/** 睡眠云端接入所需的最小配置；由 MainActivity 从 SharedPreferences 装配。 */
data class SleepCloudSettings(
    val phonenumber: String,
    val userToken: String,
    val queryGateway: String,
    val apiBaseUrl: String,
    val appName: String = "",
    val timeZone: String = "Asia/Shanghai",
    /** SDK 0.4.7 起业务接口强制渠道公共头；由 CloudSession 从渠道配置快照注入。 */
    val accessKey: String = "",
    val accessSecret: String = "",
    /** 官方 get-token 响应 expires_in 单位为分钟（示例 10080 = 7 天），不能固定写 60。 */
    val tokenMinutes: Int = 10080,
    val language: String = "zh",
    val appVersion: String = ""
)

/**
 * Demo 侧睡眠云端客户端。
 *
 * 职责边界：
 * - 把 0x35 原始历史转换成 baseDataRecord/batchInsert 需要的 type=4 基础数据；
 * - 用 AAR 的 RingCloud 上传（Token + devMac 决定用户与设备，不传手机号）；
 * - 调用合作方业务后台的睡眠查询代理（手机号 + devTime），不在 App 内持有渠道密钥。
 *
 * 所有网络调用都在工作线程执行，回调切回主线程。
 */
class SleepCloudClient(private val settings: SleepCloudSettings) {

    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** 读取 0x35 历史后上传 type=4 睡眠基础数据。 */
    fun uploadBase(
        mac: String,
        packets: List<RingPacket>,
        firmwareVersion: String,
        done: (Boolean, String) -> Unit
    ) {
        executor.execute {
            try {
                val rows = baseRowsFromPackets(packets)
                val cloud = RingCloud(
                    settings.apiBaseUrl.trim(),
                    settings.appName.trim(),
                    settings.timeZone.trim().ifBlank { "Asia/Shanghai" },
                    settings.accessKey.trim(), settings.accessSecret.trim(),
                    settings.appVersion,
                    settings.language.trim().ifBlank { "zh" },
                    15000
                )
                cloud.setUserToken(settings.userToken.trim(), settings.tokenMinutes.coerceIn(1, 10080 * 10))
                // 先确保设备属于当前 Token 用户；重复绑定失败时上传也没有正确归属，直接报错。
                cloud.bindDevice(mac)
                val reply = cloud.upload(RingUpload.BASE, mac, rows, firmwareVersion, true)
                val code = reply.opt("code")
                main.post {
                    done(true, "上传成功：${rows.length()} 条基础数据，服务端 code=$code")
                }
            } catch (e: Exception) {
                main.post { done(false, e.message ?: "睡眠基础数据上传失败") }
            }
        }
    }

    /** 云端设备绑定：确保当前 Token 用户拥有该戒指。复用睡眠配置中的 API 地址与 Token。 */
    fun bindDevice(mac: String, done: (Boolean, String) -> Unit) = cloudDeviceAction("绑定戒指", done) {
        it.bindDevice(mac)
    }

    /** 云端设备解绑：只清云端归属，不操作戒指、不清系统配对。 */
    fun unbindDevice(mac: String, done: (Boolean, String) -> Unit) = cloudDeviceAction("云端解绑", done) {
        it.unbindDevice(mac)
    }

    /**
     * 账号密码登录。
     *
     * 依据 `APP_API_DOC.md` / `LOGIN_API_DOC.md`：
     * - App 推荐 POST /dev-api/auth/mLogin（appName=MATEYOU，tenantCode=LF）；
     * - SDK 兼容 POST /api/auth/get-token（appName=JM，密码字段可能被忽略）；
     * - username/password 在客户端用公钥做 RSA/ECB/PKCS1Padding + Base64(NO_WRAP)，密码明文不落盘；
     * - expires_in 在两份文档中分别为秒/分钟，这里按数值自动识别并统一返回分钟。
     */
    fun loginByPassword(
        loginUrl: String,
        username: String,
        password: String,
        accessKey: String,
        accessSecret: String,
        appName: String,
        tenantCode: String,
        timeZone: String,
        language: String,
        done: (Boolean, String, Int?, String) -> Unit
    ) {
        executor.execute {
            var connection: HttpsURLConnection? = null
            try {
                val url = loginUrl.trim()
                if (!url.startsWith("https://")) {
                    throw IllegalArgumentException("登录地址必须以 https:// 开头")
                }
                if (username.isBlank() || password.isEmpty()) {
                    throw IllegalArgumentException("请输入账号和密码")
                }
                if (!Regex("^[A-Za-z0-9]{1,50}$").matches(username.trim())) {
                    throw IllegalArgumentException("账号须为 1–50 位字母或数字")
                }
                val body = JSONObject()
                    .put("username", CloudRsa.encrypt(username.trim()))
                    .put("password", CloudRsa.encrypt(password))
                if (tenantCode.isNotBlank()) body.put("tenantCode", tenantCode.trim())

                connection = URL(url).openConnection() as HttpsURLConnection
                connection.apply {
                    requestMethod = "POST"; doOutput = true
                    connectTimeout = 15000; readTimeout = 30000
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("My-Language", language.trim().ifBlank { "zh" })
                    setRequestProperty("system", "Android")
                    setRequestProperty("devTime", System.currentTimeMillis().toString())
                    setRequestProperty("TimeZone", timeZone.trim().ifBlank { "Asia/Shanghai" })
                    if (appName.isNotBlank()) setRequestProperty("appName", appName.trim())
                    if (tenantCode.isNotBlank()) setRequestProperty("tenantCode", tenantCode.trim())
                    if (accessKey.isNotBlank()) setRequestProperty("accessKey", accessKey.trim())
                    if (accessSecret.isNotBlank()) setRequestProperty("accessSecret", accessSecret.trim())
                }
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else (connection.errorStream ?: connection.inputStream)
                val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val reply = runCatching { JSONObject(text) }.getOrElse {
                    throw IllegalStateException("HTTP $status 响应不是 JSON：$text")
                }
                val code = reply.optInt("code", 0)
                if (status !in 200..299 || code != 200) {
                    throw IllegalStateException("服务端 HTTP $status / code=$code：${reply.optString("msg")}")
                }
                val data = reply.optJSONObject("data")
                val token = data?.optString("access_token", "").orEmpty()
                if (token.isBlank()) throw IllegalStateException("响应缺少 data.access_token：${reply.optString("msg")}")

                val raw = data?.opt("expires_in")?.toString()?.trim().orEmpty()
                val rawNumber = raw.toLongOrNull() ?: 10080
                val secondsDetected = rawNumber >= 100000L
                val minutes = (if (secondsDetected) rawNumber / 60L else rawNumber)
                    .coerceIn(1L, 100800L).toInt()
                val detail = if (raw.isEmpty()) {
                    "expires_in 缺失，按 10080 分钟处理"
                } else {
                    "expires_in=$raw（${if (secondsDetected) "按秒换算" else "按分钟"}，保存 $minutes 分钟）"
                }
                main.post { done(true, token, minutes, detail) }
            } catch (e: Exception) {
                main.post { done(false, e.message ?: "账号密码登录失败", null, "") }
            } finally {
                connection?.disconnect()
            }
        }
    }

    /** 固件升级包地址查询（纯查询，不下载/不烧录）。返回空 firmwareUrl 表示无可用升级包。 */
    fun queryFirmwarePath(version: String, hardware: String, done: (Boolean, String) -> Unit) =
        cloudDeviceAction("固件升级包查询", done) {
            val reply = it.getFirmwareDownloadPath(version, hardware)
            val url = reply.optJSONObject("data")?.optString("firmwareUrl", "") ?: ""
            if (url.isEmpty()) "FIRMWARE_PATH_EMPTY" else url
        }

    /** 统一的云端设备管理调用：工作线程执行、Token/API 来自睡眠配置、回调切主线程。 */
    private fun cloudDeviceAction(
        label: String,
        done: (Boolean, String) -> Unit,
        action: (RingCloud) -> Any
    ) {
        executor.execute {
            try {
                val cloud = RingCloud(
                    settings.apiBaseUrl.trim(),
                    settings.appName.trim(),
                    settings.timeZone.trim().ifBlank { "Asia/Shanghai" },
                    settings.accessKey.trim(), settings.accessSecret.trim(),
                    settings.appVersion,
                    settings.language.trim().ifBlank { "zh" },
                    15000
                )
                cloud.setUserToken(settings.userToken.trim(), settings.tokenMinutes.coerceIn(1, 10080 * 10))
                val result = action(cloud)
                main.post { done(true, "$label 成功：$result") }
            } catch (e: Exception) {
                main.post { done(false, "$label 失败：${e.message ?: "未知错误"}") }
            }
        }
    }

    /** 通过合作方业务后台查询某一天的睡眠算法结果。 */
    fun querySleep(day: LocalDate, done: (Boolean, String) -> Unit) {
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                val gateway = settings.queryGateway.trim().trimEnd('/')
                if (gateway.isEmpty()) throw IllegalArgumentException("请先配置查询网关地址")
                if (!gateway.startsWith("http://") && !gateway.startsWith("https://")) {
                    throw IllegalArgumentException("查询网关地址必须以 http:// 或 https:// 开头")
                }
                val phone = settings.phonenumber.trim()
                if (phone.isEmpty()) throw IllegalArgumentException("请输入手机号/用户唯一标识")

                val devTime = day.atStartOfDay(ZoneId.of(settings.timeZone.trim().ifBlank { "Asia/Shanghai" }))
                    .toInstant().toEpochMilli().toString()
                val body = JSONObject()
                    .put("phonenumber", phone)
                    .put("devTime", devTime)
                    .toString()

                connection = URL("$gateway/api/sleep/query").openConnection() as HttpURLConnection
                connection.apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else (connection.errorStream ?: connection.inputStream)
                val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (status !in 200..299) throw IllegalStateException("网关 HTTP $status：$text")

                val records = if (text.trim().startsWith("[")) {
                    JSONArray(text)
                } else {
                    val reply = JSONObject(text)
                    val code = reply.optInt("code", 200)
                    if (code != 200) throw IllegalStateException("网关业务错误 code=$code：${reply.optString("msg")}")
                    reply.optJSONArray("records") ?: JSONArray()
                }
                val preview = if (records.length() == 0) {
                    "该日期暂无睡眠结果（算法可能尚未完成，请稍后重试）"
                } else {
                    records.toString(2)
                }
                main.post { done(true, "查询到 ${records.length()} 条睡眠记录\n$preview") }
            } catch (e: Exception) {
                main.post { done(false, e.message ?: "睡眠报告查询失败") }
            } finally {
                connection?.disconnect()
            }
        }
    }

    companion object {
        /** 13 位毫秒时间戳：按配置时区取该日 00:00:00.000。 */
        fun devTimeMillis(day: LocalDate, timeZone: String = "Asia/Shanghai"): Long =
            day.atStartOfDay(ZoneId.of(timeZone)).toInstant().toEpochMilli()

        /**
         * 将 0x35 原始历史帧转换为 type=4 基础数据。
         *
         * 真机固件 01.08.05 布局：AA 61 35 | u32 起始秒 | 数据段长度 | 间隔分钟 | u16 序号 | 4 字节小端样本...
         * 即 14 字节业务头 + N×4 字节载荷；SDK 的 byte-length 布局解析也使用同一口径。
         * 若上层已把 historyLayout 配成 byte-length，则优先使用解析后的 values。
         */
        fun baseRowsFromPackets(packets: List<RingPacket>): JSONArray {
            val history = packets.filter {
                it.command == 0x61 && it.sequence == 0x35 &&
                    it.status != "empty" && it.status != "failure" && it.status != "rejected"
            }
            if (history.isEmpty()) throw IllegalArgumentException("没有可上传的睡眠原始历史")

            val rows = JSONArray()
            for (packet in history) {
                val b = packet.raw
                // 真机 01.08.05：b[5] 为 b[14] 起数据段长度，b[11] 为采样间隔。
                val newLayout = b.size >= 15 && b[5] == b.size - 14 && b[11] in 1..120
                val startSeconds: Long
                val intervalMinutes: Long
                val payload: List<Int>

                if (newLayout) {
                    startSeconds = u32(b, 6)
                    intervalMinutes = b[11].toLong()
                    payload = b.drop(14)
                } else {
                    val parsedStart = packet.values["timestampSeconds"]?.toLong()
                    val parsedInterval = packet.values["intervalMinutes"]?.toLong()
                    if (parsedStart == null || parsedInterval == null) {
                        throw IllegalArgumentException("睡眠历史元数据未确认：需要 byte-length 布局或 14 字节业务头")
                    }
                    startSeconds = parsedStart
                    intervalMinutes = parsedInterval
                    payload = packet.payload
                }
                if (payload.isEmpty() || payload.size % 4 != 0) {
                    throw IllegalArgumentException("睡眠历史载荷长度非法：${payload.size} 字节")
                }

                for (i in payload.indices step 4) {
                    val devTime = (startSeconds + (i / 4).toLong() * intervalMinutes * 60L) * 1000L
                    rows.put(
                        JSONObject()
                            .put("devTime", devTime.toString())
                            .put("type", "4")
                            .put("dataValue", u32(payload, i).toString())
                    )
                }
            }
            if (rows.length() == 0) throw IllegalArgumentException("睡眠历史转换结果为空")

            val sorted = (0 until rows.length())
                .map { rows.getJSONObject(it) }
                .sortedBy { it.getString("devTime") }
            val result = JSONArray()
            sorted.forEach { result.put(it) }
            return result
        }

        private fun u32(b: List<Int>, i: Int): Long =
            (b[i].toLong() and 0xFF) or
                ((b[i + 1].toLong() and 0xFF) shl 8) or
                ((b[i + 2].toLong() and 0xFF) shl 16) or
                ((b[i + 3].toLong() and 0xFF) shl 24)
    }
}
