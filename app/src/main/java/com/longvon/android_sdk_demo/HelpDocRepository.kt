package com.longvon.android_sdk_demo

import android.content.Context
import org.json.JSONObject

/** 单条按钮帮助：内容来自 assets/help/ring_help.json，由 scripts/sync-help-docs.cjs 从 SDK 源码同步生成。 */
data class HelpEntry(
    val id: String,
    val section: String,
    val title: String,
    val intro: String,
    val params: String,
    val response: String,
    val notes: List<String>,
    val tips: List<String>,
    val sdkMethod: String,
    val sdkSignature: String,
    val command: String,
    val composedCommands: List<String>,
    val resolved: Boolean
)

/**
 * 开发帮助文档仓库。
 *
 * 文档与 App 代码解耦：人工说明维护在 docs/help_entries.json，
 * 命令字节/方法签名由同步脚本解析 SDK 源码写入 assets/help/ring_help.json。
 * SDK 升级后只需重新运行 node scripts/sync-help-docs.cjs，App 无需改代码。
 */
class HelpDocRepository(context: Context) {

    private val entries = LinkedHashMap<String, HelpEntry>()

    /** SDK 版本号，同步脚本从 MATEYOU-SDK/package.json 读取。 */
    var sdkVersion: String = ""
        private set

    /** SDK 中尚未纳入帮助目录的命令，提醒文档维护者补充。 */
    var undocumentedCommands: List<String> = emptyList()
        private set

    val size: Int get() = entries.size

    init {
        runCatching {
            val text = context.assets.open("help/ring_help.json").bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            sdkVersion = root.optString("sdkVersion")
            undocumentedCommands = root.optJSONArray("undocumentedSdkCommands")
                ?.let { arr -> (0 until arr.length()).map { arr.getString(it) } }
                ?: emptyList()
            val all = root.getJSONObject("entries")
            val keys = all.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = all.getJSONObject(key)
                entries[key] = HelpEntry(
                    id = key,
                    section = obj.optString("section"),
                    title = obj.optString("title"),
                    intro = obj.optString("intro"),
                    params = obj.optString("params"),
                    response = obj.optString("response"),
                    notes = obj.optJSONArray("notes")?.let { arr -> (0 until arr.length()).map { arr.getString(it) } } ?: emptyList(),
                    tips = obj.optJSONArray("tips")?.let { arr -> (0 until arr.length()).map { arr.getString(it) } } ?: emptyList(),
                    sdkMethod = obj.optString("sdkMethod"),
                    sdkSignature = obj.optString("sdkSignature"),
                    command = obj.optString("command"),
                    composedCommands = obj.optJSONArray("composedCommands")
                        ?.let { arr -> (0 until arr.length()).map { arr.getString(it) } } ?: emptyList(),
                    resolved = obj.optBoolean("resolved")
                )
            }
        }
    }

    /** 按按钮文字查找帮助；未登记时返回 null，由调用方给出兜底提示。 */
    fun find(buttonLabel: String): HelpEntry? = entries[buttonLabel]
}
