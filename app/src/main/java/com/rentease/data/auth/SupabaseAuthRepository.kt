package com.rentease.data.auth

import com.rentease.data.remote.SupabaseHttpClient
import com.rentease.data.remote.SupabaseRequestException
import com.rentease.domain.model.AppUser
import com.rentease.domain.repository.AuthRepository
import io.ktor.http.HttpMethod
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SupabaseAuthRepository(
    private val http: SupabaseHttpClient,
    private val sessions: SessionStore,
    private val accountScope: AccountScope,
    private val json: Json,
) : AuthRepository {
    override suspend fun signInWithGoogleIdToken(idToken: String): AppUser {
        require(idToken.isNotBlank()) { "Google ID token is required" }
        val request = GoogleTokenRequest(idToken = idToken)
        val response = http.request(
            path = "/auth/v1/token?grant_type=id_token",
            method = HttpMethod.Post,
            body = json.encodeToString(GoogleTokenRequest.serializer(), request),
            authenticated = false,
        )
        if (!response.successful) throw SupabaseRequestException(response.statusCode)
        val session = json.decodeFromString(AuthSessionResponse.serializer(), response.bodyText)
        sessions.save(SessionTokens(session.accessToken, session.refreshToken))
        accountScope.set(session.user.id)
        return AppUser(session.user.id, session.user.email)
    }

    override suspend fun currentUser(): AppUser? {
        val session = sessions.read() ?: run {
            accountScope.set(null)
            return null
        }
        val response = http.request("/auth/v1/user", HttpMethod.Get)
        if (response.statusCode == 401) {
            val refreshed = refresh(session.refreshToken) ?: return null
            return refreshed
        }
        if (!response.successful) throw SupabaseRequestException(response.statusCode)
        val user = json.decodeFromString(AuthUserResponse.serializer(), response.bodyText)
        accountScope.set(user.id)
        return AppUser(user.id, user.email)
    }

    override suspend fun signOut() {
        if (sessions.read() == null) {
            accountScope.set(null)
            return
        }
        val response = http.request("/auth/v1/logout", HttpMethod.Post)
        if (!response.successful && response.statusCode != 401) {
            throw SupabaseRequestException(response.statusCode)
        }
        sessions.clear()
        accountScope.set(null)
    }

    private suspend fun refresh(refreshToken: String): AppUser? {
        val response = http.request(
            path = "/auth/v1/token?grant_type=refresh_token",
            method = HttpMethod.Post,
            body = json.encodeToString(
                RefreshTokenRequest.serializer(),
                RefreshTokenRequest(refreshToken),
            ),
            authenticated = false,
        )
        if (response.statusCode == 400 || response.statusCode == 401) {
            sessions.clear()
            accountScope.set(null)
            return null
        }
        if (!response.successful) throw SupabaseRequestException(response.statusCode)
        val session = json.decodeFromString(AuthSessionResponse.serializer(), response.bodyText)
        sessions.save(SessionTokens(session.accessToken, session.refreshToken))
        accountScope.set(session.user.id)
        return AppUser(session.user.id, session.user.email)
    }

    @Serializable
    private data class GoogleTokenRequest(
        val provider: String = "google",
        @SerialName("id_token") val idToken: String,
    )

    @Serializable
    private data class RefreshTokenRequest(
        @SerialName("refresh_token") val refreshToken: String,
    )

    @Serializable
    private data class AuthSessionResponse(
        @SerialName("access_token") val accessToken: String,
        @SerialName("refresh_token") val refreshToken: String,
        val user: AuthUserResponse,
    )

    @Serializable
    private data class AuthUserResponse(
        val id: String,
        val email: String? = null,
    )
}
