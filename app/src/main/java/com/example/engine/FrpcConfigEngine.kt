package com.example.engine

import com.example.data.model.FrpcGlobalConfig
import com.example.data.model.FrpcTunnelEntity
import com.example.data.model.PortProbeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

object FrpcConfigEngine {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()

    fun generateGlobalToml(
        global: FrpcGlobalConfig,
        tunnels: List<FrpcTunnelEntity>,
    ): String {
        val addr = global.serverAddr.ifBlank { "dein-frp-server.example.de" }
        val activeTunnels = tunnels.filter { it.enabled }
        val sb = StringBuilder()
        sb.appendLine("# Generiert von BlockHost — FRPC Konfiguration (TOML v0.5x / v0.6x)")
        sb.appendLine("serverAddr = \"$addr\"")
        sb.appendLine("serverPort = ${global.serverPort}")
        sb.appendLine()
        if (global.authToken.isNotBlank()) {
            sb.appendLine("auth.method = \"token\"")
            sb.appendLine("auth.token = \"${escapeToml(global.authToken)}\"")
            sb.appendLine()
        }
        sb.appendLine("transport.protocol = \"${global.transportProtocol}\"")
        sb.appendLine("transport.tls.enable = ${global.tlsEnabled}")
        sb.appendLine()
        if (global.adminEnabled) {
            sb.appendLine("webServer.addr = \"${global.adminAddr}\"")
            sb.appendLine("webServer.port = ${global.adminPort}")
            sb.appendLine()
        }
        if (activeTunnels.isEmpty()) {
            sb.appendLine("# Keine aktiven Tunnel konfiguriert")
        } else {
            for (t in activeTunnels) {
                sb.appendLine("[[proxies]]")
                sb.appendLine("name = \"${sanitizeProxyName(t.proxyName)}\"")
                sb.appendLine("type = \"${t.protocol.lowercase()}\"")
                sb.appendLine("localIP = \"${t.localIp.ifBlank { "127.0.0.1" }}\"")
                sb.appendLine("localPort = ${t.localPort}")
                sb.appendLine("remotePort = ${t.remotePort}")
                sb.appendLine()
            }
        }
        return sb.toString().trimEnd() + "\n"
    }

    fun generateTomlForTunnel(tunnel: FrpcTunnelEntity): String {
        val addr = tunnel.serverAddr.ifBlank { "dein-frp-server.example.de" }
        return buildString {
            appendLine("# BlockHost Tunnel-Konfiguration: ${tunnel.proxyName}")
            appendLine("serverAddr = \"$addr\"")
            appendLine("serverPort = ${tunnel.serverPort}")
            appendLine()
            if (tunnel.authToken.isNotBlank()) {
                appendLine("auth.method = \"token\"")
                appendLine("auth.token = \"${escapeToml(tunnel.authToken)}\"")
                appendLine()
            }
            appendLine("transport.protocol = \"${tunnel.transportProtocol}\"")
            appendLine("transport.tls.enable = ${tunnel.tlsEnabled}")
            appendLine()
            appendLine("[[proxies]]")
            appendLine("name = \"${sanitizeProxyName(tunnel.proxyName)}\"")
            appendLine("type = \"${tunnel.protocol.lowercase()}\"")
            appendLine("localIP = \"${tunnel.localIp.ifBlank { "127.0.0.1" }}\"")
            appendLine("localPort = ${tunnel.localPort}")
            appendLine("remotePort = ${tunnel.remotePort}")
        }
    }

    fun buildTermuxCommand(configPath: String): String =
        "frpc -c \"$configPath\""

    fun sanitizeProxyName(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9_-]"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "game_tunnel" }

    private fun escapeToml(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    fun validateConfig(serverAddr: String, serverPort: Int, localPort: Int, remotePort: Int): String? {
        if (serverAddr.isBlank()) return "FRP-Server-Adresse fehlt (z. B. frp.meinedomain.de)."
        if (serverAddr.contains(" ") || serverAddr.contains("://")) {
            return "Nur Hostname oder IP ohne http:// eingeben."
        }
        if (serverPort !in 1..65535) return "FRP-Server-Port muss zwischen 1 und 65535 liegen."
        if (localPort !in 1..65535) return "Lokaler Port muss zwischen 1 und 65535 liegen."
        if (remotePort !in 1..65535) return "Öffentlicher Port muss zwischen 1 und 65535 liegen."
        return null
    }

    suspend fun probeTcpEndpoint(
        host: String,
        port: Int,
        timeoutMs: Int = 2500,
    ): PortProbeResult = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank() || port !in 1..65535) {
            return@withContext PortProbeResult(
                host = cleanHost,
                port = port,
                reachable = false,
                latencyMs = -1,
                message = "Ungültiger Host oder Port",
            )
        }
        val startNs = System.nanoTime()
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(cleanHost, port), timeoutMs)
            }
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            PortProbeResult(
                host = cleanHost,
                port = port,
                reachable = true,
                latencyMs = elapsedMs,
                message = "TCP erreichbar (${elapsedMs} ms)",
            )
        } catch (e: Exception) {
            val reason = when {
                e.message?.contains("refused", ignoreCase = true) == true -> "Verbindung abgelehnt (Port geschlossen)"
                e.message?.contains("timed out", ignoreCase = true) == true -> "Zeitüberschreitung (${timeoutMs} ms)"
                e is java.net.UnknownHostException -> "Host nicht auflösbar (DNS)"
                else -> e.message?.take(60) ?: "Nicht erreichbar"
            }
            PortProbeResult(
                host = cleanHost,
                port = port,
                reachable = false,
                latencyMs = -1,
                message = reason,
            )
        }
    }

    suspend fun fetchLocalFrpcAdminStatus(
        adminAddr: String,
        adminPort: Int,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "http://${adminAddr.trim().ifBlank { "127.0.0.1" }}:$adminPort/api/status"
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string().orEmpty().take(4096)
            }
        }
    }
}
