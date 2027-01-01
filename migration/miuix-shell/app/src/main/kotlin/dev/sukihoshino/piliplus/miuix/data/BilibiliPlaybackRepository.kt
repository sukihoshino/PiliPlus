package dev.sukihoshino.piliplus.miuix.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

data class PlaybackPage(val cid: Long, val page: Int, val part: String, val durationSeconds: Int)

data class PlaybackSource(
    val url: String,
    val durationMs: Long,
    val quality: Int,
    val requestHeaders: Map<String, String>,
    val audioUrl: String? = null,
    val backupVideoUrls: List<String> = emptyList(),
    val backupAudioUrls: List<String> = emptyList(),
    val audioQualityId: Int = 0,
    val videoQualities: List<Pair<Int, String>> = emptyList(),
    val audioQualities: List<Pair<Int, String>> = emptyList(),
)

object BilibiliPlaybackRepository {
    @Volatile
    private var cachedMixinKey: String? = null
    @Volatile
    private var cachedMixinKeyAt: Long = 0L
    @Volatile
    private var cachedBiliCookie: String = ""

    private val mixinTable = intArrayOf(
        46,47,18,2,53,8,23,32,15,50,10,31,58,3,45,35,
        27,43,5,49,33,9,42,19,29,28,14,39,12,38,41,13,
    )

