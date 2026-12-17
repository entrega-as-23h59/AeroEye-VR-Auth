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

/** Everything the app keeps from a successful login. */
data class AeroEyeSession(
    val laravelSessionToken: String,
    val anomalies: List<Anomaly> = emptyList(),
    val accountName: String = "",
    val accountEmail: String = ""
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

sealed interface AnomaliesResult {
    data class Success(val anomalies: List<Anomaly>) : AnomaliesResult
    data class Failure(val message: String) : AnomaliesResult
}

sealed interface MarkDoneResult {
    data object Success : MarkDoneResult
    data class Failure(val message: String) : MarkDoneResult
}

/**
 * Static stream endpoints used by Unity. The anomaly id is appended to each one.
 * Replace these with the real URLs once they exist.
 */
object AeroEyeStreams {
    private const val MOVEMENT_SOCKET_BASE = "ws://aeroeye-socket.redylab.dpdns.org/ws/movement"
    private const val DRAW_SOCKET_BASE = "ws://aeroeye-socket.redylab.dpdns.org/ws/draw"
    private const val VIDEO_WEBRTC_BASE = "http://aeroeye-video.redylab.dpdns.org/test/whep"


    // TODO: replace by commented
//    fun movement(anomalyId: String) = "$MOVEMENT_SOCKET_BASE/$anomalyId"
    fun movement(anomalyId: String) = "$MOVEMENT_SOCKET_BASE"
//    fun draw(anomalyId: String) = "$DRAW_SOCKET_BASE/$anomalyId"
    fun draw(anomalyId: String) = "$DRAW_SOCKET_BASE"
//    fun videoWebrtc(anomalyId: String) = "$VIDEO_WEBRTC_BASE/$anomalyId"
    fun videoWebrtc(anomalyId: String) = "$VIDEO_WEBRTC_BASE"
}

private class AnomalyUrls(
    val movement: String,
    val draw: String,
    val webrtc: String
)

/** Tolerant parsers for the AeroEye API payloads. */
object AeroEyeJson {

    fun parseLogin(body: String): AeroEyeSession? = try {
        parseSession(JSONObject(body))
    } catch (e: Exception) {
        null
    }

    /** Parses GET /api/anomalies (Laravel paginator or a plain array). */
    fun parseAnomalies(body: String): List<Anomaly>? = try {
        val trimmed = body.trim()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            JSONObject(trimmed).optJSONArray("data") ?: return null
        }

        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(parseAnomaly(item, AnomalyUrls("", "", ""), index))
            }
        }
    } catch (e: Exception) {
        null
    }

    fun parseSession(root: JSONObject): AeroEyeSession? {
        val token = root.stringOrNull("token")
            ?: root.stringOrNull("laravelSessionToken")
            ?: return null

        val user = root.optJSONObject("user")
        val accountName = user?.stringOrNull("name")
            ?: root.stringOrNull("name")
            ?: ""
        val accountEmail = user?.stringOrNull("email")
            ?: root.stringOrNull("email")
            ?: ""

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

        return AeroEyeSession(
            laravelSessionToken = token,
            anomalies = anomalies,
            accountName = accountName,
            accountEmail = accountEmail
        )
    }

    private fun parseAnomaly(json: JSONObject, fallback: AnomalyUrls, index: Int): Anomaly {
        val id = json.optString("id").takeIf { it.isNotBlank() } ?: "anomaly-$index"

        val nestedUrls = json.optJSONObject("urls")

        fun url(key: String, defaultUrl: String): String =
            json.stringOrNull(key) ?: nestedUrls?.stringOrNull(key) ?: defaultUrl

        val businessObject = json.optJSONObject("business")
        val enterpriseObject = json.optJSONObject("enterprise")
        val factoryObject = json.optJSONObject("factory")
        val machineObject = json.optJSONObject("machine")
        val historyObject = json.optJSONObject("history")

        val businessName = firstNonBlank(
            json.stringOrNull("businessName"),
            json.stringOrNull("business_name"),
            json.stringOrNull("enterpriseName"),
            json.stringOrNull("enterprise_name"),
            json.stringOrNull("business"),
            json.stringOrNull("enterprise"),
            businessObject?.stringOrNull("name"),
            businessObject?.stringOrNull("businessName"),
            enterpriseObject?.stringOrNull("name"),
            enterpriseObject?.stringOrNull("enterprise_name"),
            historyObject?.stringOrNull("business_name"),
            historyObject?.stringOrNull("enterprise_name")
        )

        val factoryName = firstNonBlank(
            json.stringOrNull("factoryName"),
            json.stringOrNull("factory_name"),
            json.stringOrNull("factory"),
            factoryObject?.stringOrNull("name"),
            factoryObject?.stringOrNull("factoryName"),
            historyObject?.stringOrNull("factory_name")
        )

        val machine = firstNonBlank(
            json.stringOrNull("machineName"),
            json.stringOrNull("machine_name"),
            json.stringOrNull("machine"),
            machineObject?.stringOrNull("name"),
            machineObject?.stringOrNull("machine_name"),
            historyObject?.stringOrNull("machine_name"),
            historyObject?.stringOrNull("machine")
        )

        val status = json.stringOrNull("status")?.lowercase()
        val solvedAt = json.stringOrNull("solved_at")
        val done = json.optBoolean("done", false) ||
            solvedAt != null ||
            status in setOf("done", "completed", "resolved", "fixed", "solved")

        return Anomaly(
            id = id,
            businessName = businessName,
            factoryName = factoryName,
            machine = machine,
            type = AnomalyType.fromApi(
                json.stringOrNull("anomalyType") ?: json.stringOrNull("type")
            ),
            movementSocketUrl = url("movementSocketUrl", fallback.movement)
                .ifBlank { AeroEyeStreams.movement(id) },
            drawSocketUrl = url("drawSocketUrl", fallback.draw)
                .ifBlank { AeroEyeStreams.draw(id) },
            videoWebrtcUrl = url("videoWebrtcUrl", fallback.webrtc)
                .ifBlank { AeroEyeStreams.videoWebrtc(id) },
            done = done
        )
    }

    private fun firstNonBlank(vararg values: String?): String =
        values.firstOrNull { !it.isNullOrBlank() } ?: ""

    private fun JSONObject.stringOrNull(key: String): String? =
        (opt(key) as? String)?.takeIf { it.isNotBlank() && it != "null" }
}
