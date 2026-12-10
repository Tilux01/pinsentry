package com.pinsentry.sdk

import java.util.Locale

class Pin(
    host: String?,
    val isIncludeSubdomains: Boolean,
    primary: List<String>?,
    backup: List<String>?
) {
    val host: String = host?.lowercase(Locale.US) ?: ""
    val primary: List<String> = (primary ?: emptyList()).map(::normalize)
    val backup: List<String> = (backup ?: emptyList()).map(::normalize)

    fun matchesHost(candidate: String?): Boolean {
        if (candidate == null) return false
        val value = candidate.lowercase(Locale.US)
        if (value == host) return true
        return isIncludeSubdomains && value.endsWith(".$host")
    }

    override fun toString(): String = "$host primary=${primary.size} backup=${backup.size}"

    companion object {
        private fun normalize(value: String?): String {
            if (value == null) return ""
            val trimmed = value.trim()
            return if (trimmed.startsWith("sha256/")) trimmed.substring(7) else trimmed
        }
    }
}
