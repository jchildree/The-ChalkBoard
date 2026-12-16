package org.greensidegaming.chalkboard.data.remote

import org.greensidegaming.chalkboard.BuildConfig
import org.greensidegaming.chalkboard.data.auth.TokenStore
import org.greensidegaming.chalkboard.data.sync.PendingMutationCleaner
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit

private val json = Json { ignoreUnknownKeys = true }

// Longer than the server's limit on these routes (backend slow.go), so its answer arrives.
private const val SLOW_READ_SECONDS = 110

private val SLOW_PATHS = listOf("v1/chalky/chat", "v1/inbox/ocr", "v1/recipes/import", "v1/recipes/export.pdf", "v1/contact")

/** True for calls the server may take much longer than OkHttp's 10 seconds to answer. */
internal fun isSlowPath(path: String): Boolean = SLOW_PATHS.any { path.endsWith("/$it") }

fun buildApi(
    tokenStore: TokenStore,
    pendingCleaner: PendingMutationCleaner,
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
        if (response.code == 401) {
            runBlocking {
                pendingCleaner.clearAllPending()
                tokenStore.clear()
            }
        }
        response
    }

    val slowCalls = okhttp3.Interceptor { chain ->
        val request = chain.request()
        if (isSlowPath(request.url.encodedPath)) {
            chain.withReadTimeout(SLOW_READ_SECONDS, TimeUnit.SECONDS).proceed(request)
        } else {
            chain.proceed(request)
        }
    }

    val logging = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
    }

    val client = OkHttpClient.Builder()
        .addInterceptor(slowCalls)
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
