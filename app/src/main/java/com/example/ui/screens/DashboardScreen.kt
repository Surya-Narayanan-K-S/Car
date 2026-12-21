package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.RpmGauge
import com.example.ui.components.SpeedometerGauge
import com.example.ui.theme.*
import com.example.ui.viewmodel.EtaDriveViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun DashboardScreen(viewModel: EtaDriveViewModel) {
    val telemetry by viewModel.telemetry.collectAsState()
    val isConnected by viewModel.isConnected.collectAsState()
    val isSimulation by viewModel.isSimulationMode.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header & Connection Status Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "ETADRIVE V2V",
                    color = ElectricCyan,
                    fontSize = 20.sp,
                    fontWeight = Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "Eta Helix • TECHGIUM Prototype",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isSimulation) {
                    BadgeChip(text = "SIMULATION", color = WarningAmber)
                }
                BadgeChip(
                    text = if (isConnected) "BLE CONNECTED" else "DISCONNECTED",
                    color = if (isConnected) SuccessGreen else ErrorRed
                )
            }
        }

        // Gauges Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpeedometerGauge(speed = telemetry.speed)
                    RpmGauge(rpm = telemetry.rpm)
                }
            }
        }

        // Obstacle & Distance Status Card
        val obstacleColor = when (telemetry.obstacleStatus) {
            "CLEAR" -> SuccessGreen
            "BLOCKED" -> ErrorRed
            else -> WarningAmber
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "OBSTACLE STATUS",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = telemetry.obstacleStatus,
                        color = obstacleColor,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "ULTRASONIC DISTANCE",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "%.1f cm".format(telemetry.distance),
                        color = ElectricCyan,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Hardware Status Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusCard(
                title = "ESP32-S3",
                status = if (telemetry.esp32Connected) "ONLINE" else "OFFLINE",
                isActive = telemetry.esp32Connected,
                modifier = Modifier.weight(1f)
            )
            StatusCard(
                title = "ARDUINO UNO",
                status = if (telemetry.arduinoConnected) "ONLINE" else "OFFLINE",
                isActive = telemetry.arduinoConnected,
                modifier = Modifier.weight(1f)
            )
            StatusCard(
                title = "E-STOP",
                status = if (telemetry.emergencyStop) "TRIGGERED" else "NORMAL",
                isActive = !telemetry.emergencyStop,
                isWarning = telemetry.emergencyStop,
                modifier = Modifier.weight(1f)
            )
        }

        // Additional Telemetry Info Card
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
                    text = "TELEMETRY DETAILS",
                    color = ElectricCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
                Divider(color = SurfaceVariantDark)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TelemetryLabelValue("Encoder Pulses", "${telemetry.encoderPulses}")
                    TelemetryLabelValue("Signal Quality", "%.1f%%".format(telemetry.measurementQuality))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TelemetryLabelValue("Accel (X,Y,Z)", "%.2f, %.2f, %.2f".format(telemetry.accelX, telemetry.accelY, telemetry.accelZ))
                    TelemetryLabelValue("Sync Status", syncStatus)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(telemetry.timestamp))
                    TelemetryLabelValue("Last Update", timeStr)
                }
            }
        }
    }
}

@Composable
fun BadgeChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.2f))
            .border(1.dp, color, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StatusCard(title: String, status: String, isActive: Boolean, isWarning: Boolean = false, modifier: Modifier = Modifier) {
    val color = if (isWarning) ErrorRed else if (isActive) SuccessGreen else TextSecondary
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = title, color = TextSecondary, fontSize = 11.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = status, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TelemetryLabelValue(label: String, value: String) {
    Column {
        Text(text = label, color = TextSecondary, fontSize = 11.sp)
        Text(text = value, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
val Bold = FontWeight.Bold
