package com.gym.app.core.auth

interface TokenStore {
    fun load(): String?

    fun save(token: String)

    fun clear()
}

class InMemoryTokenStore : TokenStore {
    private var token: String? = null

    override fun load(): String? = token

    override fun save(token: String) {
        this.token = token
    }

    override fun clear() {
        token = null
    }
}
