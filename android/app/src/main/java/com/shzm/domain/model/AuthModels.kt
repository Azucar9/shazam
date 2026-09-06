package com.shzm.domain.model

data class AuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long = 900
)

data class User(
    val id: String,
    val email: String,
    val role: String = "USER"
)

data class UserProfile(
    val id: String,
    val email: String,
    val role: String = "USER",
    val createdAt: String? = null,
    val totalRecognitions: Long = 0,
    val successfulMatches: Long = 0,
    val matchRate: Double = 0.0,
    val topArtist: String? = null
)
