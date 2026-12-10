package com.pinsentry.sdk

class NetworkResult private constructor(
    val isSuccess: Boolean,
    val status: Int,
    val body: String?,
    val error: String?,
    val isPinFailure: Boolean,
    val isBlocked: Boolean
) {
    companion object {
        @JvmStatic
        fun ok(status: Int, body: String?): NetworkResult =
            NetworkResult(true, status, body, null, isPinFailure = false, isBlocked = false)

        @JvmStatic
        fun error(error: String?): NetworkResult =
            NetworkResult(false, 0, null, error, isPinFailure = false, isBlocked = false)

        @JvmStatic
        fun pinRejected(error: String?): NetworkResult =
            NetworkResult(false, 0, null, error, isPinFailure = true, isBlocked = false)

        @JvmStatic
        fun blocked(error: String?): NetworkResult =
            NetworkResult(false, 0, null, error, isPinFailure = false, isBlocked = true)
    }
}
