# PiliPlus Miuix Shell

这是 PiliPlus 后续原生迁移工作的独立 Android 外壳，当前提供原生应用入口、Miuix 主题、顶部玻璃栏、底部玻璃导航和页面占位。

本目录是独立 Gradle 项目，不属于根目录现有 Flutter 工程的构建链。原有 Flutter 页面、业务逻辑和 Android 宿主不会因本外壳而被替换。

## 当前范围

- Android 原生入口：Kotlin + Jetpack Compose。
- 最低系统版本：Android 15（API 35）；不支持 Android 14 及更早版本。
- UI 基础：Miuix UI 0.9.5-rc06。
- 玻璃效果：Miuix Glass / Blur，顶部渐进模糊栏与悬浮玻璃底栏共享页面 Backdrop。
- 底栏：Miuix GlassNavigationBar，启用系统安全区与悬浮底边距，并使用库内置的弹簧滑动选中胶囊。
- 页面结构：首页、动态、关注、我的。
- 可复用组件：PiliPlusCard、PiliPlusSectionTitle、PiliPlusInfoRow。
- 迁移层次预留：ui、domain、data。
- 暂不接入 Bilibili API、登录、视频播放、弹幕、缓存或原项目数据。

## 技术基线

| 项目 | 版本 |
| --- | --- |
| 最低支持系统 | Android 15（API 35） |
| Android Gradle Plugin | 9.5.3 |
| Kotlin Compose Compiler | 2.5.0 |
| Gradle | 9.9.3 |
| Compose BOM | 2026.12.00 |
| JDK | 21 |
| Android compileSdk / targetSdk | 37.2 / 37 |
| Miuix UI / Glass / Blur | 0.9.5-rc06 |

## APK 体积优化

- CI 产物使用 Release variant，而不是未裁剪的 Debug APK。
- Release 启用 R8（proguard-android-optimize.txt）和资源压缩，移除未使用的 Compose、Material Icons、Miuix 字节码与资源。
- CI 产物为便于侧载测试，临时使用 Android debug 签名。正式发布前必须替换为私有 release keystore；debug 签名 APK 不适合作为长期升级签名。
- 当前保留依赖支持的 ABI，不为节省很少的 native 库体积而牺牲设备兼容性。

Miuix 的 0.9.5-rc06 版本与 SukiSU-Nova 当前源码所使用的 Miuix 版本保持一致。Miuix API 仍可能变化，升级时应先检查官方 release notes。

## 打开和运行

1. 安装 JDK 21、Android SDK Platform 37.2 和 Android Studio。
2. 确保本机使用 Gradle 9.9.3。
3. 在 Android Studio 中单独打开 migration/miuix-shell，不要把它作为根目录 Flutter 工程的子模块导入。
4. 等待 Gradle Sync 完成后，选择 app 配置运行到 Android 15（API 35）或更高版本的模拟器或设备。
5. 优化构建命令：在本目录运行 gradle :app:assembleRelease。

首次构建需要从 Google Maven 和 Maven Central 下载依赖。GitHub Actions 会在迁移分支的每次相关更新后自动构建 Release APK，并上传名为 PiliPlus-Miuix-optimized-apk 的构建产物。构建工作流位于 .github/workflows/build-miuix-shell.yml。

## 目录约定

- app/src/main/kotlin/.../MainActivity.kt：Android 入口。
- app/src/main/kotlin/.../ui：主题、导航与页面。
- app/src/main/kotlin/.../ui/components：PiliPlus 的 Miuix 可复用组件。
- app/src/main/kotlin/.../domain：业务模型、用例和仓库接口预留。
- app/src/main/kotlin/.../data：网络、本地存储等实现预留。
- app/proguard-rules.pro：经过验证后追加的最小 R8 keep 规则。
- UI_STYLE_GUIDE.md：后续新页面需要遵守的视觉与间距约定。

## 迁移顺序建议

1. 固定导航、主题、窗口适配和设计系统。
2. 定义 domain 模型与用例，不让 UI 直接依赖网络实现。
3. 在 data 层建立 API、账户、设置和本地存储接口，再逐项迁移 Dart 侧能力。
4. 先迁移首页、搜索等非播放流程，再迁移播放器、弹幕、媒体会话等平台相关能力。
5. 每个阶段保持原 Flutter 版本可运行，使用独立分支和可回退的小步提交。

原 Flutter 工程仍位于仓库根目录，主要业务代码在 lib/。迁移外壳不复制原项目代码，也不直接依赖 Flutter；后续通过明确的数据契约和逐项迁移实现功能对齐。
