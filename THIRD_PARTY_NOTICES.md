# Third-Party Notices

VergeMobile builds upon the following open-source projects and libraries. All rights remain with their respective authors and contributors.

| Component | License | Source | Purpose |
| --- | --- | --- | --- |
| [Mihomo (Clash.Meta)](https://github.com/MetaCubeX/mihomo) v1.19.35 | GPL-3.0 | GitHub Releases (`scripts/fetch-cores.sh`) | Core proxy & routing engine |
| [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel) 2.21.0 | MIT | GitHub Releases (`scripts/fetch-cores.sh`) | Userspace TUN-to-SOCKS5 forwarder |
| [meta-rules-dat](https://github.com/MetaCubeX/meta-rules-dat) | GPL-3.0 / CC-BY-SA | GitHub Releases (`scripts/fetch-cores.sh`) | `geoip.dat`, `geosite.dat`, `Country.mmdb` databases |
| [OkHttp](https://github.com/square/okhttp) 4.12.0 | Apache-2.0 | Maven Central | HTTP/WebSocket control & profile client |
| [SnakeYAML](https://bitbucket.org/snakeyaml/snakeyaml) 2.3 | Apache-2.0 | Maven Central | Safe YAML parsing (`SafeConstructor`) |
| [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded) 4.3.0 | Apache-2.0 | Maven Central | QR code scanning for profile import |
| [AndroidX & Jetpack Compose](https://developer.android.com/jetpack/compose) | Apache-2.0 | Google Maven | UI framework & Material 3 components |
| [Kotlin & Coroutines](https://github.com/Kotlin/kotlinx.coroutines) | Apache-2.0 | Maven Central | Language runtime & structured concurrency |
| [JUnit 4](https://junit.org/junit4/) | EPL-1.0 | Maven Central | Unit testing (test-only) |
| [org.json](https://github.com/stleary/JSON-java) | Public Domain / JSON License | Maven Central | Unit testing (test-only) |

> **Note:** Native binaries (`libmihomo.so`, `libhev-socks5-tunnel.so`, `libtunbridge.so`) and GeoDB assets are **not** committed to this repository. Contributors fetch and compile them locally via `./scripts/fetch-cores.sh`.