    suspend fun loadSource(context: Context, aid: Long, bvid: String, cid: Long,
        requestedQuality: Int = 80, requestedAudioQuality: Int = 30232): PlaybackSource =
        withContext(Dispatchers.IO) {
            val loginCookie = context.getSharedPreferences("bilibili_login", Context.MODE_PRIVATE)
                .getString("cookie", "").orEmpty()
            if (loginCookie.isNotBlank()) cachedBiliCookie = loginCookie
            require(aid > 0L || bvid.isNotBlank()) { "视频标识无效" }
            // Public playback must work before login. Obtain browser-fingerprint cookies
            // (buvid3/buvid4) and request the progressive stream without user credentials.
            ensureAnonymousCookie()
            val resolvedCid = if (cid > 0L) cid else resolveCid(aid, bvid)
            val mixinKey = loadMixinKey()
            val params = linkedMapOf(
                "avid" to aid.toString(),
                "bvid" to bvid,
                "cid" to resolvedCid.toString(),
                "qn" to requestedQuality.toString(),
                // Preserve request flags used by PiliPlus' web playback flow.
                "fnval" to if (requestedQuality <= 32) "0" else "4048",
                "fnver" to "0",
                "fourk" to if (requestedQuality >= 80) "1" else "0",
                "gaia_source" to "pre-load",
                "isGaiaAvoided" to "true",
                "web_location" to "1315873",
                "voice_balance" to "0",
                "dm_img_list" to "[]",
                "dm_img_str" to randomBase64(16, 64),
                "dm_cover_img_str" to randomBase64(32, 128),
                "dm_img_inter" to """{"ds":[],"wh":[0,0,0],"of":[0,0,0]}""",
            ).filterValues { it.isNotBlank() }.toMutableMap()
            params["wts"] = (System.currentTimeMillis() / 1000L).toString()
            val query = params.toSortedMap().entries.joinToString("&") { (key, value) ->
                "${encode(key)}=${encode(value.replace(Regex("[!'()*]"), ""))}"
            }
            val signature = md5(query + mixinKey)
            val response = requestJson(
                "https://api.bilibili.com/x/player/wbi/playurl?$query&w_rid=$signature",
            )
            if (response.optInt("code", -1) != 0) {
                val code = response.optInt("code", -1)
                val message = response.optString("message").ifBlank { "游客播放暂不可用，请稍后重试" }
                Log.e("PiliPlus-MPV", "playurl API rejected aid=$aid cid=$resolvedCid qn=$requestedQuality code=$code message=$message")
                error("播放接口错误（$code）：$message")
            }
            val data = response.optJSONObject("data") ?: error("播放接口未返回数据")
            val durl = data.optJSONArray("durl")
            val firstSegment = durl?.optJSONObject(0)
            val source = firstSegment?.optString("url").orEmpty().ifBlank {
                firstSegment?.optJSONArray("backup_url")?.optString(0).orEmpty()
            }
            val dash = data.optJSONObject("dash")
            val dashVideos = dash?.optJSONArray("video")
            val dashAudios = dash?.optJSONArray("audio")
            val videoQualities = buildList {
                val accepted = data.optJSONArray("accept_quality")
                val descriptions = data.optJSONArray("accept_description")
                if (accepted != null) for (i in 0 until accepted.length()) {
                    add(accepted.optInt(i) to descriptions?.optString(i).orEmpty().ifBlank { "${accepted.optInt(i)}P" })
                }
                if (isEmpty() && dashVideos != null) for (i in 0 until dashVideos.length()) {
                    val v = dashVideos.optJSONObject(i) ?: continue
                    add(v.optInt("id") to "${v.optInt("height")}P")
                }
            }.distinctBy { it.first }.sortedByDescending { it.first }
            val audioQualities = buildList {
                if (dashAudios != null) for (i in 0 until dashAudios.length()) {
                    val a = dashAudios.optJSONObject(i) ?: continue
                    add(a.optInt("id") to when (a.optInt("id")) {
                        30251 -> "Hi-Res 无损"
                        30255, 30250 -> "杜比全景声"
                        30280 -> "192K"
                        30232 -> "132K"
                        30216 -> "64K"
                        else -> "音质 ${a.optInt("id")}"
                    })
                }
            }.distinctBy { it.first }
            val dashVideo = (0 until (dashVideos?.length() ?: 0))
                .mapNotNull { dashVideos?.optJSONObject(it) }
                .filter { it.optInt("id") <= requestedQuality }
                .maxByOrNull { it.optInt("id") } ?: dashVideos?.optJSONObject(0)
            val dashAudio = (0 until (dashAudios?.length() ?: 0))
                .mapNotNull { dashAudios?.optJSONObject(it) }
                .firstOrNull { it.optInt("id") == requestedAudioQuality }
                ?: (0 until (dashAudios?.length() ?: 0)).mapNotNull { dashAudios?.optJSONObject(it) }.maxByOrNull { it.optInt("id") }
            val videoUrl = dashVideo?.optString("baseUrl").orEmpty()
                .ifBlank { dashVideo?.optString("base_url").orEmpty() }
            val audioUrl = dashAudio?.optString("baseUrl").orEmpty()
                .ifBlank { dashAudio?.optString("base_url").orEmpty() }
            val backupAudioUrls = dashAudio?.let { audio ->
                val backups = audio.optJSONArray("backupUrl") ?: audio.optJSONArray("backup_url")
                if (backups == null) emptyList() else
                    (0 until backups.length()).map { backups.optString(it) }.filter { it.isNotBlank() }
            }.orEmpty()
            if (source.isBlank() && videoUrl.isBlank()) {
                Log.e("PiliPlus-MPV", "playurl returned no stream aid=$aid cid=$resolvedCid qn=$requestedQuality dashVideoCount=" + (dashVideos?.length() ?: 0) + " dashAudioCount=" + (dashAudios?.length() ?: 0) + " hasDurl=" + (durl != null))
                error("Bilibili 未返回可播放地址（可能受清晰度、登录状态或版权限制）")
            }
            val backupVideoUrls = if (videoUrl.isBlank() && source.isNotBlank()) {
                firstSegment?.optJSONArray("backup_url")?.let { array ->
                    (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
                }.orEmpty()
            } else {
                dashVideo?.optJSONArray("backupUrl")?.let { array ->
                    (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
                } ?: dashVideo?.optJSONArray("backup_url")?.let { array ->
                    (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
                }.orEmpty()
            }
            PlaybackSource(
                url = videoUrl.ifBlank { source },
                durationMs = data.optLong("timelength"),
                quality = dashVideo?.optInt("id") ?: data.optInt("quality", 32),
                requestHeaders = buildMap {
                    put("Referer", "https://www.bilibili.com/video/$bvid")
                    put("User-Agent", USER_AGENT)
                    if (cachedBiliCookie.isNotBlank()) put("Cookie", cachedBiliCookie)
                },
                audioUrl = audioUrl.takeIf { videoUrl.isNotBlank() && it.isNotBlank() },
                backupVideoUrls = backupVideoUrls,
                backupAudioUrls = backupAudioUrls,
                audioQualityId = dashAudio?.optInt("id") ?: 0,
                videoQualities = videoQualities,
                audioQualities = audioQualities,
            )
        }

    suspend fun loadPages(context: Context, aid: Long, bvid: String): List<PlaybackPage> =
        withContext(Dispatchers.IO) {
            require(aid > 0L || bvid.isNotBlank()) { "视频标识无效" }
            val idQuery = if (bvid.isNotBlank()) "bvid=${encode(bvid)}" else "aid=$aid"
            val response = requestJson("https://api.bilibili.com/x/web-interface/view?$idQuery")
            if (response.optInt("code", -1) != 0) {
                error(response.optString("message").ifBlank { "无法读取视频分 P 信息" })
            }
            val pages = response.optJSONObject("data")?.optJSONArray("pages") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until pages.length()) {
                    val item = pages.optJSONObject(i) ?: continue
                    val cid = item.optLong("cid")
                    if (cid > 0L) add(
                        PlaybackPage(
                            cid = cid,
                            page = item.optInt("page", i + 1),
                            part = item.optString("part").ifBlank { "第 ${i + 1} P" },
                            durationSeconds = item.optInt("duration"),
                        )
                    )
                }
            }
        }

    suspend fun reportProgress(
        context: Context,
        aid: Long,
        bvid: String,
        cid: Long,
        progressSeconds: Long,
    ) = withContext(Dispatchers.IO) {
        val cookie = context.getSharedPreferences("bilibili_login", Context.MODE_PRIVATE)
            .getString("cookie", "").orEmpty()
        if (cookie.isBlank() || cid <= 0L || bvid.isBlank()) return@withContext
        val csrf = Regex("(?:^|;\\s*)bili_jct=([^;]+)").find(cookie)?.groupValues?.get(1).orEmpty()
        if (csrf.isBlank()) return@withContext
        val params = linkedMapOf(
            "bvid" to bvid,
            "cid" to cid.toString(),
            "played_time" to progressSeconds.toString(),
            "type" to "3",
            "csrf" to csrf,
        )
        val body = params.entries.joinToString("&") { (key, value) -> "${encode(key)}=${encode(value)}" }
        val connection = (URL("https://api.bilibili.com/x/click-interface/web/heartbeat").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Referer", "https://www.bilibili.com/video/$bvid")
            setRequestProperty("Cookie", cookie)
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) error("播放进度上报 HTTP $status")
            val root = JSONObject(response)
            if (root.optInt("code", -1) != 0) {
                error(root.optString("message").ifBlank { "播放进度上报失败" })
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun randomBase64(minBytes: Int, maxBytes: Int): String {
        val count = minBytes + SecureRandom().nextInt((maxBytes - minBytes + 1).coerceAtLeast(1))
        val bytes = ByteArray(count)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun resolveCid(aid: Long, bvid: String): Long {
        val idQuery = if (bvid.isNotBlank()) "bvid=${encode(bvid)}" else "aid=$aid"
        val data = requestJson("https://api.bilibili.com/x/web-interface/view?$idQuery")
        if (data.optInt("code", -1) != 0) error(data.optString("message").ifBlank { "无法读取视频信息" })
        val pages = data.optJSONObject("data")?.optJSONArray("pages")
        val cid = pages?.optJSONObject(0)?.optLong("cid") ?: 0L
        if (cid <= 0L) error("视频分 P 信息缺失")
        return cid
    }

    private fun ensureAnonymousCookie() {
        if (cachedBiliCookie.isNotBlank()) return
        runCatching {
            val fingerprint = requestJson(
                "https://api.bilibili.com/x/frontend/finger/spi",
                cookie = null,
            )
            val data = fingerprint.optJSONObject("data")
            val buvid3 = data?.optString("b_3").orEmpty()
            val buvid4 = data?.optString("b_4").orEmpty()
            cachedBiliCookie = buildList {
                if (buvid3.isNotBlank()) add("buvid3=$buvid3")
                if (buvid4.isNotBlank()) add("buvid4=$buvid4")
            }.joinToString("; ")
        }
    }

    private fun loadMixinKey(): String {
        val now = System.currentTimeMillis()
        cachedMixinKey?.takeIf { now - cachedMixinKeyAt < WBI_CACHE_TTL_MS }?.let { return it }

        val navUrl = "https://api.bilibili.com/x/web-interface/nav"
        var cookie = ""
        var nav: JSONObject? = null
        var firstFailure: Exception? = null
        try {
            nav = requestJson(navUrl)
        } catch (failure: Exception) {
            firstFailure = failure
        }

        if (nav == null || nav.optInt("code", -1) != 0) {
            // Retry once with Bilibili's public browser fingerprint cookies.
            try {
                val fingerprint = requestJson("https://api.bilibili.com/x/frontend/finger/spi")
                val data = fingerprint.optJSONObject("data")
                val buvid3 = data?.optString("b_3").orEmpty()
                val buvid4 = data?.optString("b_4").orEmpty()
                cookie = buildList {
                    if (buvid3.isNotBlank()) add("buvid3=$buvid3")
                    if (buvid4.isNotBlank()) add("buvid4=$buvid4")
                }.joinToString("; ")
                if (cookie.isNotBlank()) {
                    cachedBiliCookie = cookie
                    nav = requestJson(navUrl, cookie)
                }
            } catch (retryFailure: Exception) {
                if (firstFailure == null) firstFailure = retryFailure
            }
        }

        val response = nav ?: throw IllegalStateException(
            "获取 Bilibili WBI 密钥失败：" + (firstFailure?.message ?: "导航接口无响应"),
            firstFailure,
        )
        // The unauthenticated nav endpoint commonly returns code=-101 while still
        // including data.wbi_img. WBI keys are public metadata; do not treat -101 as fatal.
        val wbi = response.optJSONObject("data")?.optJSONObject("wbi_img")
            ?: error(
                "Bilibili 未返回 WBI 密钥（接口代码 " + response.optInt("code", -1) +
                    "）：" + response.optString("message").ifBlank { "缺少 wbi_img" },
            )
        val img = fileStem(wbi.optString("img_url"))
        val sub = fileStem(wbi.optString("sub_url"))
        val original = img + sub
        if (img.length < 32 || sub.length < 32 || original.length < 64) {
            error("Bilibili WBI 密钥格式无效（img=" + img.length + ", sub=" + sub.length + "）")
        }
        return buildString(32) { mixinTable.forEach { append(original[it]) } }.also {
            cachedMixinKey = it
            cachedMixinKeyAt = now
        }
    }

    private fun fileStem(value: String): String =
        value.substringAfterLast('/').substringBeforeLast('.')

    private fun requestJson(url: String, cookie: String? = cachedBiliCookie): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 18_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Referer", "https://www.bilibili.com/")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            setRequestProperty("Origin", "https://www.bilibili.com")
            if (!cookie.isNullOrBlank()) setRequestProperty("Cookie", cookie)
        }
        try {
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = body.take(240).ifBlank { connection.responseMessage.orEmpty() }
                error("Bilibili HTTP " + status + "：" + detail)
            }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
        .replace("+", "%20")

    private fun md5(value: String): String = MessageDigest.getInstance("MD5")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private const val WBI_CACHE_TTL_MS = 6 * 60 * 60 * 1000L
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
}
