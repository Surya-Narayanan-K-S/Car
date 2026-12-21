package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.EtaDriveViewModel

@Composable
fun AnalyticsScreen(viewModel: EtaDriveViewModel) {
    val readings by viewModel.allReadings.collectAsState(initial = emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "ANALYTICS & CHARTS",
            color = ElectricCyan,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Text(
            text = "Historical telemetry trends and sensor logs",
            color = TextSecondary,
            fontSize = 13.sp
        )

        Card(
            modifier = Modifier.fillMaxWidth().height(260.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "Speed & RPM Trend (Last ${readings.size} records)", color = ElectricCyan, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))

                Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val width = size.width
                        val height = size.height
                        val points = readings.take(50).reversed()
                        if (points.size > 1) {
                            val maxSpeed = points.maxOfOrNull { it.speed }?.coerceAtLeast(50f) ?: 50f
                            val stepX = width / (points.size - 1)

                            val speedPath = Path()
                            points.forEachIndexed { index, r ->
                                val x = index * stepX
                                val y = height - (r.speed / maxSpeed) * height
                                if (index == 0) speedPath.moveTo(x, y) else speedPath.lineTo(x, y)
                            }
                            drawPath(
                                path = speedPath,
                                color = ElectricCyan,
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = "Database Statistics", color = ElectricCyan, fontWeight = FontWeight.Bold)
                Text(text = "Total Stored Records: ${readings.size}", color = TextPrimary)
                Text(text = "Unsynced Records: ${readings.count { !it.isSynced }}", color = WarningAmber)
                Text(text = "Synced Records: ${readings.count { it.isSynced }}", color = SuccessGreen)
            }
        }
    }
}
