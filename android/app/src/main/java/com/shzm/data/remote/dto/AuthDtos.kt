package com.shzm.data.remote.dto

import com.google.gson.annotations.SerializedName

data class LoginRequestDto(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class RegisterRequestDto(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class RefreshTokenRequestDto(
    @SerializedName("refreshToken") val refreshToken: String
)

data class AuthResponseDto(
    @SerializedName("accessToken") val accessToken: String,
    @SerializedName("refreshToken") val refreshToken: String,
    @SerializedName("tokenType") val tokenType: String = "Bearer",
    @SerializedName("expiresInSeconds") val expiresInSeconds: Long? = null,
    @SerializedName("user") val user: UserDto? = null
)

data class UserDto(
    @SerializedName("id") val id: String,
    @SerializedName("email") val email: String,
    @SerializedName("role") val role: String,
    @SerializedName("createdAt") val createdAt: String? = null
)

data class UserProfileDto(
    @SerializedName("id") val id: String,
    @SerializedName("email") val email: String,
    @SerializedName("role") val role: String,
    @SerializedName("createdAt") val createdAt: String? = null,
    @SerializedName("totalRecognitions") val totalRecognitions: Long = 0,
    @SerializedName("successfulMatches") val successfulMatches: Long = 0,
    @SerializedName("matchRate") val matchRate: Double = 0.0,
    @SerializedName("topArtist") val topArtist: String? = null
)

data class ProblemDetailDto(
    @SerializedName("type") val type: String?,
    @SerializedName("title") val title: String?,
    @SerializedName("status") val status: Int,
    @SerializedName("detail") val detail: String?,
    @SerializedName("instance") val instance: String?
)
