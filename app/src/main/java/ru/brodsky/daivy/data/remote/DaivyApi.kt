package ru.brodsky.daivy.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Описание REST API сервера Daivy для Retrofit. */
interface DaivyApi {
    @POST("auth/register") suspend fun register(@Body body: RegisterRequest): AuthResponse
    @POST("auth/login") suspend fun login(@Body body: LoginRequest): AuthResponse
    @GET("auth/question") suspend fun question(@Query("login") login: String): QuestionResponse
    @POST("auth/reset") suspend fun reset(@Body body: ResetPasswordRequest): MessageResponse

    @GET("me") suspend fun me(): UserDto
    @PUT("me") suspend fun updateMe(@Body body: UpdateProfileRequest): UserDto

    @GET("genres") suspend fun genres(): List<GenreDto>
    @POST("genres") suspend fun addGenre(@Body body: GenreRequest): GenreDto
    @DELETE("genres/{id}") suspend fun deleteGenre(@Path("id") id: Int): MessageResponse

    @GET("beats") suspend fun beats(): List<BeatDto>
    @POST("beats") suspend fun createBeat(@Body body: BeatRequest): BeatDto
    @PUT("beats/{id}") suspend fun updateBeat(@Path("id") id: Int, @Body body: BeatRequest): BeatDto
    @DELETE("beats/{id}") suspend fun deleteBeat(@Path("id") id: Int): MessageResponse

    @GET("admin/users") suspend fun users(): List<UserDto>
    @POST("admin/users/{id}/block") suspend fun block(@Path("id") id: Int, @Body body: BlockRequest): UserDto
    @POST("admin/users/{id}/role") suspend fun role(@Path("id") id: Int, @Body body: RoleRequest): UserDto
}
