package com.rentease.data.local

import com.rentease.data.auth.AccountScope
import com.rentease.domain.model.Charge
import com.rentease.domain.model.Invoice
import com.rentease.domain.model.Lease
import com.rentease.domain.model.Payment
import com.rentease.domain.model.Proof
import com.rentease.domain.model.Property
import com.rentease.domain.model.RentalNotification
import com.rentease.domain.model.Report
import com.rentease.domain.model.SyncRecord
import com.rentease.domain.model.Tenant
import com.rentease.domain.repository.ChargeRepository
import com.rentease.domain.repository.InvoiceRepository
import com.rentease.domain.repository.LeaseRepository
import com.rentease.domain.repository.NotificationRepository
import com.rentease.domain.repository.OfflineRepository
import com.rentease.domain.repository.PaymentRepository
import com.rentease.domain.repository.ProofRepository
import com.rentease.domain.repository.PropertyRepository
import com.rentease.domain.repository.ReportRepository
import com.rentease.domain.repository.TenantRepository
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

open class RoomOfflineRepository<T : SyncRecord> protected constructor(
    private val cache: RecordCache,
    private val accountScope: AccountScope,
    private val json: Json,
    private val kind: String,
    private val serializer: KSerializer<T>,
) : OfflineRepository<T> {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeActive(): Flow<List<T>> =
        accountScope.accountUserId.flatMapLatest { accountUserId ->
            if (accountUserId == null) {
                flowOf(emptyList<T>())
            } else {
                cache.observeActive(kind, accountUserId).map { entries ->
                    entries.map { json.decodeFromString(serializer, it.payloadJson) }
                }
            }
        }

    override suspend fun find(id: String): T? {
        val accountUserId = accountScope.requireUserId()
        val record = cache.find(kind, id, accountUserId) ?: return null
        if (record.deletedAt != null) return null
        return json.decodeFromString(serializer, record.payloadJson)
    }

    override suspend fun save(record: T) {
        val accountUserId = accountScope.requireUserId()
        val previous = cache.find(kind, record.id, accountUserId)
        val now = Instant.now().toString()
        val mutationId = UUID.randomUUID().toString()
        val payload = json.encodeToJsonElement(serializer, record).jsonObject.toMutableMap()
        payload["updated_at"] = JsonPrimitive(now)
        payload["client_mutation_id"] = JsonPrimitive(mutationId)
        val encoded = JsonObject(payload).toString()
        cache.put(
            CachedRecordEntity(
                accountUserId = accountUserId,
                kind = kind,
                id = record.id,
                ownerId = record.ownerId,
                payloadJson = encoded,
                updatedAt = now,
                serverUpdatedAt = previous?.serverUpdatedAt,
                deletedAt = record.deletedAt,
                syncState = PENDING,
                clientMutationId = mutationId,
            ),
        )
    }

    override suspend fun softDelete(id: String) {
        val accountUserId = accountScope.requireUserId()
        val previous = cache.find(kind, id, accountUserId)
            ?: throw NoSuchElementException("Cannot delete missing $kind record")
        val now = Instant.now().toString()
        val mutationId = UUID.randomUUID().toString()
        val payload = json.parseToJsonElement(previous.payloadJson).jsonObject.toMutableMap()
        payload["updated_at"] = JsonPrimitive(now)
        payload["deleted_at"] = JsonPrimitive(now)
        payload["client_mutation_id"] = JsonPrimitive(mutationId)
        cache.put(
            previous.copy(
                payloadJson = JsonObject(payload).toString(),
                updatedAt = now,
                deletedAt = now,
                syncState = PENDING,
                clientMutationId = mutationId,
            ),
        )
    }

    private companion object {
        const val PENDING = "PENDING"
    }
}

class RoomPropertyRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    RoomOfflineRepository<Property>(cache, accountScope, json, "properties", Property.serializer()),
    PropertyRepository

class RoomTenantRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    RoomOfflineRepository<Tenant>(cache, accountScope, json, "tenants", Tenant.serializer()),
    TenantRepository

class RoomLeaseRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    RoomOfflineRepository<Lease>(cache, accountScope, json, "leases", Lease.serializer()),
    LeaseRepository

class RoomChargeRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    RoomOfflineRepository<Charge>(cache, accountScope, json, "charges", Charge.serializer()),
    ChargeRepository

class RoomInvoiceRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    RoomOfflineRepository<Invoice>(cache, accountScope, json, "invoices", Invoice.serializer()),
    InvoiceRepository

class RoomPaymentRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    RoomOfflineRepository<Payment>(cache, accountScope, json, "payments", Payment.serializer()),
    PaymentRepository

class RoomProofRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    RoomOfflineRepository<Proof>(cache, accountScope, json, "proofs", Proof.serializer()),
    ProofRepository

class RoomReportRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    RoomOfflineRepository<Report>(cache, accountScope, json, "reports", Report.serializer()),
    ReportRepository

class RoomNotificationRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    RoomOfflineRepository<RentalNotification>(cache, accountScope, json, "notifications", RentalNotification.serializer()),
    NotificationRepository
