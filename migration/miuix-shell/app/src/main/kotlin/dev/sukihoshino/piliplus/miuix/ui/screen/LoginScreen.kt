package dev.sukihoshino.piliplus.miuix.ui.screen

import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.sukihoshino.piliplus.miuix.data.BiliUser
import dev.sukihoshino.piliplus.miuix.data.BilibiliLoginRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LoginScreen(onDismiss: () -> Unit, onLoggedIn: (BiliUser) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) }
    var qrRefreshKey by remember { mutableIntStateOf(0) }
    var qrUrl by remember { mutableStateOf("") }
    var authCode by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("正在获取二维码…") }
    var cookie by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(mode, qrRefreshKey) {
        if (mode == 0) {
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
                            onLoggedIn(user)
                            onDismiss()
                            break
                        }
                        86038 -> { status = "二维码已过期，请重新获取"; break }
                        86090 -> status = "已扫码，请在手机上确认"
                        86039 -> status = "等待扫码确认"
                        86101 -> status = "等待扫码"
                        else -> status = "登录状态：${result.first}"
                    }
                }
            } catch (e: Exception) { status = e.message ?: "二维码获取失败" }
        }
    } 

    // Login can complete on Passport without redirecting to www.bilibili.com.
    // Watch the shared WebView cookie jar and validate the resulting app session.
    LaunchedEffect(mode) {
        if (mode == 1) {
            val manager = CookieManager.getInstance()
            repeat(120) {
                delay(1500)
                manager.flush()
                val domains = listOf(
                    "https://www.bilibili.com",
                    "https://passport.bilibili.com",
                    "https://account.bilibili.com",
                )
                val merged = domains.flatMap { manager.getCookie(it).orEmpty().split(";") }
                    .map { it.trim() }
                    .filter { it.contains("=") }
                    .distinctBy { it.substringBefore("=") }
                    .joinToString("; ")
                if (merged.contains("SESSDATA=") && merged.contains("bili_jct=")) {
                    val result = runCatching { BilibiliLoginRepository.saveCookie(context, merged) }
                    result.onSuccess {
                        onLoggedIn(it)
                        onDismiss()
                    }
                    if (result.isSuccess) return@LaunchedEffect
                    status = result.exceptionOrNull()?.message ?: "验证登录状态失败"
                }
            }
        }
    }


    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("登录哔哩哔哩", fontSize = 20.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("扫码登录", "账号 / 短信", "Cookie").forEachIndexed { index, label ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .background(
                                    if (mode == index) MiuixTheme.colorScheme.primary.copy(alpha = .18f)
                                    else MiuixTheme.colorScheme.surfaceContainer,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable {
                                    if (mode != index) {
                                        webView?.stopLoading()
                                        mode = index
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                color = if (mode == index) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
                when (mode) {
                    0 -> {
                        if (qrUrl.isNotBlank()) {
                            val bitmap = remember(qrUrl) { BilibiliLoginRepository.qrBitmap(qrUrl) }
                            Image(bitmap.asImageBitmap(), null, Modifier.size(184.dp).align(Alignment.CenterHorizontally))
                        } else Box(Modifier.size(184.dp).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) { Text("二维码加载中…") }
                        Text(status, modifier = Modifier.align(Alignment.CenterHorizontally), fontSize = 13.sp)
                    }
                    1 -> {
                        Text("使用哔哩哔哩官方登录页，支持账号密码及短信验证。", fontSize = 13.sp)
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    CookieManager.getInstance().apply {
                                        setAcceptCookie(true)
                                        setAcceptThirdPartyCookies(this@apply, true)
                                    }
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(view: WebView, url: String) {
                                            if (url.startsWith("https://www.bilibili.com/") || url.startsWith("https://space.bilibili.com/")) {
                                                val raw = CookieManager.getInstance().getCookie("https://www.bilibili.com").orEmpty()
                                                scope.launch {
                                                    runCatching { BilibiliLoginRepository.saveCookie(context, raw) }
                                                        .onSuccess { onLoggedIn(it); onDismiss() }
                                                }
                                            }
                                        }
                                    }
                                    loadUrl("https://passport.bilibili.com/login")
                                    webView = this
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(360.dp)
                        )
                    }
                    else -> {
                        OutlinedTextField(cookie, { cookie = it }, Modifier.fillMaxWidth(), label = { Text("粘贴 Cookie") }, minLines = 3)
                        Text("Cookie 属于敏感登录凭据，请勿分享给他人。", fontSize = 12.sp)
                        Text(status, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (mode == 2) TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    runCatching { BilibiliLoginRepository.saveCookie(context, cookie) }
                        .onSuccess { onLoggedIn(it); onDismiss() }
                        .onFailure { status = it.message ?: "登录失败" }
                    busy = false
                }
            }) { Text(if (busy) "验证中…" else "登录") }
            else TextButton(onClick = { if (mode == 1) webView?.reload() else { qrUrl = ""; status = "正在重新获取二维码…"; qrRefreshKey++ } }) { Text(if (mode == 1) "刷新页面" else "刷新二维码") }
        },
        dismissButton = { TextButton(onClick = { webView?.destroy(); onDismiss() }) { Text("取消") } }
    )
}
