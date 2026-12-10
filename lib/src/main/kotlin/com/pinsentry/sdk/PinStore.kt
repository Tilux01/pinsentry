package com.pinsentry.sdk

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Locale

class PinStore private constructor() {
    private val pins = LinkedHashMap<String, Pin>()
    private val runtime = LinkedHashMap<String, Pin>()
    private val expectedSignaturesSet = HashSet<String>()
    private val trustedInstallers = HashSet<String>()

    private fun parse(root: JSONObject) {
        root.optJSONArray("expectedSignatures")?.let { signatures ->
            for (i in 0 until signatures.length()) {
                val value = signatures.optString(i, "").trim().lowercase(Locale.US)
                if (value.isNotEmpty()) expectedSignaturesSet.add(value)
            }
        }
        root.optJSONArray("trustedInstallers")?.let { installers ->
            for (i in 0 until installers.length()) {
                val value = installers.optString(i, "").trim()
                if (value.isNotEmpty()) trustedInstallers.add(value)
            }
        }
        root.optJSONArray("pins")?.let { entries ->
            for (i in 0 until entries.length()) {
                val entry = entries.optJSONObject(i) ?: continue
                val host = entry.optString("host", "")
                if (host.isEmpty()) continue
                val pin = Pin(
                    host = host,
                    isIncludeSubdomains = entry.optBoolean("includeSubdomains", false),
                    primary = readList(entry.optJSONArray("primary")),
                    backup = readList(entry.optJSONArray("backup"))
                )
                pins[host.lowercase(Locale.US)] = pin
            }
        }
    }

    private fun readList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val values = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.optString(i, "").trim()
            if (value.isNotEmpty()) values.add(value)
        }
        return values
    }

    fun all(): List<Pin> = pins.values.toList()

    fun forHost(host: String?): Pin? {
        if (host == null) return null
        val value = host.lowercase(Locale.US)
        runtime[value]?.let { return it }
        pins[value]?.let { return it }
        for (pin in pins.values) {
            if (pin.matchesHost(value)) return pin
        }
        return null
    }

    fun pinOverride(host: String?, hashes: List<String>) {
        if (host == null) return
        runtime[host.lowercase(Locale.US)] = Pin(host, false, hashes, emptyList())
    }

    fun clearOverrides() {
        runtime.clear()
    }

    fun hasOverrides(): Boolean = runtime.isNotEmpty()

    fun expectedSignatures(): Set<String> = expectedSignaturesSet.toSet()

    fun isTrustedInstaller(installer: String?): Boolean =
        installer != null && trustedInstallers.contains(installer)

    companion object {
        @JvmStatic
        fun empty(): PinStore = PinStore().apply {
            trustedInstallers.add("com.android.vending")
        }

        @JvmStatic
        fun load(context: Context, assetName: String): PinStore {
            val store = empty()
            try {
                context.assets.open(assetName).use { input ->
                    val out = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var read: Int
                    while (input.read(chunk).also { read = it } != -1) {
                        out.write(chunk, 0, read)
                    }
                    store.parse(JSONObject(out.toString("UTF-8")))
                }
            } catch (_: Exception) {
            }
            return store
        }
    }
}
