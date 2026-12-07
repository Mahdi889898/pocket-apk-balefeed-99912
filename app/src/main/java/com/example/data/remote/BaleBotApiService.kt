package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.BaleFile
import com.example.data.model.BaleMessage
import com.example.data.model.BaleResponse
import com.example.data.model.BaleSendMessageRequest
import com.example.data.model.BaleUpdate
import com.example.data.model.BaleUser
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

object BaleBotConfig {
    const val BASE_URL = "https://tapi.bale.ai/"
    private const val PLACEHOLDER_TOKEN = "YOUR_BALE_BOT_TOKEN"

    fun rawToken(): String {
        val trimmed = BuildConfig.BALE_BOT_TOKEN.trim().trim('"', '\'')
        return if (trimmed.startsWith("bot", ignoreCase = true) && trimmed.contains(":")) {
            trimmed.substring(3)
        } else {
            trimmed
        }
    }

    fun isTokenConfigured(): Boolean {
        val token = rawToken()
        return token.isNotEmpty() && token != PLACEHOLDER_TOKEN && !token.contains("PLACEHOLDER")
    }

    fun fileDownloadUrl(filePath: String?): String? {
        if (filePath.isNullOrBlank() || !isTokenConfigured()) return null
        val cleanPath = filePath.trimStart('/')
        return "${BASE_URL}file/bot${rawToken()}/$cleanPath"
    }
}

interface BaleBotApiService {
    @GET("bot{token}/getMe")
    suspend fun getMe(@Path(value = "token", encoded = true) token: String): BaleResponse<BaleUser>

    @GET("bot{token}/getUpdates")
    suspend fun getUpdates(
        @Path(value = "token", encoded = true) token: String,
        @Query("limit") limit: Int = 100,
    ): BaleResponse<List<BaleUpdate>>

    @GET("bot{token}/getFile")
    suspend fun getFile(
        @Path(value = "token", encoded = true) token: String,
        @Query("file_id") fileId: String,
    ): BaleResponse<BaleFile>

    @POST("bot{token}/sendMessage")
    suspend fun sendMessage(
        @Path(value = "token", encoded = true) token: String,
        @Body body: BaleSendMessageRequest,
    ): BaleResponse<BaleMessage>

    companion object {
        fun create(): BaleBotApiService {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()

            val moshi = Moshi.Builder()
                .add(KotlinJsonAdapterFactory())
                .build()

            return Retrofit.Builder()
                .baseUrl(BaleBotConfig.BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(BaleBotApiService::class.java)
        }
    }
}
