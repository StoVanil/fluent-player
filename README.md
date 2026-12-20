# Fluent 音乐（Fluent Player）

基于 **Jetpack Compose** 与 **Microsoft Fluent 2** 设计语言的 Android 音乐播放器，集成 **LyricKt** 原生逐字歌词渲染、网易云音乐（内置协议直连 / 自建 `ncm-server`）、**ViPER4Android** 实时 PCM 音效引擎以及 **GitHub Releases** 应用内自动更新。

## 主要特性

- **Fluent 2 材质与动效**：融合 Microsoft Fluent UI for Android 组件与官方 Fluent UI System Icons（`1.1.315`），支持 Mica / Acrylic 材质、封面自适应主题色、手机竖屏与平板/横屏双栏适配，以及多套动画曲线预设（`Fluent 2`、`轻快弹簧`、`柔和疾速`）。
- **LyricKt 原生逐字歌词**：基于 `RecyclerView` + `RenderNode` 的高性能歌词渲染，支持距离景深模糊、逐字高亮、上下控件动态边距裁切；交互支持单击切换封面/歌词、双击跳转进度、长按复制歌词，并提供字号/行距/焦点位置/模糊强度/时间偏移/音译主显等精细调节。
- **Folia 算法增强**：本地音频乱码标签（GBK/ID3）自动修复、KRC/QRC 解密、LRC 伪逐字时间轴、CJK 语义断行保护与多源在线歌词优先级匹配。
- **网易云音乐接入**：支持推荐首页（每日推荐、心动模式、排行榜、歌单分栏）、扫码/Cookie 登录、完整歌单分页加载、**无痕模式**（匿名通道、不写缓存与进度）以及**共享 VIP 模式**（听歌记录/收藏与音源取链分离）。
- **ViPER4Android 实时调音**：通过 Media3 `AudioSink` PCM `AudioProcessor` 实现 10 段 IIR 均衡器、ViPER Bass / Clarity、声场与差分环绕、电子管 6N1J、混响、Cure Tech+、AGC 与 FET 软限幅，内置多组预设与 Fluent 调音界面。
- **三种播放页排版**：支持经典 Fluent、歌词集成（样式 2）与大封面极简（样式 3），底栏控制高度一致且支持自定义按钮与沉浸式透明风格。
- **GitHub Releases 自动更新**：支持启动静默检查、设置页手动检查、更新日志弹窗、可选下载加速通道（直连 / `ghfast.top` / `ghproxy.net` / 自定义前缀）、带进度条的应用内 APK 下载与 `FileProvider` 安装。

## 下载与更新

- 前往本仓库 **[Releases](https://github.com/StoVanil/fluent-player/releases)** 页面下载最新版 `FluentPlayer-v*.apk`。
- 安装后可在 **设置 → 关于与更新** 中：
  - 手动检查或开启/关闭启动自动检查更新；
  - 切换 GitHub 下载加速源或自定义镜像前缀；
  - 自定义或重置更新源仓库（默认 `StoVanil/fluent-player`）。

## 目录结构

```text
fluent-player/
├── app/                     # Android 主应用（Compose Fluent 2 UI、Media3、网易云、ViPER DSP、GitHub 更新）
├── lyrics/                  # LyricKt 原生逐字歌词渲染模块
├── gradle/                  # Gradle Wrapper 配置
├── licenses/                # 附加许可证文本
├── .github/workflows/       # GitHub Actions 自动测试与打 Tag 发版流水线
├── LICENSE                  # AGPL-3.0-only 开源协议
└── THIRD_PARTY_NOTICES.md   # 第三方组件与算法致谢
```

## 本地构建

环境要求：
- JDK 21（或兼容的 JDK 17+）
- Android SDK（`compileSdk 37` / `buildTools 37.0.0`，`minSdk 26`）

运行单元测试并构建 Debug APK：

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Windows PowerShell：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

生成的安装包位于 `app/build/outputs/apk/debug/app-debug.apk`。

## 自动化发版（GitHub Actions）

推送 `v*` 标签（例如 `v1.8.1`）后，[`.github/workflows/release.yml`](.github/workflows/release.yml) 会自动执行 `:app:testDebugUnitTest` 与 `:app:assembleDebug`，并创建对应的 GitHub Release 且附带 `FluentPlayer-<tag>.apk`，应用内即可检测到新版本更新。

## 开源协议与致谢

本项目整体以 **`AGPL-3.0-only`** 协议开源（见 [LICENSE](LICENSE)）。第三方组件与算法参考详情请查看 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)：

- [Zennmn/LyricKt](https://github.com/Zennmn/LyricKt) & [amll-dev/applemusic-like-lyrics](https://github.com/amll-dev/applemusic-like-lyrics)
- [microsoft/fluentui-android](https://github.com/microsoft/fluentui-android) & [microsoft/fluentui-system-icons](https://github.com/microsoft/fluentui-system-icons)
- [likelikeslike/ViPER4Android](https://github.com/likelikeslike/ViPER4Android)
- [SPlayer-Dev/ncm-api-rs](https://github.com/SPlayer-Dev/ncm-api-rs)
- [chrisbanes/haze](https://github.com/chrisbanes/haze) & [google/budoux](https://github.com/google/budoux)
