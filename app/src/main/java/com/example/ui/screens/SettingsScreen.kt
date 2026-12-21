package com.example.ui.screens

import android.bluetooth.BluetoothDevice
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.EtaDriveViewModel

@Composable
fun SettingsScreen(viewModel: EtaDriveViewModel) {
    val isConnected by viewModel.isConnected.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val devices by viewModel.devices.collectAsState()
    val isSimulation by viewModel.isSimulationMode.collectAsState()
    val uploadInterval by viewModel.uploadIntervalSeconds.collectAsState()

    var vehicleId by remember { mutableStateOf("ETADRIVE_V1") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "SYSTEM SETTINGS",
            color = ElectricCyan,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Text(
            text = "BLE configuration, upload interval and vehicle parameters",
            color = TextSecondary,
            fontSize = 13.sp
        )

        // Simulation Mode Toggle Card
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Prototype Simulation Mode", color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text(text = "Simulate V2V telemetry without physical hardware", color = TextSecondary, fontSize = 12.sp)
                }
                Switch(
                    checked = isSimulation,
                    onCheckedChange = { viewModel.toggleSimulation(it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = ElectricCyan, checkedTrackColor = ElectricCyan.copy(alpha = 0.5f))
                )
            }
        }

        // BLE Connection Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Bluetooth LE Scanner", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    if (isConnected) {
                        Button(
                            onClick = { viewModel.disconnectDevice() },
                            colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                        ) {
                            Text(text = "Disconnect", color = TextPrimary)
                        }
                    } else {
                        Button(
                            onClick = { if (isScanning) viewModel.stopScan() else viewModel.startScan() },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                        ) {
                            Text(text = if (isScanning) "Stop Scan" else "Scan ESP32-S3", color = DarkBackground, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (!isConnected && devices.isNotEmpty()) {
                    Text(text = "Discovered Devices:", color = TextSecondary, fontSize = 12.sp)
                    LazyColumn(modifier = Modifier.height(140.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(devices) { device ->
                            val deviceName = device.name ?: "Unknown ESP32"
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.connectDevice(device) },
                                colors = CardDefaults.cardColors(containerColor = SurfaceVariantDark)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = deviceName, color = TextPrimary, fontWeight = FontWeight.Medium)
                                    Text(text = device.address, color = TextSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Upload Interval Slider Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "Supabase Upload Interval", color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text(text = "$uploadInterval seconds", color = ElectricCyan, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = uploadInterval.toFloat(),
                    onValueChange = { viewModel.setUploadInterval(it.toInt()) },
                    valueRange = 1f..30f,
                    steps = 29,
                    colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                )
            }
        }
    }
}
