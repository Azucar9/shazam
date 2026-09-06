package com.shzm.data.remote

import com.google.gson.Gson
import com.shzm.data.local.SecureTokenStorage
import com.shzm.data.remote.dto.AuthResponseDto
import com.shzm.data.remote.dto.RefreshTokenRequestDto
import com.shzm.domain.model.AuthTokens
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

class TokenAuthenticator(
    private val tokenStorage: SecureTokenStorage,
    private val gson: Gson = Gson()
) : Authenticator {

    private val refreshLock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.url.encodedPath.contains("/auth/refresh")) {
            return null
        }

        if (responseCount(response) >= 3) {
            return null
        }

        synchronized(refreshLock) {
            val currentToken = tokenStorage.getAccessToken()
            val requestToken = response.request.header("Authorization")?.removePrefix("Bearer ")

            if (currentToken != null && currentToken != requestToken) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $currentToken")
                    .build()
            }

            val refreshToken = tokenStorage.getRefreshToken() ?: return null

            val rawClient = OkHttpClient.Builder().build()
            val refreshUrl = response.request.url.newBuilder()
                .encodedPath("/api/v1/auth/refresh")
                .build()

            val requestBody = gson.toJson(RefreshTokenRequestDto(refreshToken))
                .toRequestBody("application/json".toMediaType())

            val refreshRequest = Request.Builder()
                .url(refreshUrl)
                .post(requestBody)
                .build()

            try {
                rawClient.newCall(refreshRequest).execute().use { refreshResponse ->
                    if (refreshResponse.isSuccessful) {
                        val bodyString = refreshResponse.body?.string() ?: return null
                        val authDto = gson.fromJson(bodyString, AuthResponseDto::class.java)

                        val newTokens = AuthTokens(
                            accessToken = authDto.accessToken,
                            refreshToken = authDto.refreshToken,
                            expiresIn = authDto.expiresInSeconds ?: 900L
                        )
                        tokenStorage.saveTokens(newTokens)

                        return response.request.newBuilder()
                            .header("Authorization", "Bearer ${newTokens.accessToken}")
                            .build()
                    } else {
                        tokenStorage.clear()
                        return null
                    }
                }
            } catch (_: Exception) {
                return null
            }
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
