package dev.sukihoshino.piliplus.miuix.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class PlaybackSource(
    val url: String,
    val durationMs: Long,
    val quality: Int,
)

object BilibiliPlaybackRepository {
    private val mixinTable = intArrayOf(
        46,47,18,2,53,8,23,32,15,50,10,31,58,3,45,35,
        27,43,5,49,33,9,42,19,29,28,14,39,12,38,41,13,
    )

    suspend fun loadSource(aid: Long, bvid: String, cid: Long): PlaybackSource =
        withContext(Dispatchers.IO) {
            require(aid > 0L || bvid.isNotBlank()) { "视频标识无效" }
            val resolvedCid = if (cid > 0L) cid else resolveCid(aid, bvid)
            val mixinKey = loadMixinKey()
            val params = linkedMapOf(
                "avid" to aid.toString(),
                "bvid" to bvid,
                "cid" to resolvedCid.toString(),
                "qn" to "32",
                "fnval" to "1",
                "fnver" to "0",
                "fourk" to "1",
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
                error(response.optString("message").ifBlank { "无法获取播放地址" })
            }
            val data = response.optJSONObject("data") ?: error("播放接口未返回数据")
            val durl = data.optJSONArray("durl")
            val source = durl?.optJSONObject(0)?.optString("url").orEmpty()
            if (source.isBlank()) {
                error("当前视频未提供可用的渐进式播放地址，DASH 多轨播放将在下一阶段接入")
            }
            PlaybackSource(
                url = source,
                durationMs = data.optLong("timelength"),
                quality = data.optInt("quality", 32),
            )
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

    private fun loadMixinKey(): String {
        val nav = requestJson("https://api.bilibili.com/x/web-interface/nav")
        if (nav.optInt("code", -1) != 0) error("获取 Bilibili WBI 密钥失败")
        val wbi = nav.optJSONObject("data")?.optJSONObject("wbi_img")
            ?: error("Bilibili 未返回 WBI 密钥")
        val img = fileStem(wbi.optString("img_url"))
        val sub = fileStem(wbi.optString("sub_url"))
        val original = img + sub
        if (original.length < 64) error("Bilibili WBI 密钥格式无效")
        return buildString(32) { mixinTable.forEach { append(original[it]) } }
    }

    private fun fileStem(value: String): String =
        value.substringAfterLast('/').substringBeforeLast('.')

    private fun requestJson(url: String): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 18_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Referer", "https://www.bilibili.com/")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) error("Bilibili HTTP $status")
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

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
}
