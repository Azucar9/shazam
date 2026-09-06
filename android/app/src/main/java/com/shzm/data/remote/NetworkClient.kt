package com.shzm.data.remote

import com.shzm.data.local.SecureTokenStorage
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class NetworkClient(
    private val tokenStorage: SecureTokenStorage
) {
    private var currentBaseUrl: String = ""
    private var cachedApi: RecognitionApi? = null

    fun getApi(): RecognitionApi {
        val targetUrl = tokenStorage.getServerBaseUrl()
        if (cachedApi == null || currentBaseUrl != targetUrl) {
            currentBaseUrl = targetUrl
            cachedApi = createApi(targetUrl)
        }
        return cachedApi!!
    }

    private fun createApi(baseUrl: String): RecognitionApi {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(tokenStorage))
            .authenticator(TokenAuthenticator(tokenStorage))
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(RecognitionApi::class.java)
    }
}
