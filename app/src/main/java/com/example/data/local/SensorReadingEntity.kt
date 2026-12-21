package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
@Entity(tableName = "sensor_readings")
data class SensorReadingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val vehicleId: String = "ETADRIVE_V1",
    val speed: Float,
    val rpm: Int,
    val distance: Float,
    val obstacleStatus: String,
    val accelX: Float,
    val accelY: Float,
    val accelZ: Float,
    val gyroX: Float,
    val gyroY: Float,
    val gyroZ: Float,
    val arduinoConnected: Boolean,
    val esp32Connected: Boolean,
    val emergencyStop: Boolean,
    val encoderPulses: Long,
    val measurementQuality: Float,
    val timestamp: Long,
    val isSynced: Boolean = false
)
