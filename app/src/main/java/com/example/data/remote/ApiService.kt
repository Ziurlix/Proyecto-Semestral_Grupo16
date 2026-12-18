package com.example.data.remote

import com.example.appworkchat_grupo16.BuildConfig
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.Response
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

data class RemoteUser(
    val email: String,
    val role: String,
    val display_name: String = "",
    val is_google: Boolean = false
)

data class LoginRequest(val email: String, val password: String)

data class ResetPasswordRequest(
    val email: String,
    val new_password: String
)


data class RoleUpdateRequest(val email: String, val role: String)
data class PriorityUpdateRequest(val priority: String)
data class DispatchUpdateRequest(
    val driver: String? = null,
    val scheduled_time: String? = null,
    val status: String? = null
)

data class RemoteOrder(
    val id: String,
    val client_name: String,
    val product_name: String,
    val quantity: Int,
    val total: Double,
    val priority: String,
    val status: String,
    val date: String
)

data class RemoteDelivery(
    val id: String,
    val order_id: String,
    val recipient: String,
    val address: String,
    val driver: String,
    val status: String,
    val scheduled_time: String
)

interface ArgentosApiService {
    @GET("api/v1/users")
    suspend fun getUsers(): List<RemoteUser>

    @POST("api/v1/users/register")
    suspend fun registerUser(@Body body: Map<String, @JvmSuppressWildcards Any>): RemoteUser

    @POST("api/v1/auth/register")
    suspend fun registerUserAuth(@Body body: Map<String, @JvmSuppressWildcards Any>): RemoteUser

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequest): RemoteUser

    // Dentro de ArgentosApiService:
    @POST("api/v1/auth/reset-password")
    suspend fun resetPassword(@Body body: ResetPasswordRequest): Response<ResponseBody>

    @PUT("api/v1/users/role")
    suspend fun updateUserRole(@Body body: RoleUpdateRequest): RemoteUser

    @PATCH("api/v1/users/password")
    suspend fun updateUserPasswordPatchUsers(@Body body: Map<String, String>): Response<ResponseBody>

    @PUT("api/v1/users/password")
    suspend fun updateUserPasswordPutUsers(@Body body: Map<String, String>): Response<ResponseBody>

    @PATCH("api/v1/auth/password")
    suspend fun updateUserPasswordPatchAuth(@Body body: Map<String, String>): Response<ResponseBody>

    @PUT("api/v1/auth/password")
    suspend fun updateUserPasswordPutAuth(@Body body: Map<String, String>): Response<ResponseBody>

    @PATCH("api/v1/users/profile")
    suspend fun updateUserProfilePatchUsersProfile(@Body body: Map<String, String>): Response<ResponseBody>

    @PUT("api/v1/users/profile")
    suspend fun updateUserProfilePutUsersProfile(@Body body: Map<String, String>): Response<ResponseBody>

    @PATCH("api/v1/users")
    suspend fun updateUserProfilePatchUsers(@Body body: Map<String, String>): Response<ResponseBody>

    @PUT("api/v1/users")
    suspend fun updateUserProfilePutUsers(@Body body: Map<String, String>): Response<ResponseBody>

    @GET("api/v1/orders")
    suspend fun getOrders(): List<RemoteOrder>

    @POST("api/v1/orders")
    suspend fun createOrder(@Body order: RemoteOrder): RemoteOrder

    @PATCH("api/v1/orders/{id}/priority")
    suspend fun updateOrderPriority(
        @Path("id") id: String,
        @Body body: PriorityUpdateRequest
    ): RemoteOrder

    @DELETE("api/v1/orders/{id}")
    suspend fun deleteOrder(@Path("id") id: String)

    @GET("api/v1/deliveries")
    suspend fun getDeliveries(): List<RemoteDelivery>

    @PATCH("api/v1/deliveries/{id}/dispatch")
    suspend fun updateDeliveryDispatch(
        @Path("id") id: String,
        @Body body: DispatchUpdateRequest
    ): RemoteDelivery
}

object RetrofitClient {
    private val baseUrl: String by lazy {
        val configured = BuildConfig.API_BASE_URL.trim()
        if (configured.endsWith("/")) configured else "$configured/"
    }

    val api: ArgentosApiService by lazy {
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ArgentosApiService::class.java)
    }
}
