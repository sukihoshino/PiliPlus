package dev.sukihoshino.piliplus.miuix.data

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

enum class MineSection(val title: String) {
    Offline("离线缓存"),
    Favorites("收藏"),
    History("观看记录"),
    Later("稍后再看"),
    Subscriptions("我的订阅"),
    Dynamic("我的动态"),
    Following("我的关注"),
    Followers("我的粉丝"),
}

data class MineEntry(
    val id: String,
    val title: String,
    val cover: String = "",
    val subtitle: String = "",
    val aid: Long = 0L,
    val bvid: String = "",
    val cid: Long = 0L,
    val folderId: Long = 0L,
    val folderType: Int = 0,
    val isFolder: Boolean = false,
    val localPath: String = "",
    val userMid: Long = 0L,
    val isUser: Boolean = false,
)

data class MinePageResult(
    val items: List<MineEntry>,
    val hasMore: Boolean,
    val nextMax: Long = 0L,
    val nextViewAt: Long = 0L,
    val nextOffset: String = "",
)

data class BiliProfile(
    val mid: Long,
    val name: String,
    val face: String,
    val sign: String,
    val level: Int,
    val following: Long,
    val followers: Long,
    val archiveCount: Long,
    val articleCount: Long,
    val likes: Long,
)

data class MineContentCounts(
    val favorites: Long? = null,
    val history: Long? = null,
    val later: Long? = null,
    val subscriptions: Long? = null,
)

object BilibiliMineRepository {
    private const val PREFS = "bilibili_login"
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
    private val mixinTable = intArrayOf(
        46,47,18,2,53,8,23,32,15,50,10,31,58,3,45,35,
        27,43,5,49,33,9,42,19,29,28,14,39,12,38,41,13,
    )

    fun storedCookie(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("cookie", "").orEmpty()

    suspend fun load(
        context: Context,
        section: MineSection,
        mid: Long,
        page: Int = 1,
        max: Long = 0L,
        viewAt: Long = 0L,
        folderId: Long? = null,
        folderType: Int = 0,
        offset: String = "",
    ): MinePageResult = withContext(Dispatchers.IO) {
        when (section) {
            MineSection.Offline -> loadOffline(context)
            MineSection.Favorites -> if (folderId == null) {
                loadFavoriteFolders(context, mid, page)
            } else {
                loadFavoriteVideos(context, folderId, page)
            }
            MineSection.History -> loadHistory(context, max, viewAt)
            MineSection.Later -> loadLater(context, page)
            MineSection.Subscriptions -> if (folderId == null) {
                loadSubscriptions(context, mid, page)
            } else if (folderType == 21) {
                loadSeasonVideos(context, folderId, page)
            } else {
                loadFavoriteVideos(context, folderId, page)
            }
            MineSection.Following -> loadRelations(context, mid, page, followers = false)
            MineSection.Followers -> loadRelations(context, mid, page, followers = true)
            MineSection.Dynamic -> loadDynamics(context, mid, offset)
        }
    }

    private fun loadOffline(context: Context): MinePageResult {
        val roots = listOfNotNull(
            File(context.filesDir, "offline_cache"),
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES),
            context.getExternalFilesDir("download"),
        ).distinct()
        val entries = roots.flatMap { root ->
            if (!root.exists()) emptyList() else runCatching {
                root.walkTopDown()
                    .filter { it.isFile && it.extension.lowercase() in setOf("mp4", "mkv", "flv", "avi", "mov") }
                    .map { file ->
                        MineEntry(
                            id = file.absolutePath,
                            title = file.nameWithoutExtension.ifBlank { file.name },
                            subtitle = formatBytes(file.length()),
                            localPath = file.absolutePath,
                        )
                    }.toList()
            }.getOrDefault(emptyList())
        }.distinctBy { it.localPath }.sortedByDescending { File(it.localPath).lastModified() }
        return MinePageResult(entries, false)
    }

