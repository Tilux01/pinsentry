package com.pinsentry.sdk

fun interface SecurityListener {
    fun onSecurityEvent(event: SecurityEvent)
}
