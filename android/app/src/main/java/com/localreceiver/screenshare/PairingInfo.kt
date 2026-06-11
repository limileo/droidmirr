package com.localreceiver.screenshare

import org.json.JSONObject

data class PairingInfo(
    val wsUrl: String,
    val sessionId: String,
    val token: String,
    val quality: String = QUALITY_STANDARD
) {
    fun toJson(): String = JSONObject()
        .put("wsUrl", wsUrl)
        .put("sessionId", sessionId)
        .put("token", token)
        .put("quality", quality)
        .toString()

    companion object {
        fun fromJson(raw: String): PairingInfo {
            val json = JSONObject(raw)
            return PairingInfo(
                wsUrl = json.getString("wsUrl"),
                sessionId = json.getString("sessionId"),
                token = json.getString("token"),
                quality = normalizeQuality(json.optString("quality", QUALITY_STANDARD))
            )
        }

        private fun normalizeQuality(value: String): String {
            return when (value) {
                QUALITY_SMOOTH -> QUALITY_SMOOTH
                QUALITY_HIGH -> QUALITY_HIGH
                else -> QUALITY_STANDARD
            }
        }
    }
}

const val QUALITY_SMOOTH = "smooth"
const val QUALITY_STANDARD = "standard"
const val QUALITY_HIGH = "high"
