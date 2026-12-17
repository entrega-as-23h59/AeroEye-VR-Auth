package com.redystum.aeroeye.data

import java.io.IOException
import java.net.URLEncoder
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
                        return@withContext AnomaliesResult.Failure(
                            serverMessage(body) ?: when (response.code) {
                                401, 403 -> "Session expired. Please sign in again."
                                else -> "Could not load anomalies (${response.code})"
                            }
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

    suspend fun resolveAnomaly(sessionToken: String, anomalyId: String): MarkDoneResult =
        withContext(Dispatchers.IO) {
            val encodedId = URLEncoder.encode(anomalyId, "UTF-8")
            val request = Request.Builder()
                .url("$ANOMALIES_URL/$encodedId/resolve")
                .header("Authorization", "Bearer $sessionToken")
                .patch(ByteArray(0).toRequestBody())
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        return@withContext MarkDoneResult.Success
                    }

                    MarkDoneResult.Failure(
                        serverMessage(response.body?.string().orEmpty()) ?: when (response.code) {
                            401, 403 -> "Session expired. Please sign in again."
                            404 -> "This anomaly no longer exists"
                            else -> "Could not resolve anomaly (${response.code})"
                        }
                    )
                }
            } catch (e: IOException) {
                MarkDoneResult.Failure("Server unreachable. Check your connection.")
            }
        }

    private fun serverMessage(body: String): String? = runCatching {
        val json = JSONObject(body)
        json.optString("message").ifBlank { null }
            ?: json.optString("error").ifBlank { null }
    }.getOrNull()

    companion object {
        /**
         * Production auth server. For the local test server (testing/server.ts) use:
         * http://<your-pc-ip>:3030
         */
        const val BASE_URL = "https://api.redylab.dpdns.org"
        const val LOGIN_URL = "$BASE_URL/api/login"
        const val ANOMALIES_URL = "$BASE_URL/api/anomalies"

        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
