package dev.sukihoshino.piliplus.miuix.ui.screen

import android.net.Uri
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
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
import dev.sukihoshino.piliplus.miuix.data.BilibiliPlaybackRepository
import dev.sukihoshino.piliplus.miuix.data.HomeVideo
import kotlinx.coroutines.CancellationException

@Composable
fun VideoPlayerScreen(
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
    var activeAudioUrl by remember(video.aid, video.bvid) { mutableStateOf<String?>(null) }
    var selectedQuality by remember(video.aid, video.bvid) { mutableStateOf(80) }
    var selectedAudioQuality by remember(video.aid, video.bvid) { mutableStateOf(30232) }
    var qualityOptions by remember(video.aid, video.bvid) { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var audioOptions by remember(video.aid, video.bvid) { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var qualityMenu by remember { mutableStateOf(false) }
    var audioMenu by remember { mutableStateOf(false) }
    var decoderMenu by remember { mutableStateOf(false) }
    var decoderMode by remember { mutableStateOf("自动") }

    val httpFactory = remember {
        DefaultHttpDataSource.Factory().setUserAgent(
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

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val httpError = generateSequence(error as Throwable?) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()
                val code = httpError?.responseCode
                if (backupIndex < backupUrls.size) {
                    val backup = backupUrls[backupIndex++]
                    val factory = DefaultMediaSourceFactory(httpFactory)
                    val videoSource = factory.createMediaSource(MediaItem.fromUri(Uri.parse(backup)))
                    if (!activeAudioUrl.isNullOrBlank()) {
                        val audioSource = factory.createMediaSource(
                            MediaItem.fromUri(Uri.parse(activeAudioUrl)),
                        )
                        exoPlayer.setMediaSource(MergingMediaSource(videoSource, audioSource))
                    } else {
                        exoPlayer.setMediaSource(videoSource)
                    }
                    exoPlayer.prepare()
                    exoPlayer.play()
                    playbackError = null
                } else {
                    playbackError = buildString {
                        append("播放失败：").append(error.errorCodeName)
                        if (code != null) append("（HTTP ").append(code).append("）")
                        append("。").append(error.message ?: "媒体流错误")
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(video.aid, video.bvid, video.cid, selectedQuality, selectedAudioQuality, decoderMode) {
        loading = true
        error = null
        playbackError = null
        backupUrls = emptyList()
        backupIndex = 0
        activeAudioUrl = null
        sourceUrl = null
        try {
            val source = BilibiliPlaybackRepository.loadSource(context, video.aid, video.bvid, video.cid, selectedQuality, selectedAudioQuality)
            qualityOptions = source.videoQualities
            audioOptions = source.audioQualities
            selectedQuality = source.quality
            selectedAudioQuality = source.audioQualityId
            sourceUrl = source.url
            backupUrls = source.backupVideoUrls
            backupIndex = 0
            activeAudioUrl = source.audioUrl
            httpFactory.setDefaultRequestProperties(source.requestHeaders + mapOf(
                "Origin" to "https://www.bilibili.com",
                "Accept" to "*/*",
            ))
            val mediaItem = MediaItem.fromUri(Uri.parse(source.url))
            if (!source.audioUrl.isNullOrBlank()) {
                val mediaSourceFactory = DefaultMediaSourceFactory(httpFactory)
                val videoSource = mediaSourceFactory.createMediaSource(mediaItem)
                val audioSource = mediaSourceFactory.createMediaSource(
                    MediaItem.fromUri(Uri.parse(source.audioUrl)),
                )
                exoPlayer.setMediaSource(MergingMediaSource(videoSource, audioSource))
            } else {
                exoPlayer.setMediaItem(mediaItem)
            }
            exoPlayer.prepare()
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
                            player = exoPlayer
                        }
                    },
                    update = { it.player = exoPlayer },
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

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                TextButton(onClick = { qualityMenu = true }) { Text("画质：${qualityOptions.firstOrNull { it.first == selectedQuality }?.second ?: "${selectedQuality}P"}") }
                DropdownMenu(expanded = qualityMenu, onDismissRequest = { qualityMenu = false }) {
                    qualityOptions.forEach { option -> DropdownMenuItem(text = { Text(option.second) },
                        onClick = { qualityMenu = false; selectedQuality = option.first }) }
                }
            }
            Box {
                TextButton(onClick = { audioMenu = true }) { Text("音质：${audioOptions.firstOrNull { it.first == selectedAudioQuality }?.second ?: "自动"}") }
                DropdownMenu(expanded = audioMenu, onDismissRequest = { audioMenu = false }) {
                    audioOptions.forEach { option -> DropdownMenuItem(text = { Text(option.second) },
                        onClick = { audioMenu = false; selectedAudioQuality = option.first }) }
                }
            }
            Box {
                TextButton(onClick = { decoderMenu = true }) { Text("解码：$decoderMode") }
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
