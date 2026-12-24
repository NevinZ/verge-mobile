package io.ripper.vergemobile.vpn

import android.util.Log
import java.io.File

object TunBridge {
    private const val TAG = "TunBridge"

    init {
        System.loadLibrary("tunbridge")
    }

    private var tunnelThread: Thread? = null

    private external fun nativeStartTunnel(configPath: String, tunFd: Int): Int
    private external fun nativeStopTunnel()

    @Synchronized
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
            Log.i(TAG, "Starting hev-socks5-tunnel (fd=$tunFd, socks=$socksPort, mtu=$mtu)")
            val rc = nativeStartTunnel(confFile.absolutePath, tunFd)
            if (rc == 0) {
                Log.i(TAG, "hev-socks5-tunnel exited cleanly (rc=0)")
            } else {
                Log.e(TAG, "hev-socks5-tunnel exited with error (rc=$rc)")
            }
        }.apply {
            name = "hev-socks5-tunnel"
            isDaemon = true
            start()
        }
    }

    @Synchronized
    fun stop() {
        val t = tunnelThread ?: return
        if (t.isAlive) {
            try {
                nativeStopTunnel()
            } catch (_: Exception) {
            }
            try {
                t.join(2000)
            } catch (_: Exception) {
            }
        }
        tunnelThread = null
    }
}
