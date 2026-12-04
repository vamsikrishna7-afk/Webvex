package org.webvex.app.data.vault

import org.json.JSONObject

/**
 * Plaintext structure serialized to JSON before Keystore AES-GCM encryption.
 */
data class EvidencePayload(
    val eventId: String,
    val timestampIso: String,
    val triggerType: String,
    val deviceLabel: String,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val notes: String,
    val isTestHarnessEvent: Boolean
) {
    fun toJsonString(): String {
        val json = JSONObject().apply {
            put("eventId", eventId)
            put("timestampIso", timestampIso)
            put("triggerType", triggerType)
            put("deviceLabel", deviceLabel)
            put("isTestHarnessEvent", isTestHarnessEvent)
            put("notes", notes)
            if (latitude != null && longitude != null) {
                put("latitude", latitude)
                put("longitude", longitude)
            }
            if (accuracyMeters != null) {
                put("accuracyMeters", accuracyMeters.toDouble())
            }
        }
        return json.toString()
    }

    companion object {
        fun fromJsonString(raw: String): EvidencePayload {
            val json = JSONObject(raw)
            val lat = if (json.has("latitude")) json.getDouble("latitude") else null
            val lon = if (json.has("longitude")) json.getDouble("longitude") else null
            val acc = if (json.has("accuracyMeters")) json.getDouble("accuracyMeters").toFloat() else null
            return EvidencePayload(
                eventId = json.getString("eventId"),
                timestampIso = json.getString("timestampIso"),
                triggerType = json.getString("triggerType"),
                deviceLabel = json.optString("deviceLabel", "Android device"),
                latitude = lat,
                longitude = lon,
                accuracyMeters = acc,
                notes = json.optString("notes", ""),
                isTestHarnessEvent = json.optBoolean("isTestHarnessEvent", false)
            )
        }
    }
}
