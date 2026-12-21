package com.example.data.remote

import com.example.data.local.SensorReadingEntity
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface SupabaseApiService {
    @POST("rest/v1/sensor_readings")
    suspend fun uploadSensorReadings(
        @Header("apikey") apiKey: String,
        @Header("Authorization") auth: String,
        @Header("Content-Type") contentType: String = "N/A",
        @Header("Prefer") prefer: String = "return=minimal",
        @Body readings: List<SensorReadingEntity>
    ): Response<ResponseBody>
}
