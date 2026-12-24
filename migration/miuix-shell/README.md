# PiliPlus Miuix Shell

这是 PiliPlus 后续原生迁移工作的独立 Android 外壳，当前仅提供应用入口、Miuix 主题、底部导航和页面占位。

> 本目录是独立 Gradle 项目，不属于根目录现有 Flutter 工程的构建链。它不会替换或修改原有 Flutter 页面、业务逻辑或 Android 宿主。

## 当前范围

- Android 原生入口：Kotlin + Jetpack Compose。
- UI 基础：Miuix UI，跟随系统浅色/深色模式。
- 页面结构：首页、动态、关注、我的。
- 迁移层次预留：ui、domain、data。
- 暂不接入 Bilibili API、登录、视频播放、弹幕、缓存或原项目数据。

## 技术基线

| 项目 | 版本 |
| --- | --- |
| Android Gradle Plugin | 9.3.1 |
| Kotlin | 2.4.20（AGP 内置 Kotlin） |
| Gradle | 9.5.0 |
| JDK | 21 |
| Android compileSdk / targetSdk | 37 |
| Miuix UI | 0.9.4 |

Miuix 目前仍处于实验阶段，组件 API 可能变化。依赖版本集中在 app/build.gradle.kts，后续升级时请先检查官方迁移说明。

## 打开和运行

1. 安装 JDK 21、Android SDK Platform 37，以及 Android Studio。
2. 在 Android Studio 中单独打开本目录 migration/miuix-shell，不要把它作为根目录 Flutter 工程的子模块导入。
3. 等待 Gradle Sync 完成后，选择 app 配置运行到 Android 模拟器或设备。
4. 若使用命令行，请使用 Gradle 9.5.0，在本目录执行：gradle :app:assembleDebug

首次构建需要从 Google Maven 和 Maven Central 下载依赖。

## 目录约定

- app/src/main/kotlin/.../MainActivity.kt：Android 入口。
- app/src/main/kotlin/.../ui：主题、导航与页面。
- app/src/main/kotlin/.../domain：业务模型、用例和仓库接口预留。
- app/src/main/kotlin/.../data：网络、本地存储等实现预留。

## 建议迁移顺序

1. 固定导航、主题、窗口适配和设计系统。
2. 定义 domain 模型与用例，不让 UI 直接依赖网络实现。
3. 在 data 层建立 API、账户、设置和本地存储接口，再逐项迁移 Dart 侧能力。
4. 先迁移首页 / 搜索等非播放流程，再迁移播放器、弹幕、媒体会话等平台相关能力。
5. 每个阶段保持原 Flutter 版本可运行，使用独立分支和可回退的小步提交。

## 与原项目的关系

原 Flutter 工程仍在仓库根目录，主要业务代码位于 lib/。迁移外壳不复制原项目代码，也不直接依赖 Flutter；后续通过明确的数据契约和逐项迁移实现功能对齐。
