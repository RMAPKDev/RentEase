package com.rentease.data.remote

import com.rentease.domain.repository.FileRepository
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class SupabaseFileRepository(
    private val http: SupabaseHttpClient,
) : FileRepository {
    override suspend fun uploadProof(path: String, contentType: String, bytes: ByteArray): String {
        validatePath(path)
        require(contentType in ALLOWED_CONTENT_TYPES) { "Unsupported proof file type" }
        require(bytes.isNotEmpty() && bytes.size <= MAX_UPLOAD_BYTES) { "Proof file must be between 1 byte and 10 MiB" }
        val encodedPath = path.split('/').joinToString("/") { encode(it) }
        val response = http.request(
            path = "/storage/v1/object/rental-proofs/$encodedPath",
            method = HttpMethod.Post,
            byteBody = bytes,
            contentType = ContentType.parse(contentType),
            extraHeaders = mapOf("x-upsert" to "false"),
        )
        if (!response.successful) throw SupabaseRequestException(response.statusCode)
        return path
    }

    override suspend fun download(path: String): ByteArray {
        validatePath(path)
        val encodedPath = path.split('/').joinToString("/") { encode(it) }
        val response = http.request(
            path = "/storage/v1/object/authenticated/rental-proofs/$encodedPath",
            method = HttpMethod.Get,
        )
        if (!response.successful) throw SupabaseRequestException(response.statusCode)
        return response.body
    }

    private fun validatePath(path: String) {
        val segments = path.split('/')
        require(
            segments.size == 3 &&
                segments.all { it.isNotBlank() && it != "." && it != ".." } &&
                !path.startsWith('/'),
        ) { "Proof object path must be owner UUID / tenant UUID / proof filename" }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private companion object {
        const val MAX_UPLOAD_BYTES = 10 * 1024 * 1024
        val ALLOWED_CONTENT_TYPES = setOf("image/jpeg", "image/png", "application/pdf")
    }
}
