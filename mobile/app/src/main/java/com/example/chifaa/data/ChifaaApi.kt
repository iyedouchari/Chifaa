package com.example.chifaa.data

import com.example.chifaa.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiFailure(val code: String) : Exception(code)

/** The caller supplies the token for the active account only. */
class ChifaaApi(private val baseUrl: String = BuildConfig.CHIFAA_API_URL.trimEnd('/')) {
    suspend fun request(path: String, method: String = "GET", body: JSONObject? = null, token: String? = null): JSONObject =
        withContext(Dispatchers.IO) {
            if (!BuildConfig.DEBUG && !baseUrl.startsWith("https://")) throw ApiFailure("HTTPS_REQUIRED")
            val conn = URL(baseUrl + path).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = 10000
                conn.readTimeout = 15000
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("Accept", "application/json")
                if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                }
                val status = conn.responseCode
                val raw = (if (status in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                if (status == 401) throw ApiFailure("AUTH_REQUIRED")
                if (status !in 200..299) throw ApiFailure(json.optJSONObject("error")?.optString("code") ?: "HTTP_ERROR")
                json
            } finally { conn.disconnect() }
        }

    suspend fun requestOtp(phone: String) = request("/auth/otp/request", "POST",
        JSONObject().put("phone", phone).put("age_confirmed_18plus", true))

    suspend fun verifyOtp(id: String, code: String) = request("/auth/otp/verify", "POST",
        JSONObject().put("challenge_id", id).put("code", code))

    suspend fun consentTexts() = request("/consents/texts")
    suspend fun consents(token: String) = request("/consents", token = token)
    suspend fun grantService(token: String, version: String) = request("/consents/" +
        URLEncoder.encode("Service use", "UTF-8").replace("+", "%20"), "PUT",
        JSONObject().put("given", true).put("version", version), token)

    suspend fun register(ticket: String, version: String, health: Boolean, survey: Boolean, profile: JSONObject) =
        request("/auth/register", "POST", JSONObject()
            .put("age_confirmed_18plus", true)
            .put("registration_ticket", ticket)
            .put("consent_version", version)
            .put("consents", JSONObject().put("service", true).put("health", health).put("survey", survey))
            .put("profile", profile))

    suspend fun healthSpace(token: String, path: String = "", data: JSONObject? = null) =
        request("/health-space" + path, when(path) {
            "/profile" -> "PUT"
            "/checkins" -> "POST"
            else -> "GET"
        }, data, token)

    suspend fun logout(token: String) = request("/auth/logout", "POST", JSONObject(), token)
    suspend fun profile(token: String) = request("/users/me", token = token)
    suspend fun updateProfile(token: String, data: JSONObject) = request("/users/me", "PUT", data, token)
}
