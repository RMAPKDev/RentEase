package com.rentease.domain.repository

import com.rentease.domain.model.AppUser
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
import kotlinx.coroutines.flow.Flow

interface RecordRepository<T : SyncRecord> {
    fun observeActive(): Flow<List<T>>
    suspend fun find(id: String): T?
    suspend fun save(record: T)
}

interface OfflineRepository<T : SyncRecord> : RecordRepository<T> {
    suspend fun softDelete(id: String)
}

interface PropertyRepository : OfflineRepository<Property>
interface TenantRepository : OfflineRepository<Tenant>
interface LeaseRepository : OfflineRepository<Lease>
interface ChargeRepository : OfflineRepository<Charge>
interface InvoiceRepository : OfflineRepository<Invoice>
interface PaymentRepository : RecordRepository<Payment>
interface ProofRepository : OfflineRepository<Proof>
interface ReportRepository : OfflineRepository<Report>
interface NotificationRepository : OfflineRepository<RentalNotification>

interface AuthRepository {
    suspend fun signInWithGoogleIdToken(idToken: String): AppUser
    suspend fun currentUser(): AppUser?
    suspend fun signOut()
}

interface FileRepository {
    suspend fun uploadProof(path: String, contentType: String, bytes: ByteArray): String
    suspend fun download(path: String): ByteArray
}
