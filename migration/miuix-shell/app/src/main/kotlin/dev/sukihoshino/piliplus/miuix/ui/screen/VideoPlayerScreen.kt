package dev.sukihoshino.piliplus.miuix.ui.screen

import android.net.Uri
import android.content.pm.ActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.ui.PlayerView
import androidx.media3.ui.TrackSelectionDialogBuilder
import androidx.media3.ui.AspectRatioFrameLayout
import dev.sukihoshino.piliplus.miuix.data.BilibiliPlaybackRepository
import dev.sukihoshino.piliplus.miuix.data.HomeVideo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable
fun VideoPlayerScreen(
    video: HomeVideo,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var useMedia3Fallback by remember(video.aid, video.bvid) { mutableStateOf(false) }
    if (useMedia3Fallback) {
        Media3VideoPlayerScreen(video, onBack, modifier)
    } else {
        MpvVideoPlayerScreen(video, onBack, modifier, onFallback = { useMedia3Fallback = true })
    }
}

@Composable
private fun Media3VideoPlayerScreen(
    video: HomeVideo,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var loading by remember(video.aid, video.bvid) { mutableStateOf(true) }
    var error by remember(video.aid, video.bvid) { mutableStateOf<String?>(null) }
    var sourceUrl by remember(video.aid, video.bvid) { mutableStateOf<String?>(null) }
    var playbackError by remember(video.aid, video.bvid) { mutableStateOf<String?>(null) }
    var backupUrls by remember(video.aid, video.bvid) { mutableStateOf<List<String>>(emptyList()) }
    var backupIndex by remember(video.aid, video.bvid) { mutableStateOf(0) }
    var backupAudioUrls by remember(video.aid, video.bvid) { mutableStateOf<List<String>>(emptyList()) }
    var audioBackupIndex by remember(video.aid, video.bvid) { mutableStateOf(0) }
    var activeVideoUrl by remember(video.aid, video.bvid) { mutableStateOf<String?>(null) }
    var activeAudioUrl by remember(video.aid, video.bvid) { mutableStateOf<String?>(null) }
    var selectedCid by remember(video.aid, video.bvid) { mutableStateOf(video.cid) }
    var videoPages by remember(video.aid, video.bvid) { mutableStateOf<List<dev.sukihoshino.piliplus.miuix.data.PlaybackPage>>(emptyList()) }
    var pageMenu by remember { mutableStateOf(false) }
    var selectedQuality by remember(video.aid, video.bvid) { mutableStateOf(80) }
    var selectedAudioQuality by remember(video.aid, video.bvid) { mutableStateOf(30232) }
    var qualityOptions by remember(video.aid, video.bvid) { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var audioOptions by remember(video.aid, video.bvid) { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var qualityMenu by remember { mutableStateOf(false) }
    var audioMenu by remember { mutableStateOf(false) }
    var decoderMenu by remember { mutableStateOf(false) }
    var decoderMode by remember { mutableStateOf("自动") }
    var speedMenu by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }
    var aspectMenu by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var repeatOne by remember { mutableStateOf(false) }
    var refreshAttempts by remember(video.aid, video.bvid) { mutableIntStateOf(0) }
    val playerScope = rememberCoroutineScope()

    val httpFactory = remember {
        DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
            .setUserAgent(
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36",
        ).setDefaultRequestProperties(
            mapOf(
                "Referer" to "https://www.bilibili.com/",
                "Origin" to "https://www.bilibili.com",
                "Accept" to "*/*",
                "Accept-Language" to "zh-CN,zh;q=0.9,en;q=0.8",
            ),
        )
    }
    val exoPlayer = remember(decoderMode) {
        val codecSelector = object : MediaCodecSelector {
            override fun getDecoderInfos(
                mimeType: String,
                requiresSecureDecoder: Boolean,
                requiresTunnelingDecoder: Boolean,
            ) = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType, requiresSecureDecoder, requiresTunnelingDecoder,
            ).let { decoders ->
                when (decoderMode) {
                    "优先硬解" -> decoders.sortedBy { it.softwareOnly }
                    "优先软解" -> decoders.sortedByDescending { it.softwareOnly }
                    else -> decoders
                }
            }
        }
        val renderersFactory = DefaultRenderersFactory(context).setMediaCodecSelector(codecSelector)
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
            }
    }

    val createMediaSource: (dev.sukihoshino.piliplus.miuix.data.PlaybackSource) -> androidx.media3.exoplayer.source.MediaSource = { source ->
        httpFactory.setDefaultRequestProperties(source.requestHeaders + mapOf(
            "Referer" to "https://www.bilibili.com/video/${video.bvid}",
            "Origin" to "https://www.bilibili.com",
            "Accept" to "*/*",
            "Accept-Language" to "zh-CN,zh;q=0.9,en;q=0.8",
        ))
        val factory = DefaultMediaSourceFactory(httpFactory)
        val videoSource = factory.createMediaSource(MediaItem.fromUri(Uri.parse(source.url)))
        if (!source.audioUrl.isNullOrBlank()) {
            val audioSource = factory.createMediaSource(MediaItem.fromUri(Uri.parse(source.audioUrl)))
            MergingMediaSource(videoSource, audioSource)
        } else videoSource
    }

    DisposableEffect(exoPlayer, selectedQuality, selectedAudioQuality) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    playerScope.launch {
                        runCatching {
                            BilibiliPlaybackRepository.reportProgress(context, video.aid, video.bvid, selectedCid, -1L)
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val httpError = generateSequence(error as Throwable?) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()
                val code = httpError?.responseCode
                if (code == 403 && refreshAttempts < 3) {
                    val attempt = refreshAttempts
                    refreshAttempts += 1
                    val resumePosition = exoPlayer.currentPosition
                    val retryQuality = if (attempt == 0) {
                        selectedQuality
                    } else if (selectedQuality > 32) {
                        32
                    } else {
                        16
                    }
                    playbackError = if (attempt == 0) {
                        "CDN 返回 HTTP 403，正在刷新同画质播放地址…"
                    } else {
                        "CDN 仍返回 HTTP 403，正在尝试兼容画质…"
                    }
                    playerScope.launch {
                        try {
                            val refreshed = BilibiliPlaybackRepository.loadSource(
                                context,
                                video.aid,
                                video.bvid,
                                selectedCid,
                                retryQuality,
                                selectedAudioQuality,
                            )
                            sourceUrl = refreshed.url
                            activeVideoUrl = refreshed.url
                            backupUrls = (backupUrls + refreshed.backupVideoUrls)
                                .filter { it.isNotBlank() && it != refreshed.url }
                                .distinct()
                            backupAudioUrls = (backupAudioUrls + refreshed.backupAudioUrls)
                                .filter { it.isNotBlank() && it != refreshed.audioUrl }
                                .distinct()
                            activeAudioUrl = refreshed.audioUrl
                            exoPlayer.setMediaSource(createMediaSource(refreshed))
                            exoPlayer.prepare()
                            exoPlayer.seekTo(resumePosition)
                            exoPlayer.play()
                            playbackError = null
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (refreshFailure: Exception) {
                            playbackError = "HTTP 403：刷新播放地址失败（${refreshFailure.message ?: "无可用地址"}）"
                        }
                    }
                    return
                }

                if (backupIndex < backupUrls.size) {
                    val backup = backupUrls[backupIndex++]
                    val resumePosition = exoPlayer.currentPosition
                    activeVideoUrl = backup
                    sourceUrl = backup
                    val factory = DefaultMediaSourceFactory(httpFactory)
                    val videoSource = factory.createMediaSource(MediaItem.fromUri(Uri.parse(backup)))
                    if (!activeAudioUrl.isNullOrBlank()) {
                        val audioSource = factory.createMediaSource(MediaItem.fromUri(Uri.parse(activeAudioUrl)))
                        exoPlayer.setMediaSource(MergingMediaSource(videoSource, audioSource))
                    } else {
                        exoPlayer.setMediaSource(videoSource)
                    }
                    exoPlayer.prepare()
                    exoPlayer.seekTo(resumePosition)
                    exoPlayer.play()
                    playbackError = "正在切换备用视频 CDN…"
                    return
                }

                if (audioBackupIndex < backupAudioUrls.size && !activeVideoUrl.isNullOrBlank()) {
                    val backupAudio = backupAudioUrls[audioBackupIndex++]
                    val resumePosition = exoPlayer.currentPosition
                    activeAudioUrl = backupAudio
                    val factory = DefaultMediaSourceFactory(httpFactory)
                    val videoSource = factory.createMediaSource(MediaItem.fromUri(Uri.parse(activeVideoUrl!!)))
                    val audioSource = factory.createMediaSource(MediaItem.fromUri(Uri.parse(backupAudio)))
                    exoPlayer.setMediaSource(MergingMediaSource(videoSource, audioSource))
                    exoPlayer.prepare()
                    exoPlayer.seekTo(resumePosition)
                    exoPlayer.play()
                    playbackError = "正在切换备用音频 CDN…"
                    return
                }

                playbackError = buildString {
                    append("播放失败：").append(error.errorCodeName)
                    if (code != null) append("（HTTP ").append(code).append("）")
                    append("。").append(error.message ?: "媒体流错误")
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(video.aid, video.bvid) {
        videoPages = runCatching {
            BilibiliPlaybackRepository.loadPages(context, video.aid, video.bvid)
        }.getOrDefault(emptyList())
    }

    LaunchedEffect(exoPlayer, video.aid, video.bvid, selectedCid) {
        var lastReportedSecond = 0L
        try {
            while (true) {
                delay(5_000)
                if (exoPlayer.isPlaying) {
                    val seconds = exoPlayer.currentPosition / 1000L
                    if (seconds > 0L && seconds - lastReportedSecond >= 5L) {
                        runCatching {
                            BilibiliPlaybackRepository.reportProgress(context, video.aid, video.bvid, selectedCid, seconds)
                        }
                        lastReportedSecond = seconds
                    }
                }
            }
        } finally {
            withContext(NonCancellable) {
                val seconds = exoPlayer.currentPosition / 1000L
                if (seconds > 0L) {
                    runCatching {
                        BilibiliPlaybackRepository.reportProgress(context, video.aid, video.bvid, selectedCid, seconds)
                    }
                }
            }
        }
    }

    LaunchedEffect(video.aid, video.bvid, selectedCid, selectedQuality, selectedAudioQuality, decoderMode) {
        loading = true
        error = null
        playbackError = null
        backupUrls = emptyList()
        backupIndex = 0
        backupAudioUrls = emptyList()
        audioBackupIndex = 0
        activeVideoUrl = null
        activeAudioUrl = null
        refreshAttempts = 0
        sourceUrl = null
        try {
            val source = BilibiliPlaybackRepository.loadSource(context, video.aid, video.bvid, selectedCid, selectedQuality, selectedAudioQuality)
            qualityOptions = source.videoQualities
            audioOptions = source.audioQualities
            selectedQuality = source.quality
            selectedAudioQuality = source.audioQualityId
            sourceUrl = source.url
            activeVideoUrl = source.url
            backupUrls = source.backupVideoUrls
            backupIndex = 0
            backupAudioUrls = source.backupAudioUrls
            audioBackupIndex = 0
            activeAudioUrl = source.audioUrl
            httpFactory.setDefaultRequestProperties(source.requestHeaders + mapOf(
                "Origin" to "https://www.bilibili.com",
                "Accept" to "*/*",
            ))
            exoPlayer.setMediaSource(createMediaSource(source))
            exoPlayer.prepare()
            exoPlayer.setPlaybackSpeed(speed)
            exoPlayer.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            exoPlayer.play()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = failure.message ?: "获取播放地址失败"
        } finally {
            loading = false
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Column(
        modifier = modifier.fillMaxSize().background(Color.Black),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF151515)).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
            }
            Text(
                text = video.title,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
            )
        }

        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            if (sourceUrl != null) {
                AndroidView(
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            useController = true
                            keepScreenOn = true
                            this.resizeMode = resizeMode
                            player = exoPlayer
                        }
                    },
                    update = {
                        it.player = exoPlayer
                        it.resizeMode = resizeMode
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (loading) {
                CircularProgressIndicator(color = Color.White)
            } else if (error != null) {
                Text(
                    text = error ?: "播放失败",
                    color = Color.White,
                    modifier = Modifier.padding(20.dp),
                )
            }
        }

        if (playbackError != null) {
            Text(
                text = playbackError ?: "播放失败",
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                TextButton(onClick = { pageMenu = true }) {
                    val currentPage = videoPages.firstOrNull { it.cid == selectedCid }
                    Text("分P：${currentPage?.page ?: 1}/${videoPages.size.coerceAtLeast(1)}")
                }
                DropdownMenu(expanded = pageMenu, onDismissRequest = { pageMenu = false }) {
                    videoPages.forEach { page ->
                        DropdownMenuItem(
                            text = { Text("P${page.page} · ${page.part}") },
                            onClick = {
                                pageMenu = false
                                if (selectedCid != page.cid) {
                                    selectedCid = page.cid
                                    refreshAttempts = 0
                                    backupIndex = 0
                                    audioBackupIndex = 0
                                }
                            },
                        )
                    }
                }
            }
            Box {
                TextButton(onClick = { qualityMenu = true }) {
                    Text("画质：" + (qualityOptions.firstOrNull { it.first == selectedQuality }?.second ?: "${selectedQuality}P"))
                }
                DropdownMenu(expanded = qualityMenu, onDismissRequest = { qualityMenu = false }) {
                    qualityOptions.forEach { option ->
                        DropdownMenuItem(text = { Text(option.second) }, onClick = {
                            qualityMenu = false
                            refreshAttempts = 0
                            backupIndex = 0
                            audioBackupIndex = 0
                            selectedQuality = option.first
                        })
                    }
                }
            }
            Box {
                TextButton(onClick = { audioMenu = true }) {
                    Text("音质：" + (audioOptions.firstOrNull { it.first == selectedAudioQuality }?.second ?: "自动"))
                }
                DropdownMenu(expanded = audioMenu, onDismissRequest = { audioMenu = false }) {
                    audioOptions.forEach { option ->
                        DropdownMenuItem(text = { Text(option.second) }, onClick = {
                            audioMenu = false
                            refreshAttempts = 0
                            backupIndex = 0
                            audioBackupIndex = 0
                            selectedAudioQuality = option.first
                        })
                    }
                }
            }
            Box {
                TextButton(onClick = { speedMenu = true }) { Text("倍速：" + speed + "x") }
                DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f).forEach { value ->
                        DropdownMenuItem(text = { Text(value.toString() + "x") }, onClick = {
                            speed = value
                            exoPlayer.setPlaybackSpeed(value)
                            speedMenu = false
                        })
                    }
                }
            }
            Box {
                TextButton(onClick = {
                    repeatOne = !repeatOne
                    exoPlayer.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                }) { Text(if (repeatOne) "单集循环" else "循环关闭") }
            }
            Box {
                TextButton(onClick = {
                    TrackSelectionDialogBuilder(context, "字幕", exoPlayer, C.TRACK_TYPE_TEXT).build().show()
                }) { Text("字幕") }
            }
            Box {
                TextButton(onClick = { aspectMenu = true }) { Text("画面比例") }
                DropdownMenu(expanded = aspectMenu, onDismissRequest = { aspectMenu = false }) {
                    listOf(
                        "适应" to AspectRatioFrameLayout.RESIZE_MODE_FIT,
                        "裁切填充" to AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                        "拉伸" to AspectRatioFrameLayout.RESIZE_MODE_FILL,
                        "固定宽度" to AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH,
                        "固定高度" to AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT,
                    ).forEach { (label, value) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = {
                            resizeMode = value
                            aspectMenu = false
                        })
                    }
                }
            }
            Box {
                TextButton(onClick = { decoderMenu = true }) { Text("解码：" + decoderMode) }
                DropdownMenu(expanded = decoderMenu, onDismissRequest = { decoderMenu = false }) {
                    listOf("自动", "优先硬解", "优先软解").forEach { mode ->
                        DropdownMenuItem(text = { Text(mode) }, onClick = {
                            decoderMode = mode
                            decoderMenu = false
                        })
                    }
                }
            }
        }
        if (error != null) {
            Text(
                text = "播放暂不可用：$error",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
