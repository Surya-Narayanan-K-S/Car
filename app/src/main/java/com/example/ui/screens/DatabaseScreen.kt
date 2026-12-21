package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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

@Composable
fun DatabaseScreen(viewModel: EtaDriveViewModel) {
    val syncStatus by viewModel.syncStatus.collectAsState()
    val readings by viewModel.allReadings.collectAsState(initial = emptyList())
    val uploadInterval by viewModel.uploadIntervalSeconds.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "SUPABASE DATABASE",
            color = ElectricCyan,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Text(
            text = "Cloud synchronization and local Room persistence",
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
                Text(text = "Cloud Status", color = ElectricCyan, fontWeight = FontWeight.Bold)
                Text(text = "Endpoint: bdmwcdokbptuohkccefe.supabase.co", color = TextSecondary, fontSize = 12.sp)
                Text(text = "Status: $syncStatus", color = TextPrimary)
                Text(text = "Upload Interval: Every $uploadInterval seconds", color = TextPrimary)

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { viewModel.manualSync() },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Sync Now with Supabase", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(text = "Local Storage Metrics", color = ElectricCyan, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "Total Cached Records", color = TextSecondary)
                    Text(text = "${readings.size}", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "Pending Uploads", color = TextSecondary)
                    Text(text = "${readings.count { !it.isSynced }}", color = WarningAmber, fontWeight = FontWeight.Bold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "Successfully Synced", color = TextSecondary)
                    Text(text = "${readings.count { it.isSynced }}", color = SuccessGreen, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
