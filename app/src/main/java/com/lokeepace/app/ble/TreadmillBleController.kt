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
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.lokeepace.app.debug.CrashLogger
import com.lokeepace.app.model.BleDeviceInfo
import com.lokeepace.app.model.ConnectionStatusState
import com.lokeepace.app.model.DeviceLinkStatus
import com.lokeepace.app.model.LinkHealth
import com.lokeepace.app.model.TreadmillSpeedMode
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
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

object BleUuids {
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    // FTMS (Fitness Machine Service)
    val FTMS_SERVICE: UUID = UUID.fromString("00001826-0000-1000-8000-00805f9b34fb")
    val FTMS_TREADMILL_DATA: UUID = UUID.fromString("00002acd-0000-1000-8000-00805f9b34fb")
    val FTMS_CONTROL_POINT: UUID = UUID.fromString("00002ad9-0000-1000-8000-00805f9b34fb")
    val FTMS_STATUS: UUID = UUID.fromString("00002ada-0000-1000-8000-00805f9b34fb")
    // FitShow Proprietary
    val FITSHOW_SERVICES = setOf(
        UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb"),
        UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb"),
        UUID.fromString("0000ae00-0000-1000-8000-00805f9b34fb")
    )
    val FITSHOW_NOTIFY: UUID = UUID.fromString("0000fff1-0000-1000-8000-00805f9b34fb")
    val FITSHOW_WRITE: UUID = UUID.fromString("0000fff2-0000-1000-8000-00805f9b34fb")
    // Standard BLE Heart Rate Broadcast (OnePlus Watch 4, chest straps, third-party broadcasters)
    val HR_SERVICE: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
    val HR_MEASUREMENT: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
}

data class TreadmillTelemetry(
    val speedKmh: Double = 0.0,
    val distanceKm: Double = 0.0,
    val steps: Int = 0,
    val calories: Int = 0
)

