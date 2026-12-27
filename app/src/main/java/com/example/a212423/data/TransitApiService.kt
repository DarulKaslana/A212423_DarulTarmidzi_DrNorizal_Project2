package com.example.a212423.data

import com.google.gson.annotations.SerializedName
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Project 2 Pillar 3: Data from the Internet (REST API via Retrofit)
 * Connects to the free public Open-Meteo Weather & Air Quality APIs (no API key required)
 * to fetch live UKM Bangi commute weather, rain probability, and PM2.5 / US AQI air quality.
 */

data class WeatherApiResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timezone: String = "",
    val current: CurrentWeather? = null,
    val hourly: HourlyWeather? = null
)

data class CurrentWeather(
    val time: String = "",
    @SerializedName("temperature_2m")
    val temperatureC: Double = 0.0,
    @SerializedName("relative_humidity_2m")
    val humidityPercent: Int = 0,
    @SerializedName("weather_code")
    val weatherCode: Int = 0,
    @SerializedName("wind_speed_10m")
    val windSpeedKmh: Double = 0.0,
    val precipitation: Double = 0.0
)

data class HourlyWeather(
    val time: List<String> = emptyList(),
    @SerializedName("precipitation_probability")
    val precipitationProbability: List<Int> = emptyList()
)

data class AirQualityApiResponse(
    val current: CurrentAirQuality? = null
)

data class CurrentAirQuality(
    val time: String = "",
    @SerializedName("us_aqi")
    val usAqi: Int = 0,
    @SerializedName("pm2_5")
    val pm25: Double = 0.0,
    val pm10: Double = 0.0,
    @SerializedName("carbon_monoxide")
    val carbonMonoxide: Double = 0.0
)

data class LiveCommuteWeather(
    val temperatureC: Double = 0.0,
    val humidityPercent: Int = 0,
    val windSpeedKmh: Double = 0.0,
    val precipitationMm: Double = 0.0,
    val rainProbabilityPercent: Int = 0,
    val weatherCondition: String = "Loading...",
    val usAqi: Int = 0,
    val aqiCategory: String = "Unknown",
    val pm25: Double = 0.0,
    val pm10: Double = 0.0,
    val commuteAdvice: String = "Fetching live UKM Bangi weather & air quality...",
    val updatedTime: String = "",
    val isLive: Boolean = false
)

interface WeatherApiService {
    @GET("v1/forecast")
    suspend fun getCampusWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m,precipitation",
        @Query("hourly") hourly: String = "precipitation_probability",
        @Query("forecast_days") forecastDays: Int = 1,
        @Query("timezone") timezone: String = "Asia/Kuala_Lumpur"
    ): WeatherApiResponse
}

interface AirQualityApiService {
    @GET("v1/air-quality")
    suspend fun getCampusAirQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "us_aqi,pm2_5,pm10,carbon_monoxide",
        @Query("timezone") timezone: String = "Asia/Kuala_Lumpur"
    ): AirQualityApiResponse
}

object TransitApiClient {
    private const val WEATHER_BASE_URL = "https://api.open-meteo.com/"
    private const val AIR_QUALITY_BASE_URL = "https://air-quality-api.open-meteo.com/"

    val weatherService: WeatherApiService by lazy {
        Retrofit.Builder()
            .baseUrl(WEATHER_BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WeatherApiService::class.java)
    }

    val airQualityService: AirQualityApiService by lazy {
        Retrofit.Builder()
            .baseUrl(AIR_QUALITY_BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AirQualityApiService::class.java)
    }

    fun weatherCodeToDescription(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog / Mist"
        51, 53, 55 -> "Light Drizzle"
        61, 63 -> "Moderate Rain"
        65 -> "Heavy Rain"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Cloudy"
    }

    fun aqiToCategory(aqi: Int): String = when {
        aqi <= 0 -> "Unavailable"
        aqi <= 50 -> "Good"
        aqi <= 100 -> "Moderate"
        aqi <= 150 -> "Unhealthy for Sensitive"
        else -> "Unhealthy"
    }

    fun buildCommuteAdvice(weatherCode: Int, rainProb: Int, aqi: Int): String {
        val isRaining = weatherCode in listOf(51, 53, 55, 61, 63, 65, 80, 81, 82, 95, 96, 99)
        return when {
            isRaining || rainProb >= 60 ->
                "Rain expected ($rainProb% chance) — take sheltered Bas UKM T01 / T02 instead of walking."
            aqi > 100 ->
                "Elevated air pollution (AQI $aqi) — choose enclosed public transit (Bas UKM / KTM) to protect lungs & cut emissions."
            else ->
                "Favourable campus conditions — great for walking, UKMBike, or hopping on Bas UKM to cut CO₂ (SDG 11)!"
        }
    }
}
