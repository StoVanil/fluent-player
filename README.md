# FluentLyric

基于 **Jetpack Compose** 与 **Microsoft Fluent 2** 设计语言的 Android 音乐播放器，集成 **LyricKt** 原生逐字歌词渲染、网易云音乐（内置协议直连 / 自建 `ncm-server`）、**ViPER4Android** 实时 PCM 音效引擎以及 **GitHub Releases** 应用内自动更新。

## 主要特性

- **Fluent 2 材质与动效**：融合 Microsoft Fluent UI for Android 组件与官方 Fluent UI System Icons（`1.1.315`），支持 Mica / Acrylic 材质、封面自适应主题色、手机竖屏与平板/横屏双栏适配，以及多套动画曲线预设（`Fluent 2`、`轻快弹簧`、`柔和疾速`）。
- **LyricKt 原生逐字歌词**：基于 `RecyclerView` + `RenderNode` 的高性能歌词渲染，支持距离景深模糊、逐字高亮、上下控件动态边距裁切；交互支持单击切换封面/歌词、双击跳转进度、长按复制歌词，并提供字号/行距/焦点位置/模糊强度/时间偏移/音译主显等精细调节。
- **Folia 算法增强**：本地音频乱码标签（GBK/ID3）自动修复、KRC/QRC 解密、LRC 伪逐字时间轴、CJK 语义断行保护与多源在线歌词优先级匹配。
- **网易云音乐接入**：支持推荐首页（每日推荐、心动模式、排行榜、歌单分栏）、扫码/Cookie 登录、完整歌单分页加载、**无痕模式**（匿名通道、不写缓存与进度）以及**共享 VIP 模式**（听歌记录/收藏与音源取链分离）。
- **ViPER4Android 实时调音**：通过 Media3 `AudioSink` PCM `AudioProcessor` 实现 10 段 IIR 均衡器、ViPER Bass / Clarity、声场与差分环绕、电子管 6N1J、混响、Cure Tech+、AGC 与 FET 软限幅，内置多组预设与 Fluent 调音界面。
- **三种播放页排版**：支持经典 Fluent、歌词集成（样式 2）与大封面极简（样式 3），底栏控制高度一致且支持自定义按钮与沉浸式透明风格。
- **GitHub Releases 自动更新**：默认关闭启动自动检查（可按需开启），支持设置页手动检查、HTTPS 白名单重定向防护、`SHA-256:` 校验与签名不一致迁移备份引导。
- **FluentLyric 2.0 日用化能力**：
  - 统一正式签名（V2/V3）+ R8 代码压缩与资源收缩；
  - Android Keystore AES-256/GCM Cookie 加密存储、自建 `ncm-server` HTTPS + 局域网显式授权、日志自动脱敏；
  - `MusicSource` 能力抽象与 **QuickJS 隔离进程脚本音源**（兼容 LX 自定义音源与 MusicFree CommonJS，SHA-256 + 域名白名单 + 防试听时长校验）；
  - 本地 MediaStore 扫描、文件夹视图、`audio/*` 外部打开、同目录 `.ttml/.lrc` 自动匹配与网易云深链；
  - P1 原生音频加固（`nativeWrite` 越界校验、无锁 `flush`、AAudio `deviceId` 与三次插值重采样、Float Biquad + Soft-clip + TPDF Dither、Gapless / 等功率交叉淡化）；
  - 状态栏/桌面歌词供数（Flyme / ColorOS / SuperLyric / Lyricon，全部默认关闭）、双变体桌面小组件、Android Auto 浏览树、TalkBack 焦点行朗读与中英双语资源。

## 文档索引

- [音源插件规范（docs/source-plugin-spec.md）](docs/source-plugin-spec.md)
- [构建、签名与 CI 发布指南（docs/building.md）](docs/building.md)

## 下载与更新

