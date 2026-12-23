# Contributing to VergeMobile

感谢你关注并考虑为 VergeMobile 贡献代码！

## 开发环境要求
- **JDK**：JDK 21（注意：Gradle 8.10.2 不兼容 JDK 25，请确保 `JAVA_HOME` 指向 JDK 21）
- **Android SDK**：API 35 (`compileSdk = 35`, `minSdk = 26`)
- **Android NDK**：推荐 r27 / r28（用于编译 `libhev-socks5-tunnel.so` 与 `libtunbridge.so`）
- **工具**：`bash`、`curl`、`tar`、`gzip`

## 本地构建步骤

1. **拉取内核与 GeoDB 资源**
   ```bash
   ./scripts/fetch-cores.sh
   ```
   若所在网络访问 GitHub 需要代理，请通过环境变量传入（不要修改 `gradle.properties`）：
   ```bash
   HTTPS_PROXY=http://127.0.0.1:7890 ./scripts/fetch-cores.sh
   ```

2. **运行单元测试**
   ```bash
   ./gradlew testDebugUnitTest --no-daemon
   ```

3. **构建 APK**
   ```bash
   ./gradlew assembleDebug --no-daemon
   ```
   Release 签名配置可参考 `keystore.properties.example` 复制为 `keystore.properties`（已被 `.gitignore` 忽略，切勿提交）。

## 代码规范与安全红线
- 遵循 `kotlin.code.style=official`（已在 `gradle.properties` 中启用）。
- **严禁提交真实凭据**：包括订阅链接、Gist URL、Token、密码、Keystore 文件或个人配置文件。
- **保持最小权限**：不要引入 `QUERY_ALL_PACKAGES`、定位、通讯录或遥测/统计 SDK。
- **控制平面安全**：保持 `external-controller` 仅绑定 `127.0.0.1`，并使用动态随机 `secret`。

## 提交 PR 与安全漏洞上报
- 提 PR 前请确保 `./gradlew testDebugUnitTest assembleDebug` 通过且无新增 Kotlin 编译警告。
- 如发现安全漏洞，请勿在公开 Issue 中披露细节，请参阅 [SECURITY.md](SECURITY.md)。
