package com.pinsentry.sdk

class SecurityEvent(
    val timestamp: Long,
    category: String?,
    outcome: String?,
    detail: String?
) {
    val category: String = category ?: "GENERAL"
    val outcome: String = outcome ?: "INFO"
    val detail: String = detail ?: ""

    fun format(): String = "$category | $outcome | $detail"

    override fun toString(): String = format()
}
