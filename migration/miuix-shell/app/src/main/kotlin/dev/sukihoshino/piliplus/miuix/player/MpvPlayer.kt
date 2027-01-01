package dev.sukihoshino.piliplus.miuix.player

import android.view.Surface
import android.util.Log
import androidx.annotation.Keep

@Keep
class MpvPlayer {
    private var handle: Long = MpvNativeBridge.nativeCreate()

    init {
        check(handle != 0L) { "MPV 原生播放器初始化失败" }
    }

    @Synchronized
    fun attachSurface(surface: Surface, width: Int, height: Int) {
        check(handle != 0L)
        check(MpvNativeBridge.nativeAttachSurface(handle, surface, width.coerceAtLeast(1), height.coerceAtLeast(1))) {
            "MPV 视频 Surface 创建失败"
        }
    }

    @Synchronized
    fun resizeSurface(width: Int, height: Int) {
        if (handle != 0L) MpvNativeBridge.nativeResizeSurface(handle, width.coerceAtLeast(1), height.coerceAtLeast(1))
    }

    @Synchronized
    fun detachSurface() {
        if (handle != 0L) MpvNativeBridge.nativeDetachSurface(handle)
    }

    @Synchronized
    fun open(videoUrl: String, audioUrl: String?, headers: Map<String, String>) {
        check(handle != 0L)
        val videoHost = runCatching { java.net.URL(videoUrl).host }.getOrDefault("unknown")
        val audioHost = audioUrl?.takeIf { it.isNotBlank() }?.let { runCatching { java.net.URL(it).host }.getOrDefault("unknown") } ?: "none"
        Log.i("PiliPlus-MPV", "nativeOpen start videoHost=$videoHost audioHost=$audioHost headerNames=${headers.keys.joinToString()}")
        // mpv's http-header-fields uses "Name: value" entries separated by commas.
        val headerString = headers.entries.joinToString(",") {
            it.key.replace(",", "").trim() + ": " + it.value.replace(",", "").trim()
        }
        val opened = MpvNativeBridge.nativeOpen(handle, videoUrl, audioUrl.orEmpty(), headerString)
        if (!opened) Log.e("PiliPlus-MPV", "nativeOpen returned false videoHost=$videoHost audioHost=$audioHost")
        check(opened) { "MPV 无法打开该视频地址" }
    }

    @Synchronized
    fun setPaused(paused: Boolean) = setProperty("pause", if (paused) "yes" else "no")
    @Synchronized
    fun setSpeed(speed: Float) = setProperty("speed", speed.toString())

    @Synchronized
    fun seek(positionSeconds: Double) {
        if (handle != 0L) MpvNativeBridge.nativeSeek(handle, positionSeconds.coerceAtLeast(0.0))
    }

    @Synchronized
    fun setProperty(name: String, value: String) {
        if (handle != 0L) MpvNativeBridge.nativeSetProperty(handle, name, value)
    }

    @Synchronized
    fun getDouble(name: String): Double {
        if (handle == 0L) return 0.0
        return MpvNativeBridge.nativeGetDouble(handle, name).takeIf { it.isFinite() } ?: 0.0
    }

    @Synchronized
    fun isPaused(): Boolean = handle == 0L || MpvNativeBridge.nativeGetString(handle, "pause") == "yes"

    @Synchronized
    fun pollError(): String? {
        if (handle == 0L) return null
        return MpvNativeBridge.nativePollError(handle)?.takeIf { it.isNotBlank() }?.also {
            Log.e("PiliPlus-MPV", "libmpv event error: $it")
        }
    }

    @Synchronized
    fun release() {
        val current = handle
        if (current != 0L) {
            handle = 0L
            MpvNativeBridge.nativeRelease(current)
        }
    }
}
