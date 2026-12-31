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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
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
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import dev.sukihoshino.piliplus.miuix.data.BilibiliPlaybackRepository
import dev.sukihoshino.piliplus.miuix.data.BilibiliLoginRepository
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
    var speedMenu by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableStateOf(1f) }

    val httpFactory = remember {
        DefaultHttpDataSource.Factory().setUserAgent(
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36",
        ).setDefaultRequestProperties(
            mapOf("Referer" to "https://www.bilibili.com/"),
        )
    }
    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
            }
    }

    LaunchedEffect(video.aid, video.bvid, video.cid) {
        loading = true
        error = null
        sourceUrl = null
        try {
            BilibiliPlaybackRepository.setLoginCookie(BilibiliLoginRepository.storedCookie(context))
            val source = BilibiliPlaybackRepository.loadSource(video.aid, video.bvid, video.cid)
            sourceUrl = source.url
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(source.url)))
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

        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF151515)).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            Box {
                TextButton(onClick = { speedMenu = true }) {
                    Text("${playbackSpeed}x", color = Color.White)
                }
                DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                        DropdownMenuItem(
                            text = { Text(if (speed == 1f) "正常" else "${speed}x") },
                            onClick = {
                                playbackSpeed = speed
                                exoPlayer.setPlaybackSpeed(speed)
                                speedMenu = false
                            },
                        )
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