    private suspend fun loadRelations(
        context: Context,
        mid: Long,
        page: Int,
        followers: Boolean,
    ): MinePageResult {
        require(mid > 0L) { "无法读取账号 UID，请重新登录" }
        val endpoint = if (followers) "followers" else "followings"
        val data = getData(
            "https://api.bilibili.com/x/relation/$endpoint",
            mapOf("vmid" to mid.toString(), "pn" to page.toString(), "ps" to "50", "order" to "desc"),
            storedCookie(context),
        )
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = buildList {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val userMid = item.optLong("mid")
                if (userMid <= 0L) continue
                add(MineEntry(
                    id = "user-$userMid",
                    title = item.optString("uname").ifBlank { "Bilibili 用户" },
                    cover = secureUrl(item.optString("face")),
                    subtitle = item.optString("sign").ifBlank {
                        if (followers) "关注了你" else "已关注"
                    },
                    userMid = userMid,
                    isUser = true,
                ))
            }
        }
        val total = data.optInt("total", 0)
        return MinePageResult(items, page * 50 < total && items.isNotEmpty())
    }

    private suspend fun loadDynamics(
        context: Context,
        mid: Long,
        offset: String,
    ): MinePageResult {
        require(mid > 0L) { "无法读取账号 UID，请重新登录" }
        val cookie = storedCookie(context)
        // The space-feed endpoint uses ordinary query parameters (not WBI).
        // Keep page=1 and the feature flag aligned with PiliPlus' working API call.
        val params = linkedMapOf(
            "host_mid" to mid.toString(),
            "offset" to offset,
            "page" to "1",
            "features" to "itemOpusStyle",
            "timezone_offset" to "-480",
        )
        val data = getData(
            "https://api.bilibili.com/x/polymer/web-dynamic/v1/feed/space",
            params,
            cookie,
        )
        val itemsJson = data.optJSONArray("items") ?: JSONArray()
        val items = buildList {
            for (i in 0 until itemsJson.length()) {
                val item = itemsJson.optJSONObject(i) ?: continue
                val modules = item.optJSONObject("modules")
                val original = item.optJSONObject("orig")
                val originalModules = original?.optJSONObject("modules")
                val author = modules?.optJSONObject("module_author")
                    ?: originalModules?.optJSONObject("module_author")
                val dynamic = modules?.optJSONObject("module_dynamic")
                val originalDynamic = originalModules?.optJSONObject("module_dynamic")
                val major = dynamic?.optJSONObject("major")
                    ?: originalDynamic?.optJSONObject("major")
                val archive = major?.optJSONObject("archive")
                val draw = major?.optJSONObject("draw")
                val article = major?.optJSONObject("article")
                val opus = major?.optJSONObject("opus")
                val desc = dynamic?.optJSONObject("desc")?.optString("text").orEmpty()
                    .ifBlank { originalDynamic?.optJSONObject("desc")?.optString("text").orEmpty() }
                val majorTitle = archive?.optString("title").orEmpty()
                    .ifBlank { article?.optString("title").orEmpty() }
                    .ifBlank { major?.optJSONObject("common")?.optString("title").orEmpty() }
                val title = majorTitle.ifBlank { desc.ifBlank {
                    when (item.optString("type")) {
                        "DYNAMIC_TYPE_DRAW" -> "图片动态"
                        "DYNAMIC_TYPE_WORD" -> "文字动态"
                        "DYNAMIC_TYPE_ARTICLE" -> "专栏动态"
                        "DYNAMIC_TYPE_LIVE_RCMD" -> "直播动态"
                        "DYNAMIC_TYPE_MUSIC" -> "音乐动态"
                        else -> "动态内容"
                    }
                } }
                val bvid = archive?.optString("bvid").orEmpty()
                val aid = archive?.optLong("aid") ?: 0L
                val drawItems = draw?.optJSONArray("items")
                val drawCover = (0 until (drawItems?.length() ?: 0))
                    .asSequence()
                    .mapNotNull { index ->
                        drawItems?.optJSONObject(index)?.let { image ->
                            image.optString("src").ifBlank { image.optString("url") }
                        }?.takeIf { it.isNotBlank() }
                    }.firstOrNull().orEmpty()
                val articleCover = article?.optJSONArray("covers")?.optString(0).orEmpty()
                val opusPics = opus?.optJSONArray("pics")
                val opusCover = (0 until (opusPics?.length() ?: 0))
                    .asSequence()
                    .mapNotNull { index ->
                        opusPics?.optJSONObject(index)?.let { image ->
                            image.optString("url").ifBlank { image.optString("src") }
                        }?.takeIf { it.isNotBlank() }
                    }.firstOrNull().orEmpty()
                val cover = archive?.optString("cover").orEmpty()
                    .ifBlank { drawCover }
                    .ifBlank { articleCover }
                    .ifBlank { opusCover }
                    .ifBlank { original?.optJSONObject("modules")?.optJSONObject("module_dynamic")
                        ?.optJSONObject("major")?.optJSONObject("archive")?.optString("cover").orEmpty() }
                val userName = author?.optString("name").orEmpty()
                val isDeletedVideo = item.optString("type") == "DYNAMIC_TYPE_AV" &&
                    (archive == null || bvid.isBlank() || cover.isBlank())
                val subtitle = if (isDeletedVideo) {
                    listOf(userName, "视频已删除或不可见").filter { it.isNotBlank() }.joinToString(" · ")
                } else {
                    listOf(userName, desc.takeIf { it != title })
                        .filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
                }
                add(MineEntry(
                    id = item.optString("id_str").ifBlank { "dynamic-$i-" + item.optString("type") },
                    title = title,
                    cover = if (isDeletedVideo) "" else secureUrl(cover),
                    subtitle = subtitle,
                    aid = aid,
                    bvid = bvid,
                    cid = archive?.optLong("cid") ?: 0L,
                ))
            }
        }
        val nextOffset = data.optString("offset")
        return MinePageResult(items, nextOffset.isNotBlank() && items.isNotEmpty(), nextOffset = nextOffset)
    }

    suspend fun loadContentCounts(context: Context, mid: Long): MineContentCounts = withContext(Dispatchers.IO) {
        require(mid > 0L) { "无法读取账号 UID" }
        val cookie = storedCookie(context)
        fun count(data: JSONObject): Long? {
            val value = when {
                data.has("count") -> data.optLong("count", -1L)
                data.optJSONObject("page")?.has("count") == true -> data.optJSONObject("page")?.optLong("count", -1L) ?: -1L
                data.optJSONObject("info")?.has("count") == true -> data.optJSONObject("info")?.optLong("count", -1L) ?: -1L
                else -> -1L
            }
            return value.takeIf { it >= 0L }
        }
        val favorites = runCatching {
            count(getData("https://api.bilibili.com/x/v3/fav/folder/created/list", mapOf("pn" to "1", "ps" to "1", "up_mid" to mid.toString()), cookie))
        }.getOrNull()
        val history = runCatching {
            count(getData("https://api.bilibili.com/x/web-interface/history/cursor", mapOf("ps" to "1", "type" to "all", "max" to "0", "view_at" to "0"), cookie))
        }.getOrNull()
        val later = runCatching {
            val params = linkedMapOf("pn" to "1", "ps" to "1", "viewed" to "0", "key" to "", "asc" to "false", "need_split" to "true", "web_location" to "333.881")
            val query = signedQuery(params, cookie)
            count(getData("https://api.bilibili.com/x/v2/history/toview/web?$query", emptyMap(), cookie))
        }.getOrNull()
        val subscriptions = runCatching {
            count(getData("https://api.bilibili.com/x/v3/fav/folder/collected/list", mapOf("up_mid" to mid.toString(), "ps" to "1", "pn" to "1", "platform" to "web"), cookie))
        }.getOrNull()
        MineContentCounts(favorites, history, later, subscriptions)
    }

    suspend fun loadProfile(context: Context, mid: Long): BiliProfile = withContext(Dispatchers.IO) {
        require(mid > 0L) { "用户 UID 无效" }
        val data = getData(
            "https://api.bilibili.com/x/web-interface/card",
            mapOf("mid" to mid.toString(), "photo" to "true"),
            storedCookie(context),
        )
        val card = data.optJSONObject("card") ?: error("用户主页未返回账号资料")
        val relation = getData(
            "https://api.bilibili.com/x/relation/stat",
            mapOf("vmid" to mid.toString()),
            storedCookie(context),
        )
        val level = card.optJSONObject("level_info")?.optInt("current_level") ?: 0
        BiliProfile(
            mid = card.optLong("mid", mid),
            name = card.optString("name").ifBlank { "Bilibili 用户" },
            face = secureUrl(card.optString("face")),
            sign = card.optString("sign"),
            level = level,
            following = relation.optLong("following", 0L),
            followers = relation.optLong("follower", 0L),
            archiveCount = data.optLong("archive_count", 0L),
            articleCount = data.optLong("article_count", 0L),
            likes = data.optLong("like_num", 0L),
        )
    }

    suspend fun loadUserArchives(context: Context, mid: Long, page: Int): MinePageResult =
        withContext(Dispatchers.IO) {
            require(mid > 0L) { "用户 UID 无效" }
            val cookie = storedCookie(context)
            val params = linkedMapOf(
                "mid" to mid.toString(),
                "ps" to "30",
                "tid" to "0",
                "pn" to page.toString(),
                "keyword" to "",
                "order" to "pubdate",
                "platform" to "web",
                "web_location" to "1550101",
                "order_avoided" to "true",
            )
            val query = signedQuery(params, cookie)
            val data = getData(
                "https://api.bilibili.com/x/space/wbi/arc/search?$query",
                emptyMap(),
                cookie,
            )
            val list = data.optJSONObject("list") ?: JSONObject()
            val vlist = list.optJSONArray("vlist") ?: JSONArray()
            val entries = buildList {
                for (i in 0 until vlist.length()) {
                    val item = vlist.optJSONObject(i) ?: continue
                    val aid = item.optLong("aid")
                    val bvid = item.optString("bvid")
                    if (aid <= 0L || bvid.isBlank()) continue
                    add(MineEntry(
                        id = "archive-$aid",
                        title = item.optString("title").ifBlank { "未命名视频" },
                        cover = secureUrl(item.optString("pic")),
                        subtitle = compactCount(item.optLong("play")) + " 播放 · " +
                            compactCount(item.optLong("video_review")) + " 弹幕",
                        aid = aid,
                        bvid = bvid,
                    ))
                }
            }
            val total = data.optJSONObject("page")?.optLong("count") ?: 0L
            MinePageResult(entries, page * 30L < total && entries.isNotEmpty())
        }

    private suspend fun loadFavoriteFolders(context: Context, mid: Long, page: Int): MinePageResult {
        require(mid > 0L) { "无法读取账号 UID，请重新登录" }
        val data = getData(
            "https://api.bilibili.com/x/v3/fav/folder/created/list",
            mapOf("pn" to page.toString(), "ps" to "20", "up_mid" to mid.toString()),
            storedCookie(context),
        )
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = buildList {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val id = item.optLong("id").takeIf { it > 0L } ?: item.optLong("media_id")
                if (id <= 0L) continue
                val attr = item.optInt("attr")
                val visibility = if ((attr and 1) == 1) "私有收藏夹" else "公开收藏夹"
                add(
                    MineEntry(
                        id = id.toString(),
                        title = item.optString("title").ifBlank { "未命名收藏夹" },
                        cover = secureUrl(item.optString("cover")),
                        subtitle = "共 ${item.optInt("media_count")} 个内容 · $visibility",
                        folderId = id,
                        folderType = 11,
                        isFolder = true,
                    )
                )
            }
        }
        return MinePageResult(items, data.optBoolean("has_more", items.size >= 20))
    }

    private suspend fun loadHistory(
        context: Context,
        max: Long,
        viewAt: Long,
    ): MinePageResult {
        val data = getData(
            "https://api.bilibili.com/x/web-interface/history/cursor",
            mapOf(
                "ps" to "20",
                "type" to "all",
                "max" to max.toString(),
                "view_at" to viewAt.toString(),
            ),
            storedCookie(context),
        )
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = buildList {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val history = item.optJSONObject("history")
                val aid = history?.optLong("oid") ?: item.optLong("aid")
                val bvid = history?.optString("bvid").orEmpty().ifBlank { item.optString("bvid") }
                val cid = history?.optLong("cid") ?: item.optLong("cid")
                val author = item.optString("author_name")
                val progress = item.optLong("progress")
                val duration = item.optLong("duration")
                val progressText = when {
                    progress == -1L -> "已看完"
                    progress > 0L -> "看到 ${formatDuration(progress)}"
                    else -> ""
                }
                add(
                    MineEntry(
                        id = "history-${history?.optLong("oid") ?: i}-${item.optLong("view_at")}",
                        title = item.optString("title").ifBlank { "已删除的视频" },
                        cover = secureUrl(item.optString("cover")),
                        subtitle = listOf(author, progressText, "时长 ${formatDuration(duration)}")
                            .filter { it.isNotBlank() }.joinToString(" · "),
                        aid = aid,
                        bvid = bvid,
                        cid = cid,
                    )
                )
            }
        }
        val last = list.optJSONObject(list.length() - 1)
        val lastHistory = last?.optJSONObject("history")
        val nextMax = lastHistory?.optLong("oid") ?: 0L
        val nextViewAt = last?.optLong("view_at") ?: 0L
        return MinePageResult(items, items.size >= 20 && nextMax > 0L, nextMax, nextViewAt)
    }

    private suspend fun loadLater(context: Context, page: Int): MinePageResult {
        val cookie = storedCookie(context)
        val params = linkedMapOf(
            "pn" to page.toString(),
            "ps" to "20",
            "viewed" to "0",
            "key" to "",
            "asc" to "false",
            "need_split" to "true",
            "web_location" to "333.881",
        )
        val query = signedQuery(params, cookie)
        val data = getData("https://api.bilibili.com/x/v2/history/toview/web?$query", emptyMap(), cookie)
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = buildList {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val owner = item.optJSONObject("owner")
                val stat = item.optJSONObject("stat")
                val aid = item.optLong("aid")
                val bvid = item.optString("bvid")
                add(
                    MineEntry(
                        id = "later-${aid}-$i",
                        title = item.optString("title").ifBlank { "稍后再看内容" },
                        cover = secureUrl(item.optString("pic")),
                        subtitle = listOf(
                            owner?.optString("name").orEmpty(),
                            compactCount(stat?.optLong("view") ?: 0L) + " 播放",
                            "时长 ${formatDuration(item.optLong("duration"))}",
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        aid = aid,
                        bvid = bvid,
                        cid = item.optLong("cid"),
                    )
                )
            }
        }
        return MinePageResult(items, items.size >= 20)
    }

    private suspend fun loadSubscriptions(context: Context, mid: Long, page: Int): MinePageResult {
        require(mid > 0L) { "无法读取账号 UID，请重新登录" }
        val data = getData(
            "https://api.bilibili.com/x/v3/fav/folder/collected/list",
            mapOf(
                "up_mid" to mid.toString(),
                "ps" to "20",
                "pn" to page.toString(),
                "platform" to "web",
            ),
            storedCookie(context),
        )
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = buildList {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val id = item.optLong("id").takeIf { it > 0L } ?: item.optLong("fid")
                if (id <= 0L) continue
                val type = item.optInt("type", 11)
                val count = item.optInt("media_count")
                add(
                    MineEntry(
                        id = "sub-$id",
                        title = item.optString("title").ifBlank { "未命名订阅" },
                        cover = secureUrl(item.optString("cover")),
                        subtitle = "${if (type == 21) "合集" else "收藏夹"} · 共 $count 个内容",
                        folderId = id,
                        folderType = type,
                        isFolder = true,
                    )
                )
            }
        }
        return MinePageResult(items, data.optBoolean("has_more", items.size >= 20))
    }

    private suspend fun loadFavoriteVideos(context: Context, folderId: Long, page: Int): MinePageResult {
        val data = getData(
            "https://api.bilibili.com/x/v3/fav/resource/list",
            mapOf(
                "media_id" to folderId.toString(),
                "pn" to page.toString(),
                "ps" to "20",
                "keyword" to "",
                "order" to "mtime",
                "type" to "0",
                "tid" to "0",
                "platform" to "web",
            ),
            storedCookie(context),
        )
        val list = data.optJSONArray("medias") ?: JSONArray()
        val items = buildList {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val owner = item.optJSONObject("upper")
                val aid = item.optLong("id")
                add(
                    MineEntry(
                        id = "fav-$aid-$i",
                        title = item.optString("title").ifBlank { "已删除的视频" },
                        cover = secureUrl(item.optString("cover")),
                        subtitle = owner?.optString("name").orEmpty(),
                        aid = aid,
                        bvid = item.optString("bvid").ifBlank { item.optString("bv_id") },
                        cid = item.optJSONObject("ugc")?.optLong("cid") ?: 0L,
                    )
                )
            }
        }
        return MinePageResult(items, data.optBoolean("has_more", items.size >= 20))
    }

    private suspend fun loadSeasonVideos(context: Context, seasonId: Long, page: Int): MinePageResult {
        val data = getData(
            "https://api.bilibili.com/x/space/fav/season/list",
            mapOf("season_id" to seasonId.toString(), "ps" to "20", "pn" to page.toString()),
            storedCookie(context),
        )
        val list = data.optJSONArray("medias") ?: data.optJSONArray("list") ?: JSONArray()
        val items = buildList {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val aid = item.optLong("id").takeIf { it > 0L } ?: item.optLong("aid")
                add(
                    MineEntry(
                        id = "season-$aid-$i",
                        title = item.optString("title"),
                        cover = secureUrl(item.optString("cover")),
                        subtitle = item.optJSONObject("upper")?.optString("name").orEmpty(),
                        aid = aid,
                        bvid = item.optString("bvid").ifBlank { item.optString("bv_id") },
                        cid = item.optLong("cid"),
                    )
                )
            }
        }
        return MinePageResult(items, items.size >= 20)
    }

    private suspend fun getData(url: String, params: Map<String, String>, cookie: String): JSONObject =
        withContext(Dispatchers.IO) {
            val query = if (url.contains("?")) url.substringAfter("?") else queryString(params)
            val target = if (url.contains("?") || params.isEmpty()) url else "$url?$query"
            val connection = (URL(target).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 18_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Referer", "https://www.bilibili.com/")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                if (cookie.isNotBlank()) setRequestProperty("Cookie", cookie)
            }
            try {
                val status = connection.responseCode
                val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) error("Bilibili 请求失败：HTTP $status")
                val root = JSONObject(body)
                val code = root.optInt("code", -1)
                if (code != 0) error(root.optString("message").ifBlank { "Bilibili 接口错误（$code）" })
                root.optJSONObject("data") ?: error("Bilibili 接口没有返回 data")
            } finally {
                connection.disconnect()
            }
        }

    private suspend fun signedQuery(params: Map<String, String>, cookie: String): String {
        val nav = getData("https://api.bilibili.com/x/web-interface/nav", emptyMap(), cookie)
        val wbi = nav.optJSONObject("wbi_img") ?: error("未能读取 WBI 签名密钥")
        val img = wbi.optString("img_url").substringAfterLast('/').substringBeforeLast('.')
        val sub = wbi.optString("sub_url").substringAfterLast('/').substringBeforeLast('.')
        val original = img + sub
        if (img.length < 32 || sub.length < 32) error("WBI 签名密钥格式异常")
        val key = buildString(32) { mixinTable.forEach { append(original[it]) } }
        val values = params.toMutableMap()
        values["wts"] = (System.currentTimeMillis() / 1000L).toString()
        val raw = queryString(values)
        val sanitized = values.toSortedMap().entries.joinToString("&") { (k, v) ->
            "${encode(k)}=${encode(v.replace(Regex("[!'()*]"), ""))}"
        }
        val sign = md5(sanitized + key)
        return "$raw&w_rid=$sign"
    }

    private fun queryString(params: Map<String, String>): String =
        params.toSortedMap().entries.joinToString("&") { (k, v) -> "${encode(k)}=${encode(v)}" }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun md5(value: String): String =
        MessageDigest.getInstance("MD5").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun secureUrl(value: String): String {
        val normalized = value.trim()
        return when {
            normalized.startsWith("//") -> "https:$normalized"
            normalized.startsWith("http://", ignoreCase = true) -> normalized.replaceFirst("http://", "https://", ignoreCase = true)
            else -> normalized
        }
    }

    private fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return ""
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    private fun compactCount(value: Long): String = when {
        value >= 100_000_000L -> "%.1f亿".format(value / 100_000_000.0)
        value >= 10_000L -> "%.1f万".format(value / 10_000.0)
        else -> value.toString()
    }

    private fun formatBytes(value: Long): String = when {
        value >= 1024L * 1024L * 1024L -> "%.2f GB".format(value / (1024.0 * 1024.0 * 1024.0))
        value >= 1024L * 1024L -> "%.1f MB".format(value / (1024.0 * 1024.0))
        value >= 1024L -> "%.1f KB".format(value / 1024.0)
        else -> "$value B"
    }
}
