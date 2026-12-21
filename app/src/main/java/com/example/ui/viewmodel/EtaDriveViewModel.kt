package com.example.ui.viewmodel

import android.app.Application
import android.bluetooth.BluetoothDevice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ble.BleManager
import com.example.data.ble.TelemetryData
import com.example.data.local.AlertEntity
import com.example.data.local.AppDatabase
import com.example.data.local.SensorReadingEntity
import com.example.data.remote.SupabaseRepository
import com.example.util.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

class EtaDriveViewModel(application: Application) : AndroidViewModel(application) {
    val bleManager = BleManager(application)
    private val database = AppDatabase.getDatabase(application)
    private val sensorDao = database.sensorDao()
    private val supabaseRepo = SupabaseRepository(sensorDao)
    private val notificationHelper = NotificationHelper(application)

    val telemetry: StateFlow<TelemetryData> = bleManager.telemetry
    val isConnected: StateFlow<Boolean> = bleManager.isConnected
    val isScanning: StateFlow<Boolean> = bleManager.isScanning
    val devices: StateFlow<List<BluetoothDevice>> = bleManager.devices
    val isSimulationMode: StateFlow<Boolean> = bleManager.isSimulationMode

    val allReadings: Flow<List<SensorReadingEntity>> = sensorDao.getAllReadings()
    val allAlerts: Flow<List<AlertEntity>> = sensorDao.getAllAlerts()

    private val _syncStatus = MutableStateFlow("Idle (Local DB Active)")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val _uploadIntervalSeconds = MutableStateFlow(5)
    val uploadIntervalSeconds: StateFlow<Int> = _uploadIntervalSeconds.asStateFlow()

    private val lastPersistTime = AtomicLong(0L)

    init {
        // Collect telemetry and persist to Room database periodically and check safety alerts
        viewModelScope.launch(Dispatchers.IO) {
            telemetry.collect { t ->
                val now = System.currentTimeMillis()
                if (now - lastPersistTime.get() >= 2000) { // store every 2 seconds
                    lastPersistTime.set(now)
                    val entity = SensorReadingEntity(
                        vehicleId = "ETADRIVE_V1",
                        speed = t.speed,
                        rpm = t.rpm,
                        distance = t.distance,
                        obstacleStatus = t.obstacleStatus,
                        accelX = t.accelX,
                        accelY = t.accelY,
                        accelZ = t.accelZ,
                        gyroX = t.gyroX,
                        gyroY = t.gyroY,
                        gyroZ = t.gyroZ,
                        arduinoConnected = t.arduinoConnected,
                        esp32Connected = t.esp32Connected,
                        emergencyStop = t.emergencyStop,
                        encoderPulses = t.encoderPulses,
                        measurementQuality = t.measurementQuality,
                        timestamp = t.timestamp,
                        isSynced = false
                    )
                    sensorDao.insertReading(entity)

                    if (t.obstacleStatus == "BLOCKED" || t.emergencyStop) {
                        val alert = AlertEntity(
                            vehicleId = "ETADRIVE_V1",
                            alertType = if (t.emergencyStop) "EMERGENCY_STOP" else "OBSTACLE_DETECTED",
                            message = "Obstacle detected at ${t.distance} cm! Speed: ${t.speed} km/h",
                            severity = "CRITICAL",
                            timestamp = t.timestamp
                        )
                        sensorDao.insertAlert(alert)
                        notificationHelper.sendAlertNotification("EtaDrive Safety Alert", alert.message)
                    }
                }
            }
        }

        // Periodic Supabase sync loop
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                kotlinx.coroutines.delay((_uploadIntervalSeconds.value * 1000).toLong())
                _syncStatus.value = "Syncing with Supabase..."
                val success = supabaseRepo.syncUnsyncedReadings()
                _syncStatus.value = if (success) "Synced successfully at ${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}"
                else "Sync pending (Offline or network error)"
            }
        }
    }

    fun setUploadInterval(seconds: Int) {
        _uploadIntervalSeconds.value = seconds
    }

    fun manualSync() {
        viewModelScope.launch(Dispatchers.IO) {
            _syncStatus.value = "Manual sync initiated..."
            val success = supabaseRepo.syncUnsyncedReadings()
            _syncStatus.value = if (success) "Manual sync successful" else "Manual sync failed (check connection)"
        }
    }

    fun toggleSimulation(enabled: Boolean) {
        bleManager.setSimulationMode(enabled)
    }

    fun startScan() {
        bleManager.startScan()
    }

    fun stopScan() {
        bleManager.stopScan()
    }

    fun connectDevice(device: BluetoothDevice) {
        bleManager.connect(device)
    }

    fun disconnectDevice() {
        bleManager.disconnect()
    }

    fun acknowledgeAlert(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            sensorDao.acknowledgeAlert(id)
        }
    }
}
