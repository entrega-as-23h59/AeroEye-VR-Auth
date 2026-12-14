package com.redystum.aeroeye.data

import java.io.IOException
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

    companion object {
        /**
         * Production auth server. For the local test server (testing/server.ts) use:
         * http://<your-pc-ip>:3030/api/login
         */
        const val LOGIN_URL = "https://aeroeye-auth.redylab.dpdns.org/api/login"

        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
