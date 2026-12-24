# Changelog

本项目遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 与语义化版本规范。

## [1.0.3] - 2026-12-24

### Added
- **代理集合管理弹窗**：在「代理」页顶栏右上角新增 `代理集合 (N)` 入口（对齐 Clash Verge Rev，仅展示 `HTTP` / `FILE` 外部代理集合），支持查看每个集合的节点数、类型、相对更新时间、已用/总量流量进度条与到期日，并支持单个集合刷新与「更新全部」。
- **逐节点并发流式测速与实时交互**：整组测速由批量等待改为逐节点并发流式测速（`Semaphore(12)` 限流），快节点即时返回结果；首页「当前节点」卡片横幅、描边框、选择弹框及「代理」页节点卡片全部同步显示测速加载圈，且支持直接点击延迟区域单独测速。

### Fixed
- 修复订阅源（`proxy-providers`）节点调用 `/proxies/{node}/delay` 返回 `404` 导致测速全超时的问题，改为携带 `providerName` 路由至 Mihomo `/providers/proxies/{provider}/{node}/healthcheck` 接口。
- 优化「代理」页节点卡片排版：双列卡片国旗内联、协议名紧凑缩写并强制延迟单行不换行；单列卡片高度收紧至 `52.dp`，单屏展示更多节点。

## [1.0.2] - 2026-12-24

### Fixed
- 修复 `TunBridge` 启动 `hev-socks5-tunnel` 前无条件调用 `nativeStopTunnel()` 触发 `SYNC_STOP` 导致首次连接后 `tun0` 无线程收发、全网断网的严重问题，并增加 `@Synchronized` 与退出码日志。
- 修复 `MainViewModel` 流量 WebSocket 后台回调非原子更新 `UiState` 的竞态问题（改用 `_ui.update`）以及跨零点未刷新今日流量快照的边界问题。

### Added
- **首页「当前节点」级联卡片全面对齐 Clash Verge Rev**：通过 Mihomo `/rules`（及未连接时 YAML 预览）统计真实规则入口与规则条数，默认优先选中 `MATCH` 兜底规则入口并本地持久化；采用顶部嵌入标签描边框样式，2 个及以上中间代理组自动两列并排；新增延迟着色 Wi-Fi 状态图标、节点排序切换（默认/延迟/名称）与顶边右上角可点击红色图钉（📌）一键取消固定。
- **本地持久化流量统计**：新增 `TrafficStatsStore` 本地加密按天累计上下行流量（10 秒节流落盘、断开/退出强制落盘），在首页「流量统计」卡片展示今日/近7天/本月/累计汇总，并提供近 7 天柱状图明细弹窗与二次确认清零。

## [1.0.1] - 2026-12-23

### Added
- **自定义分流规则管理**：在「更多 → 规则」中支持新增、编辑、启用/禁用与删除 8 类 Mihomo 规则（`DOMAIN-SUFFIX`、`DOMAIN`、`DOMAIN-KEYWORD`、`IP-CIDR`、`IP-CIDR6`、`GEOIP`、`GEOSITE`、`PROCESS-NAME`）；加密存储于本地并在启动时置顶注入，优先级高于订阅规则且更新订阅不会被覆盖。
- **结构化可读日志页**：自动解析 Mihomo 日志为时间、级别色条与可读正文，适配浅色/深色模式，支持关键词搜索、级别筛选、暂停/继续滚动与一键/单条复制。
- **GitHub Releases 检查更新与自动更新**：支持启动时自动检查与手动检查更新，优先走本地代理并内置无限流网页跳转回退（避免共享 IP 触发 API `403`）；支持缓存复用与 `FileProvider` 安全安装（安装前自动停止 VPN 释放文件锁）。
- **节点协议与 `UDP`/`XUDP` 徽章**：代理页卡片、首页「当前节点」横幅及节点选择弹框统一展示协议类型（`AnyTLS` / `Trojan` / `VMess` 等）与 `UDP`/`XUDP` 能力徽章。
- **主题自适应提示条**：浅色模式提示条跟随 4 套主题强调色，深色模式采用曜石底色高对比提示条。

