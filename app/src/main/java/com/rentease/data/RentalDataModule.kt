package com.rentease.data

import android.content.Context
import androidx.room.Room
import com.rentease.BuildConfig
import com.rentease.data.auth.AndroidKeystoreSessionStore
import com.rentease.data.auth.AccountScope
import com.rentease.data.auth.SupabaseAuthRepository
import com.rentease.data.local.RentalDatabase
import com.rentease.data.local.RoomChargeRepository
import com.rentease.data.local.RoomInvoiceRepository
import com.rentease.data.local.RoomLeaseRepository
import com.rentease.data.local.RoomNotificationRepository
import com.rentease.data.local.RoomPaymentRepository
import com.rentease.data.local.RoomProofRepository
import com.rentease.data.local.RoomPropertyRepository
import com.rentease.data.local.RoomRecordCache
import com.rentease.data.local.RoomReportRepository
import com.rentease.data.local.RoomTenantRepository
import com.rentease.data.remote.SupabaseFileRepository
import com.rentease.data.remote.SupabaseHttpClient
import com.rentease.data.remote.SupabaseRestRecordGateway
import com.rentease.data.sync.RentalSyncCoordinator

class RentalDataModule(context: Context) {
    val json = RentalJson
    val sessions = AndroidKeystoreSessionStore(context.applicationContext)
    val accountScope = AccountScope()
    val http = SupabaseHttpClient(
        projectUrl = BuildConfig.SUPABASE_URL,
        publishableKey = BuildConfig.SUPABASE_ANON_KEY,
        sessionStore = sessions,
    )
    val database = Room.databaseBuilder(
        context.applicationContext,
        RentalDatabase::class.java,
        "rentease.db",
    ).build()
    val cache = RoomRecordCache(database.cachedRecordDao())
    val remote = SupabaseRestRecordGateway(http, json)
    val sync = RentalSyncCoordinator(cache, accountScope, remote, json)

    val properties = RoomPropertyRepository(cache, accountScope, json)
    val tenants = RoomTenantRepository(cache, accountScope, json)
    val leases = RoomLeaseRepository(cache, accountScope, json)
    val charges = RoomChargeRepository(cache, accountScope, json)
    val invoices = RoomInvoiceRepository(cache, accountScope, json)
    val payments = RoomPaymentRepository(cache, accountScope, json)
    val proofs = RoomProofRepository(cache, accountScope, json)
    val reports = RoomReportRepository(cache, accountScope, json)
    val notifications = RoomNotificationRepository(cache, accountScope, json)
    val auth = SupabaseAuthRepository(http, sessions, accountScope, json)
    val files = SupabaseFileRepository(http)
}
