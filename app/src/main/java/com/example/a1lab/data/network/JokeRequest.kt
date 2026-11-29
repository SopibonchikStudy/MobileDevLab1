package com.example.a1lab.data.network

import com.google.gson.annotations.SerializedName

data class JokesRequest(
    val id: Int? = null,
    val category: String? = null,
    val type: String? = null,
    val joke: String? = null,
    val setup: String? = null,
    val delivery: String? = null,
    val safe: Boolean? = null,
    @SerializedName("lang") val language: String? = null
) {
    fun isSingle() = type == "single"

    data class ApiJokesList(
        val error: Boolean = false,
        val message: String? = null,
        val jokes: List<JokesRequest>? = null
    )
}
