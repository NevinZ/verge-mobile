# VergeMobile (Android)

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-3DDC84.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF.svg)](https://kotlinlang.org)
[![Mihomo](https://img.shields.io/badge/Mihomo-v1.19.35-0EA5E9.svg)](https://github.com/MetaCubeX/mihomo)

基于 **Mihomo (Clash.Meta) v1.19.35** 与 **hev-socks5-tunnel 2.21.0** 构建的开源 Android 客户端，支持与电脑端 **Clash Verge Rev** 共用同一份 YAML 配置文件，并在安全层做了针对性加固。

## 核心特性
- **完全兼容电脑端 Clash Verge Rev 配置**：原生支持 `proxy-providers`、`rule-providers`、`anytls`、`trojan`、`hosts`、`dns`（`fake-ip`、`nameserver-policy`、`proxy-server-nameserver-policy`）及 YAML 锚点（`&p`、`<<: *url-test` 等）。
- **双模式视觉与主题定制**：浅色模式采用现代渐变 Hero 与柔和阴影卡片，内置 **海蓝 / 翡翠 / 暮紫 / 琥珀** 4 套主题强调色；深色模式采用专属曜石蓝青流光配色、细描边卡片、圆形播放/红色停止按钮与悬浮胶囊底栏。
- **首页级联「当前节点」卡片**：对齐 Clash Verge Rev 的「规则入口 → 代理组 → 节点」级联切换，配备自适应双列（多节点）/单列（少节点）选择弹框、轻量搜索与组内一键测速。
- **地区国旗与策略组图标**：自动识别节点地区（香港、日本、美国、新加坡、台湾、英国、德国等）与常用策略组图标（AI、YouTube、Telegram、Google、GitHub 等）。
- **分组总览抽屉与常用组置顶**：顶部药丸栏支持长按置顶，右侧「全部」底部抽屉支持搜索策略组/当前节点与一键直达，置顶顺序本地持久化。
- **自动策略组直接切换节点**：与 Clash Verge Rev 一致，支持在 `URLTest` 和 `Fallback` 组内直接点击固定节点（调用 `PUT /proxies/{group}`），并支持一键「取消固定」（`DELETE /proxies/{group}`）。
- **多种配置同步方式**：支持本地 YAML 导入、HTTPS URL 导入（如私有 GitHub Gist Raw）、扫码导入以及内置 YAML 关键词搜索编辑器。
- **自定义连通性检测与分应用绕行**：仪表盘默认探测 Google / GitHub / YouTube / Cloudflare，支持自定义 HTTPS 检测站点与单点重测（基于 `EventListener` 测量 HTTP RTT）；设置中支持按应用分流绕过 VPN。
- **自定义分流规则与结构化日志**：「更多 → 规则」支持新增/编辑/启用自定义规则并在启动时置顶注入（更新订阅不会被覆盖）；「日志」页自动解析时间与级别色条，支持搜索、暂停滚动与点击复制。
- **应用内检查与自动更新**：对接 GitHub Releases（含无限流跳转回退与本地缓存复用），发现新版本可一键下载并通过 `FileProvider` 安全安装。
- **移动端 DNS 优化**：启动时可选自动剔除公司内网 `10.x` / `172.16-31.x` / `192.168.x` 的 `direct-nameserver`，避免出门使用 4G/5G 时解析超时。

## 目录结构
- `scripts/fetch-cores.sh`：下载官方 `mihomo-android-arm64-v8`、`hev-socks5-tunnel` 与 GeoDB 资源（如需走代理，请通过 `HTTPS_PROXY` 环境变量传入）。
- `app/src/main/cpp/`：NDK 编译 `libhev-socks5-tunnel.so` 与 JNI 桥接 `libtunbridge.so`。
- `app/src/main/java/io/ripper/vergemobile/core/`：`ConfigSanitizer`、`SecureStorage`、`LogRedactor`、`ProfileRepository`、`SubscriptionInfo`。
- `app/src/main/java/io/ripper/vergemobile/vpn/`：`VergeVpnService`、`MihomoProcessManager`、`TunBridge`、`VergeTileService`。
- `app/src/main/java/io/ripper/vergemobile/api/`：`MihomoApiClient`。
- `app/src/main/java/io/ripper/vergemobile/ui/`：Jetpack Compose UI 页面、`NodeBadges` 与 `theme/` 主题系统。

## 构建与安装
环境要求：**JDK 21**、**Android SDK 35**、**Android NDK（可选，编译 TUN 桥接库）**。

```bash
# 1. 拉取内核与 GeoDB（如尚未拉取）
./scripts/fetch-cores.sh

# 2. 运行单元测试
./gradlew testDebugUnitTest --no-daemon

# 3. 编译 Debug APK
./gradlew assembleDebug --no-daemon

# 4. 配置签名并编译 Release APK（参考 keystore.properties.example）
cp keystore.properties.example keystore.properties
./gradlew assembleRelease --no-daemon

# 5. 通过 ADB 安装到手机
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 文档与合规
- [安全加固说明 (SECURITY.md)](SECURITY.md)
- [贡献指南 (CONTRIBUTING.md)](CONTRIBUTING.md)
- [更新日志 (CHANGELOG.md)](CHANGELOG.md)
- [第三方开源许可声明 (THIRD_PARTY_NOTICES.md)](THIRD_PARTY_NOTICES.md)
- [开源许可证 (GPL-3.0 LICENSE)](LICENSE)

## 免责声明
本项目仅用于网络技术学习与合规场景下的代理配置管理，不包含任何代理节点或订阅服务。请遵守当地法律法规使用。
