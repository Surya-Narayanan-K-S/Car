package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.EtaDriveViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AlertsScreen(viewModel: EtaDriveViewModel) {
    val alerts by viewModel.allAlerts.collectAsState(initial = emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "SAFETY ALERTS & EVENTS",
            color = ElectricCyan,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Text(
            text = "Obstacle warnings, emergency stops and hardware faults",
            color = TextSecondary,
            fontSize = 13.sp
        )

        if (alerts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "No safety alerts recorded", color = TextSecondary)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(alerts) { alert ->
                    val color = when (alert.severity) {
                        "CRITICAL" -> ErrorRed
                        "WARNING" -> WarningAmber
                        else -> ElectricCyan
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    BadgeChip(text = alert.alertType, color = color)
                                    BadgeChip(text = alert.severity, color = color)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(text = alert.message, color = TextPrimary, fontSize = 14.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                val timeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(alert.timestamp))
                                Text(text = timeStr, color = TextSecondary, fontSize = 11.sp)
                            }

                            if (!alert.isAcknowledged) {
                                Button(
                                    onClick = { viewModel.acknowledgeAlert(alert.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = SurfaceVariantDark)
                                ) {
                                    Text(text = "Ack", color = ElectricCyan, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
