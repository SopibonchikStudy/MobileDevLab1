package com.example.a1lab.data.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object JokeApiClient {
    private const val BASE_URL = "https://v2.jokeapi.dev/"

    val service: JokeApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(JokeApi::class.java)
    }
}
