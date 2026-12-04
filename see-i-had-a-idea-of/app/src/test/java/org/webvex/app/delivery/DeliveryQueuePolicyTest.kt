package org.webvex.app.delivery

import org.junit.Assert.assertEquals
import org.junit.Test

class DeliveryQueuePolicyTest {

    @Test
    fun classifyHttpStatus_mapsSuccessRetryAndPermanent() {
        assertEquals(
            DeliveryQueuePolicy.Disposition.SUCCESS,
            DeliveryQueuePolicy.classifyHttpStatus(200, 0)
        )
        assertEquals(
            DeliveryQueuePolicy.Disposition.RETRY,
            DeliveryQueuePolicy.classifyHttpStatus(429, 0)
        )
        assertEquals(
            DeliveryQueuePolicy.Disposition.RETRY,
            DeliveryQueuePolicy.classifyHttpStatus(503, DeliveryQueuePolicy.MAX_RETRIES - 1)
        )
        assertEquals(
            DeliveryQueuePolicy.Disposition.PERMANENT_FAILURE,
            DeliveryQueuePolicy.classifyHttpStatus(503, DeliveryQueuePolicy.MAX_RETRIES)
        )
        assertEquals(
            DeliveryQueuePolicy.Disposition.PERMANENT_FAILURE,
            DeliveryQueuePolicy.classifyHttpStatus(401, 0)
        )
    }

    @Test
    fun classifyNetworkException_respectsMaxRetries() {
        assertEquals(
            DeliveryQueuePolicy.Disposition.RETRY,
            DeliveryQueuePolicy.classifyNetworkException(0)
        )
        assertEquals(
            DeliveryQueuePolicy.Disposition.PERMANENT_FAILURE,
            DeliveryQueuePolicy.classifyNetworkException(DeliveryQueuePolicy.MAX_RETRIES)
        )
    }
}
