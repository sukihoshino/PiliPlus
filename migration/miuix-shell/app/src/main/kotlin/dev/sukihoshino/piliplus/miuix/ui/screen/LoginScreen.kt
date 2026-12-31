package dev.sukihoshino.piliplus.miuix.ui.screen

import android.graphics.Color as AndroidColor
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sukihoshino.piliplus.miuix.data.BiliUser
import dev.sukihoshino.piliplus.miuix.data.BilibiliLoginRepository
import dev.sukihoshino.piliplus.miuix.data.LoginCaptchaInfo
import dev.sukihoshino.piliplus.miuix.data.LoginCaptchaProof
import dev.sukihoshino.piliplus.miuix.data.LoginCaptchaRequired
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class LoginModeItem(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private class LoginCaptchaBridge(
    private val callback: (String) -> Unit,
) {
    @JavascriptInterface
    fun onResult(value: String) {
        callback(value)
    }
}

@Composable
private fun LoginCaptchaWebView(
    captcha: LoginCaptchaInfo,
    onResult: (String) -> Unit,
) {
    val html = remember(captcha) {
        val callbackName = "geetest_" + System.currentTimeMillis()
        val js = "var C,S,T,t;" +
            "function R(n,o){if(n==='success'){window.PiliPlusCaptcha.onResult(JSON.stringify(o));}else if(n==='error'){document.getElementById('captchaStatus').textContent='验证码加载或验证失败，请关闭后重试';}}" +
            "T=()=>{if(C&&S&&!t){t=Geetest(C).onSuccess(()=>R('success',t.getValidate())).onError(o=>R('error',o)).onClose(o=>R('close',o));t.onReady(()=>t.verify())}};" +
            "window['" + callbackName + "']=(d)=>{if(!d||d.status!=='success'){R('error',d);return;}C=Object.assign({gt:'" + captcha.gt + "',challenge:'" + captcha.challenge + "',offline:false,new_captcha:true,product:'bind',width:'100%',https:true,protocol:'https://'},d.data);T()};" +
            "G=()=>{S=1;T()};"
        "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width, initial-scale=1'>" +
            "<style>html,body{margin:0;padding:0;background:transparent;color:#888;font-family:sans-serif}#captchaStatus{text-align:center;padding:16px}</style>" +
            "</head><body><div id='captchaStatus'>正在加载安全验证…</div><script>" + js + "</script>" +
            "<script src='https://static.geetest.com/static/js/fullpage.0.0.0.js' onload='G()' onerror=\"document.getElementById('captchaStatus').textContent='验证码脚本加载失败'\"></script>" +
            "<script src='https://api.geetest.com/gettype.php?gt=" + captcha.gt + "&callback=" + callbackName + "'></script>" +
            "</body></html>"
    }
    var webView by remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                removeJavascriptInterface("PiliPlusCaptcha")
                destroy()
            }
            webView = null
        }
    }
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                settings.allowFileAccess = false
                addJavascriptInterface(LoginCaptchaBridge(onResult), "PiliPlusCaptcha")
                webViewClient = WebViewClient()
                loadDataWithBaseURL("https://www.geetest.com/", html, "text/html", "UTF-8", null)
                webView = this
            }
        },
        modifier = Modifier.fillMaxWidth().height(340.dp),
        update = { webView = it },
    )
}

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    onLoggedIn: (BiliUser) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) } // password, sms, qr, cookie
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var tel by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf("86") }
    var smsCode by remember { mutableStateOf("") }
    var captchaKey by remember { mutableStateOf("") }
    var smsCooldownUntil by remember { mutableLongStateOf(0L) }
    var smsExpiresAt by remember { mutableLongStateOf(0L) }
    var smsCooldown by remember { mutableIntStateOf(0) }
    var qrRefreshKey by remember { mutableIntStateOf(0) }
    var qrUrl by remember { mutableStateOf("") }
    var authCode by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var cookie by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var captchaInfo by remember { mutableStateOf<LoginCaptchaInfo?>(null) }
    var captchaPurpose by remember { mutableIntStateOf(0) } // 0 password, 1 SMS send
    var captchaError by remember { mutableStateOf("") }

    val modes = remember {
        listOf(
            LoginModeItem("密码", Icons.Rounded.Password),
            LoginModeItem("短信", Icons.Rounded.Sms),
            LoginModeItem("扫码", Icons.Rounded.QrCode2),
            LoginModeItem("Cookie", Icons.Rounded.Cookie),
        )
    }

    fun completeLogin(user: BiliUser) {
        onLoggedIn(user)
        onDismiss()
    }

    fun submitPassword(proof: LoginCaptchaProof? = null) {
        if (busy) return
        scope.launch {
            busy = true
            status = "正在登录…"
            try {
                val user = BilibiliLoginRepository.loginByPassword(context, username.trim(), password, proof)
                completeLogin(user)
            } catch (captcha: LoginCaptchaRequired) {
                captchaPurpose = 0
                captchaInfo = captcha.captcha
                status = captcha.message ?: "请完成安全验证"
            } catch (failure: Exception) {
                status = failure.message ?: "登录失败，请稍后重试"
            } finally {
                busy = false
            }
        }
    }

    fun requestSmsCode(proof: LoginCaptchaProof? = null) {
        if (busy) return
        scope.launch {
            busy = true
            status = "正在申请短信验证码…"
            try {
                captchaKey = BilibiliLoginRepository.sendSmsCode(context, tel.trim(), countryCode.trim(), proof)
                smsCooldownUntil = System.currentTimeMillis() + 60_000L
                smsExpiresAt = System.currentTimeMillis() + 5 * 60_000L
                status = "验证码已发送，请注意查收"
            } catch (captcha: LoginCaptchaRequired) {
                captchaPurpose = 1
                captchaInfo = captcha.captcha
                status = captcha.message ?: "请完成安全验证后继续"
            } catch (failure: Exception) {
                status = failure.message ?: "发送验证码失败"
            } finally {
                busy = false
            }
        }
    }

    fun submitSmsLogin() {
        if (busy) return
        if (smsExpiresAt == 0L || System.currentTimeMillis() > smsExpiresAt) {
            status = "短信验证码已过期，请重新获取"
            return
        }
        scope.launch {
            busy = true
            status = "正在验证短信验证码…"
            try {
                val user = BilibiliLoginRepository.loginBySms(
                    context,
                    tel.trim(),
                    countryCode.trim(),
                    smsCode.trim(),
                    captchaKey,
                )
                completeLogin(user)
            } catch (failure: Exception) {
                status = failure.message ?: "短信登录失败"
            } finally {
                busy = false
            }
        }
    }

    fun finishCaptcha(raw: String) {
        scope.launch {
            runCatching {
                val result = JSONObject(raw)
                val validate = result.optString("geetest_validate")
                val seccode = result.optString("geetest_seccode")
                val challenge = result.optString("geetest_challenge")
                check(validate.isNotBlank() && seccode.isNotBlank() && challenge.isNotBlank()) {
                    "验证码结果不完整，请重试"
                }
                LoginCaptchaProof(
                    validate = validate,
                    seccode = seccode,
                    challenge = challenge,
                    token = captchaInfo?.token.orEmpty(),
                )
            }.onSuccess { proof ->
                captchaInfo = null
                if (captchaPurpose == 0) submitPassword(proof) else requestSmsCode(proof)
            }.onFailure {
                captchaError = it.message ?: "验证码解析失败"
            }
        }
    }

    LaunchedEffect(mode, qrRefreshKey) {
        if (mode == 2) {
            qrUrl = ""
            status = "正在获取二维码…"
            try {
                val qr = BilibiliLoginRepository.createQr()
                authCode = qr.authCode
                qrUrl = qr.url
                status = "请使用哔哩哔哩官方 App 扫码"
                while (true) {
                    delay(2000)
                    val result = BilibiliLoginRepository.pollQr(authCode)
                    when (result.first) {
                        0 -> {
                            val user = BilibiliLoginRepository.saveCookie(context, result.second.orEmpty())
                            completeLogin(user)
                            break
                        }
                        86038 -> {
                            status = "二维码已过期，请刷新"
                            break
                        }
                        86090 -> status = "已扫码，请在手机上确认"
                        86039 -> status = "等待扫码确认"
                        86101 -> status = "等待扫码"
                        else -> status = "登录状态：" + result.first
                    }
                }
            } catch (e: Exception) {
                status = e.message ?: "二维码获取失败"
            }
        }
    }

    LaunchedEffect(smsCooldownUntil) {
        while (smsCooldownUntil > 0L) {
            val remaining = ((smsCooldownUntil - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            smsCooldown = remaining
            if (remaining == 0) break
            delay(250)
        }
        smsCooldown = 0
    }

    Column(
        modifier = modifier.fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "返回", tint = MiuixTheme.colorScheme.onSurface)
            }
            Text("登录", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            if (mode == 2) {
                IconButton(onClick = { qrRefreshKey++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新二维码", tint = MiuixTheme.colorScheme.onSurface)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            modes.forEachIndexed { index, item ->
                Column(
                    modifier = Modifier.weight(1f)
                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                        .clickable {
                            if (mode != index) {
                                mode = index
                                status = ""
                                captchaInfo = null
                            }
                        }
                        .padding(top = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            item.icon,
                            contentDescription = null,
                            tint = if (mode == index) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            item.title,
                            fontSize = 13.sp,
                            color = if (mode == index) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth(0.56f).height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (mode == index) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surface),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MiuixTheme.colorScheme.surfaceContainerHigh))

        if (captchaInfo != null) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("安全验证", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                Text("请完成下方验证，验证结果仅用于本次登录。", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                LoginCaptchaWebView(captchaInfo!!) { result -> finishCaptcha(result) }
                if (captchaError.isNotBlank()) {
                    Text(captchaError, color = MiuixTheme.colorScheme.primary, fontSize = 12.sp)
                }
                TextButton(onClick = { captchaInfo = null }) { Text("取消验证") }
            }
        } else when (mode) {
            0 -> {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("使用账号密码登录", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.onSurface)
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("账号") },
                        placeholder = { Text("手机号或邮箱") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("密码") },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                )
                            }
                        },
                    )
                    Button(
                        onClick = { submitPassword() },
                        enabled = !busy && username.isNotBlank() && password.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (busy) "登录中…" else "登录") }
                    Text(
                        "密码会按 PiliPlus 原版流程使用 Bilibili 公钥在本地 RSA 加密后提交；应用不会保存明文密码。",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (status.isNotBlank()) {
                        Text(status, fontSize = 12.sp, color = MiuixTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            1 -> {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("使用手机短信验证码登录", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = countryCode,
                            onValueChange = { countryCode = it.filter(Char::isDigit).take(4) },
                            modifier = Modifier.width(100.dp),
                            singleLine = true,
                            label = { Text("区号") },
                            prefix = { Text("+") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        OutlinedTextField(
                            value = tel,
                            onValueChange = { tel = it.filter(Char::isDigit).take(20) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("手机号") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = smsCode,
                            onValueChange = { smsCode = it.filter(Char::isDigit).take(8) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("短信验证码") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        TextButton(
                            enabled = !busy && tel.isNotBlank() && smsCooldown == 0,
                            onClick = { requestSmsCode() },
                        ) {
                            Text(if (smsCooldown > 0) smsCooldown.toString() + " 秒" else "获取验证码")
                        }
                    }
                    Button(
                        onClick = { submitSmsLogin() },
                        enabled = !busy && tel.isNotBlank() && smsCode.isNotBlank() && captchaKey.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (busy) "验证中…" else "登录") }
                    if (status.isNotBlank()) {
                        Text(status, fontSize = 12.sp, color = MiuixTheme.colorScheme.primary)
                    }
                    Text(
                        "短信验证码由 Bilibili 官方登录接口发送；请确认手机号和区号正确。",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            2 -> {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("使用 bilibili 官方 App 扫码登录", fontSize = 15.sp, color = MiuixTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(10.dp))
                    Text(status, fontSize = 12.sp, color = MiuixTheme.colorScheme.primary)
                    Spacer(Modifier.height(20.dp))
                    if (qrUrl.isNotBlank()) {
                        val bitmap = remember(qrUrl) { BilibiliLoginRepository.qrBitmap(qrUrl, 520) }
                        Image(
                            bitmap.asImageBitmap(),
                            contentDescription = "登录二维码",
                            modifier = Modifier.size(220.dp).background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(8.dp)).padding(8.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(220.dp).background(MiuixTheme.colorScheme.surfaceContainer, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Text("二维码加载中…", color = MiuixTheme.colorScheme.onSurfaceVariantSummary) }
                    }
                    Spacer(Modifier.height(18.dp))
                    TextButton(onClick = { qrRefreshKey++ }) { Text("刷新二维码") }
                }
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("使用 Cookie 登录", fontSize = 15.sp, color = MiuixTheme.colorScheme.onSurface)
                    Text("仅粘贴你自己的 Cookie。它属于敏感登录凭据，请勿分享或发送给他人。", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    OutlinedTextField(
                        value = cookie,
                        onValueChange = { cookie = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Cookie") },
                        minLines = 2,
                        maxLines = 8,
                    )
                    Text(status, fontSize = 12.sp, color = MiuixTheme.colorScheme.primary)
                    Button(
                        enabled = !busy && cookie.isNotBlank(),
                        onClick = {
                            scope.launch {
                                busy = true
                                runCatching { BilibiliLoginRepository.saveCookie(context, cookie) }
                                    .onSuccess { completeLogin(it) }
                                    .onFailure { status = it.message ?: "登录失败" }
                                busy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (busy) "验证中…" else "登录") }
                }
            }
        }
    }
}
