#include <jni.h>
#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <dlfcn.h>
#include <cstdint>
#include <cstdio>
#include <mutex>
#include <memory>
#include <unordered_map>
#include <sstream>
#include <string>
#include <utility>

#define LOG_TAG "PiliPlus-MPV"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {
constexpr int MPV_FORMAT_INT64 = 4;
constexpr int MPV_FORMAT_DOUBLE = 5;
constexpr int MPV_EVENT_LOG_MESSAGE = 2;
constexpr int MPV_EVENT_END_FILE = 7;
constexpr int MPV_EVENT_FILE_LOADED = 8;
constexpr int MPV_END_FILE_REASON_ERROR = 4;
struct MpvEvent { int event_id; int error; uint64_t reply_userdata; void* data; };
struct MpvEventEndFile { int reason; int error; int64_t playlist_entry_id; int64_t playlist_insert_id; };
struct MpvEventLogMessage { const char* prefix; const char* level; const char* text; int log_level; };
struct MpvApi {
    void* library = nullptr;
    void* (*create)() = nullptr;
    int (*set_option_string)(void*, const char*, const char*) = nullptr;
    int (*set_property_string)(void*, const char*, const char*) = nullptr;
    int (*set_property)(void*, const char*, int, void*) = nullptr;
    int (*initialize)(void*) = nullptr;
    int (*command)(void*, const char**) = nullptr;
    int (*get_property)(void*, const char*, int, void*) = nullptr;
    char* (*get_property_string)(void*, const char*) = nullptr;
    void (*free_memory)(void*) = nullptr;
    MpvEvent* (*wait_event)(void*, double) = nullptr;
    int (*request_log_messages)(void*, const char*) = nullptr;
    const char* (*error_string)(int) = nullptr;
    void (*terminate_destroy)(void*) = nullptr;
};
MpvApi g_api;
std::mutex g_api_mutex;
struct PlayerHandle { void* context = nullptr; ANativeWindow* window = nullptr; std::string pendingAudioUrl; std::mutex mutex; };
std::mutex g_players_mutex;
std::unordered_map<intptr_t, std::shared_ptr<PlayerHandle>> g_players;

std::shared_ptr<PlayerHandle> from_handle(jlong value) {
    if (value == 0) return {};
    std::lock_guard<std::mutex> guard(g_players_mutex);
    const auto it = g_players.find(static_cast<intptr_t>(value));
    return it == g_players.end() ? std::shared_ptr<PlayerHandle>{} : it->second;
}

jlong register_handle(const std::shared_ptr<PlayerHandle>& player) {
    const auto key = reinterpret_cast<intptr_t>(player.get());
    std::lock_guard<std::mutex> guard(g_players_mutex);
    g_players.emplace(key, player);
    return static_cast<jlong>(key);
}

std::shared_ptr<PlayerHandle> remove_handle(jlong value) {
    std::lock_guard<std::mutex> guard(g_players_mutex);
    const auto it = g_players.find(static_cast<intptr_t>(value));
    if (it == g_players.end()) return {};
    auto player = it->second;
    g_players.erase(it);
    return player;
}

template <typename T> bool load_symbol(T& target, const char* name) {
    target = reinterpret_cast<T>(dlsym(g_api.library, name));
    if (target == nullptr) { LOGE("Missing libmpv symbol: %s", name); return false; }
    return true;
}
bool ensure_api() {
    std::lock_guard<std::mutex> guard(g_api_mutex);
    if (g_api.create != nullptr) return true;
    if (g_api.library == nullptr) g_api.library = dlopen("libmpv.so", RTLD_NOW | RTLD_LOCAL);
    if (g_api.library == nullptr) { LOGE("dlopen(libmpv.so) failed: %s", dlerror()); return false; }
    return load_symbol(g_api.create, "mpv_create") &&
        load_symbol(g_api.set_option_string, "mpv_set_option_string") &&
        load_symbol(g_api.set_property_string, "mpv_set_property_string") &&
        load_symbol(g_api.set_property, "mpv_set_property") &&
        load_symbol(g_api.initialize, "mpv_initialize") &&
        load_symbol(g_api.command, "mpv_command") &&
        load_symbol(g_api.get_property, "mpv_get_property") &&
        load_symbol(g_api.get_property_string, "mpv_get_property_string") &&
        load_symbol(g_api.free_memory, "mpv_free") &&
        load_symbol(g_api.wait_event, "mpv_wait_event") &&
        load_symbol(g_api.request_log_messages, "mpv_request_log_messages") &&
        load_symbol(g_api.error_string, "mpv_error_string") &&
        load_symbol(g_api.terminate_destroy, "mpv_terminate_destroy");
}
std::string jstring_to_std(JNIEnv* env, jstring value) {
    if (value == nullptr) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}
