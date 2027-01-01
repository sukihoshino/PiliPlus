package dev.sukihoshino.piliplus.miuix.ui.screen

import android.content.Context
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import dev.sukihoshino.piliplus.miuix.ui.theme.AppThemeMode
import dev.sukihoshino.piliplus.miuix.ui.theme.LocalAppThemeMode
import dev.sukihoshino.piliplus.miuix.ui.theme.LocalAppThemeModeChange
import dev.sukihoshino.piliplus.miuix.ui.theme.AppUiMode
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusCard
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.basic.ButtonDefaults

private sealed interface SettingEntry {
    val title: String
    val description: String?

    data class Toggle(
        val key: String,
        override val title: String,
        override val description: String? = null,
        val defaultValue: Boolean = false,
    ) : SettingEntry

    data class Choice(
        val key: String,
        override val title: String,
        override val description: String? = null,
        val options: List<String>,
        val defaultValue: String,
    ) : SettingEntry

    data class Decimal(
        val key: String,
        override val title: String,
        override val description: String? = null,
        val defaultValue: Float,
        val minimum: Float = 1f,
    ) : SettingEntry

    data class IntegerChoice(
        val key: String,
        override val title: String,
        override val description: String? = null,
        val values: List<Int>,
        val defaultValue: Int = 0,
        val suffix: String = "",
        val labels: List<String> = values.map { if (it == 0) "关闭" else "$it$suffix" },
    ) : SettingEntry

    data class TextValue(
        val key: String,
        override val title: String,
        override val description: String? = null,
        val defaultValue: String = "",
    ) : SettingEntry

    data class Action(
        override val title: String,
        override val description: String? = null,
    ) : SettingEntry
}

private fun toggle(
    key: String,
    title: String,
    description: String? = null,
    defaultValue: Boolean = false,
) = SettingEntry.Toggle(key, title, description, defaultValue)

private fun choice(
    key: String,
    title: String,
    options: List<String>,
    defaultValue: String = options.first(),
    description: String? = null,
) = SettingEntry.Choice(key, title, description, options, defaultValue)

private fun decimal(
    key: String,
    title: String,
    defaultValue: Float,
    description: String? = null,
    minimum: Float = 1f,
) = SettingEntry.Decimal(key, title, description, defaultValue, minimum)

private fun intChoice(
    key: String,
    title: String,
    values: List<Int>,
    description: String? = null,
    suffix: String = "",
    labels: List<String> = values.map { if (it == 0) "关闭" else "$it$suffix" },
) = SettingEntry.IntegerChoice(key, title, description, values, 0, suffix, labels)

private fun textValue(
    key: String,
    title: String,
    description: String? = null,
) = SettingEntry.TextValue(key, title, description)

private fun action(title: String, description: String? = null) =
    SettingEntry.Action(title, description)

