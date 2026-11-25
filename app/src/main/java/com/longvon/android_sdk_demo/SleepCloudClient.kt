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
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors

/** 睡眠云端接入所需的最小配置；由 MainActivity 从 SharedPreferences 装配。 */
data class SleepCloudSettings(
    val phonenumber: String,
    val userToken: String,
    val queryGateway: String,
    val apiBaseUrl: String,
    val appName: String = "MATEYOU",
    val timeZone: String = "Asia/Shanghai",
    val tokenMinutes: Int = 60,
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
                    settings.appName.trim().ifBlank { "MATEYOU" },
                    settings.timeZone.trim().ifBlank { "Asia/Shanghai" },
                    settings.appVersion,
                    "zh",
                    15000
                )
                cloud.setUserToken(settings.userToken.trim(), settings.tokenMinutes.coerceIn(1, 1440))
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
                val newLayout = b.size >= 15 && b[10] == b.size - 14 && b[11] in 1..120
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
