package com.example.engine

import android.content.Context
import android.net.Uri
import com.example.data.model.FrpcTunnelEntity
import com.example.data.model.GameServerEntity
import com.example.data.model.GameType
import com.example.data.model.LocalFileInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ServerWorkspaceManager(private val context: Context) {

    private val serversRoot: File
        get() = File(context.filesDir, "servers").apply { if (!exists()) mkdirs() }

    private val frpcRoot: File
        get() = File(context.filesDir, "frpc").apply { if (!exists()) mkdirs() }

    fun getServerDir(serverId: Long): File =
        File(serversRoot, "server_$serverId").apply { if (!exists()) mkdirs() }

    fun getGlobalFrpcFile(): File = File(frpcRoot, "frpc.toml")

    suspend fun initializeServerWorkspace(
        server: GameServerEntity,
        tunnel: FrpcTunnelEntity? = null,
    ): String = withContext(Dispatchers.IO) {
        val dir = getServerDir(server.id)
        when (server.type) {
            GameType.MINECRAFT_JAVA -> {
                writeIfMissing(File(dir, "eula.txt"), "eula=true\n")
                writeFile(File(dir, "server.properties"), buildMinecraftProperties(server))
                writeIfMissing(
                    File(dir, "start.sh"),
                    "#!/bin/sh\njava -Xmx${server.ramMb}M -Xms${(server.ramMb / 2).coerceAtLeast(256)}M -jar server.jar nogui\n",
                )
            }
            GameType.MINECRAFT_BEDROCK -> {
                writeFile(File(dir, "server.properties"), buildBedrockProperties(server))
                writeIfMissing(
                    File(dir, "start.sh"),
                    "#!/bin/sh\njava -Xmx${server.ramMb}M -jar nukkit.jar\n",
                )
            }
            GameType.TERRARIA -> {
                writeFile(File(dir, "serverconfig.txt"), buildTerrariaConfig(server))
            }
            GameType.VALHEIM -> {
                writeFile(File(dir, "server_args.cfg"), buildValheimConfig(server))
            }
            GameType.CUSTOM -> {
                writeFile(File(dir, "server.cfg"), buildCustomConfig(server))
            }
        }
        if (tunnel != null) {
            writeFile(
                File(dir, "frpc.toml"),
                FrpcConfigEngine.generateTomlForTunnel(tunnel),
            )
        }
        dir.absolutePath
    }

    suspend fun syncServerConfig(server: GameServerEntity) = withContext(Dispatchers.IO) {
        val dir = getServerDir(server.id)
        when (server.type) {
            GameType.MINECRAFT_JAVA -> writeFile(File(dir, "server.properties"), buildMinecraftProperties(server))
            GameType.MINECRAFT_BEDROCK -> writeFile(File(dir, "server.properties"), buildBedrockProperties(server))
            GameType.TERRARIA -> writeFile(File(dir, "serverconfig.txt"), buildTerrariaConfig(server))
            GameType.VALHEIM -> writeFile(File(dir, "server_args.cfg"), buildValheimConfig(server))
            GameType.CUSTOM -> writeFile(File(dir, "server.cfg"), buildCustomConfig(server))
        }
    }

    suspend fun saveGlobalFrpcConfig(content: String): File = withContext(Dispatchers.IO) {
        val file = getGlobalFrpcFile()
        file.writeText(content)
        file
    }

    suspend fun listFiles(serverId: Long): List<LocalFileInfo> = withContext(Dispatchers.IO) {
        val dir = getServerDir(serverId)
        dir.listFiles()
            ?.filter { it.isFile }
            ?.sortedBy { it.name.lowercase() }
            ?.map {
                LocalFileInfo(
                    name = it.name,
                    sizeBytes = it.length(),
                    lastModified = it.lastModified(),
                    absolutePath = it.absolutePath,
                )
            }
            .orEmpty()
    }

    suspend fun readFile(serverId: Long, fileName: String): String = withContext(Dispatchers.IO) {
        val target = resolveSafeFile(serverId, fileName) ?: return@withContext ""
        if (!target.exists()) return@withContext ""
        target.readText().take(65_536)
    }

    suspend fun saveFile(serverId: Long, fileName: String, content: String): Boolean = withContext(Dispatchers.IO) {
        val target = resolveSafeFile(serverId, fileName) ?: return@withContext false
        target.writeText(content)
        true
    }

    suspend fun importDocument(serverId: Long, uri: Uri, displayName: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = sanitizeFileName(displayName)
                val target = resolveSafeFile(serverId, safeName)
                    ?: error("Ungültiger Dateiname")
                val maxBytes = 10L * 1024L * 1024L
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var copied = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            copied += read
                            if (copied > maxBytes) error("Datei zu groß (max. 10 MB)")
                            output.write(buffer, 0, read)
                        }
                    }
                } ?: error("Datei konnte nicht geöffnet werden")
                safeName
            }
        }

    suspend fun deleteServerWorkspace(serverId: Long) = withContext(Dispatchers.IO) {
        val dir = File(serversRoot, "server_$serverId")
        if (dir.exists()) dir.deleteRecursively()
    }

    private fun resolveSafeFile(serverId: Long, rawName: String): File? {
        val dir = getServerDir(serverId).canonicalFile
        val clean = sanitizeFileName(rawName)
        if (clean.isBlank()) return null
        val target = File(dir, clean).canonicalFile
        return if (target.parentFile == dir) target else null
    }

    private fun sanitizeFileName(name: String): String =
        name.substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(80)
            .ifBlank { "imported_file.txt" }

    private fun writeIfMissing(file: File, content: String) {
        if (!file.exists()) file.writeText(content)
    }

    private fun writeFile(file: File, content: String) {
        file.writeText(content)
    }

    private fun buildMinecraftProperties(s: GameServerEntity): String = """
        # BlockHost Minecraft Java Server Properties
        motd=${s.motd}
        server-port=${s.localPort}
        max-players=${s.maxPlayers}
        gamemode=${s.gamemode}
        difficulty=${s.difficulty}
        pvp=${s.pvpEnabled}
        online-mode=${s.onlineMode}
        view-distance=8
        simulation-distance=6
        spawn-protection=16
        enable-status=true
        allow-flight=false
        white-list=false
        enable-command-block=false
    """.trimIndent() + "\n"

    private fun buildBedrockProperties(s: GameServerEntity): String = """
        # BlockHost Minecraft Bedrock Server Properties
        server-name=${s.motd}
        server-port=${s.localPort}
        server-portv6=${s.localPort + 1}
        max-players=${s.maxPlayers}
        gamemode=${s.gamemode}
        difficulty=${s.difficulty}
        online-mode=${s.onlineMode}
        view-distance=12
        tick-distance=4
        allow-cheats=false
    """.trimIndent() + "\n"

    private fun buildTerrariaConfig(s: GameServerEntity): String = """
        # BlockHost Terraria Server Configuration
        worldname=${s.name.replace(" ", "_")}
        port=${s.localPort}
        maxplayers=${s.maxPlayers}
        motd=${s.motd}
        difficulty=1
        autocreate=2
        secure=1
        priority=1
    """.trimIndent() + "\n"

    private fun buildValheimConfig(s: GameServerEntity): String = """
        # BlockHost Valheim Server Arguments
        SERVER_NAME=${s.name}
        PORT=${s.localPort}
        WORLD=${s.name.replace(" ", "_")}
        MAX_PLAYERS=${s.maxPlayers}
        PUBLIC=1
        MEMORY_MB=${s.ramMb}
    """.trimIndent() + "\n"

    private fun buildCustomConfig(s: GameServerEntity): String = """
        # BlockHost Custom Game Server Config
        name=${s.name}
        port=${s.localPort}
        protocol=${s.protocol}
        max_players=${s.maxPlayers}
        motd=${s.motd}
        memory_mb=${s.ramMb}
        command=${s.startupCommand}
    """.trimIndent() + "\n"
}
