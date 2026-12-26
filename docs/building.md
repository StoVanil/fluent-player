# FluentLyric 构建与发布指南

## 环境要求

- JDK 21（推荐 Temurin 21）
- Android SDK：`compileSdk 37`、`buildTools 37.0.0`、`minSdk 26`、`targetSdk 35`
- NDK `28.2.13676358` 与 CMake `3.22.1`（编译 `libfluent_audio.so`）

## 本地运行单元测试与插桩编译

```bash
./gradlew :app:testDebugUnitTest :lyrics:testDebugUnitTest :app:compileDebugAndroidTestKotlin
```

## 正式签名 APK 构建（Release）

Release 构建默认开启：
- `isMinifyEnabled = true` + `isShrinkResources = true`（R8 压缩与资源收缩）
- V2 / V3 正式签名校验
- Release Lint 检查（禁止全局关闭安全告警）

构建前需通过环境变量或项目根目录 `keystore.properties`（已被 `.gitignore` 忽略）提供签名信息：

- `ANDROID_KEYSTORE_PATH` / `storeFile`
- `ANDROID_KEYSTORE_PASSWORD` / `storePassword`
- `ANDROID_KEY_ALIAS` / `keyAlias`
- `ANDROID_KEY_PASSWORD` / `keyPassword`

> 未配置签名时执行 `:app:assembleRelease` / `:app:bundleRelease` 会显式报错 `release keystore not configured`，不会静默产出未签名包。

## GitHub Actions 自动化发版

推送 `v*` 标签后，[`.github/workflows/release.yml`](../.github/workflows/release.yml) 会：
1. 从 Secrets 解码统一签名密钥库；
2. 执行单元测试与 `:app:assembleRelease`；
3. 计算 APK / DEX 未压缩体积、`sha256sum` 与 `apksigner verify --verbose --print-certs`；
4. 生成 `release_body.md`（含标准 `SHA-256:` 行供应用内更新校验）并发布 GitHub Release；
5. 在 `always()` 步骤清理临时密钥库文件。

## 安全与体积说明

- `io.github.dokar3:quickjs-kt:1.1.3`（脚本音源引擎）在 3 ABI 过滤后增加约 `1.51 MB` 压缩体积（`classes.jar` `209 KB` + `libquickjs.so` 压缩 `~1.30 MB`）。
- R8 开启后 `v1.12.0` APK 从 `20.07 MiB`（`21,040,392` bytes）降至 `6.95 MiB`（`7,283,283` bytes），未压缩 DEX 从 `~47.3 MB` 降至 `9.34 MiB`（`9,793,516` bytes）。
