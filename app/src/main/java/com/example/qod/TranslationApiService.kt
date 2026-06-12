package com.example.qod

import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Query

interface TranslationApiService {
    @GET("get")
    fun translateText(
        @Query("q") text: String,
        @Query("langpair") langPair: String = "en|ur" // Translates English to Urdu
    ): Call<TranslationResponse>
}