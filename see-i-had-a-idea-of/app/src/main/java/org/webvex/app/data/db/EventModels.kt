package org.webvex.app.data.db

enum class TriggerType(val label: String) {
    MANUAL_TEST("Fake-event test"),
    FAILED_UNLOCK("Failed unlock attempt")
}

enum class DeliveryStatus(val label: String) {
    LOCAL_ONLY("Local encrypted only"),
    QUEUED("Queued for delivery"),
    DELIVERED("Delivered"),
    FAILED_RETRYING("Retrying offline"),
    FAILED_PERMANENT("Delivery failed")
}
