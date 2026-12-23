# Changelog

本项目遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 与语义化版本规范。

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
