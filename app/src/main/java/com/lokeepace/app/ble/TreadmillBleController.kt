package com.lokeepace.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.model.BleDeviceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object BleUuids {
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    // FTMS (Fitness Machine Service)
    val FTMS_SERVICE: UUID = UUID.fromString("00001826-0000-1000-8000-00805f9b34fb")
    val FTMS_TREADMILL_DATA: UUID = UUID.fromString("00002acd-0000-1000-8000-00805f9b34fb")
    val FTMS_CONTROL_POINT: UUID = UUID.fromString("00002ad9-0000-1000-8000-00805f9b34fb")
    // FitShow Proprietary
    val FITSHOW_SERVICES = setOf(
        UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb"),
        UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb"),
        UUID.fromString("0000ae00-0000-1000-8000-00805f9b34fb")
    )
    val FITSHOW_NOTIFY: UUID = UUID.fromString("0000fff1-0000-1000-8000-00805f9b34fb")
    val FITSHOW_WRITE: UUID = UUID.fromString("0000fff2-0000-1000-8000-00805f9b34fb")
    // Standard BLE Heart Rate Broadcast
    val HR_SERVICE: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
    val HR_MEASUREMENT: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
}

data class TreadmillTelemetry(
    val speedKmh: Double = 0.0,
    val distanceKm: Double = 0.0,
    val steps: Int = 0,
    val calories: Int = 0
)

