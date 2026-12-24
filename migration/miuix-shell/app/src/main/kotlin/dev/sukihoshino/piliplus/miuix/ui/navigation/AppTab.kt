package dev.sukihoshino.piliplus.miuix.ui.navigation

enum class AppTab(
    val title: String,
    val label: String,
    val description: String,
) {
    Home(
        title = "首页",
        label = "首页",
        description = "推荐流、分区入口和首页内容将在此逐步迁移。",
    ),
    Dynamic(
        title = "动态",
        label = "动态",
        description = "动态时间线、图文内容和互动能力的迁移入口。",
    ),
    Following(
        title = "关注",
        label = "关注",
        description = "关注列表、分组和关注内容的迁移入口。",
    ),
    Profile(
        title = "我的",
        label = "我的",
        description = "账户、消息、收藏、历史记录和设置的迁移入口。",
    ),
}
