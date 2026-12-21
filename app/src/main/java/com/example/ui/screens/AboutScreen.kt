package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@Composable
fun AboutScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "ABOUT ETADRIVE",
            color = ElectricCyan,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Text(
            text = "Intelligent Vehicle Monitoring Android Application",
            color = TextSecondary,
            fontSize = 13.sp
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = "EtaDrive V2V Prototype", color = ElectricCyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(text = "Developed by Eta Helix for TECHGIUM V2V project.", color = TextPrimary)
                Divider(color = SurfaceVariantDark)
                Text(text = "System Architecture:", color = ElectricCyan, fontWeight = FontWeight.Bold)
                Text(text = "• ESP32-S3 Microcontroller with BLE Telemetry", color = TextSecondary)
                Text(text = "• Arduino UNO Sensor & Actuator Subsystem", color = TextSecondary)
                Text(text = "• MPU6050 Accelerometer & Gyroscope", color = TextSecondary)
                Text(text = "• Ultrasonic Distance & Emergency Stop Protection", color = TextSecondary)
                Text(text = "• Supabase Cloud Database & Room Local Storage", color = TextSecondary)
                Divider(color = SurfaceVariantDark)
                Text(text = "Version: 1.0.0 (Production Release)", color = TextPrimary, fontSize = 12.sp)
                Text(text = "© 2026 Eta Helix. All rights reserved.", color = TextSecondary, fontSize = 12.sp)
            }
        }
    }
}
