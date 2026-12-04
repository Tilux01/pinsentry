package com.pinsentry.sdk;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Debug;
import android.provider.Settings;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class EnvironmentInspector {
    private final Context context;
    private final PinStore store;
    private final Set<String> simulated;

    public EnvironmentInspector(Context context, PinStore store, Set<String> simulated) {
        this.context = context;
        this.store = store;
        this.simulated = simulated == null ? new HashSet<String>() : simulated;
    }

    public List<RiskSignal> collect() {
        List<RiskSignal> signals = new ArrayList<RiskSignal>();
        signals.add(new RiskSignal("emulator", "Emulator environment", 30,
                flag("emulator", detectEmulator()),
                detectEmulator() ? "Build fingerprints match a virtual device" : "Physical device fingerprints"));
        signals.add(new RiskSignal("root", "Root access", 25,
                flag("root", detectRoot()),
                detectRoot() ? "Privileged su binary or test keys found" : "No su binary or test keys"));
        signals.add(new RiskSignal("debugger", "Debugger attached", 20,
                flag("debugger", detectDebugger()),
                detectDebugger() ? "A debugger is tracing this process" : "No trace or debug flag"));
        signals.add(new RiskSignal("hook", "Instrumentation framework", 35,
                flag("hook", detectHook()),
                detectHook() ? "Injection libraries mapped into the process" : "No injection libraries mapped"));
        boolean signatureOk = signatureMatches();
        signals.add(new RiskSignal("signature", "APK signature baseline", 50,
                flag("signature", !signatureOk),
                signatureOk ? "Signing certificate matches the pinned baseline"
                        : "Signing certificate differs from the baseline"));
        signals.add(new RiskSignal("installer", "Installer source", 10,
                flag("installer", !trustedInstaller()),
                installerLabel()));
        signals.add(new RiskSignal("devoptions", "Developer options", 8,
                flag("devoptions", devOptionsEnabled()),
                devOptionsEnabled() ? "Developer options are enabled" : "Developer options are off"));
        signals.add(new RiskSignal("adb", "ADB debugging", 6,
                flag("adb", adbEnabled()),
                adbEnabled() ? "Wireless or USB debugging is active" : "Debugging bridge is disabled"));
        signals.add(new RiskSignal("proxy", "HTTP proxy configured", 15,
                flag("proxy", proxyConfigured()),
                proxyConfigured() ? "A global HTTP proxy is set" : "No global HTTP proxy"));
        signals.add(new RiskSignal("vpn", "VPN transport active", 8,
                flag("vpn", vpnActive()),
                vpnActive() ? "Traffic is routed through a VPN interface" : "No VPN interface"));
        signals.add(new RiskSignal("lock", "Device lock screen", 10,
                flag("lock", !deviceLocked()),
                deviceLocked() ? "Secure lock screen configured" : "No secure lock screen"));
        return signals;
    }

    private boolean flag(String key, boolean real) {
        return real || simulated.contains(key);
    }

    private boolean detectEmulator() {
        String fp = value(Build.FINGERPRINT);
        String model = value(Build.MODEL);
        String hardware = value(Build.HARDWARE);
        String product = value(Build.PRODUCT);
        if (fp.startsWith("generic") || fp.contains("vbox") || fp.contains("emulator")) return true;
        if (model.contains("google_sdk") || model.contains("Emulator") || model.contains("Android SDK built for")) return true;
        if (hardware.contains("goldfish") || hardware.contains("ranchu")) return true;
        if (product.contains("sdk") || product.contains("vbox86p") || product.contains("emulator")) return true;
        return new File("/dev/qemu_pipe").exists() || new File("/dev/socket/qemud").exists();
    }

    private boolean detectRoot() {
        String[] paths = {
                "/sbin/su", "/system/bin/su", "/system/xbin/su", "/su/bin/su",
                "/vendor/bin/su", "/system/app/Superuser.apk", "/system/xbin/daemonsu"
        };
        for (String p : paths) {
            if (new File(p).exists()) return true;
        }
        String tags = value(Build.TAGS);
        return tags.contains("test-keys");
    }

    private boolean detectDebugger() {
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) return true;
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader("/proc/self/status"));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("TracerPid:")) {
                    String pid = line.substring(10).trim();
                    return !pid.isEmpty() && !pid.equals("0");
                }
            }
        } catch (Exception ignored) {
        } finally {
            close(reader);
        }
        return false;
    }

    private boolean detectHook() {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader("/proc/self/maps"));
            String line;
            while ((line = reader.readLine()) != null) {
                String lower = line.toLowerCase();
                if (lower.contains("frida") || lower.contains("xposed")
                        || lower.contains("substrate") || lower.contains("magisk")) {
                    return true;
                }
            }
        } catch (Exception ignored) {
        } finally {
            close(reader);
        }
        return false;
    }

    private boolean signatureMatches() {
        Set<String> expected = store == null ? new HashSet<String>() : store.expectedSignatures();
        if (expected.isEmpty()) return true;
        String actual = signatureHash();
        return actual != null && expected.contains(actual.toLowerCase());
    }

    public String signatureHash() {
        try {
            PackageInfo info;
            if (Build.VERSION.SDK_INT >= 28) {
                info = context.getPackageManager().getPackageInfo(
                        context.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                if (info.signingInfo == null) return null;
                android.content.pm.Signature[] certs = info.signingInfo.hasMultipleSigners()
                        ? info.signingInfo.getApkContentsSigners()
                        : info.signingInfo.getSigningCertificateHistory();
                if (certs == null || certs.length == 0) return null;
                return sha256Hex(certs[0].toByteArray());
            }
            info = context.getPackageManager().getPackageInfo(
                    context.getPackageName(), PackageManager.GET_SIGNATURES);
            if (info.signatures == null || info.signatures.length == 0) return null;
            return sha256Hex(info.signatures[0].toByteArray());
        } catch (Exception e) {
            return null;
        }
    }

    private String installerLabel() {
        String installer = installerPackage();
        if (installer == null) return "Installed without an installer of record (sideload)";
        if (store != null && store.isTrustedInstaller(installer)) return "Installed by " + installer;
        return "Installed by untrusted source " + installer;
    }

    private boolean trustedInstaller() {
        String installer = installerPackage();
        if (installer == null) return false;
        return store != null && store.isTrustedInstaller(installer);
    }

    private String installerPackage() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                return context.getPackageManager()
                        .getInstallSourceInfo(context.getPackageName())
                        .getInstallingPackageName();
            }
            return context.getPackageManager().getInstallerPackageName(context.getPackageName());
        } catch (Exception e) {
            return null;
        }
    }

    private boolean devOptionsEnabled() {
        try {
            return Settings.Global.getInt(context.getContentResolver(),
                    Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean adbEnabled() {
        try {
            return Settings.Global.getInt(context.getContentResolver(),
                    Settings.Global.ADB_ENABLED, 0) == 1;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean proxyConfigured() {
        String host = System.getProperty("http.proxyHost");
        if (host != null && !host.isEmpty()) return true;
        try {
            String global = System.getProperty("https.proxyHost");
            return global != null && !global.isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    private boolean vpnActive() {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            if (Build.VERSION.SDK_INT >= 23) {
                Network network = cm.getActiveNetwork();
                if (network == null) return false;
                NetworkCapabilities caps = cm.getNetworkCapabilities(network);
                return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean deviceLocked() {
        try {
            KeyguardManager km = (KeyguardManager)
                    context.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isDeviceSecure();
        } catch (Exception e) {
            return false;
        }
    }

    private static String value(String input) {
        return input == null ? "" : input;
    }

    private static void close(BufferedReader reader) {
        if (reader != null) {
            try {
                reader.close();
            } catch (Exception ignored) {
            }
        }
    }

    static String sha256Hex(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] out = digest.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : out) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
