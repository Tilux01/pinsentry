package com.pinsentry.sdk

import android.content.Context

class RiskEngine(
    private val context: Context,
    private val store: PinStore?,
    private val simulated: Set<String>?
) {
    fun evaluate(): RiskReport {
        val signals = EnvironmentInspector(context, store, simulated).collect()
        var total = 0
        for (s in signals) {
            if (s.isPresent) total += s.weight
        }
        if (total > 100) total = 100
        return RiskReport(total, RiskLevel.fromScore(total), signals, System.currentTimeMillis())
    }
}
