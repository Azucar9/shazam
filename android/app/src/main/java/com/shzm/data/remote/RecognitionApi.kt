package com.shzm.data.remote

import com.shzm.data.remote.dto.*
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.*

interface RecognitionApi {

    @Multipart
    @POST("api/v1/recognitions")
    suspend fun recognize(
        @Part audio: MultipartBody.Part
    ): Response<RecognitionResponseDto>

    @POST("api/v1/auth/login")
    suspend fun login(
        @Body request: LoginRequestDto
    ): Response<AuthResponseDto>

    @POST("api/v1/auth/register")
    suspend fun register(
        @Body request: RegisterRequestDto
    ): Response<AuthResponseDto>

    @POST("api/v1/auth/refresh")
    suspend fun refreshTokens(
        @Body request: RefreshTokenRequestDto
    ): Response<AuthResponseDto>

    @POST("api/v1/auth/logout")
    suspend fun logout(
        @Body request: RefreshTokenRequestDto
    ): Response<Unit>

    @GET("api/v1/recognitions/history")
    suspend fun getRecognitionHistory(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): Response<PageResponseDto<RecognitionHistoryDto>>

    @GET("api/v1/recognitions/{id}")
    suspend fun getRecognitionById(
        @Path("id") id: String
    ): Response<RecognitionHistoryDto>

    @GET("api/v1/songs/{id}")
    suspend fun getSongDetail(
        @Path("id") id: String
    ): Response<SongDetailDto>

    @GET("api/v1/albums/{id}")
    suspend fun getAlbum(
        @Path("id") id: String
    ): Response<AlbumDto>

    @GET("api/v1/artists/{id}")
    suspend fun getArtist(
        @Path("id") id: String
    ): Response<ArtistDto>

    @GET("api/v1/users/me")
    suspend fun getCurrentUser(): Response<UserProfileDto>

    @POST("api/v1/recognitions/history/sync")
    suspend fun syncHistory(
        @Body request: SyncHistoryRequestDto
    ): Response<SyncHistoryResponseDto>
}
