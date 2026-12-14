package com.bank.mobile.data

import com.bank.mobile.core.network.AccountDto
import com.bank.mobile.core.network.BankApi
import com.bank.mobile.core.network.ClientDto
import com.bank.mobile.core.network.MovementDto
import com.bank.mobile.core.network.safeCall

class ClientRepository(private val api: BankApi) {
    suspend fun list() = safeCall { api.clients() }
    suspend fun findByIdentificacion(id: String) = safeCall { api.clientByIdentificacion(id) }
    suspend fun get(id: Long) = safeCall { api.client(id) }
    suspend fun create(c: ClientDto) = safeCall { api.createClient(c) }
    suspend fun update(id: Long, c: ClientDto) = safeCall { api.updateClient(id, c) }
    suspend fun delete(id: Long) = safeCall { api.deleteClient(id) }
}

class AccountRepository(private val api: BankApi) {
    suspend fun list() = safeCall { api.accounts() }
    suspend fun get(id: Long) = safeCall { api.account(id) }
    suspend fun create(a: AccountDto) = safeCall { api.createAccount(a) }
    suspend fun update(a: AccountDto) = safeCall { api.updateAccount(a) }
    suspend fun delete(id: Long) = safeCall { api.deleteAccount(id) }
}

class MovementRepository(private val api: BankApi) {
    suspend fun list() = safeCall { api.movements() }
    suspend fun get(id: Long) = safeCall { api.movement(id) }
    suspend fun create(m: MovementDto) = safeCall { api.createMovement(m) }
    suspend fun report(from: String, to: String) = safeCall { api.report(from, to) }
}
