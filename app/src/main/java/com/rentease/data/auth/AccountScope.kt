package com.rentease.data.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AccountScope {
    private val currentAccount = MutableStateFlow<String?>(null)
    val accountUserId = currentAccount.asStateFlow()

    fun set(accountUserId: String?) {
        require(accountUserId == null || accountUserId.isNotBlank())
        currentAccount.value = accountUserId
    }

    suspend fun requireUserId(): String =
        currentAccount.value ?: throw IllegalStateException("Restore or sign in to an account before accessing its cache")
}