private enum class SettingCategory(
    val title: String,
    val summary: String,
    val entries: List<SettingEntry>,
) {
    PRIVACY(
        "隐私设置",
        "账号、黑名单与设备标识",
        listOf(
            action("黑名单管理", "查看与管理已拉黑用户。"),
            action("buvid 设置", "查看或编辑不同账号使用的 buvid。"),
            action("了解账号模式", "查看各账号模式对应的 API 范围。"),
        ),
    ),
    RECOMMEND(
        "推荐流设置",
        "推荐来源、刷新保留与内容过滤",
        listOf(
            intChoice("rcmdSource", "首页推荐来源", listOf(0, 1, 2), "切换后将影响首页推荐接口来源。", labels = listOf("App 端", "Web 端", "桌面端 / PC")),
            toggle("enableSaveLastData", "保留首页推荐刷新", "下拉刷新时保留上次内容。", true),
            toggle("savedRcmdTip", "显示上次看到位置提示", "保留上次推荐时显示刷新位置提示。", true),
            intChoice("minLikeRatioForRecommend", "点赞率过滤", listOf(0, 1, 2, 3, 4), "过滤掉点赞率低于设定值的视频", "%"),
            textValue("banWordForRecommend", "标题关键词过滤", "使用 | 分隔关键词，作用于推荐、热门、分区及相关视频。"),
            textValue("banWordForZone", "分区关键词过滤", "使用 | 分隔关键词，作用于 App 推荐、热门和分区。"),
            intChoice("minDurationForRcmd", "视频时长过滤", listOf(0, 30, 60, 90, 120), "过滤短于设定时长的视频", "s"),
            intChoice("minPlayForRcmd", "播放量过滤", listOf(0, 50, 100, 500, 1000), "过滤播放量低于设定值的视频"),
            toggle("exemptFilterForFollowed", "已关注 UP 豁免推荐过滤", "推荐中已关注用户发布的内容不会被过滤。", true),
            toggle("applyFilterToRelatedVideos", "过滤器也应用于详情页相关视频", "开启后过滤规则也会作用于详情页相关视频。", true),
        ),
    ),
    VIDEO(
        "音视频设置",
        "画质、音质、解码、CDN 与缓冲",
        listOf(
            toggle("video_hardware_decode", "开启硬解", "以较低功耗播放视频；若异常卡死请关闭。", true),
            toggle("video_1080p_without_login", "免登录 1080P", "免登录查看 1080P 视频。"),
            toggle("video_bili_traffic", "B站定向流量支持", "若套餐包含 B 站定向流量，可由播放器选择对应线路。"),
            action("CDN 设置", "配置视频 CDN Host。"),
            action("直播 CDN 设置", "配置直播 CDN Host。"),
            action("CDN 测速", "模拟加载视频进行测速，可能产生流量消耗。"),
            toggle("audio_ignore_cdn", "音频不跟随 CDN 设置", "使用备用音频 URL，尝试解决部分视频无声。"),
            choice("default_video_quality", "默认画质", listOf("自动", "360P", "480P", "720P", "1080P", "1080P 高码率", "4K")),
            choice("cellular_video_quality", "蜂窝网络画质", listOf("自动", "360P", "480P", "720P", "1080P")),
            choice("default_audio_quality", "默认音质", listOf("自动", "64K", "132K", "192K", "Hi-Res", "杜比全景声")),
            choice("cellular_audio_quality", "蜂窝网络音质", listOf("自动", "64K", "132K", "192K")),
            choice("default_live_quality", "直播默认画质", listOf("自动", "流畅", "高清", "蓝光")),
            choice("cellular_live_quality", "蜂窝网络直播默认画质", listOf("自动", "流畅", "高清")),
            choice("video_decoder", "首选解码格式", listOf("自动", "AVC", "HEVC", "AV1")),
            choice("cellular_video_decoder", "蜂窝网络首选解码格式", listOf("自动", "AVC", "HEVC")),
            choice("audio_output", "音频输出设备", listOf("自动", "扬声器", "听筒", "蓝牙")),
            choice("video_buffer_size", "缓冲大小", listOf("自动", "16 MB", "32 MB", "64 MB", "128 MB")),
            choice("video_buffer_duration", "缓冲时长", listOf("自动", "2 秒", "5 秒", "10 秒", "20 秒")),
            choice("video_sync", "视频同步", listOf("自动", "音频优先", "显示优先")),
            choice("hardware_decode_mode", "硬解模式", listOf("自动", "安全", "快速", "禁用")),
        ),
    ),
    PLAYER(
        "播放器设置",
        "手势、全屏、后台播放、字幕与播放行为",
        listOf(
            action("倍速设置", "设置视频播放速度。"),
            choice("player_tilt_threshold", "倾斜角度阈值", listOf("关闭", "5°", "10°", "15°", "20°")),
            choice("audio_normalization", "音量均衡", listOf("关闭", "标准化", "响度均衡")),
            choice("super_resolution", "超分辨率", listOf("关闭", "自动", "增强")),
            toggle("player_auto_play", "自动播放", "进入详情页后自动播放。"),
            toggle("player_fullscreen_lock", "全屏显示锁定按钮", defaultValue = true),
            toggle("player_fullscreen_screenshot", "全屏显示截图按钮", defaultValue = true),
            toggle("player_fullscreen_battery", "全屏显示电池电量"),
            toggle("player_double_tap_seek", "双击快退/快进", "左侧双击快退，右侧双击快进。", true),
            toggle("player_side_swipe", "左右侧滑动调节亮度/音量", defaultValue = true),
            toggle("player_wheel_volume", "滚轮调节音量"),
            toggle("player_system_brightness", "调节系统亮度"),
            toggle("player_middle_swipe_fullscreen", "中间滑动进入/退出全屏", defaultValue = true),
            toggle("player_preload", "提前初始化播放器", "尝试减少手动播放加载时间。", true),
            toggle("player_thumbnail_preview", "滑动跳转预览视频缩略图", defaultValue = true),
            toggle("player_high_energy_bar", "显示高能进度条", "显示单位时间内弹幕发送量变化趋势。"),
            toggle("player_pinch_to_shrink", "启用双指缩小视频"),
            toggle("player_subtitle_drag", "启用拖拽字幕调整底部边距"),
            toggle("player_related_videos", "视频页显示相关视频", defaultValue = true),
            toggle("player_expand_description", "默认展开视频简介"),
            toggle("player_auto_subtitle", "自动启用字幕"),
            toggle("player_minimize_pause", "最小化时暂停/还原时播放", defaultValue = true),
            toggle("player_keyboard_control", "启用键盘控制", defaultValue = true),
            toggle("player_auto_fullscreen", "自动全屏"),
            toggle("player_auto_exit_fullscreen", "自动退出全屏", defaultValue = true),
            toggle("player_background_play", "后台播放", "离开应用时继续播放。"),
            toggle("player_picture_in_picture", "后台画中画", "进入后台时尝试使用 PiP。"),
            toggle("player_pip_hide_danmaku", "画中画不加载弹幕", defaultValue = true),
            toggle("player_reverse_fullscreen_gesture", "全屏手势反向"),
            toggle("player_fullscreen_actions", "全屏展示点赞/投币/收藏等操作按钮"),
            choice("player_default_orientation", "默认全屏方向", listOf("不改变当前方向", "竖屏", "横屏", "自动")),
            choice("player_bottom_progress", "底部进度条展示", listOf("关闭", "始终显示", "全屏显示", "悬浮显示")),
            choice("player_repeat_mode", "播放顺序", listOf("顺序播放", "单集循环", "列表循环", "随机播放")),
            choice("player_volume", "播放器音量", listOf("25%", "50%", "75%", "100%"), "100%"),
            choice("player_seek_duration", "双击快进/快退时长", listOf("5 秒", "10 秒", "15 秒", "30 秒"), "10 秒"),
            choice("player_subtitle_preference", "字幕选择偏好", listOf("自动", "中文", "简体中文", "繁体中文", "英文")),
        ),
    ),
    DANMAKU(
        "弹幕设置",
        "弹幕显示、交互与合并",
        listOf(
            // These keys and defaults mirror the original Flutter SettingBoxKey values.
            toggle("enableShowDanmaku", "弹幕开关", "是否展示弹幕。", true),
            toggle("enableTapDm", "启用点击弹幕", "点击弹幕后可悬停并执行点赞、复制、举报操作。", true),
            decimal("danmakuLineHeight", "弹幕行高", 1.6f, "默认 1.6，最小值 1.0。"),
            toggle("showVipDanmaku", "显示会员彩色弹幕", defaultValue = true),
            toggle("mergeDanmaku", "合并弹幕", "合并一段时间内获取到的相同弹幕。"),
        ),
    ),
    COMMENTS(
        "评论设置",
        "评论过滤、屏蔽、记录与默认展示",
        listOf(
            toggle("show_video_comments", "显示视频评论", defaultValue = true),
            toggle("show_bangumi_comments", "显示番剧评论", defaultValue = true),
            choice("comment_fold_lines", "评论折叠行数", listOf("0（不折叠）", "3 行", "5 行", "8 行"), "5 行"),
            toggle("save_comments", "记录评论"),
            toggle("comment_antifraud", "发评反诈", "发送评论后检查评论是否可见。"),
            toggle("comment_bili_antifraud", "使用「哔哩发评反诈」检查评论"),
            toggle("block_goods_comments", "屏蔽带货评论", defaultValue = true),
            choice("block_comment_at_count", "屏蔽评论 @ 数量", listOf("关闭", "3 个及以上", "5 个及以上", "10 个及以上"), "关闭"),
            toggle("block_at_only_comment", "屏蔽只包含 @ 的评论"),
            toggle("filter_intro_comment", "屏蔽复制简介评论"),
            action("评论关键词过滤", "添加评论关键词黑名单。"),
            choice("thread_fold_depth", "线程式评论折叠阈值", listOf("0（不折叠）", "2 层", "3 层", "5 层"), "3 层"),
            toggle("comment_search_words", "评论区搜索关键词", defaultValue = true),
            toggle("default_show_comments", "默认展示评论区"),
            choice("comment_display", "评论展示", listOf("默认", "按热度", "按时间")),
            choice("sub_comment_display", "楼中楼评论展示", listOf("默认", "按热度", "按时间")),
        ),
    ),
    DYNAMIC(
        "动态设置",
        "动态过滤、屏蔽、未读检查与展示",
        listOf(
            choice("dynamic_check_interval", "检查未读动态", listOf("关闭", "1 分钟", "5 分钟", "10 分钟", "30 分钟"), "关闭"),
            toggle("dynamic_dispute_warning", "显示动态警告/争议信息", defaultValue = true),
            action("动态关键词过滤", "配置需要过滤的动态关键词。"),
            toggle("dynamic_antifraud", "发布/转发动态反诈", "发布或转发动态后检查动态是否可见。"),
            toggle("dynamic_block_goods", "屏蔽带货动态", defaultValue = true),
            toggle("dynamic_action_bar", "动态/专栏详情页展示底部操作栏", defaultValue = true),
            choice("dynamic_display", "动态展示", listOf("默认", "最新优先", "关注优先")),
            toggle("dynamic_interactions", "显示动态互动内容", "显示关注的人点赞、热评等互动内容。", true),
            toggle("dynamic_waterfall", "动态页启用瀑布流"),
        ),
    ),
    APPEARANCE(
        "外观设置",
        "布局、导航、主题、图片与动画",
        listOf(
            toggle("layout_horizontal_screen", "横屏适配", "启用横屏布局与逻辑，适合平板与折叠屏。"),
            toggle("layout_sidebar", "改用侧边栏", "开启后底栏与顶栏被替换。"),
            toggle("layout_hide_sidebar_label", "隐藏侧边栏文字"),
            action("App 字体设置", "调整应用字体。"),
            choice("ui_scale", "界面缩放", listOf("0.85", "0.9", "0.95", "1.0", "1.05", "1.1", "1.15"), "1.0"),
            toggle("home_tab_animation", "首页切换页面动画"),
            choice("page_transition", "页面过渡动画", listOf("默认", "淡入淡出", "滑动", "缩放")),
            toggle("tablet_navigation_optimization", "优化平板导航栏", defaultValue = true),
            toggle("material_you_bottom_bar", "MD3 样式底栏", "Material You 设计规范底栏。", true),
            toggle("floating_navigation_bar", "悬浮底栏"),
            toggle("show_fan_medal", "显示粉丝勋章", defaultValue = true),
            toggle("show_decorations", "展示头像/评论/动态装饰", defaultValue = true),
            toggle("emote_tooltip", "点击表情显示 Tooltip"),
            choice("recommend_card_width", "列表宽度（dp）限制", listOf("自动", "160 dp", "180 dp", "200 dp", "220 dp")),
            toggle("remove_player_safe_area", "播放页移除安全边距"),
            toggle("dark_video_page", "视频播放页使用深色主题"),
            toggle("dynamic_waterfall_layout", "动态页启用瀑布流"),
            choice("dynamic_up_position", "动态页 UP 主显示位置", listOf("顶部", "左侧", "隐藏")),
            toggle("dynamic_show_all_followed", "动态页显示所有已关注 UP 主"),
            toggle("dynamic_expand_live", "动态页展开正在直播 UP 列表"),
            choice("unread_badge_mode", "动态未读标记", listOf("数字", "红点", "关闭")),
            choice("message_badge_mode", "消息未读标记", listOf("数字", "红点", "关闭")),
            choice("nav_bar_collapse", "顶/底栏收起类型", listOf("不收起", "向上滚动收起", "自动")),
            choice("member_default_tab", "用户页默认展示 TAB", listOf("主页", "投稿", "动态", "收藏")),
            toggle("show_member_shop", "显示 UP 主页小店 TAB"),
            choice("image_quality", "图片质量", listOf("60%", "75%", "85%", "100%"), "100%"),
            choice("large_image_quality", "查看大图质量", listOf("60%", "75%", "85%", "100%"), "100%"),
            toggle("dark_image_tint", "深色下图片颜色叠加"),
            choice("toast_opacity", "气泡提示不透明度", listOf("60%", "70%", "80%", "90%", "100%"), "100%"),
            toggle("pure_black_theme", "纯黑主题"),
            choice("default_start_page", "默认启动页", listOf("首页", "动态", "关注", "我的"), "首页"),
            choice("screen_frame_rate", "屏幕帧率", listOf("系统默认", "60 Hz", "90 Hz", "120 Hz")),
        ),
    ),
    EXTRA(
        "其它设置",
        "搜索、收藏、下载、网络与更新",
        listOf(
            toggle("allow_private_storage_provider", "允许三方 APP 访问私有存储"),
            toggle("sponsor_block_enabled", "空降助手", "启用后可跳过番剧片头/片尾。"),
            choice("pgc_skip_type", "番剧片头/片尾跳过类型", listOf("关闭", "仅片头", "仅片尾", "片头和片尾")),
            toggle("disable_ssl_verify", "禁用 SSL 证书验证", "谨慎开启，可能受到中间人攻击。"),
            toggle("open_external_browser", "使用外部浏览器打开链接"),
            toggle("show_hot_recommendations", "显示热门推荐"),
            toggle("search_suggestions", "搜索建议", defaultValue = true),
            toggle("record_search_history", "记录搜索历史", defaultValue = true),
            toggle("preview_live_photo", "预览 Live Photo", defaultValue = true),
            toggle("slide_dismiss_subpage", "侧滑关闭二级页面"),
            toggle("show_pgc_timeline", "展示追番时间表", defaultValue = true),
            toggle("silent_image_download", "静默下载图片"),
            toggle("image_long_press_menu", "长按/右键显示图片菜单"),
            toggle("haptic_feedback", "震动反馈", defaultValue = true),
            toggle("show_hot_search", "大家都在搜", defaultValue = true),
            toggle("show_search_discovery", "搜索发现", defaultValue = true),
            toggle("show_search_default_word", "搜索默认词"),
            action("快速收藏", "设置默认收藏夹；点按收藏至默认，长按选择文件夹。"),
            toggle("enable_ai_summary", "启用 AI 总结"),
            toggle("disable_message_page", "消息页禁用"),
            toggle("enable_http2", "启用 HTTP/2", defaultValue = true),
            choice("connection_retry_count", "连接重试次数", listOf("0", "1", "2", "3", "5"), "3"),
            choice("connection_retry_interval", "连接重试间隔", listOf("1 秒", "2 秒", "3 秒", "5 秒"), "2 秒"),
            action("设置代理", "设置代理 host:port。"),
            choice("max_cache_size", "最大缓存大小", listOf("128 MB", "256 MB", "512 MB", "1 GB", "2 GB")),
            toggle("check_updates", "检查更新", defaultValue = true),
        ),
    ),
    WEBDAV(
        "WebDAV 设置",
        "备份、恢复与远程存储",
        listOf(
            action("WebDAV 服务器", "配置服务器地址、用户名和密码。"),
            action("备份设置", "将当前原生外壳设置导出到 WebDAV。"),
            action("恢复设置", "从 WebDAV 恢复原生外壳设置。"),
            action("连接测试", "测试 WebDAV 服务器连接。"),
        ),
    ),
    ABOUT(
        "关于",
        "版本信息与项目说明",
        listOf(
            action("PiliPlus Miuix", "原生迁移外壳，当前处于功能迁移阶段。"),
            action("开源项目", "查看项目仓库与迁移进度。"),
            action("版本信息", "查看当前应用版本与构建信息。"),
        ),
    ),
}

