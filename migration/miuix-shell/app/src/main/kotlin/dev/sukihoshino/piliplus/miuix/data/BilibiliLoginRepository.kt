package dev.sukihoshino.piliplus.miuix.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class LoginQr(val authCode: String, val url: String)
data class BiliUser(
    val mid: String,
    val name: String,
    val face: String,
    val dynamicCount: Long? = null,
    val following: Long? = null,
    val follower: Long? = null,
)

object BilibiliLoginRepository {
    private const val APP_KEY = "dfca71928277209b"
    private const val APP_SEC = "b5475a8825547a4fc26c7d518eaaa02e"
    private const val PREFS = "bilibili_login"
    private const val PASS = "https://passport.bilibili.com"

    private fun signed(values: Map<String, String>): String {
        val p = values.toMutableMap()
        p["appkey"] = APP_KEY
        p["ts"] = (System.currentTimeMillis() / 1000).toString()
        val raw = p.toSortedMap().entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        } + APP_SEC
        p["sign"] = MessageDigest.getInstance("MD5").digest(raw.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return p.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }
    }

    private fun request(url: String, post: Boolean = false, body: String? = null, cookie: String? = null): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = if (post) "POST" else "GET"
            c.connectTimeout = 12000
            c.readTimeout = 15000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            c.setRequestProperty("Referer", "https://www.bilibili.com/")
            c.setRequestProperty("Accept", "application/json")
            if (post) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
                c.outputStream.use { it.write(body.orEmpty().toByteArray(Charsets.UTF_8)) }
            }
            if (!cookie.isNullOrBlank()) c.setRequestProperty("Cookie", cookie)
            val status = c.responseCode
            val stream = if (status in 200..299) c.inputStream else c.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (response.trimStart().startsWith("<")) {
                error("Bilibili 登录接口返回了网页而非 JSON（HTTP $status），请稍后重试")
            }
            return JSONObject(response)
        } finally { c.disconnect() }
    }

    suspend fun createQr(): LoginQr = withContext(Dispatchers.IO) {
        val q = signed(mapOf("local_id" to "0", "platform" to "android", "mobi_app" to "android_hd"))
        val root = request("$PASS/x/passport-tv-login/qrcode/auth_code", true, q)
        check(root.optInt("code") == 0) { root.optString("message", "二维码申请失败") }
        val d = root.getJSONObject("data")
        LoginQr(d.getString("auth_code"), d.getString("url"))
    }

    suspend fun pollQr(authCode: String): Pair<Int, String?> = withContext(Dispatchers.IO) {
        val q = signed(mapOf("auth_code" to authCode, "local_id" to "0"))
        val root = request("$PASS/x/passport-tv-login/qrcode/poll", true, q)
        val code = root.optInt("code", -1)
        if (code != 0) return@withContext code to null
        val a = root.getJSONObject("data").getJSONObject("cookie_info").getJSONArray("cookies")
        val cookie = buildList {
            for (i in 0 until a.length()) {
                val item = a.getJSONObject(i)
                add(item.optString("name") + "=" + item.optString("value"))
            }
        }.joinToString("; ")
        code to cookie
    }

    suspend fun validateCookie(cookie: String): BiliUser = withContext(Dispatchers.IO) {
        val normalized = cookie.split(";").map { it.trim() }.filter { it.contains("=") }.joinToString("; ")
        require(normalized.contains("SESSDATA=") && normalized.contains("bili_jct=")) {
            "Cookie 缺少 SESSDATA 或 bili_jct"
        }
        val root = request("https://api.bilibili.com/x/web-interface/nav", cookie = normalized)
        val data = root.optJSONObject("data")
        check(root.optInt("code") == 0 && data?.optBoolean("isLogin") == true) { "Cookie 无效或已过期" }
        val stat = runCatching {
            request("https://api.bilibili.com/x/web-interface/nav/stat", cookie = normalized)
                .optJSONObject("data")
        }.getOrNull()
        BiliUser(
            mid = data!!.optString("mid"),
            name = data.optString("uname"),
            face = data.optString("face"),
            dynamicCount = stat?.optLong("dynamic_count")?.takeIf { it >= 0L },
            following = stat?.optLong("following")?.takeIf { it >= 0L },
            follower = stat?.optLong("follower")?.takeIf { it >= 0L },
        )
    }

    suspend fun saveCookie(context: Context, cookie: String): BiliUser {
        val user = validateCookie(cookie)
        val normalized = cookie.split(";").map { it.trim() }.filter { it.contains("=") }.joinToString("; ")
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("cookie", normalized).apply()
        return user
    }

    suspend fun currentUser(context: Context): BiliUser? {
        val cookie = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("cookie", "").orEmpty()
        return if (cookie.isBlank()) null else runCatching { validateCookie(cookie) }.getOrNull()
    }

    fun qrBitmap(value: String, size: Int = 560): Bitmap {
        val matrix = MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, size, size)
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { b ->
            for (x in 0 until size) for (y in 0 until size) {
                b.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
    }
}
