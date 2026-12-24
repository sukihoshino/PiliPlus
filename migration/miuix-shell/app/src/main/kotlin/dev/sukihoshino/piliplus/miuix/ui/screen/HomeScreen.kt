package dev.sukihoshino.piliplus.miuix.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "PiliPlus",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "面向后续迁移的原生 UI 起点",
            fontSize = 15.sp,
        )

        SmallTitle(text = "迁移模块")
        BasicComponent(
            title = "首页与推荐流",
            summary = "预留推荐列表、分区入口、筛选和刷新状态。",
        )
        BasicComponent(
            title = "视频与播放器",
            summary = "预留播放页面、播放状态、弹幕和媒体会话边界。",
        )
        BasicComponent(
            title = "账户与个人中心",
            summary = "预留登录态、用户资料、消息、收藏和历史记录。",
        )
        BasicComponent(
            title = "设置与本地数据",
            summary = "预留主题、偏好设置、缓存和数据迁移入口。",
        )

        SmallTitle(text = "当前状态")
        BasicComponent(
            title = "外壳已就绪",
            summary = "当前只实现主题、导航和页面占位，尚未连接网络或原项目业务。",
        )
    }
}