@SuppressLint("MissingPermission")
class TreadmillBleController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager.adapter

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _showAllDevices = MutableStateFlow(false)
    val showAllDevices: StateFlow<Boolean> = _showAllDevices.asStateFlow()

    private val _devices = MutableStateFlow<List<BleDeviceInfo>>(emptyList())
    val devices: StateFlow<List<BleDeviceInfo>> = _devices.asStateFlow()

    private val _treadmillConnected = MutableStateFlow(false)
    val treadmillConnected: StateFlow<Boolean> = _treadmillConnected.asStateFlow()

    private val _treadmillName = MutableStateFlow("Беговая дорожка")
    val treadmillName: StateFlow<String> = _treadmillName.asStateFlow()

    private val _protocolLabel = MutableStateFlow("Не подключена")
    val protocolLabel: StateFlow<String> = _protocolLabel.asStateFlow()

    private val _telemetry = MutableStateFlow(TreadmillTelemetry())
    val telemetry: StateFlow<TreadmillTelemetry> = _telemetry.asStateFlow()

    private val _hrConnected = MutableStateFlow(false)
    val hrConnected: StateFlow<Boolean> = _hrConnected.asStateFlow()

    private val _hrDeviceName = MutableStateFlow("Часы не подключены")
    val hrDeviceName: StateFlow<String> = _hrDeviceName.asStateFlow()

    private val _heartRateBpm = MutableStateFlow(0)
    val heartRateBpm: StateFlow<Int> = _heartRateBpm.asStateFlow()

    private val _rawLog = MutableStateFlow<List<String>>(emptyList())
    val rawLog: StateFlow<List<String>> = _rawLog.asStateFlow()

    private var treadmillGatt: BluetoothGatt? = null
    private var hrGatt: BluetoothGatt? = null
    private var fitShowWriteChar: BluetoothGattCharacteristic? = null
    private var ftmsControlChar: BluetoothGattCharacteristic? = null
    private var keepAliveJob: Job? = null
    private var scanStopJob: Job? = null

    private fun log(msg: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val line = "[$stamp] $msg"
        _rawLog.update { (it + line).takeLast(60) }
        CrashLogger.event("BLE", msg)
    }

    fun hasScanPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED

    fun hasConnectPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    fun setShowAllDevices(showAll: Boolean) {
        _showAllDevices.value = showAll
        if (_isScanning.value) {
            stopScan()
            startScan()
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            runCatching {
                val device = result.device ?: return
                val name = result.scanRecord?.deviceName ?: (if (hasConnectPermission()) device.name else null) ?: return
                val upper = name.uppercase(Locale.US)
                if (upper.contains("AUDIO") || upper.contains("SPEAKER") || upper.contains("BT-MUSIC")) return

                val uuids = result.scanRecord?.serviceUuids?.map { it.uuid } ?: emptyList()
                val isHr = uuids.contains(BleUuids.HR_SERVICE) ||
                    upper.contains("WATCH") || upper.contains("HR") || upper.contains("POLAR") || upper.contains("GARMIN")
                val isTreadmill = uuids.contains(BleUuids.FTMS_SERVICE) ||
                    uuids.any { BleUuids.FITSHOW_SERVICES.contains(it) } ||
                    upper.startsWith("FS-") || upper.contains("RFX") || upper.contains("T340") ||
                    upper.contains("FITSHOW") || upper.contains("TREADMILL")

                val info = BleDeviceInfo(
                    address = device.address,
                    name = name,
                    rssi = result.rssi,
                    isTreadmillCandidate = isTreadmill,
                    isHrCandidate = isHr
                )
                _devices.update { list ->
                    val map = list.associateBy { it.address }.toMutableMap()
                    map[info.address] = info
                    map.values.sortedWith(
                        compareByDescending<BleDeviceInfo> { it.isTreadmillCandidate || it.isHrCandidate }
                            .thenByDescending { it.rssi }
                    )
                }
            }.onFailure { CrashLogger.logError("BLE", "onScanResult error", it) }
        }
    }

    fun startScan() {
        if (!hasScanPermission()) {
            log("Нет разрешения BLUETOOTH_SCAN — выдай «Устройства поблизости»")
            return
        }
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            log("Bluetooth выключен или недоступен")
            return
        }
        val scanner = btAdapter.bluetoothLeScanner ?: run {
            log("BLE-сканер недоступен")
            return
        }
        _devices.value = emptyList()
        _isScanning.value = true

        val filters: List<ScanFilter>? = if (_showAllDevices.value) {
            null
        } else {
            buildList {
                add(ScanFilter.Builder().setServiceUuid(ParcelUuid(BleUuids.FTMS_SERVICE)).build())
                add(ScanFilter.Builder().setServiceUuid(ParcelUuid(BleUuids.HR_SERVICE)).build())
                BleUuids.FITSHOW_SERVICES.forEach { uuid ->
                    add(ScanFilter.Builder().setServiceUuid(ParcelUuid(uuid)).build())
                }
            }
        }

        val modeLabel = if (_showAllDevices.value) "все BLE-устройства" else "аппаратный фильтр FTMS/FitShow/HR"
        log("Запущен BLE-сканер ($modeLabel)...")
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(filters, settings, scanCallback)
        }.onFailure {
            _isScanning.value = false
            CrashLogger.logError("BLE", "startScan failed", it)
            log("Ошибка запуска сканера: ${it.message}")
            return
        }

        scanStopJob?.cancel()
        scanStopJob = scope.launch {
            delay(12_000)
            stopScan()
        }
    }

    fun stopScan() {
        if (!_isScanning.value) return
        _isScanning.value = false
        scanStopJob?.cancel()
        runCatching {
            if (hasScanPermission()) {
                adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            }
        }
        log("Сканирование завершено")
    }

    fun connectTreadmill(address: String, displayName: String) {
        if (!hasConnectPermission()) {
            log("Нет разрешения BLUETOOTH_CONNECT")
            return
        }
        stopScan()
        disconnectTreadmill()
        runCatching {
            val device = adapter?.getRemoteDevice(address) ?: return
            _treadmillName.value = displayName
            _protocolLabel.value = "Подключение..."
            log("Подключаюсь к дорожке $displayName ($address)")
            treadmillGatt = device.connectGatt(context, false, treadmillGattCallback, BluetoothDevice.TRANSPORT_LE)
        }.onFailure {
            CrashLogger.logError("BLE", "connectTreadmill failed", it)
            _protocolLabel.value = "Ошибка подключения"
        }
    }

    fun disconnectTreadmill() {
        keepAliveJob?.cancel()
        keepAliveJob = null
        fitShowWriteChar = null
        ftmsControlChar = null
        runCatching { treadmillGatt?.disconnect(); treadmillGatt?.close() }
        treadmillGatt = null
        _treadmillConnected.value = false
        _protocolLabel.value = "Не подключена"
    }

    fun connectHrSensor(address: String, displayName: String) {
        if (!hasConnectPermission()) {
            log("Нет разрешения BLUETOOTH_CONNECT")
            return
        }
        stopScan()
        disconnectHrSensor()
        runCatching {
            val device = adapter?.getRemoteDevice(address) ?: return
            _hrDeviceName.value = displayName
            log("Подключаюсь к пульсу: $displayName ($address)")
            hrGatt = device.connectGatt(context, false, hrGattCallback, BluetoothDevice.TRANSPORT_LE)
        }.onFailure {
            CrashLogger.logError("BLE", "connectHrSensor failed", it)
        }
    }

    fun disconnectHrSensor() {
        runCatching { hrGatt?.disconnect(); hrGatt?.close() }
        hrGatt = null
        _hrConnected.value = false
        _heartRateBpm.value = 0
        _hrDeviceName.value = "Часы не подключены"
    }

    fun closeAll() {
        stopScan()
        disconnectTreadmill()
        disconnectHrSensor()
    }

    fun setTargetSpeedKmh(kmh: Double) {
        if (!hasConnectPermission()) return
        val clamped = kmh.coerceIn(1.0, 14.0)
        ftmsControlChar?.let { char ->
            val raw = (clamped * 100).toInt()
            val payload = byteArrayOf(0x02, (raw and 0xFF).toByte(), ((raw shr 8) and 0xFF).toByte())
            writeCharacteristicCompat(treadmillGatt, char, payload)
            log("FTMS SetSpeed -> %.1f км/ч".format(clamped))
            return
        }
        fitShowWriteChar?.let { char ->
            val speedByte = (clamped * 10).toInt().toByte()
            val body = byteArrayOf(0x53, 0x02, speedByte, 0x00)
            val frame = buildFitShowFrame(body)
            writeCharacteristicCompat(treadmillGatt, char, frame)
            log("FitShow SetSpeed -> %.1f км/ч".format(clamped))
        }
    }

    private fun buildFitShowFrame(payload: ByteArray): ByteArray {
        var xor = 0
        payload.forEach { xor = xor xor (it.toInt() and 0xFF) }
        return byteArrayOf(0x02) + payload + byteArrayOf(xor.toByte(), 0x03)
    }

    private fun enableNotifications(gatt: BluetoothGatt, char: BluetoothGattCharacteristic) {
        runCatching {
            gatt.setCharacteristicNotification(char, true)
            val cccd = char.getDescriptor(BleUuids.CCCD) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(cccd)
            }
        }.onFailure { CrashLogger.logError("BLE", "enableNotifications failed", it) }
    }

    private fun writeCharacteristicCompat(
        gatt: BluetoothGatt?,
        char: BluetoothGattCharacteristic,
        data: ByteArray
    ) {
        if (gatt == null || !hasConnectPermission()) return
        runCatching {
            val writeType = if ((char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            } else {
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(char, data, writeType)
            } else {
                @Suppress("DEPRECATION")
                char.value = data
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(char)
            }
        }.onFailure { CrashLogger.logError("BLE", "writeCharacteristic failed", it) }
    }

    private val treadmillGattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                _treadmillConnected.value = true
                log("Дорожка подключена, ищу GATT-сервисы...")
                runCatching { gatt.discoverServices() }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _treadmillConnected.value = false
                _protocolLabel.value = "Отключена"
                keepAliveJob?.cancel()
                log("Дорожка отключена (status=$status)")
                runCatching { gatt.close() }
                if (treadmillGatt === gatt) treadmillGatt = null
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            runCatching { gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_BALANCED) }
            val serviceUuids = gatt.services.map { it.uuid.toString().substring(4, 8).uppercase(Locale.US) }
            log("Сервисы дорожки: ${serviceUuids.joinToString(", ")}")

            val fitShowSvc = gatt.services.firstOrNull { BleUuids.FITSHOW_SERVICES.contains(it.uuid) }
            val ftmsSvc = gatt.getService(BleUuids.FTMS_SERVICE)

            if (fitShowSvc != null) {
                val notifyChar = fitShowSvc.getCharacteristic(BleUuids.FITSHOW_NOTIFY)
                    ?: fitShowSvc.characteristics.firstOrNull {
                        (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                    }
                val writeChar = fitShowSvc.getCharacteristic(BleUuids.FITSHOW_WRITE)
                    ?: fitShowSvc.characteristics.firstOrNull {
                        (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                            (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                    }
                if (notifyChar != null) {
                    enableNotifications(gatt, notifyChar)
                    fitShowWriteChar = writeChar
                    _protocolLabel.value = if (ftmsSvc != null) "FitShow + FTMS" else "FitShow"
                    log("Активирован протокол ${_protocolLabel.value}")
                    startFitShowKeepAlive(gatt)
                    return
                }
            }

            if (ftmsSvc != null) {
                val dataChar = ftmsSvc.getCharacteristic(BleUuids.FTMS_TREADMILL_DATA)
                ftmsControlChar = ftmsSvc.getCharacteristic(BleUuids.FTMS_CONTROL_POINT)
                if (dataChar != null) {
                    enableNotifications(gatt, dataChar)
                    _protocolLabel.value = "FTMS (0x1826)"
                    log("Активирован стандартный FTMS (0x2ACD)")
                }
            } else {
                _protocolLabel.value = "Неизвестный протокол"
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleTreadmillPacket(characteristic.uuid, value)
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            handleTreadmillPacket(characteristic.uuid, characteristic.value ?: return)
        }
    }

    private fun startFitShowKeepAlive(gatt: BluetoothGatt) {
        keepAliveJob?.cancel()
        keepAliveJob = scope.launch {
            val pollFrame = byteArrayOf(0x02, 0x51, 0x51, 0x03)
            while (isActive && _treadmillConnected.value) {
                fitShowWriteChar?.let { writeCharacteristicCompat(gatt, it, pollFrame) }
                delay(1000L)
            }
        }
    }

    private fun handleTreadmillPacket(uuid: UUID, bytes: ByteArray) {
        val hex = bytes.joinToString(" ") { "%02X".format(it) }
        if (uuid == BleUuids.FTMS_TREADMILL_DATA && bytes.size >= 4) {
            val flags = (bytes[0].toInt() and 0xFF) or ((bytes[1].toInt() and 0xFF) shl 8)
            var offset = 2
            var speed = _telemetry.value.speedKmh
            var distanceKm = _telemetry.value.distanceKm
            if ((flags and 0x01) == 0 && offset + 1 < bytes.size) {
                val rawSpeed = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
                speed = rawSpeed / 100.0
                offset += 2
            }
            if ((flags and 0x02) != 0) offset += 2
            if ((flags and 0x04) != 0 && offset + 2 < bytes.size) {
                val meters = (bytes[offset].toInt() and 0xFF) or
                    ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
                    ((bytes[offset + 2].toInt() and 0xFF) shl 16)
                distanceKm = meters / 1000.0
            }
            _telemetry.update { it.copy(speedKmh = speed, distanceKm = distanceKm) }
            log("FTMS: $hex")
        } else {
            if (bytes.size >= 11 && bytes[0] == 0x02.toByte() && bytes[1] == 0x51.toByte()) {
                val speed = (bytes[3].toInt() and 0xFF) / 10.0
                val distRaw = (bytes[7].toInt() and 0xFF) or ((bytes[8].toInt() and 0xFF) shl 8)
                val kcal = (bytes[9].toInt() and 0xFF) or ((bytes[10].toInt() and 0xFF) shl 8)
                val steps = if (bytes.size >= 13) {
                    (bytes[11].toInt() and 0xFF) or ((bytes[12].toInt() and 0xFF) shl 8)
                } else {
                    _telemetry.value.steps
                }
                _telemetry.update {
                    it.copy(
                        speedKmh = speed,
                        distanceKm = distRaw / 100.0,
                        calories = kcal,
                        steps = steps
                    )
                }
            }
            log("FS: $hex")
        }
    }

    private val hrGattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                _hrConnected.value = true
                log("Пульсометр подключён, ищу 0x180D...")
                runCatching { gatt.discoverServices() }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _hrConnected.value = false
                _heartRateBpm.value = 0
                log("Трансляция пульса отключена")
                runCatching { gatt.close() }
                if (hrGatt === gatt) hrGatt = null
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            runCatching { gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_BALANCED) }
            val hrChar = gatt.getService(BleUuids.HR_SERVICE)?.getCharacteristic(BleUuids.HR_MEASUREMENT)
            if (hrChar != null) {
                enableNotifications(gatt, hrChar)
                log("Подписка на BLE Heart Rate (0x2A37) активна")
            } else {
                log("Устройство не транслирует 0x180D")
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            parseHrPacket(value)
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            parseHrPacket(characteristic.value ?: return)
        }
    }

    private fun parseHrPacket(bytes: ByteArray) {
        if (bytes.size < 2) return
        val is16Bit = (bytes[0].toInt() and 0x01) != 0
        val bpm = if (is16Bit && bytes.size >= 3) {
            (bytes[1].toInt() and 0xFF) or ((bytes[2].toInt() and 0xFF) shl 8)
        } else {
            bytes[1].toInt() and 0xFF
        }
        if (bpm in 30..230) {
            _heartRateBpm.value = bpm
        }
    }
}
