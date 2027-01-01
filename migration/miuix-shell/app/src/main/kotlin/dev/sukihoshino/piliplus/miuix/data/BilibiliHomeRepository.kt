package dev.sukihoshino.piliplus.miuix.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.security.MessageDigest
import org.json.JSONArray

data class HomeVideo(
    val aid: Long,
    val bvid: String,
    val cid: Long,
    val title: String,
    val cover: String,
    val author: String,
    val authorId: Long,
    val durationSeconds: Int,
    val views: String,
    val danmaku: String,
)

object BilibiliHomeRepository {
    @Volatile
    private var recommendationCache: List<HomeVideo> = emptyList()

    fun cachedRecommendations(): List<HomeVideo> = recommendationCache

    private const val FEED_URL = "https://app.bilibili.com/x/v2/feed/index"
    @Volatile
    private var hotCache: List<HomeVideo> = emptyList()

    fun cachedHot(): List<HomeVideo> = hotCache

    suspend fun loadHot(page: Int = 1): List<HomeVideo> = withContext(Dispatchers.IO) {
        val url = URL("https://api.bilibili.com/x/web-interface/popular?pn=$page&ps=20")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Referer", "https://www.bilibili.com/")
        }
        try {
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) error("热门视频接口 HTTP $status")
            val root = JSONObject(body)
            val code = root.optInt("code", -1)
            if (code != 0) error(root.optString("message").ifBlank { "热门视频接口错误（$code）" })
            val list = root.optJSONObject("data")?.optJSONArray("list")
                ?: error("热门视频接口未返回列表")
            val result = buildList {
                for (i in 0 until list.length()) {
                    val item = list.optJSONObject(i) ?: continue
                    val aid = item.optLong("aid")
                    val title = item.optString("title").trim()
                    val cover = item.optString("pic")
                    if (aid <= 0L || title.isBlank() || cover.isBlank()) continue
                    val owner = item.optJSONObject("owner")
                    val stat = item.optJSONObject("stat")
                    add(
                        HomeVideo(
                            aid = aid,
                            bvid = item.optString("bvid"),
                            cid = 0L,
                            title = title,
                            cover = cover.replace("http://", "https://"),
                            author = owner?.optString("name").orEmpty(),
                            authorId = owner?.optLong("mid") ?: 0L,
                            durationSeconds = parseDuration(item.optString("duration")),
                            views = compactCount(stat?.optLong("view") ?: 0L),
                            danmaku = compactCount(stat?.optLong("danmaku") ?: 0L),
                        )
                    )
                }
            }
            hotCache = if (page <= 1) result else hotCache + result
            result
        } finally {
            connection.disconnect()
        }
    }

    private fun parseDuration(value: String): Int {
        val parts = value.split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            else -> 0
        }
    }

    private fun compactCount(value: Long): String = when {
        value >= 100_000_000 -> "%.1f亿".format(value / 100_000_000.0)
        value >= 10_000 -> "%.1f万".format(value / 10_000.0)
        else -> value.toString()
    }



    suspend fun searchVideos(keyword: String, cookie: String = "", page: Int = 1): List<HomeVideo> = withContext(Dispatchers.IO) {
        require(keyword.isNotBlank()) { "请输入搜索关键词" }
        val headers = mapOf(
            "User-Agent" to "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36",
            "Referer" to "https://www.bilibili.com/",
            "Accept" to "application/json",
        )
        fun request(url: String): JSONObject {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 18_000
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
                if (cookie.isNotBlank()) setRequestProperty("Cookie", cookie)
            }
            try {
                val status = connection.responseCode
                val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) error("搜索请求失败：HTTP $status")
                val root = JSONObject(body)
                val code = root.optInt("code", -1)
                if (code != 0) error(root.optString("message").ifBlank { "搜索接口错误（$code）" })
                return root
            } finally { connection.disconnect() }
        }
        val nav = request("https://api.bilibili.com/x/web-interface/nav").optJSONObject("data")
            ?: error("无法获取 WBI 密钥")
        val wbi = nav.optJSONObject("wbi_img") ?: error("WBI 密钥缺失")
        val img = wbi.optString("img_url").substringAfterLast('/').substringBeforeLast('.')
        val sub = wbi.optString("sub_url").substringAfterLast('/').substringBeforeLast('.')
        val original = img + sub
        val mixin = intArrayOf(46,47,18,2,53,8,23,32,15,50,10,31,58,3,45,35,27,43,5,49,33,9,42,19,29,28,14,39,12,38,41,13)
        if (img.length < 32 || sub.length < 32) error("WBI 密钥格式异常")
        val key = buildString(32) { mixin.forEach { append(original[it]) } }
        val params = sortedMapOf(
            "keyword" to keyword,
            "page" to page.toString(),
            "page_size" to "20",
            "search_type" to "video",
            "web_location" to "1430654",
            "wts" to (System.currentTimeMillis() / 1000L).toString(),
        )
        val signed = params.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v.replace(Regex("[!'()*]"), ""), "UTF-8").replace("+", "%20")}"
        }
        val digest = MessageDigest.getInstance("MD5").digest((signed + key).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val root = request("https://api.bilibili.com/x/web-interface/wbi/search/type?$signed&w_rid=$digest")
        val data = root.optJSONObject("data") ?: error("搜索结果为空")
        val list = data.optJSONArray("result") ?: JSONArray()
        buildList {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val aid = item.optLong("aid")
                val title = item.optString("title").replace(Regex("<[^>]+>"), "").trim()
                val cover = item.optString("pic")
                if (aid <= 0L || title.isBlank() || cover.isBlank()) continue
                val owner = item.optJSONObject("owner")
                val stat = item.optJSONObject("stat")
                add(HomeVideo(
                    aid = aid,
                    bvid = item.optString("bvid"),
                    cid = 0L,
                    title = title,
                    cover = cover.replace("http://", "https://"),
                    author = owner?.optString("name").orEmpty(),
                    authorId = owner?.optLong("mid") ?: 0L,
                    durationSeconds = parseDuration(item.optString("duration")),
                    views = compactCount(stat?.optLong("view") ?: 0L),
                    danmaku = compactCount(stat?.optLong("danmaku") ?: 0L),
                ))
            }
        }
    }

    suspend fun loadRecommendations(index: Int = 0): List<HomeVideo> = withContext(Dispatchers.IO) {
        val params = linkedMapOf(
            "build" to "8430300",
            "c_locale" to "zh_CN",
            "channel" to "master",
            "column" to "2",
            "device" to "phone",
            "device_name" to "android",
            "device_type" to "0",
            "disable_rcmd" to "0",
            "flush" to "8",
            "fnval" to "976",
            "fnver" to "0",
            "force_host" to "2",
            "fourk" to "1",
            "guidance" to "1",
            "https_url_req" to "1",
            "idx" to index.toString(),
            "mobi_app" to "android_i",
            "network" to "wifi",
            "platform" to "android",
            "player_net" to "1",
            "pull" to if (index == 0) "true" else "false",
            "qn" to "32",
            "recsys_mode" to "0",
            "s_locale" to "zh_CN",
            "splash_id" to "",
            "voice_balance" to "0",
        )
        val query = params.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }
        val connection = (URL("$FEED_URL?$query").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Referer", "https://www.bilibili.com/")
        }
        try {
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) error("HTTP $status")
            val root = JSONObject(body)
            val code = root.optInt("code", -1)
            if (code != 0) {
                val message = root.optString("message").ifBlank { root.optString("msg", "Bilibili API error ($code)") }
                error(message)
            }
            val items = root.optJSONObject("data")?.optJSONArray("items")
                ?: error("推荐接口未返回视频列表")
            val result = buildList {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    if (item.optString("card_goto") != "av" || item.has("ad_info")) continue
                    val player = item.optJSONObject("player_args")
                    val args = item.optJSONObject("args")
                    val aid = player?.optLong("aid") ?: item.optString("param").toLongOrNull() ?: 0L
                    if (aid <= 0L) continue
                    val cover = item.optString("cover").ifBlank { item.optString("pic") }
                    val title = item.optString("title").trim()
                    if (title.isBlank() || cover.isBlank()) continue
                    add(
                        HomeVideo(
                            aid = aid,
                            bvid = item.optString("bvid"),
                            cid = player?.optLong("cid") ?: args?.optLong("cid") ?: 0L,
                            title = title,
                            cover = cover.replace("http://", "https://"),
                            author = args?.optString("up_name").orEmpty().ifBlank {
                                item.optJSONObject("desc_button")?.optString("text").orEmpty()
                            },
                            authorId = args?.optLong("up_id") ?: 0L,
                            durationSeconds = player?.optInt("duration") ?: 0,
                            views = item.optString("cover_left_text_1"),
                            danmaku = item.optString("cover_left_text_2"),
                        )
                    )
                }
            }
            recommendationCache = if (index == 0) result else recommendationCache + result
            result
        } finally {
            connection.disconnect()
        }
    }
}
