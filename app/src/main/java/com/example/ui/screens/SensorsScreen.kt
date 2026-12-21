package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.EtaDriveViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SensorsScreen(viewModel: EtaDriveViewModel) {
    val telemetry by viewModel.telemetry.collectAsState()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "HARDWARE SENSORS",
            color = ElectricCyan,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Text(
            text = "Real-time telemetry from ESP32-S3 & Arduino UNO modules",
            color = TextSecondary,
            fontSize = 13.sp
        )

        SensorDetailCard("Vehicle Speed & RPM", listOf(
            "Speed" to "%.2f km/h".format(telemetry.speed),
            "Wheel RPM" to "${telemetry.rpm} RPM",
            "Encoder Pulses" to "${telemetry.encoderPulses}",
            "Measurement Quality" to "%.1f%%".format(telemetry.measurementQuality)
        ))

        SensorDetailCard("Ultrasonic & Obstacle Detection", listOf(
            "Distance" to "%.1f cm".format(telemetry.distance),
            "Obstacle Status" to telemetry.obstacleStatus,
            "Emergency Stop" to if (telemetry.emergencyStop) "ACTIVE (TRIGGERED)" else "NORMAL"
        ))

        SensorDetailCard("MPU6050 Accelerometer", listOf(
            "Acceleration X" to "%.3f m/s²".format(telemetry.accelX),
            "Acceleration Y" to "%.3f m/s²".format(telemetry.accelY),
            "Acceleration Z" to "%.3f m/s²".format(telemetry.accelZ)
        ))

        SensorDetailCard("MPU6050 Gyroscope", listOf(
            "Gyroscope X" to "%.3f rad/s".format(telemetry.gyroX),
            "Gyroscope Y" to "%.3f rad/s".format(telemetry.gyroY),
            "Gyroscope Z" to "%.3f rad/s".format(telemetry.gyroZ)
        ))

        SensorDetailCard("System & Microcontrollers", listOf(
            "ESP32-S3 Status" to if (telemetry.esp32Connected) "Connected" else "Disconnected",
            "Arduino UNO Status" to if (telemetry.arduinoConnected) "Connected" else "Disconnected",
            "Data Source" to if (telemetry.isSimulated) "Simulated Test Mode" else "Physical BLE Hardware",
            "Last Timestamp" to SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date(telemetry.timestamp))
        ))
    }
}

@Composable
fun SensorDetailCard(title: String, items: List<Pair<String, String>>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                color = ElectricCyan,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Divider(color = SurfaceVariantDark)
            items.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = label, color = TextSecondary, fontSize = 13.sp)
                    Text(text = value, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
