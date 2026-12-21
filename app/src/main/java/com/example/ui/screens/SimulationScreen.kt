package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
fun SimulationScreen(viewModel: EtaDriveViewModel) {
    val isSimulation by viewModel.isSimulationMode.collectAsState()
    var throttle by remember { mutableStateOf(0f) }
    var steering by remember { mutableStateOf(0f) }
    var gear by remember { mutableStateOf("Park") }
    var leftBlinker by remember { mutableStateOf(false) }
    var rightBlinker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "PROTOTYPE SIMULATION",
                    color = ElectricCyan,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "Interactive virtual V2V test cockpit",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }

            Button(
                onClick = { viewModel.toggleSimulation(!isSimulation) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSimulation) SuccessGreen else ElectricCyan
                )
            ) {
                Text(text = if (isSimulation) "Simulation Active" else "Start Simulation", color = DarkBackground)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(text = "Cockpit Controls", color = ElectricCyan, fontWeight = FontWeight.Bold)

                // Gear Selection
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("Park", "Reverse", "Neutral", "Drive").forEach { g ->
                        Button(
                            onClick = { gear = g },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (gear == g) ElectricCyan else SurfaceVariantDark
                            ),
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                        ) {
                            Text(text = g, color = if (gear == g) DarkBackground else TextPrimary, fontSize = 12.sp)
                        }
                    }
                }

                // Throttle Slider
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = "Accelerator Throttle", color = TextSecondary, fontSize = 13.sp)
                        Text(text = "${(throttle * 100).toInt()}%", color = ElectricCyan, fontSize = 13.sp)
                    }
                    Slider(
                        value = throttle,
                        onValueChange = { throttle = it },
                        colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                    )
                }

                // Steering Slider
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = "Steering Angle", color = TextSecondary, fontSize = 13.sp)
                        Text(text = "%.1f°".format(steering * 45), color = ElectricCyan, fontSize = 13.sp)
                    }
                    Slider(
                        value = steering,
                        onValueChange = { steering = it },
                        valueRange = -1f..1f,
                        colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                    )
                }

                // Directional Indicators
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Button(
                        onClick = { leftBlinker = !leftBlinker; rightBlinker = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (leftBlinker) WarningAmber else SurfaceVariantDark
                        )
                    ) {
                        Text(text = "Left Blinker", color = if (leftBlinker) DarkBackground else TextPrimary)
                    }
                    Button(
                        onClick = { rightBlinker = !rightBlinker; leftBlinker = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (rightBlinker) WarningAmber else SurfaceVariantDark
                        )
                    ) {
                        Text(text = "Right Blinker", color = if (rightBlinker) DarkBackground else TextPrimary)
                    }
                }
            }
        }
    }
}
