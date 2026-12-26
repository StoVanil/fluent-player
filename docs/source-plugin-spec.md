# 音源插件规范（FluentLyric 2.0）

FluentLyric 参考 `MeiloX` 的能力声明设计，在 `core/source/` 下提供统一的 `MusicSource` 接口，并支持通过 **QuickJS 隔离进程（`:script_sandbox`）** 运行第三方脚本音源。

## 1. 能力声明枚举（`SourceCapability`）

UI 会严格检查音源是否声明对应能力；未声明的能力不渲染入口。

| 能力 | 说明 |
| --- | --- |
| `SEARCH` | 搜索单曲 |
| `ALBUM` | 获取专辑详情 |
| `ARTIST` | 获取歌手主页 |
| `PLAYLIST` | 获取歌单与曲目列表 |
| `FEED_HOME` | 首页推荐流 |
| `LIBRARY_LIKED` | 账号/本地收藏列表 |
| `PLAYBACK_RESOLVE` | 解析可播放的 HTTPS 音频流 URL |
| `LYRICS` | 拉取歌词（原文/译文） |
| `DOWNLOAD` | 下载离线缓存 |

## 2. 脚本音源格式兼容

### A. LX 自定义音源（`LX_CUSTOM`）
宿主注入 `globalThis.lx`：
- `EVENT_NAMES`: `{ request: 'request', inited: 'inited', updateAlert: 'updateAlert' }`
- `on('request', handler)` / `send('inited', data)`
- `request(url, options, callback)`（受 HTTPS 与域名白名单限制）
- `utils.buffer.from(str).toString('base64')`

当回退解析音轨时，宿主调用 `request` 监听器传入 `{ source: 'wy', action: 'musicUrl', info: { type, musicInfo } }`。

### B. MusicFree CommonJS（`MUSICFREE_CJS`）
宿主注入 `module`、`exports`、`require('axios')`（映射至受白名单管控的 `HttpURLConnection` 桥接）与 `require('crypto-js')` 基础工具，支持：
- `module.exports.search(query, page, 'music')`
- `module.exports.getMediaSource(musicItem, quality)`
- `module.exports.getLyric(musicItem)`

## 3. 安全沙箱约束

1. **隔离进程**：所有脚本均在 `ScriptSourceSandboxService`（`android:process=":script_sandbox"`, `exported="false"`）中运行。
2. **SHA-256 完整性校验**：导入时计算并落盘脚本哈希，每次执行前复查 `verifyScriptIntegrity`，不匹配立即拒绝执行。
3. **域名白名单与 HTTPS 强校验**：仅允许访问脚本声明且被用户认可的 `https://` 域名；阻止 `http://` 与一切本机/内网/局域网地址。
4. **资源上限**：QuickJS 堆内存上限 `16 MB`，单次执行超时 `12 s`。
5. **时长防试听校验**：`validateResolvedAudioDuration` 自动拦截疑似 30s VIP 试听片段，并按用户顺序回退下一个音源。
