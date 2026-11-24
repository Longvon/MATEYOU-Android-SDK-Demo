package com.longvon.android_sdk_demo

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 单条版本发布记录；中英文摘要可选，英文缺失时展示中文原文。 */
data class VersionRelease(
    val versionName: String,
    val versionCode: Int,
    val date: String,
    val summary: String,
    val summaryEn: String,
    val changes: List<String>,
    val changesEn: List<String>
)

/** 版本目录快照，来自 assets/version/version-history.json（由 bump-version.cjs 生成）。 */
data class VersionCatalog(
    val currentVersion: String = "--",
    val currentCode: Int = 0,
    val releasedAt: String = "",
    val sdkVersion: String = "--",
    val history: List<VersionRelease> = emptyList()
)

/** 读取构建时生成的版本目录；App 只展示，不修改版本文件。 */
class VersionCatalogRepository(private val context: Context) {

    fun load(): VersionCatalog = runCatching {
        val text = context.assets.open("version/version-history.json").bufferedReader().use { it.readText() }
        val root = JSONObject(text)
        VersionCatalog(
            currentVersion = root.optString("currentVersion", "--"),
            currentCode = root.optInt("currentCode", 0),
            releasedAt = root.optString("releasedAt"),
            sdkVersion = root.optString("sdkVersion", "--"),
            history = root.optJSONArray("history").toReleases()
        )
    }.getOrDefault(VersionCatalog())

    private fun JSONArray?.toReleases(): List<VersionRelease> {
        if (this == null) return emptyList()
        return (0 until length()).map { i ->
            val obj = getJSONObject(i)
            VersionRelease(
                versionName = obj.optString("versionName", "--"),
                versionCode = obj.optInt("versionCode", 0),
                date = obj.optString("date"),
                summary = obj.optString("summary"),
                summaryEn = obj.optString("summaryEn"),
                changes = obj.optJSONArray("changes").toStrings(),
                changesEn = obj.optJSONArray("changesEn").toStrings()
            )
        }
    }

    private fun JSONArray?.toStrings(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).map { getString(it) }
    }
}
