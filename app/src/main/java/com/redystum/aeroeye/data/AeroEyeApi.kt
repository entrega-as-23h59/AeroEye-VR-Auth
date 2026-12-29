package com.redystum.aeroeye.data

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class AeroEyeApi(private val client: OkHttpClient = OkHttpClient()) {

    suspend fun login(email: String, password: String): LoginResult =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().apply {
                put("email", email)
                put("password", password)
            }.toString().toRequestBody(JSON_MEDIA_TYPE)

            val request = Request.Builder()
                .url(LOGIN_URL)
                .post(payload)
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()

                    if (!response.isSuccessful) {
                        return@withContext LoginResult.Failure(
                            serverMessage(body) ?: when (response.code) {
                                401, 403 -> "Invalid email or password"
                                else -> "Server error (${response.code})"
                            }
                        )
                    }

                    val session = AeroEyeJson.parseLogin(body)
                        ?: return@withContext LoginResult.Failure("Unexpected server response")

                    LoginResult.Success(session)
                }
            } catch (e: IOException) {
                LoginResult.Failure("Server unreachable. Check your connection.")
            }
        }

    suspend fun fetchAnomalies(sessionToken: String): AnomaliesResult =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(ANOMALIES_URL)
                .header("Authorization", "Bearer $sessionToken")
                .get()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()

                    if (!response.isSuccessful) {
                        // Only 401 means the saved login is no longer valid.
                        if (response.code == 401) {
                            return@withContext AnomaliesResult.Unauthorized
                        }

                        return@withContext AnomaliesResult.Failure(
                            serverMessage(body) ?: "Could not load anomalies (${response.code})"
                        )
                    }

                    val anomalies = AeroEyeJson.parseAnomalies(body)
                        ?: return@withContext AnomaliesResult.Failure("Unexpected server response")

                    AnomaliesResult.Success(anomalies)
                }
            } catch (e: IOException) {
                AnomaliesResult.Failure("Server unreachable. Check your connection.")
            }
        }

    suspend fun resolveAnomaly(sessionToken: String, anomalyId: String): ActionResult =
        patchAnomaly(sessionToken, anomalyId, action = "resolve", actionLabel = "resolve")

    suspend fun startAnomaly(sessionToken: String, anomalyId: String): ActionResult =
        patchAnomaly(sessionToken, anomalyId, action = "start", actionLabel = "start")

    private suspend fun patchAnomaly(
        sessionToken: String,
        anomalyId: String,
        action: String,
        actionLabel: String
    ): ActionResult = withContext(Dispatchers.IO) {
        val encodedId = URLEncoder.encode(anomalyId, "UTF-8")
        val request = Request.Builder()
            .url("$ANOMALIES_URL/$encodedId/$action")
            .header("Authorization", "Bearer $sessionToken")
            .patch(ByteArray(0).toRequestBody())
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    return@withContext ActionResult.Success
                }

                ActionResult.Failure(
                    serverMessage(response.body?.string().orEmpty()) ?: when (response.code) {
                        401, 403 -> "Session expired. Please sign in again."
                        404 -> "This anomaly no longer exists"
                        else -> "Could not $actionLabel anomaly (${response.code})"
                    }
                )
            }
        } catch (e: IOException) {
            ActionResult.Failure("Server unreachable. Check your connection.")
        }
    }

    /** Emails the user a link to choose a new password. */
    suspend fun sendPasswordReset(sessionToken: String, userId: String): ActionResult =
        withContext(Dispatchers.IO) {
            val encodedId = URLEncoder.encode(userId, "UTF-8")
            val request = Request.Builder()
                .url("$USERS_URL/$encodedId/send-password-reset")
                .header("Authorization", "Bearer $sessionToken")
                // Without it Laravel redirects on errors, which would look like a success
                .header("Accept", "application/json")
                .post(ByteArray(0).toRequestBody())
                .build()

            // The server may only answer once the email is sent
            val patientClient = client.newBuilder().readTimeout(30, TimeUnit.SECONDS).build()

            try {
                patientClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        return@withContext ActionResult.Success
                    }

                    ActionResult.Failure(
                        when (response.code) {
                            401 -> "Session expired. Please sign in again."
                            429 -> "Too many attempts. Wait a moment and try again."
                            else -> serverMessage(response.body?.string().orEmpty())
                                ?: "Could not send the email (${response.code})"
                        }
                    )
                }
            } catch (e: SocketTimeoutException) {
                ActionResult.Failure("The server took too long to answer. Check your inbox before trying again.")
            } catch (e: IOException) {
                ActionResult.Failure("Server unreachable. Check your connection.")
            }
        }

    private fun serverMessage(body: String): String? = runCatching {
        val json = JSONObject(body)
        json.optString("message").ifBlank { null }
            ?: json.optString("error").ifBlank { null }
    }.getOrNull()

    companion object {
        /**
         * AeroEye backend. On a Quest, 127.0.0.1 is the headset itself: use the PC's
         * LAN IP (or `adb reverse tcp:8000 tcp:8000`) when testing against a local server.
         */
        const val BASE_URL = "https://api.redylab.dpdns.org"
        const val LOGIN_URL = "$BASE_URL/api/login"
        const val ANOMALIES_URL = "$BASE_URL/api/anomalies"
        const val USERS_URL = "$BASE_URL/api/users"

        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
