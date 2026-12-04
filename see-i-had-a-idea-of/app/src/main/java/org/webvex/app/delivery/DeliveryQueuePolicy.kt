package org.webvex.app.delivery

/**
 * Pure-Kotlin retry classification for HTTP and network delivery failures.
 */
object DeliveryQueuePolicy {
    const val MAX_RETRIES = 5

    enum class Disposition {
        SUCCESS,
        RETRY,
        PERMANENT_FAILURE
    }

    fun classifyHttpStatus(httpCode: Int, currentRetryCount: Int): Disposition {
        return when {
            httpCode in 200..299 -> Disposition.SUCCESS
            httpCode == 429 || httpCode >= 500 -> {
                if (currentRetryCount < MAX_RETRIES) Disposition.RETRY else Disposition.PERMANENT_FAILURE
            }
            else -> Disposition.PERMANENT_FAILURE
        }
    }

    fun classifyNetworkException(currentRetryCount: Int): Disposition {
        return if (currentRetryCount < MAX_RETRIES) {
            Disposition.RETRY
        } else {
            Disposition.PERMANENT_FAILURE
        }
    }
}
