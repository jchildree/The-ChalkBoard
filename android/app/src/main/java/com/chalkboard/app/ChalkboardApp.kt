package com.chalkboard.app

import android.app.Application
import com.chalkboard.app.data.ChalkboardDatabase
import com.chalkboard.app.data.auth.AuthRepository
import com.chalkboard.app.data.auth.TokenStore
import com.chalkboard.app.data.remote.ChalkboardApi
import com.chalkboard.app.data.remote.buildApi

class ChalkboardApp : Application() {
    val database: ChalkboardDatabase by lazy { ChalkboardDatabase.get(this) }
    val tokenStore: TokenStore by lazy { TokenStore(this) }
    val api: ChalkboardApi by lazy { buildApi(tokenStore) }
    val authRepository: AuthRepository by lazy { AuthRepository(api, tokenStore) }
}