void detach_surface(PlayerHandle* player) {
    if (player == nullptr || player->context == nullptr) return;
    int64_t noWindow = 0;
    g_api.set_property(player->context, "wid", MPV_FORMAT_INT64, &noWindow);
    if (player->window != nullptr) {
        ANativeWindow_release(player->window);
        player->window = nullptr;
    }
}
} // namespace

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    if (ensure_api()) {
        using SetJavaVm = int (*)(void*);
        auto set_vm = reinterpret_cast<SetJavaVm>(dlsym(g_api.library, "mpv_lavc_set_java_vm"));
        if (set_vm != nullptr) set_vm(vm);
        else LOGE("mpv_lavc_set_java_vm not exported; hardware decode may be limited");
    }
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jlong JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativeCreate(JNIEnv*, jclass) {
    if (!ensure_api()) return 0;
    auto player = std::make_shared<PlayerHandle>();
    player->context = g_api.create();
    if (player->context == nullptr) return 0;
    const std::pair<const char*, const char*> options[] = {
        {"config", "no"}, {"terminal", "no"}, {"vo", "gpu"}, {"hwdec", "auto-safe"},
        {"vid", "auto"}, {"opengl-es", "yes"}, {"force-window", "yes"}, {"gpu-context", "android"},
        {"sub-auto", "fuzzy"}, {"sub-use-margins", "no"}, {"sub-font-provider", "none"},
        {"sub-scale-with-window", "yes"}, {"hwdec-codecs", "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1"},
        {"osd-level", "0"}, {"input-default-bindings", "no"}, {"input-vo-keyboard", "no"},
        {"msg-level", "all=debug"}, {"network-timeout", "20"},
    };
    for (const auto& option : options) {
        const int result = g_api.set_option_string(player->context, option.first, option.second);
        if (result < 0) LOGE("mpv option %s rejected: %d", option.first, result);
    }
    const int result = g_api.initialize(player->context);
    if (result < 0) {
        const char* message = g_api.error_string(result);
        LOGE("mpv_initialize failed: %s", message == nullptr ? "unknown" : message);
        g_api.terminate_destroy(player->context);
        return 0;
    }
    const int logResult = g_api.request_log_messages(player->context, "debug");
    if (logResult < 0) LOGE("mpv_request_log_messages failed: %d", logResult);
    else LOGI("libmpv debug logging enabled");
    return register_handle(player);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativeAttachSurface(JNIEnv* env, jclass, jlong handle, jobject surface, jint width, jint height) {
    auto player = from_handle(handle);
    if (player == nullptr || surface == nullptr) return JNI_FALSE;
    std::lock_guard<std::mutex> guard(player->mutex);
    if (player->context == nullptr) return JNI_FALSE;
    detach_surface(player);
    player->window = ANativeWindow_fromSurface(env, surface);
    if (player->window == nullptr) return JNI_FALSE;
    int64_t wid = static_cast<int64_t>(reinterpret_cast<intptr_t>(player->window));
    const int result = g_api.set_property(player->context, "wid", MPV_FORMAT_INT64, &wid);
    if (result < 0) {
        const char* message = g_api.error_string(result);
        LOGE("MPV surface attach failed: %s", message == nullptr ? "unknown" : message);
        detach_surface(player);
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativeResizeSurface(JNIEnv*, jclass, jlong handle, jint width, jint height) {
    auto player = from_handle(handle);
    if (player == nullptr) return;
    std::lock_guard<std::mutex> guard(player->mutex);
    if (player->context == nullptr) return;
    (void)width;
    (void)height;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativeDetachSurface(JNIEnv*, jclass, jlong handle) {
    auto player = from_handle(handle);
    if (player == nullptr) return;
    std::lock_guard<std::mutex> guard(player->mutex);
    detach_surface(player);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativeOpen(JNIEnv* env, jclass, jlong handle, jstring videoUrl, jstring audioUrl, jstring headers) {
    auto player = from_handle(handle);
    if (player == nullptr) return JNI_FALSE;
    std::lock_guard<std::mutex> guard(player->mutex);
    if (player->context == nullptr) return JNI_FALSE;
    const std::string video = jstring_to_std(env, videoUrl);
    const std::string audio = jstring_to_std(env, audioUrl);
    const std::string headerFields = jstring_to_std(env, headers);
    if (video.empty()) { LOGE("nativeOpen rejected: empty video URL"); return JNI_FALSE; }
    LOGI("nativeOpen requested: video_url_length=%zu audio_url_length=%zu headers_length=%zu", video.size(), audio.size(), headerFields.size());
    if (!headerFields.empty()) g_api.set_property_string(player->context, "http-header-fields", headerFields.c_str());
    const char* loadArgs[] = {"loadfile", video.c_str(), "replace", nullptr};
    const int result = g_api.command(player->context, loadArgs);
    if (result < 0) {
        const char* message = g_api.error_string(result);
        LOGE("mpv loadfile command failed: code=%d message=%s", result, message == nullptr ? "unknown" : message);
        return JNI_FALSE;
    }
    player->pendingAudioUrl = audio;
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativeSetProperty(JNIEnv* env, jclass, jlong handle, jstring name, jstring value) {
    auto player = from_handle(handle);
    if (player == nullptr) return JNI_FALSE;
    std::lock_guard<std::mutex> guard(player->mutex);
    if (player->context == nullptr) return JNI_FALSE;
    const std::string property = jstring_to_std(env, name);
    const std::string data = jstring_to_std(env, value);
    const int result = g_api.set_property_string(player->context, property.c_str(), data.c_str());
    if (result < 0) LOGE("mpv set property failed: %s code=%d", property.c_str(), result);
    return result >= 0 ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativeSeek(JNIEnv* env, jclass, jlong handle, jdouble seconds) {
    auto player = from_handle(handle);
    if (player == nullptr) return JNI_FALSE;
    std::lock_guard<std::mutex> guard(player->mutex);
    if (player->context == nullptr) return JNI_FALSE;
    const std::string position = std::to_string(seconds < 0 ? 0 : seconds);
    const char* args[] = {"seek", position.c_str(), "absolute", "exact", nullptr};
    return g_api.command(player->context, args) >= 0 ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jdouble JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativeGetDouble(JNIEnv* env, jclass, jlong handle, jstring name) {
    auto player = from_handle(handle);
    if (player == nullptr) return 0.0;
    std::lock_guard<std::mutex> guard(player->mutex);
    if (player->context == nullptr) return 0.0;
    const std::string property = jstring_to_std(env, name);
    double value = 0.0;
    return g_api.get_property(player->context, property.c_str(), MPV_FORMAT_DOUBLE, &value) >= 0 ? value : 0.0;
}

extern "C" JNIEXPORT jstring JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativeGetString(JNIEnv* env, jclass, jlong handle, jstring name) {
    auto player = from_handle(handle);
    if (player == nullptr) return nullptr;
    std::lock_guard<std::mutex> guard(player->mutex);
    if (player->context == nullptr) return nullptr;
    const std::string property = jstring_to_std(env, name);
    char* value = g_api.get_property_string(player->context, property.c_str());
    if (value == nullptr) return nullptr;
    jstring result = env->NewStringUTF(value);
    g_api.free_memory(value);
    return result;
}

extern "C" JNIEXPORT jstring JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativePollError(JNIEnv* env, jclass, jlong handle) {
    auto player = from_handle(handle);
    if (!player) return nullptr;
    std::lock_guard<std::mutex> guard(player->mutex);
    if (player->context == nullptr) return nullptr;
    for (int i = 0; i < 32; ++i) {
        MpvEvent* event = g_api.wait_event(player->context, 0.0);
        if (event == nullptr || event->event_id == 0) break;
        if (event->event_id == MPV_EVENT_FILE_LOADED && !player->pendingAudioUrl.empty()) {
            const std::string audio = player->pendingAudioUrl;
            player->pendingAudioUrl.clear();
            const char* audioArgs[] = {"audio-add", audio.c_str(), "select", nullptr};
            const int audioResult = g_api.command(player->context, audioArgs);
            if (audioResult < 0) {
                const char* message = g_api.error_string(audioResult);
                LOGE("mpv audio-add after file-loaded failed: code=%d message=%s", audioResult, message == nullptr ? "unknown" : message);
            } else {
                LOGI("mpv external audio track added successfully");
            }
        }
        if (event->event_id == MPV_EVENT_LOG_MESSAGE && event->data != nullptr) {
            auto* log = static_cast<MpvEventLogMessage*>(event->data);
            LOGI("libmpv[%s][%s] %s", log->prefix == nullptr ? "unknown" : log->prefix, log->level == nullptr ? "unknown" : log->level, log->text == nullptr ? "" : log->text);
            continue;
        }
        if (event->event_id != 0) LOGI("libmpv event: id=%d error=%d", event->event_id, event->error);
        if (event->event_id == MPV_EVENT_END_FILE && event->data != nullptr) {
            auto* end = static_cast<MpvEventEndFile*>(event->data);
            if (end->reason == MPV_END_FILE_REASON_ERROR) {
                const char* message = g_api.error_string(end->error);
                char detail[512];
                snprintf(detail, sizeof(detail), "reason=%d error=%d message=%s", end->reason, end->error, message == nullptr ? "unknown" : message);
                LOGE("MPV end-file failure: %s", detail);
                return env->NewStringUTF(detail);
            }
        }
    }
    return nullptr;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_sukihoshino_piliplus_miuix_player_MpvNativeBridge_nativeRelease(JNIEnv*, jclass, jlong handle) {
    auto player = remove_handle(handle);
    if (!player) return;
    {
        std::lock_guard<std::mutex> guard(player->mutex);
        detach_surface(player);
        if (player->context != nullptr) {
            g_api.terminate_destroy(player->context);
            player->context = nullptr;
        }
    }
}
