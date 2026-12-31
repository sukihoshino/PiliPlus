package dev.sukihoshino.piliplus.miuix.ui.screen

import android.widget.Toast
import dev.sukihoshino.piliplus.miuix.data.BiliUser
import dev.sukihoshino.piliplus.miuix.data.BilibiliLoginRepository
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusCard
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusUiTokens
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class MineShortcut(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private data class MinePreviewSection(val title: String, val subtitle: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun MineScreen(
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var anonymousMode by remember { mutableStateOf(false) }
    var showLogin by remember { mutableStateOf(false) }
    var loggedUser by remember { mutableStateOf<BiliUser?>(null) }
    LaunchedEffect(Unit) { loggedUser = BilibiliLoginRepository.currentUser(context) }
    val shortcuts = remember {
        listOf(
            MineShortcut("离线缓存", Icons.Rounded.Download),
            MineShortcut("观看记录", Icons.Rounded.History),
            MineShortcut("我的订阅", Icons.Rounded.BookmarkBorder),
            MineShortcut("稍后再看", Icons.Rounded.FavoriteBorder),
        )
    }
    val sections = remember {
        listOf(
            MinePreviewSection("收藏", "收藏夹与收藏的视频", Icons.Rounded.FavoriteBorder),
            MinePreviewSection("历史记录", "最近观看的视频", Icons.Rounded.History),
            MinePreviewSection("稍后再看", "保存待观看的内容", Icons.Rounded.BookmarkBorder),
            MinePreviewSection("订阅", "关注的合集与频道", Icons.Rounded.Person),
        )
    }
    fun notReady(name: String) {
        Toast.makeText(context, "${name}功能正在迁移中", Toast.LENGTH_SHORT).show()
    }

    if (showLogin) LoginScreen(onDismiss = { showLogin = false }, onLoggedIn = { loggedUser = it })
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = PiliPlusUiTokens.PageHorizontalPadding,
            top = 8.dp,
            end = PiliPlusUiTokens.PageHorizontalPadding,
            bottom = 116.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MineHeaderAction(Icons.Rounded.Search, "搜索") { notReady("搜索") }
                MineHeaderAction(Icons.Rounded.Message, "消息") { notReady("消息") }
                MineHeaderAction(
                    if (anonymousMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Person,
                    if (anonymousMode) "退出无痕模式" else "无痕模式",
                ) { anonymousMode = !anonymousMode }
                MineHeaderAction(Icons.Rounded.SwapHoriz, "切换账号") { showLogin = true }
                MineHeaderAction(Icons.Rounded.Settings, "设置", onOpenSettings)
            }
        }
        item {
            PiliPlusCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showLogin = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(58.dp).clip(CircleShape)
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(loggedUser?.name ?: "点击登录", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                        Text(loggedUser?.let { "UID：${it.mid}" } ?: "登录后查看个人信息与云端数据", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    MineStat("动态", "--") { notReady("动态") }
                    MineStat("关注", "--") { notReady("关注") }
                    MineStat("粉丝", "--") { notReady("粉丝") }
                }
            }
        }
        item {
            PiliPlusCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    shortcuts.forEach { shortcut ->
                        Column(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .clickable { notReady(shortcut.title) }.padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(shortcut.icon, contentDescription = shortcut.title, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Text(shortcut.title, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurface, maxLines = 1)
                        }
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("我的内容", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                Text("全部", fontSize = 12.sp, color = MiuixTheme.colorScheme.primary)
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(17.dp))
            }
        }
        items(sections) { section ->
            PiliPlusCard(
                modifier = Modifier.fillMaxWidth().clickable { notReady(section.title) },
                contentPadding = 14.dp,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(section.icon, contentDescription = null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(section.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.onSurface)
                        Text(section.subtitle, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    Text("登录后查看", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(18.dp))
                }
            }
        }
        item {
            PiliPlusCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenSettings), contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = MiuixTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("设置", fontSize = 15.sp, color = MiuixTheme.colorScheme.onSurface)
                        Text("推荐流、播放器、弹幕、评论与外观", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
        }
    }
}

@Composable
private fun MineHeaderAction(
    image: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(image, contentDescription = description, tint = MiuixTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun MineStat(title: String, value: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
        Text(title, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}
