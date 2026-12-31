package dev.sukihoshino.piliplus.miuix.ui.screen

import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.IconButton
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
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class LoginModeItem(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    onLoggedIn: (BiliUser) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) } // password, sms, qr, cookie
    var qrRefreshKey by remember { mutableIntStateOf(0) }
    var qrUrl by remember { mutableStateOf("") }
    var authCode by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("正在获取二维码…") }
    var cookie by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    val modes = remember {
        listOf(
            LoginModeItem("密码", Icons.Rounded.Password),
            LoginModeItem("短信", Icons.Rounded.Sms),
            LoginModeItem("扫码", Icons.Rounded.QrCode2),
            LoginModeItem("Cookie", Icons.Rounded.Cookie),
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                destroy()
            }
            webView = null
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
                            onLoggedIn(user)
                            onDismiss()
                            break
                        }
                        86038 -> {
                            status = "二维码已过期，请刷新"
                            break
                        }
                        86090 -> status = "已扫码，请在手机上确认"
                        86039 -> status = "等待扫码确认"
                        86101 -> status = "等待扫码"
                        else -> status = "登录状态：${result.first}"
                    }
                }
            } catch (e: Exception) {
                status = e.message ?: "二维码获取失败"
            }
        }
    }

    LaunchedEffect(mode) {
        if (mode == 0 || mode == 1) {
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

    Column(
        modifier = modifier.fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                webView?.stopLoading()
                onDismiss()
            }) {
                Icon(Icons.Rounded.Close, contentDescription = "返回", tint = MiuixTheme.colorScheme.onSurface)
            }
            Text("登录", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            if (mode == 0 || mode == 1) {
                IconButton(onClick = { webView?.reload() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新登录页", tint = MiuixTheme.colorScheme.onSurface)
                }
            }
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
                                webView?.stopLoading()
                                mode = index
                                if (index == 0 || index == 1) webView?.loadUrl("https://passport.bilibili.com/login")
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

        Box(Modifier.fillMaxWidth().height(1.dp).background(MiuixTheme.colorScheme.outlineVariant))

        when (mode) {
            0, 1 -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        if (mode == 0) "使用账号密码登录" else "使用手机短信验证登录",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        "身份验证由哔哩哔哩官方页面处理，PiliPlus 不会读取或保存你的密码。",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            CookieManager.getInstance().apply {
                                setAcceptCookie(true)
                                setAcceptThirdPartyCookies(this@apply, true)
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView, url: String) {
                                    CookieManager.getInstance().flush()
                                }
                            }
                            loadUrl("https://passport.bilibili.com/login")
                            webView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    update = { webView = it },
                )
            }
            2 -> {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Spacer(Modifier.height(18.dp))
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
                    Text(
                        "请确认登录页面和二维码来自官方哔哩哔哩服务。",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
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
                    TextButton(
                        enabled = !busy && cookie.isNotBlank(),
                        onClick = {
                            busy = true
                            scope.launch {
                                runCatching { BilibiliLoginRepository.saveCookie(context, cookie) }
                                    .onSuccess {
                                        onLoggedIn(it)
                                        onDismiss()
                                    }
                                    .onFailure { status = it.message ?: "登录失败" }
                                busy = false
                            }
                        },
                    ) { Text(if (busy) "验证中…" else "登录") }
                }
            }
        }
    }
}
