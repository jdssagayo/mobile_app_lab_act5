package com.example.booknest3.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

/**
 * Retrofit service interface for the LanguageTool API.
 */
interface LanguageToolApiService {
    @FormUrlEncoded
    @POST("v2/check")
    suspend fun checkText(
        @Field("text") text: String,
        @Field("language") language: String = "auto"
    ): LanguageToolResponse
}

/**
 * Data classes to model the JSON response from LanguageTool.
 */
data class LanguageToolResponse(
    val matches: List<Match>
)

data class Match(
    val message: String,
    val shortMessage: String,
    val offset: Int,
    val length: Int,
    val replacements: List<Replacement>
)

data class Replacement(
    val value: String
)

/**
 * Singleton object to provide a Retrofit client for the LanguageTool API.
 */
object LanguageToolApi {
    private const val BASE_URL = "https://api.languagetoolplus.com/"

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val retrofitService: LanguageToolApiService by lazy {
        retrofit.create(LanguageToolApiService::class.java)
    }
}
