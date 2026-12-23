package io.ripper.vergemobile.vpn

import android.content.Context
import io.ripper.vergemobile.api.MihomoApiClient
import io.ripper.vergemobile.core.LogRedactor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

class MihomoProcessManager(private val context: Context) {
    private var process: Process? = null
    private var readerThread: Thread? = null

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    val workDir: File
        get() = File(context.filesDir, "mihomo").apply { mkdirs() }

    val runtimeConfigFile: File
        get() = File(workDir, "runtime.yaml")

    fun ensureGeoAssets() {
        val assetFiles = listOf("Country.mmdb", "geoip.dat", "geosite.dat")
        for (name in assetFiles) {
            val target = File(workDir, name)
            if (!target.exists()) {
                try {
                    context.assets.open("mihomo/$name").use { input ->
                        target.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    suspend fun start(runtimeYaml: String, apiPort: Int, secret: String): MihomoApiClient {
        stop()
        ensureGeoAssets()
        runtimeConfigFile.writeText(runtimeYaml, Charsets.UTF_8)

        val binary = File(context.applicationInfo.nativeLibraryDir, "libmihomo.so")
        if (!binary.exists()) {
            throw IllegalStateException("Mihomo core binary missing at ${binary.absolutePath}")
        }
        binary.setExecutable(true)

        val pb = ProcessBuilder(
            binary.absolutePath,
            "-d", workDir.absolutePath,
            "-f", runtimeConfigFile.absolutePath
        )
        pb.redirectErrorStream(true)
        val proc = pb.start()
        process = proc

        readerThread = Thread {
            try {
                proc.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { raw ->
                        appendLog(LogRedactor.redact(raw))
                    }
                }
            } catch (_: Exception) {
            }
        }.apply {
            name = "mihomo-log-reader"
            isDaemon = true
            start()
        }

        val apiClient = MihomoApiClient(port = apiPort, secret = secret)
        repeat(40) {
            if (!proc.isAlive) {
                val exit = proc.exitValue()
                throw IllegalStateException("Mihomo exited prematurely (code $exit). Check logs.")
            }
            try {
                apiClient.getVersion()
                return apiClient
            } catch (_: Exception) {
                delay(250)
            }
        }
        stop()
        throw IllegalStateException("Timed out waiting for Mihomo control API on 127.0.0.1:$apiPort")
    }

    fun stop() {
        process?.let { proc ->
            proc.destroy()
            try {
                if (!proc.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) {
                    proc.destroyForcibly()
                }
            } catch (_: Exception) {
                proc.destroyForcibly()
            }
        }
        process = null
        readerThread?.interrupt()
        readerThread = null
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    private fun appendLog(line: String) {
        _logs.update { current ->
            if (current.size >= MAX_LOG_LINES) {
                current.drop(current.size - MAX_LOG_LINES + 1) + line
            } else {
                current + line
            }
        }
    }

    companion object {
        private const val MAX_LOG_LINES = 300
    }
}
