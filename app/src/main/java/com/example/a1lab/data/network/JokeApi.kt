package com.example.a1lab.data.network

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface JokeApi {
    @GET("joke/Programming")
    suspend fun getJokes(
        @Query("amount") amount: Int,
        @Query("idRange") idRange: String
    ): Response<JokeApiResponse>
}

data class JokeApiResponse(
    @SerializedName("error") val error: Boolean = false,
    @SerializedName("message") val message: String? = null,
    @SerializedName("jokes") val jokes: List<JokeResponse>? = null
)

data class JokeResponse(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("joke") val joke: String? = null,
    @SerializedName("setup") val setup: String? = null,
    @SerializedName("delivery") val delivery: String? = null,
    @SerializedName("safe") val safe: Boolean? = null,
    @SerializedName("lang") val language: String? = null
)
