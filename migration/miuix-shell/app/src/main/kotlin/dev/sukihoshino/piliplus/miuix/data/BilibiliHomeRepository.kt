package dev.sukihoshino.piliplus.miuix.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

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
