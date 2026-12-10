package com.pinsentry.sdk

enum class PinningMode {
    OFF,
    REPORT_ONLY,
    ENFORCE;

    fun display(): String = when (this) {
        OFF -> "Pinning disabled"
        REPORT_ONLY -> "Report only"
        ENFORCE -> "Enforce pins"
    }
}
