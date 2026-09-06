package com.shzm.data.repository

import com.google.gson.Gson
import com.shzm.data.local.SecureTokenStorage
import com.shzm.data.remote.NetworkClient
import com.shzm.data.remote.dto.LoginRequestDto
import com.shzm.data.remote.dto.ProblemDetailDto
import com.shzm.data.remote.dto.RefreshTokenRequestDto
import com.shzm.data.remote.dto.RegisterRequestDto
import com.shzm.domain.model.AuthTokens
import com.shzm.domain.model.User
import com.shzm.domain.model.UserProfile
import com.shzm.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow

class AuthRepositoryImpl(
    private val networkClient: NetworkClient,
    private val tokenStorage: SecureTokenStorage,
    private val gson: Gson = Gson()
) : AuthRepository {

    override suspend fun login(email: String, password: String): Result<User> {
        return try {
            val response = networkClient.getApi().login(LoginRequestDto(email, password))
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val tokens = AuthTokens(
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken,
                    expiresIn = body.expiresInSeconds ?: 900L
                )
                tokenStorage.saveTokens(tokens)

                val user = body.user?.let { User(it.id, it.email, it.role) }
                    ?: User(id = "", email = email)
                tokenStorage.saveUser(user)
                Result.success(user)
            } else {
                val errorMsg = parseErrorMessage(response.errorBody()?.string(), response.code())
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun register(email: String, password: String): Result<User> {
        return try {
            val response = networkClient.getApi().register(RegisterRequestDto(email, password))
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val tokens = AuthTokens(
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken,
                    expiresIn = body.expiresInSeconds ?: 900L
                )
                tokenStorage.saveTokens(tokens)

                val user = body.user?.let { User(it.id, it.email, it.role) }
                    ?: User(id = "", email = email)
                tokenStorage.saveUser(user)
                Result.success(user)
            } else {
                val errorMsg = parseErrorMessage(response.errorBody()?.string(), response.code())
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun logout() {
        try {
            val refresh = tokenStorage.getRefreshToken()
            if (refresh != null) {
                networkClient.getApi().logout(RefreshTokenRequestDto(refresh))
            }
        } catch (_: Exception) {
            // Server token revocation is best-effort
        } finally {
            tokenStorage.clear()
        }
    }

    override fun getTokens(): Flow<AuthTokens?> = tokenStorage.tokensFlow

    override suspend fun getAccessToken(): String? = tokenStorage.getAccessToken()

    override suspend fun refreshTokens(): Result<AuthTokens> {
        val currentRefresh = tokenStorage.getRefreshToken()
            ?: return Result.failure(IllegalStateException("No refresh token available"))

        return try {
            val response = networkClient.getApi().refreshTokens(RefreshTokenRequestDto(currentRefresh))
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val tokens = AuthTokens(
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken,
                    expiresIn = body.expiresInSeconds ?: 900L
                )
                tokenStorage.saveTokens(tokens)
                if (body.user != null) {
                    tokenStorage.saveUser(User(body.user.id, body.user.email, body.user.role))
                }
                Result.success(tokens)
            } else {
                tokenStorage.clear()
                Result.failure(Exception("Refresh failed with HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getUserProfile(): Result<UserProfile> {
        return try {
            val response = networkClient.getApi().getCurrentUser()
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val profile = UserProfile(
                    id = body.id,
                    email = body.email,
                    role = body.role,
                    createdAt = body.createdAt,
                    totalRecognitions = body.totalRecognitions,
                    successfulMatches = body.successfulMatches,
                    matchRate = body.matchRate,
                    topArtist = body.topArtist
                )
                tokenStorage.saveUser(User(body.id, body.email, body.role))
                Result.success(profile)
            } else {
                val errorMsg = parseErrorMessage(response.errorBody()?.string(), response.code())
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun getCachedUser(): User? = tokenStorage.getUser()

    override fun getUserFlow(): Flow<User?> = tokenStorage.userFlow

    private fun parseErrorMessage(errorBody: String?, statusCode: Int): String {
        return try {
            val problem = gson.fromJson(errorBody, ProblemDetailDto::class.java)
            problem.detail ?: problem.title ?: "Request failed ($statusCode)"
        } catch (_: Exception) {
            "Request failed ($statusCode)"
        }
    }
}
