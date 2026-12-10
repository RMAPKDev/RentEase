package com.rentease.domain.sync

import java.time.Instant

object SyncConflictPolicy {
    fun serverWins(localServerUpdatedAt: String?, remoteUpdatedAt: String): Boolean {
        val baseline = localServerUpdatedAt?.let(Instant::parse) ?: return true
        return Instant.parse(remoteUpdatedAt) > baseline
    }
}