private data class GattWriteOp(
    val gatt: BluetoothGatt,
    val char: BluetoothGattCharacteristic?,
    val desc: BluetoothGattDescriptor?,
    val payload: ByteArray,
    val writeType: Int,
    val label: String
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

    private val _hrSensorContact = MutableStateFlow(true)
    val hrSensorContact: StateFlow<Boolean> = _hrSensorContact.asStateFlow()

    private val _connectionStatus = MutableStateFlow(ConnectionStatusState())
    val connectionStatus: StateFlow<ConnectionStatusState> = _connectionStatus.asStateFlow()

    private val _rawLog = MutableStateFlow<List<String>>(emptyList())
    val rawLog: StateFlow<List<String>> = _rawLog.asStateFlow()

    @Volatile
    private var packetLoggerEnabled: Boolean = false

    @Volatile
    private var speedMode: TreadmillSpeedMode = TreadmillSpeedMode.RUNNING_1_14

    @Volatile
    private var ftmsControlGranted: Boolean = false

    @Volatile
    private var safetyKeyTripped: Boolean = false

    private var treadmillGatt: BluetoothGatt? = null
    private var hrGatt: BluetoothGatt? = null
    private var lastTreadmillAddress: String? = null
    private var lastHrAddress: String? = null
    private var fitShowWriteChar: BluetoothGattCharacteristic? = null
    private var ftmsControlChar: BluetoothGattCharacteristic? = null

    private var lastTreadmillPacketMs: Long = 0L
    private var lastHrPacketMs: Long = 0L
    private var treadmillReconnectAttempt: Int = 0
    private var hrReconnectAttempt: Int = 0
    private var manualTreadmillDisconnect = true
    private var manualHrDisconnect = true

    private val treadmillQueueLock = Any()
    private val treadmillQueue = ArrayDeque<GattWriteOp>()
    @Volatile
    private var treadmillOpInFlight = false
    private var treadmillTimeoutJob: Job? = null

    private val hrQueueLock = Any()
    private val hrQueue = ArrayDeque<GattWriteOp>()
    @Volatile
    private var hrOpInFlight = false
    private var hrTimeoutJob: Job? = null

    @Volatile
    private var treadmillConnState: Int = BluetoothProfile.STATE_DISCONNECTED
    @Volatile
    private var hrConnState: Int = BluetoothProfile.STATE_DISCONNECTED
    private val hrFirstPacketLogged = AtomicBoolean(false)
    private var hrNoPacketWatchdogJob: Job? = null

    private var keepAliveJob: Job? = null
    private var watchdogJob: Job? = null
    private var scanStopJob: Job? = null
    private var treadmillReconnectJob: Job? = null
    private var hrReconnectJob: Job? = null

    init {
        startWatchdog()
    }

    fun setPacketLoggerEnabled(enabled: Boolean) {
        packetLoggerEnabled = enabled
        if (!enabled) {
            CrashLogger.rotateAndCompressBleLog()
        }
        log("BLE Packet Logger: ${if (enabled) "ВКЛ" else "ВЫКЛ"}")
    }

    fun setSpeedMode(mode: TreadmillSpeedMode) {
        speedMode = mode
        log("Режим скорости дорожки: ${mode.label}")
    }

    private fun log(msg: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val line = "[$stamp] $msg"
        _rawLog.update { (it + line).takeLast(80) }
        CrashLogger.event("BLE", msg)
    }

    private fun logPacket(dir: String, uuid: UUID, data: ByteArray, note: String = "") {
        if (!packetLoggerEnabled) return
        val hex = data.joinToString(" ") { "%02X".format(it) }
        CrashLogger.logBlePacket(dir, uuid.toString().substring(4, 8), hex, note)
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
            val device = result.device ?: return
            val name = runCatching { result.scanRecord?.deviceName ?: device.name }.getOrNull()?.trim().orEmpty()
            val uuids = result.scanRecord?.serviceUuids?.map { it.uuid }?.toSet().orEmpty()
            val lower = name.lowercase(Locale.ROOT)

            val isTreadmill = uuids.contains(BleUuids.FTMS_SERVICE) ||
                uuids.any { it in BleUuids.FITSHOW_SERVICES } ||
                lower.contains("rfx") || lower.contains("t340") || lower.contains("fitshow") ||
                lower.contains("fs-") || lower.contains("treadmill") || lower.contains("walking") ||
                lower.contains("run") || lower.contains("xt") || lower.contains("kingsmith")

            val isHr = uuids.contains(BleUuids.HR_SERVICE) ||
                lower.contains("heart") || lower.contains("hr") || lower.contains("polar") ||
                lower.contains("coospo") || lower.contains("oneplus watch") || lower.contains("watch")

            if (!_showAllDevices.value && !isTreadmill && !isHr) return
            val displayName = name.ifBlank { "BLE ${device.address.takeLast(5)}" }
            val info = BleDeviceInfo(
                address = device.address,
                name = displayName,
                rssi = result.rssi,
                isTreadmillCandidate = isTreadmill,
                isHrCandidate = isHr
            )
            _devices.update { list ->
                val filtered = list.filterNot { it.address == info.address } + info
                filtered.sortedWith(
                    compareByDescending<BleDeviceInfo> { it.isTreadmillCandidate || it.isHrCandidate }
                        .thenByDescending { it.rssi }
                )
            }
        }

        override fun onScanFailed(errorCode: Int) {
            log("Ошибка сканирования BLE: code=$errorCode")
            _isScanning.value = false
        }
    }

    fun startScan() {
        if (!hasScanPermission() || !hasConnectPermission()) {
            log("Нет разрешений Bluetooth")
            return
        }
        val scanner = adapter?.bluetoothLeScanner ?: run {
            log("Bluetooth выключен")
            return
        }
        stopScan()
        _devices.value = emptyList()
        _isScanning.value = true

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            if (_showAllDevices.value) {
                scanner.startScan(null, settings, scanCallback)
                log("Сканирование BLE: все устройства")
            } else {
                scanner.startScan(emptyList(), settings, scanCallback)
                log("Сканирование BLE: дорожки + пульс (умный фильтр)")
            }
        }.onFailure {
            log("Не удалось запустить скан: ${it.message}")
            _isScanning.value = false
        }

        scanStopJob?.cancel()
        scanStopJob = scope.launch {
            delay(15_000L)
            stopScan()
        }
    }

    fun stopScan() {
        scanStopJob?.cancel()
        scanStopJob = null
        if (_isScanning.value) {
            runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
            _isScanning.value = false
            log("Скан остановлен")
        }
    }

    fun connectTreadmill(address: String) {
        if (!hasConnectPermission()) return
        val activeAddr = treadmillGatt?.device?.address
        if (activeAddr != null && activeAddr.equals(address, ignoreCase = true) &&
            (treadmillConnState == BluetoothProfile.STATE_CONNECTED || treadmillConnState == BluetoothProfile.STATE_CONNECTING)
        ) {
            log("Дорожка $address уже подключена — повторное подключение пропущено")
            return
        }
        val device = runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return
        stopScan()
        manualTreadmillDisconnect = false
        lastTreadmillAddress = address
        treadmillReconnectJob?.cancel()
        closeTreadmillGattOnly()
        safetyKeyTripped = false
        ftmsControlGranted = false
        treadmillConnState = BluetoothProfile.STATE_CONNECTING
        log("Подключение к дорожке $address...")
        updateLinkStatuses(treadmillOverride = LinkHealth.CONNECTING)
        treadmillGatt = device.connectGatt(context, false, treadmillCallback, BluetoothDevice.TRANSPORT_LE)
    }

    fun disconnectTreadmill() {
        manualTreadmillDisconnect = true
        treadmillReconnectJob?.cancel()
        treadmillReconnectAttempt = 0
        closeTreadmillGattOnly()
        _treadmillConnected.value = false
        _protocolLabel.value = "Не подключена"
        ftmsControlGranted = false
        updateLinkStatuses(treadmillOverride = LinkHealth.DISCONNECTED)
        log("Дорожка отключена")
    }

    private fun clearTreadmillQueue() {
        treadmillTimeoutJob?.cancel()
        treadmillTimeoutJob = null
        synchronized(treadmillQueueLock) {
            treadmillQueue.clear()
            treadmillOpInFlight = false
        }
    }

    private fun clearHrQueue() {
        hrTimeoutJob?.cancel()
        hrTimeoutJob = null
        synchronized(hrQueueLock) {
            hrQueue.clear()
            hrOpInFlight = false
        }
    }

    private fun resetHrPacketDiagnostics() {
        hrNoPacketWatchdogJob?.cancel()
        hrNoPacketWatchdogJob = null
        hrFirstPacketLogged.set(false)
    }

    private fun closeTreadmillGattOnly() {
        treadmillConnState = BluetoothProfile.STATE_DISCONNECTED
        clearTreadmillQueue()
        keepAliveJob?.cancel()
        keepAliveJob = null
        fitShowWriteChar = null
        ftmsControlChar = null
        ftmsControlGranted = false
        runCatching { treadmillGatt?.disconnect() }
        runCatching { treadmillGatt?.close() }
        treadmillGatt = null
    }

    fun connectHr(address: String) {
        if (!hasConnectPermission()) return
        val activeAddr = hrGatt?.device?.address
        if (activeAddr != null && activeAddr.equals(address, ignoreCase = true) &&
            (hrConnState == BluetoothProfile.STATE_CONNECTED || hrConnState == BluetoothProfile.STATE_CONNECTING)
        ) {
            log("Часы/HR $address уже подключены — повторное подключение пропущено")
            return
        }
        val device = runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return
        stopScan()
        manualHrDisconnect = false
        lastHrAddress = address
        hrReconnectJob?.cancel()
        closeHrGattOnly()
        hrConnState = BluetoothProfile.STATE_CONNECTING
        log("Подключение к пульсометру/часам $address...")
        updateLinkStatuses(hrOverride = LinkHealth.CONNECTING)
        hrGatt = device.connectGatt(context, false, hrCallback, BluetoothDevice.TRANSPORT_LE)
    }

    fun disconnectHr() {
        manualHrDisconnect = true
        hrReconnectJob?.cancel()
        hrReconnectAttempt = 0
        closeHrGattOnly()
        _hrConnected.value = false
        _heartRateBpm.value = 0
        _hrDeviceName.value = "Часы не подключены"
        updateLinkStatuses(hrOverride = LinkHealth.DISCONNECTED)
        log("Пульсометр/часы отключены")
    }

    private fun closeHrGattOnly() {
        hrConnState = BluetoothProfile.STATE_DISCONNECTED
        clearHrQueue()
        resetHrPacketDiagnostics()
        runCatching { hrGatt?.disconnect() }
        runCatching { hrGatt?.close() }
        hrGatt = null
    }

    fun reconnectNow() {
        if (!manualTreadmillDisconnect) {
            lastTreadmillAddress?.let { connectTreadmill(it) }
        }
        if (!manualHrDisconnect) {
            lastHrAddress?.let { connectHr(it) }
        }
    }

    // --- Serialized GATT command queue ---

    private fun enqueueWrite(op: GattWriteOp, priority: Boolean = false) {
        val isHr = op.gatt === hrGatt
        if (isHr) {
            synchronized(hrQueueLock) {
                if (priority) hrQueue.addFirst(op) else hrQueue.addLast(op)
            }
            drainHrQueue()
        } else {
            synchronized(treadmillQueueLock) {
                if (priority) treadmillQueue.addFirst(op) else treadmillQueue.addLast(op)
            }
            drainTreadmillQueue()
        }
    }

    private fun drainTreadmillQueue() {
        val op: GattWriteOp
        synchronized(treadmillQueueLock) {
            if (treadmillOpInFlight) return
            op = treadmillQueue.pollFirst() ?: return
            treadmillOpInFlight = true
        }
        treadmillTimeoutJob?.cancel()
        treadmillTimeoutJob = scope.launch {
            delay(1_500L)
            if (treadmillOpInFlight) {
                log("GATT (дорожка) таймаут: ${op.label}")
                treadmillOpInFlight = false
                drainTreadmillQueue()
            }
        }
        executeGattOp(op, isHr = false)
    }

    private fun drainHrQueue() {
        val op: GattWriteOp
        synchronized(hrQueueLock) {
            if (hrOpInFlight) return
            op = hrQueue.pollFirst() ?: return
            hrOpInFlight = true
        }
        hrTimeoutJob?.cancel()
        hrTimeoutJob = scope.launch {
            delay(1_500L)
            if (hrOpInFlight) {
                log("GATT (часы) таймаут: ${op.label}")
                hrOpInFlight = false
                drainHrQueue()
            }
        }
        executeGattOp(op, isHr = true)
    }

    private fun executeGattOp(op: GattWriteOp, isHr: Boolean) {
        runCatching {
            if (op.desc != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    op.gatt.writeDescriptor(op.desc, op.payload)
                } else {
                    @Suppress("DEPRECATION")
                    op.desc.value = op.payload
                    @Suppress("DEPRECATION")
                    op.gatt.writeDescriptor(op.desc)
                }
            } else if (op.char != null) {
                logPacket("TX", op.char.uuid, op.payload, op.label)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    op.gatt.writeCharacteristic(op.char, op.payload, op.writeType)
                } else {
                    @Suppress("DEPRECATION")
                    op.char.writeType = op.writeType
                    @Suppress("DEPRECATION")
                    op.char.value = op.payload
                    @Suppress("DEPRECATION")
                    op.gatt.writeCharacteristic(op.char)
                }
            } else {
                completeGattOp(isHr)
            }
        }.onFailure {
            log("GATT ошибка ${op.label}: ${it.message}")
            completeGattOp(isHr)
        }
    }

    private fun completeGattOp(isHr: Boolean) {
        if (isHr) {
            hrTimeoutJob?.cancel()
            hrOpInFlight = false
            drainHrQueue()
        } else {
            treadmillTimeoutJob?.cancel()
            treadmillOpInFlight = false
            drainTreadmillQueue()
        }
    }

    // --- FTMS Control Point Commands (NO incline commands for RFX T340F!) ---

    fun requestFtmsControl() {
        val gatt = treadmillGatt ?: return
        val ctrl = ftmsControlChar ?: return
        enqueueWrite(
            GattWriteOp(
                gatt = gatt,
                char = ctrl,
                desc = null,
                payload = byteArrayOf(0x00),
                writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                label = "FTMS RequestControl"
            )
        )
    }

    fun sendStartOrResume() {
        if (safetyKeyTripped) {
            log("Заблокирован старт: сработал ключ безопасности")
            return
        }
        val gatt = treadmillGatt ?: return
        val ctrl = ftmsControlChar
        if (ctrl != null) {
            if (!ftmsControlGranted) requestFtmsControl()
            enqueueWrite(
                GattWriteOp(
                    gatt = gatt,
                    char = ctrl,
                    desc = null,
                    payload = byteArrayOf(0x07),
                    writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                    label = "FTMS Start/Resume"
                )
            )
            log("Отправлено FTMS Start/Resume")
        }
    }

    fun sendPause() {
        val gatt = treadmillGatt ?: return
        val ctrl = ftmsControlChar
        if (ctrl != null) {
            enqueueWrite(
                GattWriteOp(
                    gatt = gatt,
                    char = ctrl,
                    desc = null,
                    payload = byteArrayOf(0x08, 0x02),
                    writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                    label = "FTMS Pause"
                ),
                priority = true
            )
            log("Отправлено FTMS Pause")
        }
    }

    fun sendStop() {
        val gatt = treadmillGatt ?: return
        val ctrl = ftmsControlChar
        if (ctrl != null) {
            enqueueWrite(
                GattWriteOp(
                    gatt = gatt,
                    char = ctrl,
                    desc = null,
                    payload = byteArrayOf(0x08, 0x01),
                    writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                    label = "FTMS Stop"
                ),
                priority = true
            )
            log("Отправлено FTMS Stop (priority)")
        }
    }

    fun sendTargetSpeed(kmh: Double) {
        if (safetyKeyTripped) {
            log("SPEED blocked: safety key tripped")
            return
        }
        val clamped = kmh.coerceIn(speedMode.minKmh, speedMode.maxKmh)
        val gatt = treadmillGatt ?: return
        val ctrl = ftmsControlChar ?: run {
            log("FTMS Control Point недоступен (только чтение)")
            return
        }
        if (!ftmsControlGranted) requestFtmsControl()
        val raw = (clamped * 100.0).toInt()
        val payload = byteArrayOf(
            0x02,
            (raw and 0xFF).toByte(),
            ((raw shr 8) and 0xFF).toByte()
        )
        enqueueWrite(
            GattWriteOp(
                gatt = gatt,
                char = ctrl,
                desc = null,
                payload = payload,
                writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                label = "FTMS SetSpeed %.1f".format(Locale.US, clamped)
            )
        )
        log("Задана скорость %.1f км/ч (FTMS, режим ${speedMode.label})".format(clamped))
    }

    private fun enableCccd(gatt: BluetoothGatt, ch: BluetoothGattCharacteristic, indicate: Boolean = false) {
        gatt.setCharacteristicNotification(ch, true)
        val cccd = ch.getDescriptor(BleUuids.CCCD) ?: return
        val value = if (indicate) {
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        } else {
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        }
        enqueueWrite(
            GattWriteOp(
                gatt = gatt,
                char = null,
                desc = cccd,
                payload = value,
                writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                label = "CCCD ${ch.uuid.toString().substring(4, 8)}"
            )
        )
    }

    // --- Watchdog & Backoff Reconnect ---

    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            while (isActive) {
                delay(500L)
                updateLinkStatuses()
            }
        }
    }

    private fun updateLinkStatuses(
        treadmillOverride: LinkHealth? = null,
        hrOverride: LinkHealth? = null
    ) {
        val now = SystemClock.elapsedRealtime()
        val tAge = if (lastTreadmillPacketMs > 0L) now - lastTreadmillPacketMs else null
        val hAge = if (lastHrPacketMs > 0L) now - lastHrPacketMs else null

        val tHealth = treadmillOverride ?: when {
            !_treadmillConnected.value -> if (!manualTreadmillDisconnect && treadmillReconnectAttempt > 0) LinkHealth.RECONNECTING else LinkHealth.DISCONNECTED
            tAge == null -> LinkHealth.CONNECTED
            tAge >= 5_000L -> LinkHealth.LOST
            tAge >= 2_500L -> LinkHealth.STALE
            else -> LinkHealth.CONNECTED
        }

        val hHealth = hrOverride ?: when {
            !_hrConnected.value -> if (!manualHrDisconnect && hrReconnectAttempt > 0) LinkHealth.RECONNECTING else LinkHealth.DISCONNECTED
            hAge == null -> LinkHealth.CONNECTED
            hAge >= 5_000L -> LinkHealth.LOST
            hAge >= 2_500L -> LinkHealth.STALE
            else -> LinkHealth.CONNECTED
        }

        if (hHealth == LinkHealth.LOST && _heartRateBpm.value != 0) {
            _heartRateBpm.value = 0
        }

        _connectionStatus.value = ConnectionStatusState(
            treadmill = DeviceLinkStatus(
                health = tHealth,
                label = _treadmillName.value,
                protocol = if (_treadmillConnected.value) _protocolLabel.value else null,
                lastPacketAgeMs = tAge,
                reconnectAttempt = treadmillReconnectAttempt,
                isControlGranted = ftmsControlGranted
            ),
            heartRate = DeviceLinkStatus(
                health = hHealth,
                label = _hrDeviceName.value,
                protocol = if (_hrConnected.value) "BLE 0x180D" else null,
                lastPacketAgeMs = hAge,
                reconnectAttempt = hrReconnectAttempt
            ),
            safetyKeyTripped = safetyKeyTripped
        )
    }

    private fun scheduleTreadmillReconnect() {
        if (manualTreadmillDisconnect || lastTreadmillAddress == null) return
        treadmillReconnectJob?.cancel()
        val delays = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L)
        val waitMs = delays[treadmillReconnectAttempt.coerceAtMost(delays.lastIndex)]
        treadmillReconnectAttempt++
        updateLinkStatuses(treadmillOverride = LinkHealth.RECONNECTING)
        treadmillReconnectJob = scope.launch {
            log("Переподключение к дорожке через ${waitMs / 1000} с (попытка #$treadmillReconnectAttempt)")
            delay(waitMs)
            // SAFETY: reconnect NEVER auto-sends Start (0x07)!
            lastTreadmillAddress?.let { connectTreadmill(it) }
        }
    }

    private fun scheduleHrReconnect() {
        if (manualHrDisconnect || lastHrAddress == null) return
        hrReconnectJob?.cancel()
        val delays = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L)
        val waitMs = delays[hrReconnectAttempt.coerceAtMost(delays.lastIndex)]
        hrReconnectAttempt++
        updateLinkStatuses(hrOverride = LinkHealth.RECONNECTING)
        hrReconnectJob = scope.launch {
            log("Переподключение к часам/HR через ${waitMs / 1000} с (попытка #$hrReconnectAttempt)")
            delay(waitMs)
            lastHrAddress?.let { connectHr(it) }
        }
    }

    // --- Callbacks ---

    private val treadmillCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                treadmillConnState = BluetoothProfile.STATE_CONNECTED
                treadmillReconnectAttempt = 0
                lastTreadmillPacketMs = SystemClock.elapsedRealtime()
                _treadmillConnected.value = true
                _treadmillName.value = runCatching { gatt.device.name }.getOrNull()?.ifBlank { "RFX T340F" } ?: "RFX T340F"
                log("Подключено к ${_treadmillName.value}, опрос сервисов...")
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                treadmillConnState = BluetoothProfile.STATE_DISCONNECTED
                clearTreadmillQueue()
                _treadmillConnected.value = false
                ftmsControlGranted = false
                keepAliveJob?.cancel()
                log("Дорожка отключилась (status=$status)")
                updateLinkStatuses(treadmillOverride = if (manualTreadmillDisconnect) LinkHealth.DISCONNECTED else LinkHealth.LOST)
                if (!manualTreadmillDisconnect) scheduleTreadmillReconnect()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                log("Ошибка discoverServices: $status")
                return
            }
            val ftmsService = gatt.getService(BleUuids.FTMS_SERVICE)
            val fitShowService = BleUuids.FITSHOW_SERVICES.firstNotNullOfOrNull { gatt.getService(it) }

            val protoParts = mutableListOf<String>()

            // Always inspect FTMS control & telemetry even if FitShow is also present!
            if (ftmsService != null) {
                val ctrl = ftmsService.getCharacteristic(BleUuids.FTMS_CONTROL_POINT)
                val data = ftmsService.getCharacteristic(BleUuids.FTMS_TREADMILL_DATA)
                val st = ftmsService.getCharacteristic(BleUuids.FTMS_STATUS)
                if (ctrl != null) {
                    ftmsControlChar = ctrl
                    enableCccd(gatt, ctrl, indicate = true)
                    requestFtmsControl()
                }
                if (data != null) {
                    enableCccd(gatt, data, indicate = false)
                }
                if (st != null) {
                    enableCccd(gatt, st, indicate = false)
                }
                protoParts += "FTMS"
            }

            if (fitShowService != null) {
                val notifyCh = fitShowService.getCharacteristic(BleUuids.FITSHOW_NOTIFY)
                val writeCh = fitShowService.getCharacteristic(BleUuids.FITSHOW_WRITE)
                if (writeCh != null) fitShowWriteChar = writeCh
                if (notifyCh != null) enableCccd(gatt, notifyCh, indicate = false)
                protoParts += "FitShow"
                startFitShowKeepAlive(gatt)
            }

            val finalProto = if (protoParts.isNotEmpty()) protoParts.joinToString(" + ") else "Неизвестный GATT"
            _protocolLabel.value = finalProto
            log("Найден протокол: $finalProto")
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            completeGattOp(isHr = false)
        }

        override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                log("Ошибка записи ${characteristic.uuid.toString().substring(4, 8)}: status=$status")
            }
            completeGattOp(isHr = false)
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            handleTreadmillPacket(characteristic.uuid, characteristic.value ?: return)
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            handleTreadmillPacket(characteristic.uuid, value)
        }
    }

    private fun startFitShowKeepAlive(gatt: BluetoothGatt) {
        keepAliveJob?.cancel()
        keepAliveJob = scope.launch {
            while (isActive && _treadmillConnected.value) {
                val w = fitShowWriteChar ?: break
                val poll = byteArrayOf(0x02, 0x51, 0x51, 0x03)
                enqueueWrite(
                    GattWriteOp(
                        gatt = gatt,
                        char = w,
                        desc = null,
                        payload = poll,
                        writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE,
                        label = "FitShow Poll"
                    )
                )
                delay(1_200L)
            }
        }
    }

    private fun handleTreadmillPacket(uuid: UUID, bytes: ByteArray) {
        lastTreadmillPacketMs = SystemClock.elapsedRealtime()
        logPacket("RX", uuid, bytes)
        when (uuid) {
            BleUuids.FTMS_TREADMILL_DATA -> parseFtmsTreadmillData(bytes)
            BleUuids.FTMS_CONTROL_POINT -> parseFtmsControlResponse(bytes)
            BleUuids.FTMS_STATUS -> parseFtmsStatus(bytes)
            BleUuids.FITSHOW_NOTIFY -> parseFitShowFrame(bytes)
        }
    }

    private fun parseFtmsControlResponse(bytes: ByteArray) {
        if (bytes.size >= 3 && (bytes[0].toInt() and 0xFF) == 0x80) {
            val req = bytes[1].toInt() and 0xFF
            val res = bytes[2].toInt() and 0xFF
            if (req == 0x00 && res == 0x01) {
                ftmsControlGranted = true
                log("FTMS контроль получен (0x00 → OK)")
            } else if (res == 0x05) {
                ftmsControlGranted = false
                log("FTMS контроль потерян (0x05), запрашиваю снова")
                requestFtmsControl()
            } else if (res != 0x01) {
                log("FTMS ошибка ответа: op=0x%02X res=0x%02X".format(req, res))
            }
        }
    }

    private fun parseFtmsStatus(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        val code = bytes[0].toInt() and 0xFF
        if (code == 0x03) {
            safetyKeyTripped = true
            log("СРАБОТАЛ КЛЮЧ БЕЗОПАСНОСТИ (0x03)")
            updateLinkStatuses()
        } else if (code == 0x04) {
            safetyKeyTripped = false
        }
    }

    private fun parseFtmsTreadmillData(bytes: ByteArray) {
        if (bytes.size < 4) return
        val flags = (bytes[0].toInt() and 0xFF) or ((bytes[1].toInt() and 0xFF) shl 8)
        var offset = 2
        // Instantaneous Speed is present when bit 0 == 0
        val speedKmh = if ((flags and 0x0001) == 0 && offset + 2 <= bytes.size) {
            val raw = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
            offset += 2
            raw / 100.0
        } else _telemetry.value.speedKmh

        // Average Speed (bit 1)
        if ((flags and 0x0002) != 0 && offset + 2 <= bytes.size) offset += 2

        // Total Distance (bit 2, uint24 meters)
        val distKm = if ((flags and 0x0004) != 0 && offset + 3 <= bytes.size) {
            val m = (bytes[offset].toInt() and 0xFF) or
                ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
                ((bytes[offset + 2].toInt() and 0xFF) shl 16)
            offset += 3
            m / 1000.0
        } else _telemetry.value.distanceKm

        // Skip Inclination (bit 3, 4 bytes) & Elevation Gain (bit 4, 4 bytes)
        if ((flags and 0x0008) != 0 && offset + 4 <= bytes.size) offset += 4
        if ((flags and 0x0010) != 0 && offset + 4 <= bytes.size) offset += 4
        // Skip Pace (bit 5, 1 byte) & Avg Pace (bit 6, 1 byte)
        if ((flags and 0x0020) != 0 && offset + 1 <= bytes.size) offset += 1
        if ((flags and 0x0040) != 0 && offset + 1 <= bytes.size) offset += 1

        // Expended Energy (bit 7, total kcal uint16)
        val kcal = if ((flags and 0x0080) != 0 && offset + 5 <= bytes.size) {
            val v = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
            offset += 5
            v
        } else _telemetry.value.calories

        _telemetry.update { it.copy(speedKmh = speedKmh, distanceKm = distKm, calories = kcal) }
    }

    private fun parseFitShowFrame(bytes: ByteArray) {
        if (bytes.size < 10 || bytes[0] != 0x02.toByte() || bytes[1] != 0x51.toByte()) return
        val endIdx = bytes.lastIndex
        if (bytes[endIdx] != 0x03.toByte()) return
        // Verify XOR checksum (bytes 1 .. endIdx-2)
        var xor = 0
        for (i in 1 until endIdx - 1) xor = xor xor (bytes[i].toInt() and 0xFF)
        if (xor != (bytes[endIdx - 1].toInt() and 0xFF)) return

        val speedKmh = (bytes[3].toInt() and 0xFF) / 10.0
        val distKm = (((bytes[7].toInt() and 0xFF) shl 8) or (bytes[8].toInt() and 0xFF)) / 100.0
        _telemetry.update { it.copy(speedKmh = speedKmh, distanceKm = distKm) }
    }

    private val hrCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                hrConnState = BluetoothProfile.STATE_CONNECTED
                hrReconnectAttempt = 0
                lastHrPacketMs = SystemClock.elapsedRealtime()
                _hrConnected.value = true
                _hrDeviceName.value = runCatching { gatt.device.name }.getOrNull()?.ifBlank { "Пульсометр BLE" } ?: "Пульсометр BLE"
                log("Подключены часы/HR: ${_hrDeviceName.value}")
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                hrConnState = BluetoothProfile.STATE_DISCONNECTED
                clearHrQueue()
                resetHrPacketDiagnostics()
                _hrConnected.value = false
                _heartRateBpm.value = 0
                log("Пульсометр отключился (status=$status)")
                updateLinkStatuses(hrOverride = if (manualHrDisconnect) LinkHealth.DISCONNECTED else LinkHealth.LOST)
                if (!manualHrDisconnect) scheduleHrReconnect()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            val hrChar = gatt.getService(BleUuids.HR_SERVICE)?.getCharacteristic(BleUuids.HR_MEASUREMENT)
            if (hrChar != null) {
                enableCccd(gatt, hrChar, indicate = false)
                log("Подписка на пульс 0x180D/0x2A37 активна")
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            completeGattOp(isHr = true)
            if (status == BluetoothGatt.GATT_SUCCESS && descriptor.characteristic?.uuid == BleUuids.HR_MEASUREMENT) {
                hrNoPacketWatchdogJob?.cancel()
                hrFirstPacketLogged.set(false)
                hrNoPacketWatchdogJob = scope.launch {
                    delay(6_000L)
                    if (!hrFirstPacketLogged.get() && hrConnState == BluetoothProfile.STATE_CONNECTED) {
                        log("За 6 с после подписки 0x2A37 пульс не пришёл — включи трансляцию пульса (HR Broadcast) на часах")
                    }
                }
            }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            handleHrPacket(characteristic.uuid, characteristic.value ?: return)
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            handleHrPacket(characteristic.uuid, value)
        }
    }

    private fun handleHrPacket(uuid: UUID, bytes: ByteArray) {
        if (uuid != BleUuids.HR_MEASUREMENT || bytes.size < 2) return
        lastHrPacketMs = SystemClock.elapsedRealtime()
        logPacket("RX", uuid, bytes, "HR")
        val flags = bytes[0].toInt() and 0xFF
        val is16Bit = (flags and 0x01) != 0
        val contactSupported = (flags and 0x04) != 0
        val contactDetected = (flags and 0x02) != 0
        _hrSensorContact.value = !contactSupported || contactDetected

        val bpm = if (is16Bit && bytes.size >= 3) {
            (bytes[1].toInt() and 0xFF) or ((bytes[2].toInt() and 0xFF) shl 8)
        } else {
            bytes[1].toInt() and 0xFF
        }
        if (hrFirstPacketLogged.compareAndSet(false, true)) {
            hrNoPacketWatchdogJob?.cancel()
            hrNoPacketWatchdogJob = null
            log("Первый пакет пульса получен: $bpm уд/мин (контакт=${if (_hrSensorContact.value) "да" else "нет"})")
        }
        _heartRateBpm.value = if (_hrSensorContact.value) bpm else 0
    }

    fun closeAll() {
        stopScan()
        disconnectTreadmill()
        disconnectHr()
        watchdogJob?.cancel()
        treadmillTimeoutJob?.cancel()
        hrTimeoutJob?.cancel()
        hrNoPacketWatchdogJob?.cancel()
    }
}
