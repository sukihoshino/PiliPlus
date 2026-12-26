# PiliPlus Miuix Shell

这是 PiliPlus 后续原生迁移工作的独立 Android 外壳。当前包含 Miuix / Material 双风格外壳、原版设置分类与本地设置项持久化。

本目录是独立 Gradle 项目，不属于根目录现有 Flutter 工程的构建链。原有 Flutter 页面、业务逻辑和 Android 宿主不会因本外壳而被替换。

## 当前范围

- Android 原生入口：Kotlin + Jetpack Compose。
- 最低系统版本：Android 15（API 35）；不支持 Android 14 及更早版本。
- 双页面风格：`miuix` 对齐小米 HyperOS 4 的柔光玻璃、环境色融合、流动光影与悬浮框架；`material` 对齐原生 Android 17 的 Material 3 Expressive、动态取色、弹性动效和鲜明层级。
- `miuix`：Miuix UI 0.9.5-rc06；柔光玻璃卡片使用自适应主题色、半透明叠层和细高光描边；顶部渐进模糊栏与悬浮玻璃底栏共享 Backdrop。
- `material`：Material 3 Expressive 页面层级、Android 动态色、扩展圆角尺度和原生 NavigationBar；通过 Android 17 的动态色与弹性组件动效建立系统感。
- 两套视觉有独立容器、卡片、顶部栏和底栏，不再只是共用一组 Material 控件的换色主题。
- 设置分类：隐私、推荐流、音视频、播放器、弹幕、评论、动态、外观、其它、WebDAV、关于。
- 设置值：开关和选项会保存到本地 SharedPreferences。
- 可复用组件：PiliPlusCard、PiliPlusSectionTitle、PiliPlusInfoRow。
- 迁移层次预留：ui、domain、data。

**迁移边界：** 目前已迁移原版设置的分类、选项名称、说明、选项选择控件和本地保存；依赖原版账号、Bilibili API、播放器、弹幕、网络服务的设置值尚未接入对应业务模块，所以暂时只保存配置，不会改变这些业务行为。黑名单、buvid、WebDAV、CDN 等入口会在对应功能迁移时继续补齐。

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
| Material UI | Material 3（Compose BOM 管理） |

## APK 体积优化

- CI 产物使用 Release variant，而不是未裁剪的 Debug APK。
- Release 启用 R8（proguard-android-optimize.txt）和资源压缩，移除未使用的 Compose、Material Icons、Miuix 与 Material 3 字节码和资源。
- CI 从 GitHub Actions Secrets 读取固定的私有 release keystore；配置后每次正式分支推送和手动构建都使用同一签名，支持覆盖升级。
- **正式分支推送和手动构建在未配置完整签名 Secrets 时会直接失败**，避免误发临时签名 APK。
- 只有 Pull Request 预览构建在 Secrets 不可用时才允许临时 Debug 签名，并在 Actions 摘要中标记；这种预览 APK 不应安装为日常更新包。
- **首次从旧 Debug 签名包切换到新的私有 release 签名时，需要先卸载旧包一次。** 从固定签名 APK 开始，后续升级才可以直接覆盖安装。
- 当前保留依赖支持的 ABI，不为节省少量 native 库体积而牺牲设备兼容性。

### 配置固定签名

在本机安装 JDK 21 后生成一次专用密钥库，并妥善备份 `piliplus-release.jks`。不要把密钥库或密码提交到 Git：

```bash
keytool -genkeypair -v -keystore piliplus-release.jks -alias piliplus-release -keyalg RSA -keysize 3072 -validity 10000
```

将密钥库转换成单行 Base64（Linux）：

```bash
base64 -w 0 piliplus-release.jks
```

Windows PowerShell 可用下面的命令复制 Base64 内容，再粘贴到 GitHub Secret：
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("piliplus-release.jks")) | Set-Clipboard
```

然后打开 GitHub 仓库 **Settings → Secrets and variables → Actions → New repository secret**，逐个添加以下 4 个 Repository secrets：

| Secret 名称 | 内容 |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | 上一步生成的完整 Base64 字符串 |
| `ANDROID_KEYSTORE_PASSWORD` | 生成密钥库时设置的 keystore 密码 |
| `ANDROID_KEY_ALIAS` | 本示例为 `piliplus-release` |
| `ANDROID_KEY_PASSWORD` | 生成密钥时设置的 key 密码 |

后续 GitHub Actions 会自动解码密钥库、校验别名并使用固定签名；构建摘要会显示证书 SHA-256 指纹，方便确认不同构建使用的是同一证书。配置前，正式分支推送/手动构建会明确报错；PR 预览构建仍可用临时签名完成编译检查。请把原始 `.jks` 文件和密码保存在安全位置，并保留离线备份；丢失密钥将导致已安装应用无法通过常规覆盖安装升级。

## 打开和运行

1. 安装 JDK 21、Android SDK Platform 37.2 和 Android Studio。
2. 确保本机使用 Gradle 9.9.3。
3. 在 Android Studio 中单独打开 migration/miuix-shell，不要把它作为根目录 Flutter 工程的子模块导入。
4. 等待 Gradle Sync 完成后，选择 app 配置运行到 Android 15（API 35）或更高版本的模拟器或设备。
5. 优化构建命令：在本目录运行 `gradle :app:assembleRelease`。

GitHub Actions 会在迁移分支的每次相关更新后自动构建优化 Release APK。未配置固定密钥时，产物会命名为 `PiliPlus-Miuix-debug-apk`；配置四项 Secrets 后，产物名为 `PiliPlus-Miuix-persistent-apk`。请只安装 persistent 产物作为日常更新版本。构建工作流位于 `.github/workflows/build-miuix-shell.yml`。

## 目录约定

- app/src/main/kotlin/.../MainActivity.kt：Android 入口。
- app/src/main/kotlin/.../ui：主题、导航、双风格页面与设置。
- app/src/main/kotlin/.../ui/theme/AppUiMode.kt：页面风格和持久化选择。
- app/src/main/kotlin/.../ui/screen/SettingsScreen.kt：原版设置分类、设置项模型和本地值存储。
- app/src/main/kotlin/.../domain：业务模型、用例和仓库接口预留。
- app/src/main/kotlin/.../data：网络、本地存储等实现预留。
- app/proguard-rules.pro：经过验证后追加的最小 R8 keep 规则。
- UI_STYLE_GUIDE.md：后续新页面需要遵守的视觉与间距约定。

原 Flutter 工程仍位于仓库根目录，主要业务代码在 lib/。迁移外壳不复制原项目代码，也不直接依赖 Flutter；后续通过明确的数据契约和逐项迁移实现功能对齐。
