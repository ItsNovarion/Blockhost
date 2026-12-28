package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.example.data.model.DeviceTelemetry
import com.example.data.model.NetworkInterfaceInfo
import com.example.data.model.RuntimeCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface

class DeviceTelemetryReader(private val context: Context) {

    suspend fun readTelemetry(): DeviceTelemetry = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)

        val statFs = try {
            StatFs(context.filesDir.absolutePath)
        } catch (_: Exception) {
            StatFs(Environment.getDataDirectory().absolutePath)
        }
        val totalStorageBytes = statFs.blockCountLong * statFs.blockSizeLong
        val freeStorageBytes = statFs.availableBlocksLong * statFs.blockSizeLong
        val gbDiv = 1024f * 1024f * 1024f

        val interfaces = readNetworkInterfaces()
        val preferredLan = interfaces.firstOrNull { !it.isLoopback }?.address ?: "Nicht verbunden"

        val batteryIntent = try {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        }
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = rawTemp / 10f
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        DeviceTelemetry(
            totalRamMb = totalRamMb,
            usedRamMb = usedRamMb,
            availableRamMb = availRamMb,
            totalStorageGb = totalStorageBytes / gbDiv,
            freeStorageGb = freeStorageBytes / gbDiv,
            lanIp = preferredLan,
            networkInterfaces = interfaces,
            batteryPercent = batteryPercent,
            batteryTempC = tempC,
            isCharging = isCharging,
            cpuAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unbekannt",
            cpuCores = Runtime.getRuntime().availableProcessors(),
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            appFilesPath = context.filesDir.absolutePath,
        )
    }

    suspend fun checkRuntimes(customFrpcPath: String): RuntimeCheckResult = withContext(Dispatchers.IO) {
        val nativeDir = context.applicationInfo.nativeLibraryDir.orEmpty()
        val candidates = buildList {
            if (customFrpcPath.isNotBlank()) add(customFrpcPath.trim())
            if (nativeDir.isNotBlank()) {
                add("$nativeDir/libfrpc.so")
                add("$nativeDir/frpc")
            }
            add(File(context.filesDir, "bin/frpc").absolutePath)
        }

        val foundBinary = candidates.firstOrNull { path ->
            val f = File(path)
            f.exists() && f.isFile && f.canExecute()
        }

        val versionText = if (foundBinary != null) {
            try {
                val proc = ProcessBuilder(foundBinary, "--version")
                    .redirectErrorStream(true)
                    .start()
                val out = proc.inputStream.bufferedReader().readText().trim()
                proc.waitFor()
                out.ifBlank { "Gefunden ($foundBinary)" }.take(64)
            } catch (e: Exception) {
                "Gefunden, Start fehlgeschlagen: ${e.message?.take(40)}"
            }
        } else {
            "Nicht gebündelt (Config- & TCP-Modus)"
        }

        val javaAvailable = listOf(
            "/data/data/com.termux/files/usr/bin/java",
            "/system/bin/java",
        ).any { File(it).canExecute() }

        RuntimeCheckResult(
            frpcBinaryPath = foundBinary,
            frpcBinaryFound = foundBinary != null,
            frpcVersionText = versionText,
            javaAvailable = javaAvailable,
            nativeLibDir = nativeDir,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unbekannt",
        )
    }

    private fun readNetworkInterfaces(): List<NetworkInterfaceInfo> {
        val result = mutableListOf<NetworkInterfaceInfo>()
        try {
            val all = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (iface in all) {
                if (!iface.isUp) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address) {
                        val ip = addr.hostAddress ?: continue
                        result.add(
                            NetworkInterfaceInfo(
                                name = iface.displayName,
                                address = ip,
                                isLoopback = addr.isLoopbackAddress,
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Network interfaces unavailable in restricted environments
        }
        return result.sortedWith(
            compareBy<NetworkInterfaceInfo> { it.isLoopback }
                .thenBy { !it.name.startsWith("wlan") }
                .thenBy { it.name }
        )
    }
}
