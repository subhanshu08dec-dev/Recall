package com.recall.app.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    /** Direct link to the .apk, if the release has one. */
    val apkUrl: String?,
    val pageUrl: String,
)

sealed interface UpdateResult {
    data class Available(val info: UpdateInfo) : UpdateResult
    data class UpToDate(val latestName: String) : UpdateResult
    /** GitHub answered 404: no release yet, or the repository is private. */
    data object NotVisible : UpdateResult
    data class Failed(val reason: String) : UpdateResult
}

/**
 * Asks GitHub for the newest release of RECALL. Each build is published as a release tagged
 * v1.0.N, where N is also the app's versionCode, so comparing numbers is exact.
 * This is the only place the app uses the internet, and only when checking for updates.
 */
object UpdateChecker {
    const val REPO = "subhanshu08dec-dev/Recall"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases/latest"

    suspend fun check(currentVersionCode: Int): UpdateResult = withContext(Dispatchers.IO) {
        val conn = (URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection)
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "RECALL-Android")
            when (val code = conn.responseCode) {
                200 -> {
                    val body = conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                    val info = parse(body) ?: return@withContext UpdateResult.Failed("Unexpected reply from GitHub")
                    if (info.versionCode > currentVersionCode) UpdateResult.Available(info)
                    else UpdateResult.UpToDate(info.versionName)
                }
                404 -> UpdateResult.NotVisible
                else -> UpdateResult.Failed("GitHub replied $code")
            }
        } catch (e: Exception) {
            UpdateResult.Failed("No internet connection")
        } finally {
            conn.disconnect()
        }
    }

    fun parse(json: String): UpdateInfo? {
        val o = JSONObject(json)
        val tag = o.optString("tag_name")
        val code = tag.substringAfterLast('.').toIntOrNull() ?: return null
        val assets = o.optJSONArray("assets")
        var apk: String? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apk = a.optString("browser_download_url").ifBlank { null }
                    break
                }
            }
        }
        return UpdateInfo(
            versionCode = code,
            versionName = tag.removePrefix("v"),
            apkUrl = apk,
            pageUrl = o.optString("html_url").ifBlank { RELEASES_PAGE },
        )
    }
}
