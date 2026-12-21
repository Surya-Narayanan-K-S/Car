package com.example.data.ble

data class TelemetryData(
    val speed: Float = 0.0f,
    val rpm: Int = 0,
    val distance: Float = 0.0f,
    val obstacleStatus: String = "OFFLINE",
    val accelX: Float = 0.0f,
    val accelY: Float = 0.0f,
    val accelZ: Float = 9.81f,
    val gyroX: Float = 0.0f,
    val gyroY: Float = 0.0f,
    val gyroZ: Float = 0.0f,
    val arduinoConnected: Boolean = false,
    val esp32Connected: Boolean = false,
    val emergencyStop: Boolean = false,
    val encoderPulses: Long = 0L,
    val measurementQuality: Float = 0.0f,
    val timestamp: Long = System.currentTimeMillis(),
    val isSimulated: Boolean = false
)
