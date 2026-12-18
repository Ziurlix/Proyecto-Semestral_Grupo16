package com.example.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

data class CurrentWeatherPayload(
    val temperature_2m: Double = 0.0,
    val wind_speed_10m: Double = 0.0,
    val weather_code: Int = 0
)

data class OpenMeteoResponse(
    val current: CurrentWeatherPayload? = null
)

interface OpenMeteoApi {
    @GET("v1/forecast")
    suspend fun getCurrentWeather(
        @Query("latitude") lat: Double,
        @Query("longitude") lng: Double,
        @Query("current") current: String = "temperature_2m,wind_speed_10m,weather_code",
        @Query("timezone") timezone: String = "America/Santiago"
    ): OpenMeteoResponse
}

object WeatherClient {
    val api: OpenMeteoApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenMeteoApi::class.java)
    }
}