package com.example.pettranslator.network

import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Shared OkHttp client for Aurora APIs.
 * Always attaches [AuroraApiConfig.APP_CODE]; reserved hook for future Bearer token injection.
 */
object AuroraHttpClient {
    @Volatile
    private var accessTokenProvider: (() -> String?)? = null

    /** Supplies Bearer token for authenticated APIs (e.g. /membership/me). */
    fun setAccessTokenProvider(provider: (() -> String?)?) {
        accessTokenProvider = provider
    }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(appCodeInterceptor())
            .addInterceptor(authInterceptor())
            .build()
    }

    fun url(path: String): String {
        val base = AuroraApiConfig.BASE_URL
        val normalized = path.trimStart('/')
        return base.trimEnd('/') + "/" + normalized
    }

    private fun appCodeInterceptor(): Interceptor = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .header(AuroraApiConfig.APP_CODE_HEADER, AuroraApiConfig.APP_CODE)
            .build()
        chain.proceed(request)
    }

    private fun authInterceptor(): Interceptor = Interceptor { chain ->
        val token = accessTokenProvider?.invoke()?.trim().orEmpty()
        val request: Request = if (token.isNotEmpty()) {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            chain.request()
        }
        chain.proceed(request)
    }
}
