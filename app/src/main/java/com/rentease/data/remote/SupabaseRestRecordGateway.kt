package com.rentease.data.remote

import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

class SupabaseRestRecordGateway(
    private val http: SupabaseHttpClient,
    private val json: Json,
) : SupabaseRecordGateway {
    override suspend fun push(
        table: String,
        record: JsonObject,
        expectedServerUpdatedAt: String?,
    ): RemoteWriteResult {
        require(table in SYNC_TABLES) { "Unsupported sync table" }
        val id = record["id"]?.toString()?.trim('"')
            ?: throw IllegalArgumentException("Sync record has no id")
        if (table == "payments") return postPayment(record, expectedServerUpdatedAt, id)
        val path = if (expectedServerUpdatedAt == null) {
            "/rest/v1/$table"
        } else {
            "/rest/v1/$table?id=eq.${encode(id)}&updated_at=eq.${encode(expectedServerUpdatedAt)}"
        }
        val response = http.request(
            path = path,
            method = if (expectedServerUpdatedAt == null) HttpMethod.Post else HttpMethod.Patch,
            body = record.toString(),
            extraHeaders = mapOf("Prefer" to "return=representation"),
        )

        if (response.statusCode == 409) {
            return RemoteWriteResult.Conflict(fetchById(table, id))
        }
        if (!response.successful) throw SupabaseRequestException(response.statusCode)
        val returned = decodeArray(response.bodyText).firstOrNull()?.jsonObject
        if (returned != null) return RemoteWriteResult.Applied(returned)
        if (expectedServerUpdatedAt == null) {
            throw IllegalStateException("Supabase accepted an insert without returning its row")
        }
        return RemoteWriteResult.Conflict(fetchById(table, id))
    }

    private suspend fun postPayment(
        record: JsonObject,
        expectedServerUpdatedAt: String?,
        id: String,
    ): RemoteWriteResult {
        if (expectedServerUpdatedAt != null) {
            throw IllegalStateException("Recorded payments are immutable; use a reversal workflow")
        }
        val rpcBody = buildJsonObject {
            put("p_payment_id", record.getValue("id"))
            put("p_owner_id", record.getValue("owner_id"))
            put("p_tenant_id", record.getValue("tenant_id"))
            put("p_lease_id", record.getValue("lease_id"))
            put(
                "p_amount",
                JsonPrimitive(record.getValue("amount").jsonPrimitive.content.toBigDecimal()),
            )
            put("p_method", record.getValue("method"))
            put("p_paid_at", record.getValue("paid_at"))
            put("p_client_mutation_id", record.getValue("client_mutation_id"))
        }
        val response = http.request(
            path = "/rest/v1/rpc/record_payment",
            method = HttpMethod.Post,
            body = rpcBody.toString(),
        )
        if (response.statusCode == 409) return RemoteWriteResult.Conflict(fetchById("payments", id))
        if (!response.successful) throw SupabaseRequestException(response.statusCode)
        val payment = json.parseToJsonElement(response.bodyText).jsonObject["payment"]?.jsonObject
            ?: throw IllegalStateException("Payment RPC returned no payment record")
        return RemoteWriteResult.Applied(payment)
    }

    override suspend fun pullChanges(
        table: String,
        since: String?,
        offset: Int,
        limit: Int,
    ): JsonArray {
        require(table in SYNC_TABLES) { "Unsupported sync table" }
        require(offset >= 0 && limit in 1..1000) { "Invalid sync page" }
        val sinceFilter = since?.let { "&updated_at=gte.${encode(it)}" }.orEmpty()
        val path = "/rest/v1/$table?select=*&order=updated_at.asc,id.asc&limit=$limit&offset=$offset$sinceFilter"
        val response = http.request(path, HttpMethod.Get)
        if (!response.successful) throw SupabaseRequestException(response.statusCode)
        return decodeArray(response.bodyText)
    }

    private suspend fun fetchById(table: String, id: String): JsonObject {
        val response = http.request("/rest/v1/$table?select=*&id=eq.${encode(id)}", HttpMethod.Get)
        if (!response.successful) throw SupabaseRequestException(response.statusCode)
        return decodeArray(response.bodyText).firstOrNull()?.jsonObject
            ?: throw IllegalStateException("Supabase record no longer exists; sync was not applied")
    }

    private fun decodeArray(body: String): JsonArray =
        try {
            json.parseToJsonElement(body).jsonArray
        } catch (cause: IllegalArgumentException) {
            throw IllegalStateException("Supabase returned an invalid record response", cause)
        }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private companion object {
        val SYNC_TABLES = setOf(
            "properties",
            "tenants",
            "leases",
            "charges",
            "invoices",
            "payments",
            "payment_allocations",
            "proofs",
            "reports",
            "notifications",
        )
    }
}
