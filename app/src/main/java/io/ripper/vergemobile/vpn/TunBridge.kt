package io.ripper.vergemobile.vpn

import java.io.File

object TunBridge {
    init {
        System.loadLibrary("tunbridge")
    }

    private var tunnelThread: Thread? = null

    private external fun nativeStartTunnel(configPath: String, tunFd: Int): Int
    private external fun nativeStopTunnel()

    fun start(workDir: File, tunFd: Int, socksPort: Int, mtu: Int = 1500) {
        stop()
        val confFile = File(workDir, "tun2socks.yaml")
        confFile.writeText(
            """
            tunnel:
              mtu: $mtu
              ipv4: 198.18.0.1
            socks5:
              port: $socksPort
              address: 127.0.0.1
              udp: 'udp'
            mapdns:
              address: 198.18.0.2
              port: 53
              network: 100.64.0.0
              netmask: 255.192.0.0
              cache-size: 10000
            misc:
              task-stack-size: 81920
              log-level: warn
            """.trimIndent(),
            Charsets.UTF_8
        )

        tunnelThread = Thread {
            nativeStartTunnel(confFile.absolutePath, tunFd)
        }.apply {
            name = "hev-socks5-tunnel"
            isDaemon = true
            start()
        }
    }

    fun stop() {
        try {
            nativeStopTunnel()
        } catch (_: Exception) {
        }
        try {
            tunnelThread?.join(1500)
        } catch (_: Exception) {
        }
        tunnelThread = null
    }
}
