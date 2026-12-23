# Security Hardening Checklist (VergeMobile)

本项目针对常见代理客户端的典型安全风险做了以下剔除与加固：

1. **控制接口回环隔离 & 动态强口令**
   - `ConfigSanitizer` 强制重写 `external-controller: 127.0.0.1:19097`，不允许绑定 `0.0.0.0` 或局域网地址。
   - 每次启动 `VergeVpnService` 时通过 `SecureRandom` 生成 192-bit 随机 `secret`，所有 REST/WebSocket 请求必须携带 `Authorization: Bearer <secret>`。
   - 强制关闭 `allow-lan: false`，并剥离 `external-ui`、`external-ui-url`、`external-controller-unix`、`external-controller-cors`、`external-controller-tls`。

2. **YAML 解析与路径穿越防护**
   - 使用 SnakeYAML `SafeConstructor` 解析外部配置，阻止任意 Java 对象反序列化（`!!` tag 注入）。
   - 检查并拦截 `proxy-providers.*.path` 和 `rule-providers.*.path` 中的 `..` 或绝对路径（抛出 `SecurityException`）。
   - 强制远程订阅与 Provider URL 必须使用 `https://`，拒绝明文 `http://`。

3. **Android 清单与网络安全配置**
   - `android:allowBackup="false"`：禁止通过 ADB 备份或云备份导出私密配置文件与凭据。
   - `android:usesCleartextTraffic="false"` 配合 `network_security_config.xml`，仅允许对 `127.0.0.1` / `localhost` 的本地内核控制通信使用明文 HTTP。
   - `VergeVpnService` 设置 `android:exported="false"` 与 `android:permission="android.permission.BIND_VPN_SERVICE"`。
   - 仅申请必需的最小权限（`INTERNET`、`CAMERA` 仅用于扫描二维码、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`POST_NOTIFICATIONS`、`REQUEST_INSTALL_PACKAGES` 仅用于从 GitHub Releases 下载并安装应用内更新），通过 `<queries>` 仅声明 `ACTION_MAIN` + `CATEGORY_LAUNCHER` 用于分应用绕行，不包含 `QUERY_ALL_PACKAGES`、定位、通讯录、外部存储或遥测 SDK。
   - 应用内更新强制校验 `https://` 下载地址并通过 `FileProvider` 仅暴露 `cache/updates/` 目录，拒绝任意外部路径访问。

4. **凭据加密与日志脱敏**
   - 订阅链接索引、置顶分组、自定义分流规则与分应用绕行配置使用 `AndroidKeyStore`（`AES/GCM/NoPadding`）加密存储。
   - `LogRedactor` 对内核输出中的 `password`、`secret`、`token`、`Bearer`、`OwO=`、`sid=` 及 URL Basic Auth 凭据做自动脱敏。

5. **VPN 路由防回环**
   - `VpnService.Builder.addDisallowedApplication(packageName)` 将本应用（含 Mihomo 内核进程）排除在 TUN 之外，防止出站流量回环死锁。
