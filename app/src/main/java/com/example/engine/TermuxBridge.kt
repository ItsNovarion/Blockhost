package com.example.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.model.GameServerEntity

object TermuxBridge {
    private const val TERMUX_PACKAGE = "com.termux"
    private const val TERMUX_SERVICE = "com.termux.app.RunCommandService"
    private const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    private const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
    private const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
    private const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
    private const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
    private const val EXTRA_SESSION_ACTION = "com.termux.RUN_COMMAND_SESSION_ACTION"

    private const val TERMUX_HOME = "/data/data/com.termux/files/home"
    private const val TERMUX_BIN_SH = "/data/data/com.termux/files/usr/bin/sh"

    fun isTermuxInstalled(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    TERMUX_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Single-line one-time setup for Termux so BlockHost can launch servers/frpc
     * in the background via RUN_COMMAND without manual terminal work afterwards.
     */
    fun buildOneTimeSetupCommand(serverPort: Int): String =
        "mkdir -p ~/.termux ~/blockhost/server && " +
            "grep -qxF 'allow-external-apps=true' ~/.termux/termux.properties 2>/dev/null || " +
            "echo 'allow-external-apps=true' >> ~/.termux/termux.properties; " +
            "pkg update -y && pkg install openjdk-21 -y && termux-reload-settings"

    fun buildServerStartCommand(server: GameServerEntity): String {
        val xms = (server.ramMb / 2).coerceAtLeast(256)
        return "java -Xmx${server.ramMb}M -Xms${xms}M -jar server.jar nogui"
    }

    fun buildServerWorkDir(serverId: Long): String = "$TERMUX_HOME/blockhost/server_$serverId"

    fun launchServerInTermux(
        context: Context,
        server: GameServerEntity,
        background: Boolean = true,
    ): Result<String> {
        val workDir = buildServerWorkDir(server.id)
        val xms = (server.ramMb / 2).coerceAtLeast(256)
        val script = buildString {
            append("mkdir -p \"$workDir\" && cd \"$workDir\" && ")
            append("([ -f eula.txt ] || echo 'eula=true' > eula.txt) && ")
            append("(grep -q '^server-port=' server.properties 2>/dev/null && ")
            append("sed -i 's/^server-port=.*/server-port=${server.localPort}/' server.properties || ")
            append("echo 'server-port=${server.localPort}' >> server.properties) && ")
            append("java -Xmx${server.ramMb}M -Xms${xms}M -jar server.jar nogui")
        }
        return sendCommandToTermux(
            context = context,
            shellScript = script,
            workDir = TERMUX_HOME,
            background = background,
        )
    }

    fun launchFrpcInTermux(
        context: Context,
        configContent: String,
    ): Result<String> {
        val escaped = configContent.replace("'", "'\\''")
        val script = "mkdir -p \"$TERMUX_HOME/blockhost/frpc\" && " +
            "printf '%s' '$escaped' > \"$TERMUX_HOME/blockhost/frpc/frpc.toml\" && " +
            "frpc -c \"$TERMUX_HOME/blockhost/frpc/frpc.toml\""
        return sendCommandToTermux(
            context = context,
            shellScript = script,
            workDir = "$TERMUX_HOME/blockhost/frpc",
            background = true,
        )
    }

    fun sendCommandToTermux(
        context: Context,
        shellScript: String,
        workDir: String = TERMUX_HOME,
        background: Boolean = true,
    ): Result<String> = runCatching {
        if (!isTermuxInstalled(context)) {
            error("Termux ist nicht installiert (bitte einmalig über F-Droid installieren).")
        }
        val intent = Intent(ACTION_RUN_COMMAND).apply {
            setClassName(TERMUX_PACKAGE, TERMUX_SERVICE)
            putExtra(EXTRA_COMMAND_PATH, TERMUX_BIN_SH)
            putExtra(EXTRA_ARGUMENTS, arrayOf("-c", shellScript))
            putExtra(EXTRA_WORKDIR, workDir)
            putExtra(EXTRA_BACKGROUND, background)
            putExtra(EXTRA_SESSION_ACTION, "0")
        }
        context.startService(intent)
        if (background) {
            "Startbefehl im Hintergrund an Termux gesendet"
        } else {
            "Befehl in Termux geöffnet"
        }
    }.recoverCatching { err ->
        when (err) {
            is SecurityException -> error(
                "Berechtigung fehlt: Erlaube 'Termux-Befehle' in den App-Einstellungen & setze allow-external-apps=true in Termux."
            )
            else -> throw err
        }
    }
}
