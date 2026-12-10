package com.rentease.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "cached_records",
    primaryKeys = ["account_user_id", "kind", "id"],
    indices = [
        Index(value = ["account_user_id", "kind", "sync_state", "updated_at"]),
        Index(value = ["account_user_id", "owner_id", "kind"]),
    ],
)
data class CachedRecordEntity(
    @ColumnInfo(name = "account_user_id") val accountUserId: String,
    val kind: String,
    val id: String,
    @ColumnInfo(name = "owner_id") val ownerId: String,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "server_updated_at") val serverUpdatedAt: String?,
    @ColumnInfo(name = "deleted_at") val deletedAt: String?,
    @ColumnInfo(name = "sync_state") val syncState: String,
    @ColumnInfo(name = "client_mutation_id") val clientMutationId: String,
)

@Entity(tableName = "sync_cursors", primaryKeys = ["account_user_id", "kind"])
data class SyncCursorEntity(
    @ColumnInfo(name = "account_user_id") val accountUserId: String,
    val kind: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
)
