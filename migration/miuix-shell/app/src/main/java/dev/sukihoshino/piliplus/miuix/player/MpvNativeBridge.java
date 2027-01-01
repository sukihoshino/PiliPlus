package dev.sukihoshino.piliplus.miuix.player;

import android.view.Surface;
import androidx.annotation.Keep;

@Keep
public final class MpvNativeBridge {
    static {
        System.loadLibrary("mpv");
        System.loadLibrary("mpv_bridge");
    }

    private MpvNativeBridge() {}
    public static native long nativeCreate();
    public static native boolean nativeAttachSurface(long handle, Surface surface, int width, int height);
    public static native void nativeResizeSurface(long handle, int width, int height);
    public static native void nativeDetachSurface(long handle);
    public static native boolean nativeOpen(long handle, String videoUrl, String audioUrl, String headers);
    public static native boolean nativeSetProperty(long handle, String name, String value);
    public static native boolean nativeSeek(long handle, double seconds);
    public static native double nativeGetDouble(long handle, String name);
    public static native String nativeGetString(long handle, String name);
    public static native String nativePollError(long handle);
    public static native void nativeRelease(long handle);
}
