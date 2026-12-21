package com.example.data.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.*

@SuppressLint("MissingPermission")
class BleManager(private val context: Context) {
    private val bluetoothManager: BluetoothManager? = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private var bluetoothGatt: BluetoothGatt? = null

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _telemetry = MutableStateFlow(TelemetryData())
    val telemetry: StateFlow<TelemetryData> = _telemetry.asStateFlow()

    private val _devices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val devices: StateFlow<List<BluetoothDevice>> = _devices.asStateFlow()

    private val _isSimulationMode = MutableStateFlow(false)
    val isSimulationMode: StateFlow<Boolean> = _isSimulationMode.asStateFlow()

    private var simulationJob: Job? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Default)

    fun setSimulationMode(enabled: Boolean) {
        _isSimulationMode.value = enabled
        if (enabled) {
            startSimulation()
        } else {
            stopSimulation()
            if (!_isConnected.value) {
                _telemetry.value = TelemetryData(obstacleStatus = "OFFLINE", esp32Connected = false, arduinoConnected = false)
            }
        }
    }

    private fun startSimulation() {
        simulationJob?.cancel()
        simulationJob = coroutineScope.launch {
            var speed = 25.0f
            var rpm = 1500
            var distance = 150.0f
            var enc = 1000L
            while (_isSimulationMode.value) {
                speed = (20.0f + Math.sin(System.currentTimeMillis() / 1000.0) * 15.0f).toFloat().coerceAtLeast(0f)
                rpm = (speed * 60).toInt()
                distance = (100.0f + Math.cos(System.currentTimeMillis() / 1500.0) * 80.0f).toFloat().coerceAtLeast(5f)
                enc += (speed / 10).toLong()
                val obstacle = if (distance < 30f) "BLOCKED" else "CLEAR"
                
                _telemetry.value = TelemetryData(
                    speed = speed,
                    rpm = rpm,
                    distance = distance,
                    obstacleStatus = obstacle,
                    accelX = 0.1f,
                    accelY = 0.05f,
                    accelZ = 9.81f,
                    gyroX = 0.01f,
                    gyroY = 0.02f,
                    gyroZ = 0.005f,
                    arduinoConnected = true,
                    esp32Connected = true,
                    emergencyStop = distance < 15f,
                    encoderPulses = enc,
                    measurementQuality = 98.5f,
                    timestamp = System.currentTimeMillis(),
                    isSimulated = true
                )
                delay(500)
            }
        }
    }

    private fun stopSimulation() {
        simulationJob?.cancel()
        simulationJob = null
    }

    fun startScan() {
        if (_isScanning.value || bluetoothAdapter == null || !bluetoothAdapter.isEnabled) return
        _devices.value = emptyList()
        _isScanning.value = true

        val scanner = bluetoothAdapter.bluetoothLeScanner
        scanner?.startScan(object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult?) {
                result?.device?.let { device ->
                    val name = device.name ?: "Unknown ESP32"
                    val currentList = _devices.value.toMutableList()
                    if (!currentList.any { it.address == device.address }) {
                        currentList.add(device)
                        _devices.value = currentList
                    }
                }
            }
        })

        Handler(Looper.getMainLooper()).postDelayed({
            stopScan()
        }, 10000)
    }

    fun stopScan() {
        if (!_isScanning.value || bluetoothAdapter == null) return
        try {
            bluetoothAdapter.bluetoothLeScanner?.stopScan(object : ScanCallback() {})
        } catch (_: Exception) {}
        _isScanning.value = false
    }

    fun connect(device: BluetoothDevice) {
        stopScan()
        bluetoothGatt?.close()
        bluetoothGatt = device.connectGatt(context, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    _isConnected.value = true
                    gatt?.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    _isConnected.value = false
                    _telemetry.value = TelemetryData(obstacleStatus = "OFFLINE", esp32Connected = false, arduinoConnected = false)
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    gatt?.services?.forEach { service ->
                        service.characteristics.forEach { characteristic ->
                            if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                                gatt.setCharacteristicNotification(characteristic, true)
                                val descriptor = characteristic.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                                descriptor?.let {
                                    it.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                    gatt.writeDescriptor(it)
                                }
                            }
                        }
                    }
                }
            }

            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                try {
                    val rawText = characteristic.getStringValue(0) ?: String(characteristic.value ?: byteArrayOf())
                    parseTelemetryJson(rawText)
                } catch (e: Exception) {
                    Log.e("BleManager", "Error parsing characteristic", e)
                }
            }
        }, BluetoothDevice.TRANSPORT_LE)
    }

    private fun parseTelemetryJson(jsonStr: String) {
        try {
            val json = JSONObject(jsonStr)
            val speed = json.optDouble("speed", 0.0).toFloat()
            val rpm = json.optInt("rpm", 0)
            val distance = json.optDouble("distance", 0.0).toFloat()
            val obstacleStatus = json.optString("obstacleStatus", "CLEAR")
            val ax = json.optDouble("accelX", 0.0).toFloat()
            val ay = json.optDouble("accelY", 0.0).toFloat()
            val az = json.optDouble("accelZ", 9.81).toFloat()
            val gx = json.optDouble("gyroX", 0.0).toFloat()
            val gy = json.optDouble("gyroY", 0.0).toFloat()
            val gz = json.optDouble("gyroZ", 0.0).toFloat()
            val arduinoConn = json.optBoolean("arduinoConnected", true)
            val esp32Conn = json.optBoolean("esp32Connected", true)
            val eStop = json.optBoolean("emergencyStop", false)
            val encoder = json.optLong("encoderPulses", 0L)
            val quality = json.optDouble("measurementQuality", 95.0).toFloat()

            _telemetry.value = TelemetryData(
                speed = speed,
                rpm = rpm,
                distance = distance,
                obstacleStatus = obstacleStatus,
                accelX = ax,
                accelY = ay,
                accelZ = az,
                gyroX = gx,
                gyroY = gy,
                gyroZ = gz,
                arduinoConnected = arduinoConn,
                esp32Connected = esp32Conn,
                emergencyStop = eStop,
                encoderPulses = encoder,
                measurementQuality = quality,
                timestamp = System.currentTimeMillis(),
                isSimulated = false
            )
        } catch (_: Exception) {}
    }

    fun disconnect() {
        bluetoothGatt?.disconnect()
        bluetoothGatt?.close()
        bluetoothGatt = null
        _isConnected.value = false
        _telemetry.value = TelemetryData(obstacleStatus = "OFFLINE", esp32Connected = false, arduinoConnected = false)
    }
}
