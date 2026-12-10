package com.pinsentry.sdk

class RiskReport(
    val score: Int,
    val level: RiskLevel,
    signals: List<RiskSignal>,
    val computedAt: Long
) {
    val signals: List<RiskSignal> = signals.toList()

    fun summary(): String {
        val sb = StringBuilder()
        sb.append(level.name).append(" (").append(score).append("/100)")
        for (s in signals) {
            if (s.isPresent) {
                sb.append("\n- ").append(s.label).append(": ").append(s.detail)
            }
        }
        return sb.toString()
    }
}
