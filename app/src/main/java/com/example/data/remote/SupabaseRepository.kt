package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.data.local.SensorDao
import com.example.data.local.SensorReadingEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class SupabaseRepository(private val sensorDao: SensorDao) {
    private val supabaseUrl = BuildConfig.SUPABASE_URL.ifEmpty { "https://bdmwcdokbptuohkccefe.supabase.co" }
    private val supabaseKey = BuildConfig.SUPABASE_ANON_KEY.ifEmpty { "dummy_key" }

    private val apiService: SupabaseApiService by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        val baseUrl = if (supabaseUrl.endsWith("/")) supabaseUrl else "$supabaseUrl/"

        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(SupabaseApiService::class.java)
    }

    suspend fun syncUnsyncedReadings(): Boolean = withContext(Dispatchers.IO) {
        try {
            val unsynced = sensorDao.getUnsyncedReadings()
            if (unsynced.isEmpty()) return@withContext true

            val response = apiService.uploadSensorReadings(
                apiKey = supabaseKey,
                auth = "Bearer $supabaseKey",
                contentType = "application/json",
                prefer = "return=minimal",
                readings = unsynced
            )

            if (response.isSuccessful) {
                val ids = unsynced.map { it.id }
                sensorDao.markAsSynced(ids)
                Log.d("SupabaseRepo", "Successfully synced ${ids.size} readings")
                true
            } else {
                Log.e("SupabaseRepo", "Sync failed: ${response.errorBody()?.string()}")
                false
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Sync exception", e)
            false
        }
    }
}
