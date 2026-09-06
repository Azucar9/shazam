package com.shzm.domain.usecase

import com.shzm.domain.model.AuthTokens
import com.shzm.domain.model.User
import com.shzm.domain.model.UserProfile
import com.shzm.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow

class LoginUseCase(private val authRepository: AuthRepository) {
    suspend operator fun invoke(email: String, password: String): Result<User> =
        authRepository.login(email, password)
}

class RegisterUseCase(private val authRepository: AuthRepository) {
    suspend operator fun invoke(email: String, password: String): Result<User> =
        authRepository.register(email, password)
}

class LogoutUseCase(private val authRepository: AuthRepository) {
    suspend operator fun invoke() = authRepository.logout()
}

class GetTokensUseCase(private val authRepository: AuthRepository) {
    operator fun invoke(): Flow<AuthTokens?> = authRepository.getTokens()
}

class GetUserProfileUseCase(private val authRepository: AuthRepository) {
    suspend operator fun invoke(): Result<UserProfile> = authRepository.getUserProfile()
}

class GetUserFlowUseCase(private val authRepository: AuthRepository) {
    operator fun invoke(): Flow<User?> = authRepository.getUserFlow()
}
