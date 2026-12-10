package com.pinsentry.sdk

class SecurityPolicy private constructor(
    val level: RiskLevel,
    val pinningMode: PinningMode,
    val isBackupPinsAllowed: Boolean,
    val isNetworkAllowed: Boolean,
    val isSensitiveOpsAllowed: Boolean,
    val isStepUpRequired: Boolean
) {
    fun describe(): String =
        "level=${level.name}" +
            " pinning=${pinningMode.name}" +
            " backupPins=$isBackupPinsAllowed" +
            " network=$isNetworkAllowed" +
            " sensitiveOps=$isSensitiveOpsAllowed" +
            " stepUp=$isStepUpRequired"

    companion object {
        @JvmStatic
        fun forLevel(level: RiskLevel): SecurityPolicy = when (level) {
            RiskLevel.COMPROMISED -> SecurityPolicy(
                level = level,
                pinningMode = PinningMode.ENFORCE,
                isBackupPinsAllowed = false,
                isNetworkAllowed = false,
                isSensitiveOpsAllowed = false,
                isStepUpRequired = true
            )
            RiskLevel.ELEVATED -> SecurityPolicy(
                level = level,
                pinningMode = PinningMode.ENFORCE,
                isBackupPinsAllowed = false,
                isNetworkAllowed = true,
                isSensitiveOpsAllowed = false,
                isStepUpRequired = true
            )
            RiskLevel.GUARDED -> SecurityPolicy(
                level = level,
                pinningMode = PinningMode.ENFORCE,
                isBackupPinsAllowed = true,
                isNetworkAllowed = true,
                isSensitiveOpsAllowed = true,
                isStepUpRequired = false
            )
            RiskLevel.TRUSTED -> SecurityPolicy(
                level = level,
                pinningMode = PinningMode.ENFORCE,
                isBackupPinsAllowed = true,
                isNetworkAllowed = true,
                isSensitiveOpsAllowed = true,
                isStepUpRequired = false
            )
        }
    }
}
