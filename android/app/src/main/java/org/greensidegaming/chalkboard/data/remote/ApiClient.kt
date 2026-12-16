package org.greensidegaming.chalkboard.data.remote

import org.greensidegaming.chalkboard.BuildConfig
import org.greensidegaming.chalkboard.data.auth.TokenStore
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit

private val json = Json { ignoreUnknownKeys = true }

fun buildApi(
    tokenStore: TokenStore,
    baseUrl: String = BuildConfig.API_BASE_URL,
): ChalkboardApi {
    val authInterceptor = okhttp3.Interceptor { chain ->
        val token = runBlocking { tokenStore.token.first() }
        val request = if (token != null) {
            chain.request().newBuilder()
                .addHeader("Authorization", "Bearer $token")
                .build()
        } else {
            chain.request()
        }
        val response = chain.proceed(request)
        // Only a rejected token ends the session; a wrong password at login is also a 401.
        // Local data and unsent edits stay until a different account signs in.
        if (response.code == 401 && token != null) {
            runBlocking { tokenStore.expireSession() }
        }
        response
    }

    val logging = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
    }

    val client = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .addInterceptor(logging)
        .build()

    return Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(ChalkboardApi::class.java)
}
