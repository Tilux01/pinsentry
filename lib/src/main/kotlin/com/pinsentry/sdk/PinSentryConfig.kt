package com.pinsentry.sdk

class PinSentryConfig {
    var assetName: String = "pinsentry.json"
        private set
    var logCapacity: Int = 250
        private set
    var isVerbose: Boolean = true
        private set

    fun assetName(name: String): PinSentryConfig = apply {
        assetName = name
    }

    fun logCapacity(capacity: Int): PinSentryConfig = apply {
        logCapacity = capacity
    }

    fun verbose(enabled: Boolean): PinSentryConfig = apply {
        isVerbose = enabled
    }
}