### Fixed
- 修复 `evictProbeConnections()` 在主线程关闭 TLS 连接池触发的 `NetworkOnMainThreadException` 闪退。
- 修复 `Fallback` / `URLTest` 后台自动切换后 UI 不刷新问题（每 6 秒同步 `/proxies` 与 `/providers/proxies`）。
- 合并订阅源（`proxy-providers`）及 `default` 节点的真实协议类型、延迟与 `udp`/`xudp` 状态。
- 修复 Android 14+ 快捷开关未授权 VPN 时 `startActivityAndCollapse(Intent)` 崩溃，改用 `PendingIntent`。
- 修复 VPN 运行时导入/更新远程订阅或 GitHub Gist 未走本地代理的问题（代理优先、失败回退直连）。
- 统一 `MihomoApiClient` 路径编码（`buildApiUrl`），优化 `MihomoProcessManager` 日志原子更新与未连接时的轮询开销。

## [1.0.0] - 2026-12-23

首个符合开源发布标准的正式版本。

### Added
- **全新品牌视觉与图标**：新增「路由星轨 V」Adaptive Icon、单色通知栏图标与首页一体化渐变艺术体品牌顶栏。
- **双模式视觉系统与主题定制**：浅色模式支持 **海蓝 / 翡翠 / 暮紫 / 琥珀** 4 套主题强调色、现代渐变 Hero 与柔和阴影无边框卡片；深色模式采用专属曜石蓝青流光配色、连接态径向环境光晕与细描边质感卡片；配备圆形播放/红色停止主控按钮与悬浮胶囊底栏。
- **首页「当前节点」级联切换卡片**：对齐 Clash Verge Rev 的「规则入口 → 代理组 → 节点」级联切换体验，内置自适应双列（多节点）/单列（少节点）选择弹框、轻量搜索框与组内一键测速。
- **自动地区国旗与策略组图标**：根据节点与策略组名称自动匹配地区旗帜与语义图标（避免重复双国旗与流量 `GB` 误判为英国国旗）。
- **策略组总览抽屉与常用组置顶**：顶部药丸栏支持长按置顶，右侧固定「全部」抽屉支持搜索策略组/当前节点与一键直达，置顶顺序本地持久化。
- **自定义连通性检测与低开销测速**：默认探测 `Google` / `GitHub` / `YouTube` / `Cloudflare`，支持自定义 HTTPS 检测站点与单点重测；复用连接池并基于 OkHttp `EventListener` 测量纯 HTTP RTT 延时，减少冷握手误差。
- **配置与代理管理增强**：支持本地 YAML、HTTPS URL（如私有 GitHub Gist Raw）与扫码导入；内置 YAML 关键词搜索编辑器；代理页支持一键「隐藏超时节点」、按延迟排序、单列/双列切换、自动策略组节点固定/取消固定，以及高兼容双源测速回退（`cp.cloudflare.com` / `gstatic.com`）。
- **开源合规与社区文件**：新增 `LICENSE` (GPL-3.0)、`THIRD_PARTY_NOTICES.md`、`CONTRIBUTING.md`、`CHANGELOG.md`、`keystore.properties.example`、GitHub Actions CI 工作流及 Issue 模板。

### Security
- 控制接口强制回环绑定 `127.0.0.1:19097`，每次启动通过 `SecureRandom` 生成 192-bit 随机 Bearer Secret。
- 禁用 `allow-lan`、剥离危险桌面端控制字段，使用 SnakeYAML `SafeConstructor` 防反序列化注入，拦截 Provider 路径穿越与明文 HTTP URL。
- `AndroidKeyStore` (`AES/GCM/NoPadding`) 加密存储订阅索引、置顶分组与分应用绕行配置。
- `LogRedactor` 自动脱敏内核日志中的凭据与 Token。
- 禁用云备份与全局明文流量，遵循最小权限原则（无 `QUERY_ALL_PACKAGES` 与遥测 SDK）。