private object NativeSettingsStore {
    private const val PREFS = "piliplus_native_settings"

    fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getBoolean(context: Context, key: String, defaultValue: Boolean) =
        preferences(context).getBoolean(key, defaultValue)

    fun putBoolean(context: Context, key: String, value: Boolean) {
        preferences(context).edit().putBoolean(key, value).apply()
    }

    fun getFloat(context: Context, key: String, defaultValue: Float) =
        preferences(context).getFloat(key, defaultValue)

    fun putFloat(context: Context, key: String, value: Float) {
        preferences(context).edit().putFloat(key, value).apply()
    }

    fun getInt(context: Context, key: String, defaultValue: Int) =
        preferences(context).getInt(key, defaultValue)

    fun putInt(context: Context, key: String, value: Int) {
        preferences(context).edit().putInt(key, value).apply()
    }

    fun getString(context: Context, key: String, defaultValue: String) =
        preferences(context).getString(key, defaultValue) ?: defaultValue

    fun putString(context: Context, key: String, value: String) {
        preferences(context).edit().putString(key, value).apply()
    }
}

@Composable
fun SettingsScreen(
    uiMode: AppUiMode,
    onUiModeChange: (AppUiMode) -> Unit,
    onCategoryDetailChanged: (Boolean) -> Unit,
    onBackGestureProgress: (Float, Float) -> Unit = { _, _ -> },
    onOverlayVisibilityChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    val activeCategory = SettingCategory.entries.firstOrNull { it.name == selectedCategory }
    val backProgress = remember { Animatable(0f) }
    var backGestureActive by remember { mutableStateOf(false) }
    var backSwipeDirection by remember { mutableFloatStateOf(1f) }

    PredictiveBackHandler(enabled = activeCategory != null) { events ->
        backGestureActive = true
        try {
            events.collect { event ->
                backSwipeDirection = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                backProgress.snapTo(event.progress)
                onBackGestureProgress(event.progress, backSwipeDirection)
            }
            backProgress.animateTo(1f, tween(durationMillis = if (uiMode == AppUiMode.Miuix) 140 else 170))
            // Remove the outgoing detail while it is fully displaced, then reset the
            // gesture state. This avoids briefly restoring the detail to x=0 after
            // the predictive-back animation has already completed.
            selectedCategory = null
            onCategoryDetailChanged(false)
            onBackGestureProgress(0f, backSwipeDirection)
            backGestureActive = false
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                backProgress.animateTo(
                    0f,
                    spring(
                        dampingRatio = if (uiMode == AppUiMode.Miuix) 0.80f else 0.88f,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
            throw cancelled
        } finally {
            backGestureActive = false
            backProgress.snapTo(0f)
            onBackGestureProgress(0f, backSwipeDirection)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val p = if (backGestureActive) backProgress.value.coerceIn(0f, 1f) else 0f
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        // The destination page is a stable, independently drawn underlay.
        // Do not transform or clip it: during predictive back it must remain visible
        // everywhere the foreground detail page moves away.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(0f)
                .background(
                    if (uiMode == AppUiMode.Miuix) {
                        MiuixTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                ),
        ) {
            SettingsRootContent(
                uiMode = uiMode,
                onCategorySelected = {
                    selectedCategory = it.name
                    onCategoryDetailChanged(true)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }


        if (activeCategory != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    // Move the complete foreground container, including its opaque
                    // background. Keeping background outside offset leaves a full-screen
                    // stationary cover, which hides the settings list underneath.
                    .offset {
                        IntOffset(
                            x = (widthPx * p * backSwipeDirection).roundToInt(),
                            y = 0,
                        )
                    }
                    .background(
                        if (uiMode == AppUiMode.Miuix) {
                            MiuixTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.background
                        },
                    ),
            ) {
                SettingsCategoryContent(
                    category = activeCategory,
                    uiMode = uiMode,
                    onBack = {
                        selectedCategory = null
                        onCategoryDetailChanged(false)
                    },
                    onUiModeChange = onUiModeChange,
                    onOverlayVisibilityChanged = onOverlayVisibilityChanged,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun SettingsRootContent(
    uiMode: AppUiMode,
    onCategorySelected: (SettingCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            if (uiMode == AppUiMode.Miuix) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    MiuixText("设置", fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onBackground)
                    MiuixText(
                        "按原版 PiliPlus 设置分类整理的原生设置入口。",
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("设置", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "按原版 PiliPlus 设置分类整理的原生设置入口。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item { SettingsMigrationNotice(uiMode) }
        items(SettingCategory.entries.toList(), key = { it.name }) { category ->
            SettingsCategoryCard(category, uiMode) { onCategorySelected(category) }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SettingsCategoryContent(
    category: SettingCategory,
    uiMode: AppUiMode,
    onBack: () -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
    onOverlayVisibilityChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            if (uiMode == AppUiMode.Miuix) {
                MiuixTextButton(text = "返回设置", onClick = onBack, colors = ButtonDefaults.textButtonColorsPrimary())
                Spacer(Modifier.height(4.dp))
                MiuixText(
                    text = category.title,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onBackground,
                )
                MiuixText(text = category.summary, fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            } else {
                TextButton(onClick = onBack) {
                    androidx.compose.material.icons.Icons.Rounded.ArrowBack.let {
                        androidx.compose.material3.Icon(it, contentDescription = null)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("返回设置")
                }
                Text(category.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(category.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (category == SettingCategory.APPEARANCE) {
            item { UiModeSelector(uiMode = uiMode, onUiModeChange = onUiModeChange, style = uiMode) }
            item { ThemeModeSelector(style = uiMode) }
        }
        item { SettingsMigrationNotice(uiMode) }
        item {
            SettingsCard(uiMode = uiMode) {
                category.entries.forEachIndexed { index, entry ->
                    SettingEntryRow(
                        entry = entry,
                        uiMode = uiMode,
                        onOverlayVisibilityChanged = onOverlayVisibilityChanged,
                    )
                    if (index != category.entries.lastIndex) {
                        if (uiMode == AppUiMode.Miuix) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(1.dp)
                                    .background(MiuixTheme.colorScheme.outline.copy(alpha = 0.28f)),
                            )
                        } else {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeModeSelector(style: AppUiMode) {
    val selectedMode = LocalAppThemeMode.current
    val onThemeModeChange = LocalAppThemeModeChange.current
    SettingsCard(uiMode = style) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (style == AppUiMode.Miuix) {
                MiuixText(
                    text = "主题模式",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                MiuixText(
                    text = "选择跟随系统、浅色或深色外观。",
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        MiuixButton(
                            onClick = { onThemeModeChange(mode) },
                            modifier = Modifier.weight(1f),
                            colors = if (selectedMode == mode) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
                        ) { MiuixText(mode.label) }
                    }
                }
            } else {
                Text("主题模式", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "选择跟随系统、浅色或深色外观。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        if (selectedMode == mode) {
                            FilledTonalButton(
                                onClick = { onThemeModeChange(mode) },
                                modifier = Modifier.weight(1f),
                            ) { Text(mode.label) }
                        } else {
                            OutlinedButton(
                                onClick = { onThemeModeChange(mode) },
                                modifier = Modifier.weight(1f),
                            ) { Text(mode.label) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UiModeSelector(
    uiMode: AppUiMode,
    onUiModeChange: (AppUiMode) -> Unit,
    style: AppUiMode,
) {
    SettingsCard(uiMode = style) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (uiMode == AppUiMode.Miuix) {
                MiuixText(
                    text = "页面风格",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                MiuixText(
                    text = "miuix：小米 HyperOS 4 柔光玻璃与灵动光影。",
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiuixButton(
                        onClick = { onUiModeChange(AppUiMode.Miuix) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { MiuixText("miuix") }
                    MiuixButton(
                        onClick = { onUiModeChange(AppUiMode.Material) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(),
                    ) { MiuixText("material") }
                }
            } else {
                Text("页面风格", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "material：原生 Android 17 的 Material 3 Expressive。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { onUiModeChange(AppUiMode.Miuix) }, modifier = Modifier.weight(1f)) {
                        Text("miuix")
                    }
                    FilledTonalButton(onClick = { onUiModeChange(AppUiMode.Material) }, modifier = Modifier.weight(1f)) {
                        Text("material")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsMigrationNotice(uiMode: AppUiMode) {
    val notice = "说明：当前已迁移设置分类、选项展示与本地保存。依赖原版 Bilibili API、账号、播放器或网络服务的选项，需等对应原生功能迁移后才会真正生效。"
    if (uiMode == AppUiMode.Miuix) {
        PiliPlusCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 14.dp,
            cornerRadius = 20.dp,
        ) {
            MiuixText(
                text = notice,
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            shape = RoundedCornerShape(24.dp),
        ) {
            Text(
                notice,
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    category: SettingCategory,
    uiMode: AppUiMode,
    onClick: () -> Unit,
) {
    if (uiMode == AppUiMode.Miuix) {
        SettingsCard(uiMode = uiMode) {
            ArrowPreference(
                title = category.title,
                summary = category.summary,
                startAction = {
                    MiuixIcon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                },
                onClick = onClick,
            )
        }
    } else {
        SettingsCard(uiMode = uiMode) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Icon(
                    Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(category.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    Text(category.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                androidx.compose.material3.Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    uiMode: AppUiMode,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (uiMode == AppUiMode.Miuix) {
        PiliPlusCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 0.dp,
            cornerRadius = 24.dp,
            content = content,
        )
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            content = content,
        )
    }
}

@Composable
private fun SettingEntryRow(
    entry: SettingEntry,
    uiMode: AppUiMode,
    onOverlayVisibilityChanged: (Boolean) -> Unit,
) {
    when (entry) {
        is SettingEntry.Toggle -> ToggleSettingRow(entry, uiMode)
        is SettingEntry.Choice -> ChoiceSettingRow(entry, uiMode, onOverlayVisibilityChanged)
        is SettingEntry.Decimal -> DecimalSettingRow(entry, uiMode, onOverlayVisibilityChanged)
        is SettingEntry.IntegerChoice -> IntegerChoiceSettingRow(entry, uiMode, onOverlayVisibilityChanged)
        is SettingEntry.TextValue -> TextValueSettingRow(entry, uiMode, onOverlayVisibilityChanged)
        is SettingEntry.Action -> ActionSettingRow(entry, uiMode, onOverlayVisibilityChanged)
    }
}

@Composable
private fun ToggleSettingRow(entry: SettingEntry.Toggle, uiMode: AppUiMode) {
    val context = LocalContext.current
    var checked by remember(entry.key) {
        mutableStateOf(NativeSettingsStore.getBoolean(context, entry.key, entry.defaultValue))
    }
    if (uiMode == AppUiMode.Miuix) {
        SwitchPreference(
            title = entry.title,
            summary = entry.description,
            checked = checked,
            onCheckedChange = {
                checked = it
                NativeSettingsStore.putBoolean(context, entry.key, it)
            },
        )
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().clickable {
                checked = !checked
                NativeSettingsStore.putBoolean(context, entry.key, checked)
            }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.title, style = MaterialTheme.typography.bodyLarge)
                entry.description?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = {
                    checked = it
                    NativeSettingsStore.putBoolean(context, entry.key, it)
                },
            )
        }
    }
}

@Composable
private fun ChoiceSettingRow(
    entry: SettingEntry.Choice,
    uiMode: AppUiMode,
    onOverlayVisibilityChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var selected by remember(entry.key) {
        mutableStateOf(NativeSettingsStore.getString(context, entry.key, entry.defaultValue))
    }
    if (uiMode == AppUiMode.Miuix) {
        OverlayDropdownPreference(
            title = entry.title,
            summary = entry.description,
            items = entry.options,
            selectedIndex = entry.options.indexOf(selected).coerceAtLeast(0),
            onSelectedIndexChange = { index ->
                entry.options.getOrNull(index)?.let { option ->
                    selected = option
                    NativeSettingsStore.putString(context, entry.key, option)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            onExpandedChange = onOverlayVisibilityChanged,
        )
    } else {
        var showDialog by rememberSaveable(entry.key) { mutableStateOf(false) }
        val openDialog = {
            showDialog = true
            onOverlayVisibilityChanged(true)
        }
        val closeDialog = {
            showDialog = false
            onOverlayVisibilityChanged(false)
        }
        Row(
            modifier = Modifier.fillMaxWidth().clickable { openDialog() }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.title, style = MaterialTheme.typography.bodyLarge)
                entry.description?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = { openDialog() }) {
                Text(selected, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (showDialog) {
            AlertDialog(
                onDismissRequest = { closeDialog() },
                title = { Text(entry.title) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        entry.options.forEach { option ->
                            TextButton(
                                onClick = {
                                    selected = option
                                    NativeSettingsStore.putString(context, entry.key, option)
                                    closeDialog()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(option, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { closeDialog() }) { Text("关闭") }
                },
            )
        }
    }
}

@Composable
private fun IntegerChoiceSettingRow(
    entry: SettingEntry.IntegerChoice,
    uiMode: AppUiMode,
    onOverlayVisibilityChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var selected by remember(entry.key) { mutableStateOf(NativeSettingsStore.getInt(context, entry.key, entry.defaultValue)) }
    val labels = entry.labels
    val selectedIndex = entry.values.indexOf(selected).coerceAtLeast(0)
    if (uiMode == AppUiMode.Miuix) {
        OverlayDropdownPreference(
            title = entry.title, summary = entry.description, items = labels,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = { index -> entry.values.getOrNull(index)?.let { selected = it; NativeSettingsStore.putInt(context, entry.key, it); if (entry.key == "rcmdSource") NativeSettingsStore.putBoolean(context, "appRcmd", it == 0) } },
            modifier = Modifier.fillMaxWidth(), onExpandedChange = onOverlayVisibilityChanged,
        )
    } else {
        var showDialog by rememberSaveable(entry.key) { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().clickable { showDialog = true; onOverlayVisibilityChanged(true) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(entry.title, style = MaterialTheme.typography.bodyLarge); entry.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            TextButton(onClick = { showDialog = true; onOverlayVisibilityChanged(true) }) { Text(labels.getOrElse(selectedIndex) { "关闭" }) }
        }
        if (showDialog) AlertDialog(onDismissRequest = { showDialog = false; onOverlayVisibilityChanged(false) }, title = { Text(entry.title) }, text = { Column { labels.forEachIndexed { index, label -> TextButton(onClick = { selected = entry.values[index]; NativeSettingsStore.putInt(context, entry.key, selected); if (entry.key == "rcmdSource") NativeSettingsStore.putBoolean(context, "appRcmd", selected == 0); showDialog = false; onOverlayVisibilityChanged(false) }, modifier = Modifier.fillMaxWidth()) { Text(label, modifier = Modifier.fillMaxWidth()) } } } }, confirmButton = { TextButton(onClick = { showDialog = false; onOverlayVisibilityChanged(false) }) { Text("关闭") } })
    }
}

@Composable
private fun TextValueSettingRow(
    entry: SettingEntry.TextValue,
    uiMode: AppUiMode,
    onOverlayVisibilityChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var value by remember(entry.key) { mutableStateOf(NativeSettingsStore.getString(context, entry.key, entry.defaultValue)) }
    var editText by remember(entry.key) { mutableStateOf(value) }
    var showDialog by rememberSaveable(entry.key) { mutableStateOf(false) }
    val open = { editText = value; showDialog = true; onOverlayVisibilityChanged(true) }
    val close = { showDialog = false; onOverlayVisibilityChanged(false) }
    if (uiMode == AppUiMode.Miuix) ArrowPreference(title = entry.title, summary = if (value.isBlank()) entry.description else value, onClick = { open() }, holdDownState = showDialog)
    else Row(Modifier.fillMaxWidth().clickable { open() }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(entry.title); Text(if (value.isBlank()) entry.description.orEmpty() else value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2) }; TextButton(onClick = { open() }) { Text("编辑") } }
    if (showDialog) AlertDialog(onDismissRequest = { close() }, title = { Text(entry.title) }, text = { OutlinedTextField(value = editText, onValueChange = { editText = it }, minLines = 2, maxLines = 4, label = { Text("使用 | 分隔关键词") }) }, confirmButton = { TextButton(onClick = { value = editText; NativeSettingsStore.putString(context, entry.key, value); close() }) { Text("保存") } }, dismissButton = { TextButton(onClick = { close() }) { Text("取消") } })
}
@Composable
private fun DecimalSettingRow(
    entry: SettingEntry.Decimal,
    uiMode: AppUiMode,
    onOverlayVisibilityChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var value by remember(entry.key) {
        mutableFloatStateOf(NativeSettingsStore.getFloat(context, entry.key, entry.defaultValue))
    }
    var editText by remember(entry.key) { mutableStateOf(value.toString()) }
    var showDialog by rememberSaveable(entry.key) { mutableStateOf(false) }

    val openDialog = {
        editText = value.toString()
        showDialog = true
        onOverlayVisibilityChanged(true)
    }
    val closeDialog = {
        showDialog = false
        onOverlayVisibilityChanged(false)
    }

    if (uiMode == AppUiMode.Miuix) {
        ArrowPreference(
            title = entry.title,
            summary = entry.description ?: "当前：${"%.1f".format(value)}",
            onClick = { openDialog() },
            holdDownState = showDialog,
        )
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { openDialog() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(entry.title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    entry.description ?: "当前：${"%.1f".format(value)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { openDialog() }) {
                Text("%.1f".format(value), color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { closeDialog() },
            title = { Text(entry.title) },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text("数值（最小 ${entry.minimum}）") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = editText.toFloatOrNull()
                        if (parsed != null && parsed.isFinite()) {
                            value = maxOf(entry.minimum, parsed).let { (it * 10f).toInt() / 10f }
                            NativeSettingsStore.putFloat(context, entry.key, value)
                            closeDialog()
                        }
                    },
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { closeDialog() }) { Text("取消") }
            },
        )
    }
}
@Composable
private fun ActionSettingRow(
    entry: SettingEntry.Action,
    uiMode: AppUiMode,
    onOverlayVisibilityChanged: (Boolean) -> Unit,
) {
    var showDialog by rememberSaveable(entry.title) { mutableStateOf(false) }
    val openDialog = {
        showDialog = true
        onOverlayVisibilityChanged(true)
    }
    val closeDialog = {
        showDialog = false
        onOverlayVisibilityChanged(false)
    }
    val explanation = (entry.description ?: "该入口已从原版设置迁移。") +
        "\n\n此原生迁移阶段尚未接入对应的原版服务或账号逻辑。"
    if (uiMode == AppUiMode.Miuix) {
        ArrowPreference(
            title = entry.title,
            summary = entry.description,
            onClick = { openDialog() },
            holdDownState = showDialog,
        )
        OverlayDialog(
            show = showDialog,
            title = entry.title,
            summary = explanation,
            onDismissRequest = { closeDialog() },
        ) {
            MiuixTextButton(
                text = "知道了",
                onClick = { closeDialog() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { openDialog() }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.title, style = MaterialTheme.typography.bodyLarge)
                entry.description?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = { openDialog() }) { Text("详情") }
        }
        if (showDialog) {
            AlertDialog(
                onDismissRequest = { closeDialog() },
                title = { Text(entry.title) },
                text = { Text(explanation) },
                confirmButton = {
                    TextButton(onClick = { closeDialog() }) { Text("知道了") }
                },
            )
        }
    }
}
