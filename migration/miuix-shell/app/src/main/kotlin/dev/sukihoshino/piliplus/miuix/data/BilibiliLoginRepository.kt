package dev.sukihoshino.piliplus.miuix.data

import android.content.Context
import android.net.Uri
import android.util.Base64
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
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import java.util.UUID

data class LoginQr(val authCode: String, val url: String)
data class LoginCaptchaInfo(val gt: String, val challenge: String, val token: String)
data class LoginCaptchaProof(val validate: String, val seccode: String, val challenge: String, val token: String)
class LoginCaptchaRequired(val captcha: LoginCaptchaInfo, message: String = "需要完成安全验证") : Exception(message)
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


    private const val APP_KEY = "dfca71928277209b"
    private const val APP_SEC = "b5475a8825547a4fc26c7d518eaaa02e"
    private const val APP_USER_AGENT =
        "Mozilla/5.0 BiliDroid/2.0.1 (bbcallen@gmail.com) os/android model/android_hd mobi_app/android_hd build/2001100 channel/master innerVer/2001100 osVer/15 network/2"
    private const val APP_STATISTICS = """{"appId":5,"platform":3,"version":"2.0.1","abtest":""}"""

    private data class AppIdentity(val buvid: String, val deviceId: String)

    private fun appIdentity(context: Context): AppIdentity {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val buvid = prefs.getString("login_buvid", null) ?: run {
            val digest = MessageDigest.getInstance("MD5")
                .digest(ByteArray(16).also { SecureRandom().nextBytes(it) })
                .joinToString("") { "%02X".format(it) }
            ("XY" + digest[2] + digest[12] + digest[22] + digest).also {
                prefs.edit().putString("login_buvid", it).apply()
            }
        }
        val deviceId = prefs.getString("login_device_id", null) ?: UUID.randomUUID()
            .toString().replace("-", "").also {
                prefs.edit().putString("login_device_id", it).apply()
            }
        return AppIdentity(buvid, deviceId)
    }

    private fun encodeForm(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun md5Hex(value: String): String =
        MessageDigest.getInstance("MD5").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun signedAppParams(values: Map<String, String>): LinkedHashMap<String, String> {
        val params = LinkedHashMap(values)
        params["appkey"] = APP_KEY
        params["ts"] = (System.currentTimeMillis() / 1000L).toString()
        val signatureBase = params.toSortedMap().entries.joinToString("&") { (key, value) ->
            encodeForm(key) + "=" + encodeForm(value)
        } + APP_SEC
        params["sign"] = md5Hex(signatureBase)
        return params
    }

    private fun postAppSigned(
        context: Context,
        endpoint: String,
        values: Map<String, String>,
    ): JSONObject {
        val identity = appIdentity(context)
        val params = signedAppParams(values)
        val body = params.entries.joinToString("&") { (key, value) ->
            encodeForm(key) + "=" + encodeForm(value)
        }
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 20000
            doOutput = true
            setRequestProperty("User-Agent", APP_USER_AGENT)
            setRequestProperty("Referer", "https://passport.bilibili.com/")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
            setRequestProperty("buvid", identity.buvid)
            setRequestProperty("env", "prod")
            setRequestProperty("app-key", "android_hd")
        }
        return try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (response.trimStart().startsWith("<")) {
                error("PiliPlus 登录接口返回网页（HTTP " + status + "），请稍后重试")
            }
            JSONObject(response)
        } finally {
            connection.disconnect()
        }
    }

    private fun encryptRsa(publicKeyPem: String, plainText: String): String {
        val keyBody = publicKeyPem
            .replace("\\n", "\n")
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .filterNot { it.isWhitespace() }
        val keyBytes = Base64.decode(keyBody, Base64.DEFAULT)
        val publicKey = KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(keyBytes))
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, publicKey)
        return Base64.encodeToString(
            cipher.doFinal(plainText.toByteArray(Charsets.UTF_8)),
            Base64.NO_WRAP,
        )
    }

    private fun randomString(length: Int): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val random = SecureRandom()
        return buildString(length) {
            repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    private suspend fun getWebKey(): Pair<String, String> = withContext(Dispatchers.IO) {
        val root = request("$PASS/x/passport-login/web/key")
        val data = root.optJSONObject("data")
        check(root.optInt("code", -1) == 0 && data != null) {
            root.optString("message").ifBlank { "获取登录公钥失败" }
        }
        val salt = data!!.optString("hash")
        val key = data.optString("key")
        check(salt.isNotBlank() && key.isNotBlank()) { "登录公钥数据不完整" }
        salt to key
    }

    private fun captchaFromUrl(value: String?): LoginCaptchaInfo? {
        if (value.isNullOrBlank()) return null
        val uri = Uri.parse(value)
        val gt = uri.getQueryParameter("gee_gt").orEmpty()
        val challenge = uri.getQueryParameter("gee_challenge").orEmpty()
        val token = uri.getQueryParameter("recaptcha_token").orEmpty()
        return if (gt.isNotBlank() && challenge.isNotBlank() && token.isNotBlank()) {
            LoginCaptchaInfo(gt, challenge, token)
        } else null
    }

    private suspend fun preCapture(): LoginCaptchaInfo = withContext(Dispatchers.IO) {
        val root = request("$PASS/x/safecenter/captcha/pre", post = true, body = "")
        val data = root.optJSONObject("data")
        val gt = data?.optString("gee_gt").orEmpty()
        val challenge = data?.optString("gee_challenge").orEmpty()
        val token = data?.optString("recaptcha_token").orEmpty()
        check(root.optInt("code", -1) == 0 && gt.isNotBlank() && challenge.isNotBlank() && token.isNotBlank()) {
            root.optString("message").ifBlank { "获取极验参数失败" }
        }
        LoginCaptchaInfo(gt, challenge, token)
    }

    private suspend fun saveLoginResponse(context: Context, root: JSONObject): BiliUser {
        val code = root.optInt("code", -1)
        val data = root.optJSONObject("data")
        if (code != 0) {
            val challenge = captchaFromUrl(data?.optString("url"))
                ?: captchaFromUrl(data?.optString("recaptcha_url"))
            if (challenge != null) throw LoginCaptchaRequired(challenge)
            error(root.optString("message").ifBlank { "登录失败（" + code + "）" })
        }
        if (data?.optInt("status") == 2) {
            error(data.optString("message").ifBlank { "账号需要额外安全验证，请改用短信或扫码登录" })
        }
        val cookieArray = data?.optJSONObject("cookie_info")?.optJSONArray("cookies")
            ?: error("登录接口未返回 Cookie，可能触发账号风控，请尝试扫码登录")
        val cookie = buildList {
            for (index in 0 until cookieArray.length()) {
                val item = cookieArray.optJSONObject(index) ?: continue
                val name = item.optString("name")
                val value = item.optString("value")
                if (name.isNotBlank()) add(name + "=" + value)
            }
        }.joinToString("; ")
        check(cookie.isNotBlank()) { "登录成功但未返回有效 Cookie" }
        return saveCookie(context, cookie)
    }

    suspend fun loginByPassword(
        context: Context,
        username: String,
        password: String,
        captcha: LoginCaptchaProof? = null,
    ): BiliUser = withContext(Dispatchers.IO) {
        require(username.isNotBlank() && password.isNotBlank()) { "请输入账号和密码" }
        val (salt, publicKey) = getWebKey()
        val identity = appIdentity(context)
        val encryptedPassword = encryptRsa(publicKey, salt + password)
        val encryptedDeviceToken = encryptRsa(publicKey, randomString(16))
        val params = linkedMapOf(
            "bili_local_id" to identity.deviceId,
            "build" to "2001100",
            "buvid" to identity.buvid,
            "c_locale" to "zh_CN",
            "channel" to "master",
            "device" to "phone",
            "device_id" to identity.deviceId,
            "device_name" to "android",
            "device_platform" to "Android15",
            "disable_rcmd" to "0",
            "dt" to encryptedDeviceToken,
            "from_pv" to "main.homepage.avatar-nologin.all.click",
            "from_url" to "bilibili://pegasus/promo",
            "local_id" to identity.buvid,
            "mobi_app" to "android_hd",
            "password" to encryptedPassword,
            "permission" to "ALL",
            "platform" to "android",
            "statistics" to APP_STATISTICS,
            "username" to username,
        )
        captcha?.let {
            params["gee_challenge"] = it.challenge
            params["gee_seccode"] = it.seccode
            params["gee_validate"] = it.validate
            params["recaptcha_token"] = it.token
        }
        val root = postAppSigned(context, "$PASS/x/passport-login/oauth2/login", params)
        saveLoginResponse(context, root)
    }

    suspend fun sendSmsCode(
        context: Context,
        tel: String,
        countryCode: String,
        captcha: LoginCaptchaProof? = null,
    ): String = withContext(Dispatchers.IO) {
        require(tel.isNotBlank()) { "请输入手机号" }
        val identity = appIdentity(context)
        val timestamp = System.currentTimeMillis()
        val params = linkedMapOf(
            "build" to "2001100",
            "buvid" to identity.buvid,
            "c_locale" to "zh_CN",
            "channel" to "master",
            "cid" to countryCode,
            "disable_rcmd" to "0",
            "local_id" to identity.buvid,
            "login_session_id" to md5Hex(identity.buvid + timestamp.toString()),
            "mobi_app" to "android_hd",
            "platform" to "android",
            "s_locale" to "zh_CN",
            "statistics" to APP_STATISTICS,
            "tel" to tel,
            "ts" to (timestamp / 1000L).toString(),
        )
        captcha?.let {
            params["gee_challenge"] = it.challenge
            params["gee_seccode"] = it.seccode
            params["gee_validate"] = it.validate
            params["recaptcha_token"] = it.token
        }
        val root = postAppSigned(context, "$PASS/x/passport-login/sms/send", params)
        val data = root.optJSONObject("data")
        val recaptchaUrl = data?.optString("recaptcha_url").orEmpty()
        if (root.optInt("code", -1) == 0 && recaptchaUrl.isBlank()) {
            val key = data?.optString("captcha_key").orEmpty()
            check(key.isNotBlank()) { "短信接口没有返回 captcha_key" }
            return@withContext key
        }
        val challenge = captchaFromUrl(recaptchaUrl) ?: runCatching { preCapture() }.getOrNull()
        if (challenge != null) throw LoginCaptchaRequired(challenge, root.optString("message"))
        error(root.optString("message").ifBlank { "获取短信验证码失败（" + root.optInt("code", -1) + "）" })
    }

    suspend fun loginBySms(
        context: Context,
        tel: String,
        countryCode: String,
        smsCode: String,
        captchaKey: String,
    ): BiliUser = withContext(Dispatchers.IO) {
        require(tel.isNotBlank()) { "请输入手机号" }
        require(smsCode.isNotBlank()) { "请输入短信验证码" }
        require(captchaKey.isNotBlank()) { "请先获取短信验证码" }
        val (_, publicKey) = getWebKey()
        val identity = appIdentity(context)
        val encryptedDeviceToken = encryptRsa(publicKey, randomString(16))
        val params = linkedMapOf(
            "bili_local_id" to identity.deviceId,
            "build" to "2001100",
            "buvid" to identity.buvid,
            "c_locale" to "zh_CN",
            "captcha_key" to captchaKey,
            "channel" to "master",
            "cid" to countryCode,
            "code" to smsCode,
            "device" to "phone",
            "device_id" to identity.deviceId,
            "device_name" to "android",
            "device_platform" to "Android15",
            "disable_rcmd" to "0",
            "dt" to encryptedDeviceToken,
            "from_pv" to "main.my-information.my-login.0.click",
            "from_url" to "bilibili://user_center/mine",
            "local_id" to identity.buvid,
            "mobi_app" to "android_hd",
            "platform" to "android",
            "s_locale" to "zh_CN",
            "statistics" to APP_STATISTICS,
            "tel" to tel,
        )
        val root = postAppSigned(context, "$PASS/x/passport-login/login/sms", params)
        saveLoginResponse(context, root)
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
