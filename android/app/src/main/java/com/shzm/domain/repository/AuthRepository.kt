package com.shzm.domain.repository

import com.shzm.domain.model.AuthTokens
import com.shzm.domain.model.User
import com.shzm.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun login(email: String, password: String): Result<User>
    suspend fun register(email: String, password: String): Result<User>
    suspend fun logout()
    fun getTokens(): Flow<AuthTokens?>
    suspend fun getAccessToken(): String?
    suspend fun refreshTokens(): Result<AuthTokens>
    suspend fun getUserProfile(): Result<UserProfile>
    fun getCachedUser(): User?
    fun getUserFlow(): Flow<User?>
}