- 前往本仓库 **[Releases](https://github.com/StoVanil/FluentLyric/releases)** 页面下载最新版 `FluentLyric-v*.apk`。
- 安装后可在 **设置 → 关于与更新** 中：
  - 手动检查或开启/关闭启动自动检查更新；
  - 切换 GitHub 下载加速源或自定义镜像前缀；
  - 自定义或重置更新源仓库（默认 `StoVanil/FluentLyric`）。

## 目录结构

```text
FluentLyric/
├── app/                     # Android 主应用（Compose Fluent 2 UI、Media3、网易云、ViPER DSP、GitHub 更新）
├── exporter/                # 旧版 Debug 签名覆盖导出工具（io.github.zennmn.fluentplayer → zip 迁移包）
├── lyrics/                  # LyricKt 原生逐字歌词渲染模块
├── gradle/                  # Gradle Wrapper 配置
├── licenses/                # 附加许可证文本
├── .github/workflows/       # GitHub Actions 自动测试与打 Tag 发版流水线
├── LICENSE                  # AGPL-3.0-only 开源协议
└── THIRD_PARTY_NOTICES.md   # 第三方组件与算法致谢
```

## 校验（正式签名指纹）

自 `v1.12.0` 起，所有 GitHub Releases 官方构建均使用统一正式签名证书（启用 V1/V2/V3 签名，R8 代码压缩与资源收缩）。每次发版会在 Release 正文附带 `SHA-256:` 与 `apksigner` 输出：

- **证书主体（Owner）**：`CN=FluentLyric, OU=Star, O=StoVanil, C=CN`
- **别名（Alias）**：`fluent-release`
- **有效期**：`2026-12-26` 至 `2054-05-13`
- **SHA-1**：`05:A4:ED:53:EF:1E:CC:43:D0:62:E9:93:33:31:76:84:1D:BD:69:E3`
- **SHA-256**：`69:32:F7:55:76:F5:A5:19:49:54:ED:25:B2:A3:2D:1B:F3:2B:A8:BF:A2:BE:16:DB:9D:7F:58:E6:8F:76:35:2E`

校验示例：

```bash
sha256sum FluentLyric-v*.apk
apksigner verify --verbose --print-certs FluentLyric-v*.apk
```

> 从旧版（`v1.11.1` 及更早 Debug 签名）升级时，应用会拦截覆盖安装并引导导出迁移备份 zip；卸载旧版并安装正式签名版后，首次启动可一键导入恢复登录态、本地收藏、收听统计、播放队列与已下载歌曲。

## 本地构建

环境要求：
- JDK 21（或兼容的 JDK 17+）
- Android SDK（`compileSdk 37` / `buildTools 37.0.0`，`minSdk 26`）

运行单元测试：

```bash
./gradlew :app:testDebugUnitTest
```

构建正式签名 Release APK（需配置环境变量 `ANDROID_KEYSTORE_PATH` / `ANDROID_KEYSTORE_PASSWORD` / `ANDROID_KEY_ALIAS` / `ANDROID_KEY_PASSWORD` 或根目录 `keystore.properties`；未配置时构建会显式报错）：

```bash
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

Windows PowerShell：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease
```

生成的安装包位于 `app/build/outputs/apk/release/app-release.apk`。

## 自动化发版（GitHub Actions）

推送 `v*` 标签（例如 `v1.12.0`）后，[`.github/workflows/release.yml`](.github/workflows/release.yml) 会使用 GitHub Actions Secrets 中的统一签名密钥执行 `:app:testDebugUnitTest` 与 `:app:assembleRelease`，通过 `apksigner` 校验签名与计算 `SHA-256`，并将结果写入 GitHub Release 正文（`body_path`），附带 `FluentLyric-<tag>.apk`。

## 开源协议与致谢

本项目整体以 **`AGPL-3.0-only`** 协议开源（见 [LICENSE](LICENSE)）。第三方组件与算法参考详情请查看 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)：

- [Zennmn/LyricKt](https://github.com/Zennmn/LyricKt) & [amll-dev/applemusic-like-lyrics](https://github.com/amll-dev/applemusic-like-lyrics)
- [microsoft/fluentui-android](https://github.com/microsoft/fluentui-android) & [microsoft/fluentui-system-icons](https://github.com/microsoft/fluentui-system-icons)
- [likelikeslike/ViPER4Android](https://github.com/likelikeslike/ViPER4Android)
- [SPlayer-Dev/ncm-api-rs](https://github.com/SPlayer-Dev/ncm-api-rs)
- [chrisbanes/haze](https://github.com/chrisbanes/haze) & [google/budoux](https://github.com/google/budoux)
