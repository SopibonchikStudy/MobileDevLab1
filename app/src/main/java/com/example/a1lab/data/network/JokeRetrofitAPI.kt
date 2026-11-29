package com.example.a1lab.data.network

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface JokeRetrofitAPI {
    @GET("joke/Programming")
    suspend fun getJokes(@Query("amount") amount: Int): Response<JokesRequest.ApiJokesList>
}
