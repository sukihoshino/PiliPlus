package dev.sukihoshino.piliplus.miuix.ui.screen

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.sukihoshino.piliplus.miuix.data.BilibiliPlaybackRepository
import dev.sukihoshino.piliplus.miuix.data.HomeVideo
import dev.sukihoshino.piliplus.miuix.data.PlaybackSource
import dev.sukihoshino.piliplus.miuix.player.MpvPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

@Composable
fun MpvVideoPlayerScreen(
    video: HomeVideo,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    BackHandler(enabled = true, onBack = onBack)
    val player = remember(video.aid, video.bvid) { runCatching { MpvPlayer() }.onFailure { Log.e("PiliPlus-MPV", "MPV 初始化失败 aid=${video.aid} bvid=${video.bvid}", it) }.getOrNull() }
    if (player == null) {
        Box(modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text("MPV 原生播放器初始化失败，请查看 Logcat 中的 PiliPlus-MPV 日志", color = Color.White)
        }
        return
    }

    var selectedCid by remember(video.aid, video.bvid) { mutableStateOf(video.cid) }
    var pages by remember(video.aid, video.bvid) { mutableStateOf<List<dev.sukihoshino.piliplus.miuix.data.PlaybackPage>>(emptyList()) }
    var pagesLoaded by remember(video.aid, video.bvid) { mutableStateOf(false) }
    var selectedQuality by remember(video.aid, video.bvid) { mutableIntStateOf(80) }
    var selectedAudioQuality by remember(video.aid, video.bvid) { mutableIntStateOf(30232) }
    var speed by remember(video.aid, video.bvid) { mutableStateOf(1f) }
    var repeatOne by remember(video.aid, video.bvid) { mutableStateOf(false) }
    var qualityOptions by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var audioOptions by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var currentSource by remember { mutableStateOf<PlaybackSource?>(null) }
    var activeVideoCandidates by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeVideoIndex by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var positionSeconds by remember { mutableStateOf(0.0) }
    var durationSeconds by remember { mutableStateOf(0.0) }
    var isPaused by remember { mutableStateOf(false) }
    var retryAttempts by remember(video.aid, video.bvid) { mutableIntStateOf(0) }
    var sourceReloadToken by remember(video.aid, video.bvid) { mutableIntStateOf(0) }
    var pageMenu by remember { mutableStateOf(false) }
    var qualityMenu by remember { mutableStateOf(false) }
    var audioMenu by remember { mutableStateOf(false) }
    var speedMenu by remember { mutableStateOf(false) }
    var seeking by remember { mutableStateOf(false) }
    var seekPreview by remember { mutableStateOf(0.0) }

    LaunchedEffect(video.aid, video.bvid) {
        try {
            pages = BilibiliPlaybackRepository.loadPages(context, video.aid, video.bvid)
            if (selectedCid <= 0L) selectedCid = pages.firstOrNull()?.cid ?: 0L
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            pages = emptyList()
        } finally {
            pagesLoaded = true
        }
    }

    LaunchedEffect(player, selectedCid, selectedQuality, selectedAudioQuality, pagesLoaded, sourceReloadToken) {
        if (!pagesLoaded) return@LaunchedEffect
        loading = true
        errorMessage = null
        try {
            val source = BilibiliPlaybackRepository.loadSource(
                context, video.aid, video.bvid, selectedCid, selectedQuality, selectedAudioQuality
            )
            currentCoroutineContext().ensureActive()
            currentSource = source
            activeVideoCandidates = (listOf(source.url) + source.backupVideoUrls).distinct()
            activeVideoIndex = 0
            Log.i("PiliPlus-MPV", "播放源已获取 aid=${video.aid} cid=$selectedCid quality=${source.quality} audio=${source.audioQualityId} videoHost=${runCatching { java.net.URL(source.url).host }.getOrDefault("unknown")} audioHost=${source.audioUrl?.let { runCatching { java.net.URL(it).host }.getOrDefault("unknown") } ?: "none"}")
            qualityOptions = source.videoQualities
            audioOptions = source.audioQualities
            player.open(source.url, source.audioUrl, source.requestHeaders)
            player.setSpeed(speed)
            player.setProperty("loop-file", if (repeatOne) "inf" else "no")
            retryAttempts = 0
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            errorMessage = failure.message ?: "MPV 播放地址加载失败"
            Log.e("PiliPlus-MPV", "播放地址获取/打开失败 aid=${video.aid} cid=$selectedCid quality=$selectedQuality", failure)
        } finally {
            loading = false
        }
    }

    DisposableEffect(player) { onDispose { player.release() } }

    LaunchedEffect(player, selectedCid) {
        var lastHeartbeatAt = 0L
        while (true) {
            val playbackState = runCatching {
                Triple(
                    player.getDouble("time-pos").coerceAtLeast(0.0),
                    player.getDouble("duration").coerceAtLeast(0.0),
                    player.isPaused(),
                )
            }.onFailure { failure ->
                Log.e("PiliPlus-MPV", "读取 MPV 播放状态失败 aid=${video.aid}", failure)
                if (!loading) errorMessage = "播放器状态读取失败：" + (failure.message ?: "未知错误")
            }.getOrNull()
            if (playbackState != null) {
                positionSeconds = playbackState.first
                durationSeconds = playbackState.second
                isPaused = playbackState.third
            }

            // Keep queued end-file events until a replacement source has finished loading.
            val mpvFailure = if (!loading) {
                runCatching { player.pollError() }
                    .onFailure { Log.e("PiliPlus-MPV", "读取 MPV 事件失败 aid=${video.aid}", it) }
                    .getOrNull()
            } else null

            if (mpvFailure != null) {
                if (activeVideoIndex < activeVideoCandidates.lastIndex) {
                    activeVideoIndex++
                    val alternateUrl = activeVideoCandidates[activeVideoIndex]
                    Log.w("PiliPlus-MPV", "主播放地址加载失败，切换备用视频源 index=$activeVideoIndex/${activeVideoCandidates.lastIndex} aid=${video.aid} cid=${selectedCid} host=${runCatching { java.net.URL(alternateUrl).host }.getOrDefault("unknown")} reason=$mpvFailure")
                    val alternateResult = runCatching {
                        player.open(alternateUrl, currentSource?.audioUrl, currentSource?.requestHeaders.orEmpty())
                    }
                    if (alternateResult.isFailure) {
                        val failure = alternateResult.exceptionOrNull()
                        errorMessage = "备用播放源打开失败：" + (failure?.message ?: mpvFailure)
                        Log.e("PiliPlus-MPV", "备用视频源打开失败 index=$activeVideoIndex", failure)
                    } else {
                        errorMessage = null
                    }
                } else if (retryAttempts < 2) {
                    val attempt = retryAttempts
                    retryAttempts++
                    val quality = if (attempt == 0) selectedQuality else 32
                    loading = true
                    errorMessage = "MPV 播放流异常，正在刷新播放地址…"
                    try {
                        val refreshed = BilibiliPlaybackRepository.loadSource(
                            context, video.aid, video.bvid, selectedCid, quality, selectedAudioQuality
                        )
                        currentCoroutineContext().ensureActive()
                        currentSource = refreshed
                        activeVideoCandidates = (listOf(refreshed.url) + refreshed.backupVideoUrls).distinct()
                        activeVideoIndex = 0
                        Log.w("PiliPlus-MPV", "MPV 播放错误，刷新播放源 attempt=$retryAttempts aid=${video.aid} cid=${selectedCid} reason=$mpvFailure")
                        player.open(refreshed.url, refreshed.audioUrl, refreshed.requestHeaders)
                        errorMessage = null
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        errorMessage = "MPV 地址刷新失败：" + (failure.message ?: mpvFailure)
                        Log.e("PiliPlus-MPV", "播放源刷新失败 aid=${video.aid} cid=${selectedCid}", failure)
                    } finally {
                        loading = false
                    }
                } else {
                    errorMessage = "MPV 播放失败：" + mpvFailure
                    Log.e("PiliPlus-MPV", "MPV 播放失败 aid=${video.aid} cid=${selectedCid}：$mpvFailure")
                }
            }

            if (!isPaused && positionSeconds > 0.0 &&
                System.currentTimeMillis() - lastHeartbeatAt >= 5_000L
            ) {
                runCatching {
                    BilibiliPlaybackRepository.reportProgress(
                        context, video.aid, video.bvid, selectedCid, positionSeconds.toLong()
                    )
                }
                lastHeartbeatAt = System.currentTimeMillis()
            }
            delay(350)
        }
    }

    Column(
        modifier = modifier.fillMaxSize().background(Color.Black),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
            }
            Text(video.title, modifier = Modifier.weight(1f), color = Color.White, maxLines = 1)
        }
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { viewContext ->
                    TextureView(viewContext).apply {
                        isOpaque = false
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            private var outputSurface: Surface? = null
                            override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                                surfaceTexture.setDefaultBufferSize(width.coerceAtLeast(1), height.coerceAtLeast(1))
                                outputSurface = Surface(surfaceTexture)
                                runCatching { player.attachSurface(outputSurface!!, width, height) }
                                    .onFailure {
                                        errorMessage = it.message ?: "MPV Surface 连接失败"
                                        Log.e("PiliPlus-MPV", "Surface 连接失败 aid=${video.aid}", it)
                                    }
                            }
                            override fun onSurfaceTextureSizeChanged(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                                surfaceTexture.setDefaultBufferSize(width.coerceAtLeast(1), height.coerceAtLeast(1))
                                player.resizeSurface(width, height)
                            }
                            override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                                player.detachSurface()
                                outputSurface?.release()
                                outputSurface = null
                                return true
                            }
                            override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (loading) CircularProgressIndicator(color = Color.White)
        }
        if (durationSeconds > 0.0) {
            Slider(
                value = (if (seeking) seekPreview else positionSeconds).toFloat()
                    .div(durationSeconds.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f),
                onValueChange = {
                    seeking = true
                    seekPreview = it.toDouble() * durationSeconds
                },
                onValueChangeFinished = {
                    player.seek(seekPreview)
                    seeking = false
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = { player.setPaused(!isPaused) }) {
                Icon(
                    if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = "播放/暂停",
                    tint = Color.White,
                )
            }
            Text(
                formatMpvTime(positionSeconds) + " / " + formatMpvTime(durationSeconds),
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            Box {
                TextButton(onClick = { pageMenu = true }) { Text("分P", color = Color.White) }
                DropdownMenu(expanded = pageMenu, onDismissRequest = { pageMenu = false }) {
                    pages.forEach { page ->
                        DropdownMenuItem(
                            text = { Text("P" + page.page + " · " + page.part) },
                            onClick = {
                                pageMenu = false
                                if (selectedCid != page.cid) {
                                    selectedCid = page.cid
                                    retryAttempts = 0
                                }
                            },
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                TextButton(onClick = { qualityMenu = true }) { Text("画质", color = Color.White) }
                DropdownMenu(expanded = qualityMenu, onDismissRequest = { qualityMenu = false }) {
                    qualityOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.second) },
                            onClick = { selectedQuality = option.first; qualityMenu = false; retryAttempts = 0 },
                        )
                    }
                }
            }
            Box {
                TextButton(onClick = { audioMenu = true }) { Text("音质", color = Color.White) }
                DropdownMenu(expanded = audioMenu, onDismissRequest = { audioMenu = false }) {
                    audioOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.second) },
                            onClick = { selectedAudioQuality = option.first; audioMenu = false; retryAttempts = 0 },
                        )
                    }
                }
            }
            Box {
                TextButton(onClick = { speedMenu = true }) { Text("倍速 " + speed + "x", color = Color.White) }
                DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f).forEach { value ->
                        DropdownMenuItem(
                            text = { Text(value.toString() + "x") },
                            onClick = { speed = value; player.setSpeed(value); speedMenu = false },
                        )
                    }
                }
            }
            TextButton(onClick = {
                repeatOne = !repeatOne
                player.setProperty("loop-file", if (repeatOne) "inf" else "no")
            }) {
                Text(if (repeatOne) "单集循环" else "循环关闭", color = Color.White)
            }
        }
        if (errorMessage != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    errorMessage ?: "",
                    color = Color(0xFFFFB4AB),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        retryAttempts = 0
                        activeVideoIndex = 0
                        loading = true
                        sourceReloadToken++
                    },
                ) { Text("重试", color = Color.White) }
            }
        }
        if (currentSource != null) {
            Text("MPV/libmpv 原生播放器", color = Color(0xFF9AD0FF), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
    }
}

private fun formatMpvTime(seconds: Double): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val remainder = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, remainder)
    else "%02d:%02d".format(minutes, remainder)
}
