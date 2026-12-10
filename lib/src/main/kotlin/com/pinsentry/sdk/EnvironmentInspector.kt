package com.pinsentry.sdk

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Debug
import android.provider.Settings
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.security.MessageDigest
import java.util.Locale

class EnvironmentInspector(
    private val context: Context,
    private val store: PinStore?,
    simulated: Set<String>?
) {
    private val simulated: Set<String> = simulated ?: emptySet()

    fun collect(): List<RiskSignal> {
        val signals = ArrayList<RiskSignal>(11)
        val emu = detectEmulator()
        signals.add(
            RiskSignal(
                "emulator",
                "Emulator environment",
                30,
                flag("emulator", emu),
                if (emu) "Build fingerprints match a virtual device" else "Physical device fingerprints"
            )
        )
        val root = detectRoot()
        signals.add(
            RiskSignal(
                "root",
                "Root access",
                25,
                flag("root", root),
                if (root) "Privileged su binary or test keys found" else "No su binary or test keys"
            )
        )
        val dbg = detectDebugger()
        signals.add(
            RiskSignal(
                "debugger",
                "Debugger attached",
                20,
                flag("debugger", dbg),
                if (dbg) "A debugger is tracing this process" else "No trace or debug flag"
            )
        )
        val hook = detectHook()
        signals.add(
            RiskSignal(
                "hook",
                "Instrumentation framework",
                35,
                flag("hook", hook),
                if (hook) "Injection libraries mapped into the process" else "No injection libraries mapped"
            )
        )
        val signatureOk = signatureMatches()
        signals.add(
            RiskSignal(
                "signature",
                "APK signature baseline",
                50,
                flag("signature", !signatureOk),
                if (signatureOk) "Signing certificate matches the pinned baseline"
                else "Signing certificate differs from the baseline"
            )
        )
        signals.add(
            RiskSignal(
                "installer",
                "Installer source",
                10,
                flag("installer", !trustedInstaller()),
                installerLabel()
            )
        )
        val devOpts = devOptionsEnabled()
        signals.add(
            RiskSignal(
                "devoptions",
                "Developer options",
                8,
                flag("devoptions", devOpts),
                if (devOpts) "Developer options are enabled" else "Developer options are off"
            )
        )
        val adb = adbEnabled()
        signals.add(
            RiskSignal(
                "adb",
                "ADB debugging",
                6,
                flag("adb", adb),
                if (adb) "Wireless or USB debugging is active" else "Debugging bridge is disabled"
            )
        )
        val proxy = proxyConfigured()
        signals.add(
            RiskSignal(
                "proxy",
                "HTTP proxy configured",
                25,
                flag("proxy", proxy),
                if (proxy) "A global HTTP proxy is set" else "No global HTTP proxy"
            )
        )
        val vpn = vpnActive()
        signals.add(
            RiskSignal(
                "vpn",
                "VPN transport active",
                20,
                flag("vpn", vpn),
                if (vpn) "Traffic is routed through a VPN interface" else "No VPN interface"
            )
        )
        val locked = deviceLocked()
        signals.add(
            RiskSignal(
                "lock",
                "Device lock screen",
                10,
                flag("lock", !locked),
                if (locked) "Secure lock screen configured" else "No secure lock screen"
            )
        )
        return signals
    }

    private fun flag(key: String, real: Boolean): Boolean = real || simulated.contains(key)

    private fun detectEmulator(): Boolean {
        val fp = value(Build.FINGERPRINT)
        val model = value(Build.MODEL)
        val hardware = value(Build.HARDWARE)
        val product = value(Build.PRODUCT)
        if (fp.startsWith("generic") || fp.contains("vbox") || fp.contains("emulator")) return true
        if (model.contains("google_sdk") || model.contains("Emulator") || model.contains("Android SDK built for")) return true
        if (hardware.contains("goldfish") || hardware.contains("ranchu")) return true
        if (product.contains("sdk") || product.contains("vbox86p") || product.contains("emulator")) return true
        return File("/dev/qemu_pipe").exists() || File("/dev/socket/qemud").exists()
    }

    private fun detectRoot(): Boolean {
        val paths = arrayOf(
            "/sbin/su", "/system/bin/su", "/system/xbin/su", "/su/bin/su",
            "/vendor/bin/su", "/system/app/Superuser.apk", "/system/xbin/daemonsu"
        )
        for (p in paths) {
            if (File(p).exists()) return true
        }
        return value(Build.TAGS).contains("test-keys")
    }

    private fun detectDebugger(): Boolean {
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) return true
        try {
            BufferedReader(FileReader("/proc/self/status")).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val row = line ?: continue
                    if (row.startsWith("TracerPid:")) {
                        val pid = row.substring(10).trim()
                        return pid.isNotEmpty() && pid != "0"
                    }
                }
            }
        } catch (_: Exception) {
        }
        return false
    }

    private fun detectHook(): Boolean {
        try {
            BufferedReader(FileReader("/proc/self/maps")).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val lower = (line ?: continue).lowercase(Locale.US)
                    if (lower.contains("frida") || lower.contains("xposed") ||
                        lower.contains("substrate") || lower.contains("magisk")
                    ) {
                        return true
                    }
                }
            }
        } catch (_: Exception) {
        }
        return false
    }

    private fun signatureMatches(): Boolean {
        val expected = store?.expectedSignatures() ?: emptySet()
        if (expected.isEmpty()) return true
        val actual = signatureHash() ?: return false
        return expected.contains(actual.lowercase(Locale.US))
    }

    @Suppress("DEPRECATION")
    fun signatureHash(): String? {
        return try {
            val info: PackageInfo
            if (Build.VERSION.SDK_INT >= 28) {
                info = context.packageManager.getPackageInfo(
                    context.packageName, PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signingInfo = info.signingInfo ?: return null
                val certs = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                if (certs.isNullOrEmpty()) return null
                sha256Hex(certs[0].toByteArray())
            } else {
                info = context.packageManager.getPackageInfo(
                    context.packageName, PackageManager.GET_SIGNATURES
                )
                val certs = info.signatures
                if (certs.isNullOrEmpty()) return null
                sha256Hex(certs[0].toByteArray())
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun installerLabel(): String {
        val installer = installerPackage() ?: return "Installed without an installer of record (sideload)"
        return if (store != null && store.isTrustedInstaller(installer)) {
            "Installed by $installer"
        } else {
            "Installed by untrusted source $installer"
        }
    }

    private fun trustedInstaller(): Boolean {
        val installer = installerPackage() ?: return false
        return store != null && store.isTrustedInstaller(installer)
    }

    @Suppress("DEPRECATION")
    private fun installerPackage(): String? {
        return try {
            if (Build.VERSION.SDK_INT >= 30) {
                context.packageManager
                    .getInstallSourceInfo(context.packageName)
                    .installingPackageName
            } else {
                context.packageManager.getInstallerPackageName(context.packageName)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun devOptionsEnabled(): Boolean = try {
        Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            0
        ) == 1
    } catch (_: Exception) {
        false
    }

    private fun adbEnabled(): Boolean = try {
        Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.ADB_ENABLED,
            0
        ) == 1
    } catch (_: Exception) {
        false
    }

    private fun proxyConfigured(): Boolean {
        val host = System.getProperty("http.proxyHost")
        if (!host.isNullOrEmpty()) return true
        return try {
            !System.getProperty("https.proxyHost").isNullOrEmpty()
        } catch (_: Exception) {
            false
        }
    }

    private fun vpnActive(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network)
            caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        } catch (_: Exception) {
            false
        }
    }

    private fun deviceLocked(): Boolean {
        return try {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km != null && km.isDeviceSecure
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val B64_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

        private fun value(input: String?): String = input ?: ""

        @JvmStatic
        fun sha256Hex(data: ByteArray): String? {
            return try {
                val out = MessageDigest.getInstance("SHA-256").digest(data)
                val sb = StringBuilder(out.size * 2)
                for (b in out) {
                    sb.append(String.format(Locale.US, "%02x", b))
                }
                sb.toString()
            } catch (_: Exception) {
                null
            }
        }

        @JvmStatic
        fun sha256Base64(data: ByteArray): String? {
            return try {
                val out = MessageDigest.getInstance("SHA-256").digest(data)
                encodeBase64(out)
            } catch (_: Exception) {
                null
            }
        }

        private fun encodeBase64(bytes: ByteArray): String {
            val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
            var i = 0
            while (i < bytes.size) {
                val b0 = bytes[i].toInt() and 0xFF
                val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
                val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
                sb.append(B64_ALPHABET[(b0 ushr 2) and 0x3F])
                sb.append(B64_ALPHABET[((b0 shl 4) or (b1 ushr 4)) and 0x3F])
                sb.append(if (i + 1 < bytes.size) B64_ALPHABET[((b1 shl 2) or (b2 ushr 6)) and 0x3F] else '=')
                sb.append(if (i + 2 < bytes.size) B64_ALPHABET[b2 and 0x3F] else '=')
                i += 3
            }
            return sb.toString()
        }
    }
}
