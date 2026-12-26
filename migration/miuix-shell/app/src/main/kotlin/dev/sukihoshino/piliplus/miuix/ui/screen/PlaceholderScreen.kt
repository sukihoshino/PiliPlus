package dev.sukihoshino.piliplus.miuix.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusCard
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusSectionTitle
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusUiTokens

@Composable
fun PlaceholderScreen(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    scrollBehavior: ScrollBehavior,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .padding(horizontal = PiliPlusUiTokens.PageHorizontalPadding),
        contentPadding = PaddingValues(top = PiliPlusUiTokens.PageVerticalPadding, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(PiliPlusUiTokens.SectionSpacing),
    ) {
        item {
            PiliPlusSectionTitle(
                title = title,
                subtitle = "PiliPlus · Miuix 原生迁移版",
            )
        }
        item {
            PiliPlusCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "这个页面已经预留入口",
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        item {
            PiliPlusCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "当前阶段",
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Text(
                    text = "先完成 Miuix 视觉规范、页面结构和导航；真实数据和操作逻辑会在后续迁移中接入。",
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
