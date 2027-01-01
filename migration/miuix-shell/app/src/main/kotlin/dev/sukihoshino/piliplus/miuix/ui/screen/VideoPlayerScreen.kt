package dev.sukihoshino.piliplus.miuix.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.sukihoshino.piliplus.miuix.data.HomeVideo

/**
 * The migrated player is MPV-only. Playback failures stay in the MPV screen
 * and are reported through Logcat; there is deliberately no Media3 fallback.
 */
@Composable
fun VideoPlayerScreen(
    video: HomeVideo,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MpvVideoPlayerScreen(video = video, onBack = onBack, modifier = modifier)
}
