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
                        val serverMessage = runCatching {
                            JSONObject(body).optString("error").ifBlank { null }
                        }.getOrNull()

                        return@withContext LoginResult.Failure(
                            serverMessage ?: when (response.code) {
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

    suspend fun markAnomalyDone(sessionToken: String, anomalyId: String): MarkDoneResult =
        withContext(Dispatchers.IO) {
            val encodedId = URLEncoder.encode(anomalyId, "UTF-8")
            val request = Request.Builder()
                .url("$BASE_URL/api/anomalies/$encodedId/complete")
                .header("Authorization", "Bearer $sessionToken")
                .post(JSONObject().toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        return@withContext MarkDoneResult.Success
                    }

                    val serverMessage = runCatching {
                        JSONObject(response.body?.string().orEmpty())
                            .optString("error")
                            .ifBlank { null }
                    }.getOrNull()

                    MarkDoneResult.Failure(
                        serverMessage ?: when (response.code) {
                            401, 403 -> "Session expired. Please sign in again."
                            404 -> "This anomaly no longer exists"
                            else -> "Could not mark anomaly as done (${response.code})"
                        }
                    )
                }
            } catch (e: IOException) {
                MarkDoneResult.Failure("Server unreachable. Check your connection.")
            }
        }

    companion object {
        /**
         * Production auth server. For the local test server (testing/server.ts) use:
         * http://<your-pc-ip>:3030
         */
        const val BASE_URL = "https://aeroeye-auth.redylab.dpdns.org"
        const val LOGIN_URL = "$BASE_URL/api/login"

        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
