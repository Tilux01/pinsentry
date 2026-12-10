package com.pinsentry.sdk

enum class RiskLevel {
    TRUSTED,
    GUARDED,
    ELEVATED,
    COMPROMISED;

    fun display(): String = when (this) {
        COMPROMISED -> "Compromised"
        ELEVATED -> "Elevated"
        GUARDED -> "Guarded"
        TRUSTED -> "Trusted"
    }

    companion object {
        @JvmStatic
        fun fromScore(score: Int): RiskLevel = when {
            score >= 70 -> COMPROMISED
            score >= 45 -> ELEVATED
            score >= 20 -> GUARDED
            else -> TRUSTED
        }
    }
}
