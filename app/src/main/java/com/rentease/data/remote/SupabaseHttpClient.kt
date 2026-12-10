package com.rentease.data.remote

import com.rentease.data.auth.SessionStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.headers
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import java.nio.charset.StandardCharsets

data class SupabaseResponse(
    val statusCode: Int,
    val body: ByteArray,
    val successful: Boolean,
) {
    val bodyText: String
        get() = String(body, StandardCharsets.UTF_8)
}

class SupabaseHttpClient(
    private val projectUrl: String,
    private val publishableKey: String,
    private val sessionStore: SessionStore,
    private val client: HttpClient = HttpClient(Android),
) {
    init {
        require(projectUrl.startsWith("https://") || projectUrl.startsWith("http://10.0.2.2:")) {
            "Supabase URL must use HTTPS, except for the Android emulator loopback"
        }
        require(publishableKey.isNotBlank()) { "Supabase publishable key is not configured" }
    }

    suspend fun request(
        path: String,
        method: HttpMethod,
        body: String? = null,
        byteBody: ByteArray? = null,
        contentType: ContentType = ContentType.Application.Json,
        authenticated: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap(),
    ): SupabaseResponse {
        require(path.startsWith('/')) { "Supabase API path must be absolute" }
        val accessToken = if (authenticated) {
            sessionStore.read()?.accessToken
                ?: throw IllegalStateException("Sign-in is required for this request")
        } else {
            null
        }
        val response = client.request(projectUrl.trimEnd('/') + path) {
            this.method = method
            headers {
                append("apikey", publishableKey)
                accessToken?.let { append("Authorization", "Bearer $it") }
                extraHeaders.forEach { (name, value) -> append(name, value) }
            }
            if (body != null || byteBody != null) {
                contentType(contentType)
                setBody(byteBody ?: body.orEmpty())
            }
        }
        return SupabaseResponse(
            statusCode = response.status.value,
            body = response.bodyAsBytes(),
            successful = response.status.isSuccess(),
        )
    }
}

class SupabaseRequestException(statusCode: Int) :
    IllegalStateException("Supabase request failed with HTTP $statusCode")
