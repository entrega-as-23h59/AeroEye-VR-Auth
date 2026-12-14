package com.redystum.aeroeye.data

import org.json.JSONArray
import org.json.JSONObject

/** Anomaly kinds reported by the AeroEye server. */
enum class AnomalyType(val label: String) {
    TEMPERATURE("Temperature"),
    NOISE("Noise"),
    SMOKE("Smoke"),
    OIL_LEAKAGE("Oil Leakage"),
    UNKNOWN("Anomaly");

    companion object {
        /** Accepts "temperature", "Oil Leakage", "oil_leakage", "OIL_LEAKAGE", ... */
        fun fromApi(raw: String?): AnomalyType {
            val normalized = raw
                ?.lowercase()
                ?.filter { it.isLetterOrDigit() }
                ?: return UNKNOWN
            return when (normalized) {
                "temperature", "temp", "overheating" -> TEMPERATURE
                "noise", "sound", "loud" -> NOISE
                "smoke", "fumes", "fire" -> SMOKE
                "oilleakage", "oilleak", "oil", "leak", "leakage" -> OIL_LEAKAGE
                else -> UNKNOWN
            }
        }
    }
}

/** One anomaly assigned to the signed-in user, with its own VR stream endpoints. */
data class Anomaly(
    val id: String,
    val businessName: String,
    val factoryName: String,
    val machine: String,
    val type: AnomalyType,
    val movementSocketUrl: String,
    val drawSocketUrl: String,
    val videoWebrtcUrl: String,
    val done: Boolean = false
)

/** Everything the server returns on a successful login. */
data class AeroEyeSession(
    val laravelSessionToken: String,
    val anomalies: List<Anomaly>
)

/** Values handed over to the Unity activity once an anomaly is selected. */
data class UnitySessionConfig(
    val movementSocketUrl: String,
    val drawSocketUrl: String,
    val videoWebrtcUrl: String,
    val laravelSessionToken: String,
    val anomalyId: String = "",
    val anomalyType: String = "",
    val businessName: String = "",
    val factoryName: String = "",
    val machine: String = ""
) {
    companion object {
        fun from(session: AeroEyeSession, anomaly: Anomaly) = UnitySessionConfig(
            movementSocketUrl = anomaly.movementSocketUrl,
            drawSocketUrl = anomaly.drawSocketUrl,
            videoWebrtcUrl = anomaly.videoWebrtcUrl,
            laravelSessionToken = session.laravelSessionToken,
            anomalyId = anomaly.id,
            anomalyType = anomaly.type.label,
            businessName = anomaly.businessName,
            factoryName = anomaly.factoryName,
            machine = anomaly.machine
        )
    }
}

sealed interface LoginResult {
    data class Success(val session: AeroEyeSession) : LoginResult
    data class Failure(val message: String) : LoginResult
}

sealed interface MarkDoneResult {
    data object Success : MarkDoneResult
    data class Failure(val message: String) : MarkDoneResult
}

private class AnomalyUrls(
    val movement: String,
    val draw: String,
    val webrtc: String
)

/** Tolerant parser for the login payload. */
object AeroEyeJson {

    fun parseLogin(body: String): AeroEyeSession? = try {
        parseSession(JSONObject(body))
    } catch (e: Exception) {
        null
    }

    fun parseSession(root: JSONObject): AeroEyeSession? {
        val token = root.stringOrNull("laravelSessionToken")
            ?: root.stringOrNull("token")
            ?: return null

        val rootUrls = root.optJSONObject("urls")
        val fallback = AnomalyUrls(
            movement = root.stringOrNull("movementSocketUrl")
                ?: rootUrls?.stringOrNull("movementSocketUrl")
                ?: "",
            draw = root.stringOrNull("drawSocketUrl")
                ?: rootUrls?.stringOrNull("drawSocketUrl")
                ?: "",
            webrtc = root.stringOrNull("videoWebrtcUrl")
                ?: rootUrls?.stringOrNull("videoWebrtcUrl")
                ?: ""
        )

        val array: JSONArray = root.optJSONArray("anomalies")
            ?: root.optJSONArray("data")
            ?: JSONArray()

        val anomalies = buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(parseAnomaly(item, fallback, index))
            }
        }

        return AeroEyeSession(laravelSessionToken = token, anomalies = anomalies)
    }

    private fun parseAnomaly(json: JSONObject, fallback: AnomalyUrls, index: Int): Anomaly {
        val nestedUrls = json.optJSONObject("urls")

        fun url(key: String, defaultValue: String): String =
            json.stringOrNull(key) ?: nestedUrls?.stringOrNull(key) ?: defaultValue

        val machine = json.stringOrNull("machine")
            ?: json.stringOrNull("machineName")
            ?: ""

        val status = json.stringOrNull("status")?.lowercase()
        val done = json.optBoolean("done", false) ||
            status in setOf("done", "completed", "resolved", "fixed")

        return Anomaly(
            id = json.stringOrNull("id")
                ?: json.stringOrNull("anomalyId")
                ?: "anomaly-$index",
            businessName = json.stringOrNull("businessName")
                ?: json.stringOrNull("business")
                ?: "",
            factoryName = json.stringOrNull("factoryName")
                ?: json.stringOrNull("factory")
                ?: "",
            machine = machine,
            type = AnomalyType.fromApi(
                json.stringOrNull("anomalyType") ?: json.stringOrNull("type")
            ),
            movementSocketUrl = url("movementSocketUrl", fallback.movement),
            drawSocketUrl = url("drawSocketUrl", fallback.draw),
            videoWebrtcUrl = url("videoWebrtcUrl", fallback.webrtc),
            done = done
        )
    }

    private fun JSONObject.stringOrNull(key: String): String? =
        optString(key).takeIf { it.isNotBlank() && it != "null" }
}
