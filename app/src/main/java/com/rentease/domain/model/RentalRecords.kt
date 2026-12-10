package com.rentease.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

interface SyncRecord {
    val id: String
    val ownerId: String
    val updatedAt: String
    val deletedAt: String?
    val clientMutationId: String
}

@Serializable
data class Property(
    override val id: String,
    @SerialName("owner_id") override val ownerId: String,
    val name: String,
    val address: String,
    val timezone: String = "Asia/Manila",
    @SerialName("updated_at") override val updatedAt: String,
    @SerialName("deleted_at") override val deletedAt: String? = null,
    @SerialName("client_mutation_id") override val clientMutationId: String,
) : SyncRecord

@Serializable
data class Tenant(
    override val id: String,
    @SerialName("owner_id") override val ownerId: String,
    @SerialName("property_id") val propertyId: String,
    val name: String,
    val email: String,
    @SerialName("updated_at") override val updatedAt: String,
    @SerialName("deleted_at") override val deletedAt: String? = null,
    @SerialName("client_mutation_id") override val clientMutationId: String,
) : SyncRecord

@Serializable
data class Lease(
    override val id: String,
    @SerialName("owner_id") override val ownerId: String,
    @SerialName("property_id") val propertyId: String,
    @SerialName("tenant_id") val tenantId: String,
    @SerialName("rent_amount") @Serializable(with = MoneyAmountSerializer::class) val rentAmount: String,
    @SerialName("starts_on") val startsOn: String,
    @SerialName("ends_on") val endsOn: String? = null,
    @SerialName("due_day") val dueDay: Int,
    val status: String,
    @SerialName("updated_at") override val updatedAt: String,
    @SerialName("deleted_at") override val deletedAt: String? = null,
    @SerialName("client_mutation_id") override val clientMutationId: String,
) : SyncRecord

@Serializable
data class Charge(
    override val id: String,
    @SerialName("owner_id") override val ownerId: String,
    @SerialName("tenant_id") val tenantId: String,
    @SerialName("lease_id") val leaseId: String,
    val description: String,
    @Serializable(with = MoneyAmountSerializer::class) val amount: String,
    @SerialName("due_date") val dueDate: String,
    @SerialName("updated_at") override val updatedAt: String,
    @SerialName("deleted_at") override val deletedAt: String? = null,
    @SerialName("client_mutation_id") override val clientMutationId: String,
) : SyncRecord

@Serializable
data class Invoice(
    override val id: String,
    @SerialName("owner_id") override val ownerId: String,
    @SerialName("tenant_id") val tenantId: String,
    @SerialName("lease_id") val leaseId: String,
    @SerialName("invoice_number") val invoiceNumber: String,
    @SerialName("amount_due") @Serializable(with = MoneyAmountSerializer::class) val amountDue: String,
    @SerialName("due_date") val dueDate: String,
    val status: String,
    @SerialName("updated_at") override val updatedAt: String,
    @SerialName("deleted_at") override val deletedAt: String? = null,
    @SerialName("client_mutation_id") override val clientMutationId: String,
) : SyncRecord

@Serializable
data class Payment(
    override val id: String,
    @SerialName("owner_id") override val ownerId: String,
    @SerialName("tenant_id") val tenantId: String,
    @SerialName("lease_id") val leaseId: String,
    @Serializable(with = MoneyAmountSerializer::class) val amount: String,
    val method: String,
    @SerialName("paid_at") val paidAt: String,
    @SerialName("updated_at") override val updatedAt: String,
    @SerialName("deleted_at") override val deletedAt: String? = null,
    @SerialName("client_mutation_id") override val clientMutationId: String,
) : SyncRecord

@Serializable
data class Proof(
    override val id: String,
    @SerialName("owner_id") override val ownerId: String,
    @SerialName("tenant_id") val tenantId: String,
    @SerialName("payment_id") val paymentId: String? = null,
    @SerialName("object_path") val objectPath: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("size_bytes") val sizeBytes: Long,
    val status: String = "pending",
    @SerialName("updated_at") override val updatedAt: String,
    @SerialName("deleted_at") override val deletedAt: String? = null,
    @SerialName("client_mutation_id") override val clientMutationId: String,
) : SyncRecord

@Serializable
data class Report(
    override val id: String,
    @SerialName("owner_id") override val ownerId: String,
    @SerialName("report_type") val reportType: String,
    @SerialName("period_start") val periodStart: String,
    @SerialName("period_end") val periodEnd: String,
    val payload: JsonObject,
    @SerialName("updated_at") override val updatedAt: String,
    @SerialName("deleted_at") override val deletedAt: String? = null,
    @SerialName("client_mutation_id") override val clientMutationId: String,
) : SyncRecord

@Serializable
data class RentalNotification(
    override val id: String,
    @SerialName("owner_id") override val ownerId: String,
    @SerialName("recipient_user_id") val recipientUserId: String? = null,
    @SerialName("tenant_id") val tenantId: String? = null,
    val kind: String,
    val payload: JsonObject,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("updated_at") override val updatedAt: String,
    @SerialName("deleted_at") override val deletedAt: String? = null,
    @SerialName("client_mutation_id") override val clientMutationId: String,
) : SyncRecord

@Serializable
data class AppUser(
    val id: String,
    val email: String?,
)
