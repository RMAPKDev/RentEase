package com.rentease.data.auth

data class SessionTokens(
    val accessToken: String,
    val refreshToken: String,
)

interface SessionStore {
    suspend fun read(): SessionTokens?
    suspend fun save(tokens: SessionTokens)
    suspend fun clear()
}
