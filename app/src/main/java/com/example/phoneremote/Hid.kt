package com.example.phoneremote

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.BLUETOOTH_ADVERTISE
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

enum class ConnectionState {
    OFFLINE,
    INITIALIZING,
    READY,
    CONNECTING,
    CONNECTED
}

data class ScannedDevice(
    val device: BluetoothDevice,
    val name: String,
    val address: String,
    val isComputer: Boolean
)

@SuppressLint("MissingPermission")
class Hid private constructor(private val ctx: Context) {

    companion object {
        @Volatile
        private var instance: Hid? = null

        fun getInstance(context: Context): Hid {
            return instance ?: synchronized(this) {
                instance ?: Hid(context.applicationContext).also { instance = it }
            }
        }

        fun resetForTests() {
            synchronized(this) {
                instance?.stop()
                instance = null
            }
        }
    }

    val store = DeviceStore(ctx)

    private val bluetoothManager: BluetoothManager? = runCatching {
        ctx.getSystemService(BluetoothManager::class.java)
    }.getOrNull()
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val mainHandler = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()

    @Volatile
    private var proxy: BluetoothHidDevice? = null

    @Volatile
    private var host: BluetoothDevice? = null

    @Volatile
    private var buttons = 0

    @Volatile
    private var capsStart = 0L

    private var connectStartedAt = 0L
    private var connectingAddress: String? = null
    private var pendingConnectAddress: String? = null
    private var bondingAddress: String? = null
    private var receiverRegistered = false
    private var didAutoConnect = false
    private var connectTimeoutRunnable: Runnable? = null
    private var pingTimeoutRunnable: Runnable? = null

    var onMediaDispatchForTest: ((Int) -> Unit)? = null

    var connectionState by mutableStateOf(ConnectionState.OFFLINE)
        private set
    var status by mutableStateOf("Starting")
        private set
    var lastError by mutableStateOf<String?>(null)
        private set
    var isRegistered by mutableStateOf(false)
        private set
    var isBluetoothEnabled by mutableStateOf(adapter?.isEnabled == true)
        private set
    var isScanning by mutableStateOf(false)
        private set
    var connectedName by mutableStateOf<String?>(null)
        private set
    var connectedAddress by mutableStateOf<String?>(null)
        private set
    var latency by mutableStateOf("Not tested")
        private set

    var bondedDevices by mutableStateOf<List<BluetoothDevice>>(emptyList())
        private set
    var nearbyDevices by mutableStateOf<List<ScannedDevice>>(emptyList())
        private set

    var removedAddresses by mutableStateOf(store.getRemovedAddresses())
        private set
    var customNames by mutableStateOf(store.getCustomNames())
        private set
    var favouriteAddress by mutableStateOf(store.getFavouriteAddress())
        private set
    var autoConnectEnabled by mutableStateOf(store.isAutoConnect())
        private set
    var hapticsEnabled by mutableStateOf(store.isHapticsEnabled())
        private set
    var volumeSlideEnabled by mutableStateOf(store.isVolumeSlideEnabled())
        private set
    var shortcuts by mutableStateOf(store.getShortcuts())
        private set

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            HidCodec.safeRun { block() }
        } else {
            mainHandler.post { HidCodec.safeRun { block() } }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            runOnMain {
                when (action) {
                    BluetoothAdapter.ACTION_STATE_CHANGED -> {
                        val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                        when (state) {
                            BluetoothAdapter.STATE_ON -> {
                                isBluetoothEnabled = true
                                lastError = null
                                start()
                            }
                            BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                                isBluetoothEnabled = false
                                isScanning = false
                                handleDisconnectedState("Bluetooth is off")
                                closeProxyOnly()
                                connectionState = ConnectionState.OFFLINE
                            }
                        }
                    }
                    BluetoothDevice.ACTION_FOUND -> {
                        val device = intent.parcelableDevice(BluetoothDevice.EXTRA_DEVICE) ?: return@runOnMain
                        if (!hasConnectPermission()) return@runOnMain
                        val address = device.address ?: return@runOnMain
                        if (device.bondState == BluetoothDevice.BOND_BONDED) return@runOnMain
                        val rawName = runCatching { device.name }.getOrNull()?.trim()
                        if (rawName.isNullOrEmpty()) return@runOnMain
                        val majorClass = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull()
                        val isComputer = majorClass == BluetoothClass.Device.Major.COMPUTER
                        val entry = ScannedDevice(device, rawName, address, isComputer)
                        val updated = nearbyDevices.filterNot { it.address == address } + entry
                        nearbyDevices = updated.sortedWith(
                            compareByDescending<ScannedDevice> { it.isComputer }.thenBy { it.name.lowercase() }
                        )
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        isScanning = false
                    }
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        val device = intent.parcelableDevice(BluetoothDevice.EXTRA_DEVICE) ?: return@runOnMain
                        if (!hasConnectPermission()) return@runOnMain
                        val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                        val prevState = intent.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, BluetoothDevice.BOND_NONE)
                        when (bondState) {
                            BluetoothDevice.BOND_BONDING -> {
                                bondingAddress = device.address
                                status = "Pairing with ${displayName(device)}..."
                                lastError = null
                            }
                            BluetoothDevice.BOND_BONDED -> {
                                refreshBonded()
                                nearbyDevices = nearbyDevices.filterNot { it.address == device.address }
                                if (bondingAddress == device.address || prevState == BluetoothDevice.BOND_BONDING) {
                                    bondingAddress = null
                                    lastError = null
                                    mainHandler.postDelayed({ connect(device) }, 400)
                                }
                            }
                            BluetoothDevice.BOND_NONE -> {
                                if (bondingAddress == device.address) {
                                    bondingAddress = null
                                    status = if (isRegistered) "Ready" else "Not registered"
                                    lastError = "Pairing cancelled or rejected by ${displayName(device)}."
                                }
                                refreshBonded()
                            }
                        }
                    }
                }
            }
        }
    }

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(plugged: BluetoothDevice?, registered: Boolean) {
            runOnMain {
                isRegistered = registered
                refreshBonded()
                if (!registered) {
                    if (host != null) handleDisconnectedState("HID unregistered")
                    connectionState = if (isBluetoothEnabled) ConnectionState.INITIALIZING else ConnectionState.OFFLINE
                    status = "HID profile unregistered"
                    return@runOnMain
                }

                val alreadyConnected = plugged ?: runCatching { proxy?.connectedDevices?.firstOrNull() }.getOrNull()
                if (alreadyConnected != null) {
                    markConnected(alreadyConnected)
                    return@runOnMain
                }

                connectionState = ConnectionState.READY
                status = "Ready to connect"

                val pending = pendingConnectAddress?.let { addr -> bondedDevices.find { it.address == addr } }
                if (pending != null) {
                    pendingConnectAddress = null
                    mainHandler.postDelayed({ connect(pending) }, 250)
                    return@runOnMain
                }

                if (autoConnectEnabled && !didAutoConnect) {
                    didAutoConnect = true
                    val targetAddr = favouriteAddress?.takeIf { it !in removedAddresses }
                        ?: store.getLastAddress()?.takeIf { it !in removedAddresses }
                    val target = targetAddr?.let { addr -> bondedDevices.find { it.address == addr } }
                    if (target != null) {
                        mainHandler.postDelayed({ connect(target) }, 350)
                    }
                }
            }
        }

        override fun onConnectionStateChanged(d: BluetoothDevice?, state: Int) {
            runOnMain {
                val device = d ?: return@runOnMain
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> markConnected(device)
                    BluetoothProfile.STATE_CONNECTING -> {
                        connectingAddress = device.address
                        connectionState = ConnectionState.CONNECTING
                        status = "Connecting to ${displayName(device)}..."
                    }
                    BluetoothProfile.STATE_DISCONNECTING -> {
                        status = "Disconnecting from ${displayName(device)}..."
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        val wasAttemptingThis = connectingAddress == device.address ||
                            (connectStartedAt > 0L && SystemClock.elapsedRealtime() - connectStartedAt < 5000L)
                        handleDisconnectedState("Disconnected")
                        if (pendingConnectAddress != null) {
                            val nextAddr = pendingConnectAddress
                            pendingConnectAddress = null
                            val nextDevice = bondedDevices.find { it.address == nextAddr }
                            if (nextDevice != null) {
                                mainHandler.postDelayed({ connect(nextDevice) }, 300)
                                return@runOnMain
                            }
                        }
                        if (wasAttemptingThis) {
                            lastError = "Could not connect to ${displayName(device)}. Ensure PC Bluetooth is on. If paired before opening Phone Remote, unpair on both Phone & PC and pair again here."
                        }
                    }
                }
                refreshBonded()
            }
        }

        override fun onGetReport(d: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
            val device = d ?: return
            val report = HidCodec.emptyReportForId(id.toInt())
            HidCodec.safeRun {
                if (report == null) {
                    proxy?.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
                } else {
                    proxy?.replyReport(device, type, id, report)
                }
            }
        }

        override fun onSetReport(d: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
            d?.let { device ->
                HidCodec.safeRun { proxy?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS) }
            }
            runOnMain { led() }
        }

        override fun onSetProtocol(d: BluetoothDevice?, protocol: Byte) {
            // Host negotiated boot or report protocol.
        }

        override fun onInterruptData(d: BluetoothDevice?, reportId: Byte, data: ByteArray?) {
            runOnMain { led() }
        }

        override fun onVirtualCableUnplug(d: BluetoothDevice?) {
            runOnMain {
                if (d == null || host?.address == d.address) {
                    handleDisconnectedState("Disconnected by host")
                }
            }
        }
    }

    fun invokeCallbackForTestNullSafety() {
        callback.onAppStatusChanged(null, false)
        callback.onConnectionStateChanged(null, BluetoothProfile.STATE_DISCONNECTED)
        callback.onGetReport(null, 1, 1, 8)
        callback.onSetReport(null, 2, 1, null)
        callback.onSetProtocol(null, 1)
        callback.onInterruptData(null, 1, null)
        callback.onVirtualCableUnplug(null)
    }

    fun hasConnectPermission(): Boolean {
        return Build.VERSION.SDK_INT < 31 ||
            ContextCompat.checkSelfPermission(ctx, BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    }

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= 31) {
            ContextCompat.checkSelfPermission(ctx, BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(ctx, ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(ctx, ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasAdvertisePermission(): Boolean {
        return Build.VERSION.SDK_INT < 31 ||
            ContextCompat.checkSelfPermission(ctx, BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureReceiverRegistered() {
        if (receiverRegistered) return
        HidCodec.safeRun {
            val filter = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                ctx.registerReceiver(receiver, filter)
            }
            receiverRegistered = true
        }
    }

    fun start() {
        ensureReceiverRegistered()
        isBluetoothEnabled = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

        val btAdapter = adapter
        if (btAdapter == null) {
            connectionState = ConnectionState.OFFLINE
            status = "Bluetooth not supported"
            lastError = "This device has no Bluetooth adapter."
            return
        }
        if (!isBluetoothEnabled) {
            connectionState = ConnectionState.OFFLINE
            status = "Bluetooth is off"
            return
        }
        if (!hasConnectPermission()) {
            connectionState = ConnectionState.OFFLINE
            status = "Nearby devices permission needed"
            return
        }

        refreshBonded()

        val existingProxy = proxy
        if (existingProxy != null) {
            if (!isRegistered) {
                registerHidApp(existingProxy)
            }
            return
        }

        connectionState = ConnectionState.INITIALIZING
        status = "Starting Bluetooth HID..."
        lastError = null

        val ok = runCatching {
            btAdapter.getProfileProxy(ctx, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, p: BluetoothProfile) {
                    runOnMain {
                        val hidProxy = p as? BluetoothHidDevice ?: return@runOnMain
                        proxy = hidProxy
                        registerHidApp(hidProxy)
                    }
                }

                override fun onServiceDisconnected(profile: Int) {
                    runOnMain {
                        proxy = null
                        isRegistered = false
                        handleDisconnectedState("HID service disconnected")
                        connectionState = if (isBluetoothEnabled) ConnectionState.INITIALIZING else ConnectionState.OFFLINE
                    }
                }
            }, BluetoothProfile.HID_DEVICE)
        }.getOrDefault(false)

        if (!ok) {
            connectionState = ConnectionState.OFFLINE
            status = "Bluetooth HID unsupported"
            lastError = "This phone maker may have disabled the Bluetooth HID Device profile."
        }
    }

    private fun registerHidApp(hidProxy: BluetoothHidDevice, attempt: Int = 1) {
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "Phone Remote",
            "Wireless Mouse, Keyboard & Presenter",
            "Phone Remote",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            HidCodec.DESCRIPTOR
        )
        val ok = runCatching {
            hidProxy.registerApp(sdp, null, null, ctx.mainExecutor, callback)
        }.getOrDefault(false)

        if (!ok) {
            if (attempt == 1) {
                runCatching { hidProxy.unregisterApp() }
                mainHandler.postDelayed({
                    proxy?.let { registerHidApp(it, attempt = 2) }
                }, 450)
            } else {
                isRegistered = false
                connectionState = ConnectionState.OFFLINE
                status = "HID registration failed"
                lastError = "Could not register Bluetooth HID. Toggle Bluetooth off and on, or close any other Bluetooth remote app."
            }
        }
    }

    fun stop() {
        stopScan()
        cancelConnectTimeout()
        pingTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        pingTimeoutRunnable = null
        closeProxyOnly()
        if (receiverRegistered) {
            runCatching { ctx.unregisterReceiver(receiver) }
            receiverRegistered = false
        }
        HidService.stop(ctx)
    }

    private fun closeProxyOnly() {
        val p = proxy
        proxy = null
        isRegistered = false
        if (p != null) {
            runCatching { p.unregisterApp() }
            runCatching { adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, p) }
        }
    }

    fun refreshBonded() {
        val btAdapter = adapter
        if (!hasConnectPermission() || btAdapter == null) {
            bondedDevices = emptyList()
            return
        }
        bondedDevices = runCatching {
            btAdapter.bondedDevices?.toList()?.sortedBy { displayName(it).lowercase() } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun startScan() {
        lastError = null
        if (!isBluetoothEnabled) {
            lastError = "Turn on Bluetooth first."
            return
        }
        if (!hasScanPermission() || !hasConnectPermission()) {
            lastError = "Grant Nearby devices / scan permission to search for PCs."
            return
        }
        val btAdapter = adapter ?: return
        runCatching { if (btAdapter.isDiscovering) btAdapter.cancelDiscovery() }
        nearbyDevices = emptyList()
        val started = runCatching { btAdapter.startDiscovery() }.getOrDefault(false)
        isScanning = started
        if (!started) {
            lastError = "Could not start Bluetooth scan. Try turning Bluetooth off and back on."
        }
    }

    fun stopScan() {
        if (!hasScanPermission()) {
            isScanning = false
            return
        }
        val btAdapter = adapter
        runCatching {
            if (btAdapter?.isDiscovering == true) {
                btAdapter.cancelDiscovery()
            }
        }
        isScanning = false
    }

    fun pairAndConnect(device: BluetoothDevice) {
        if (!hasConnectPermission()) {
            lastError = "Allow Nearby devices permission first."
            return
        }
        stopScan()
        lastError = null
        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            connect(device)
            return
        }
        bondingAddress = device.address
        status = "Pairing with ${displayName(device)}..."
        val ok = runCatching { device.createBond() }.getOrDefault(false)
        if (!ok) {
            bondingAddress = null
            status = if (isRegistered) "Ready" else "Not registered"
            lastError = "Could not start pairing with ${displayName(device)}. Try pairing from Android Settings while this app stays open."
        }
    }

    fun connect(d: BluetoothDevice) {
        if (!hasConnectPermission()) {
            lastError = "Allow Nearby devices permission first."
            return
        }
        stopScan()
        lastError = null

        if (!isBluetoothEnabled) {
            lastError = "Turn on Bluetooth first."
            return
        }
        if (proxy == null || !isRegistered) {
            pendingConnectAddress = d.address
            status = "Waiting for HID profile..."
            start()
            return
        }
        if (host?.address == d.address) {
            markConnected(d)
            return
        }
        if (host != null && host?.address != d.address) {
            pendingConnectAddress = d.address
            disconnect()
            return
        }

        val currentState = runCatching { proxy?.getConnectionState(d) }.getOrNull()
        if (currentState == BluetoothProfile.STATE_CONNECTED) {
            markConnected(d)
            return
        }

        val initiated = runCatching { proxy?.connect(d) == true }.getOrDefault(false)
        if (initiated) {
            connectingAddress = d.address
            connectStartedAt = SystemClock.elapsedRealtime()
            connectionState = ConnectionState.CONNECTING
            status = "Connecting to ${displayName(d)}..."
            scheduleConnectTimeout(d)
        } else {
            connectionState = ConnectionState.READY
            status = "Ready"
            lastError = "Could not initiate connection to ${displayName(d)}. If paired before opening Phone Remote, unpair on both Phone & PC and re-pair here."
        }
    }

    fun disconnect() {
        cancelConnectTimeout()
        pendingConnectAddress = null
        val h = host
        if (h != null) {
            runCatching { proxy?.disconnect(h) }
        }
        handleDisconnectedState("Disconnected")
    }

    private fun markConnected(d: BluetoothDevice) {
        cancelConnectTimeout()
        connectingAddress = null
        connectStartedAt = 0L
        host = d
        connectedAddress = d.address
        connectedName = displayName(d)
        connectionState = ConnectionState.CONNECTED
        status = "Connected · ${displayName(d)}"
        lastError = null
        store.setLastAddress(d.address)
        restoreDevice(d.address)
        HidService.start(ctx, displayName(d))
    }

    private fun handleDisconnectedState(newStatus: String) {
        cancelConnectTimeout()
        connectingAddress = null
        connectStartedAt = 0L
        host = null
        connectedAddress = null
        connectedName = null
        buttons = 0
        connectionState = if (isRegistered && isBluetoothEnabled) ConnectionState.READY else ConnectionState.OFFLINE
        status = newStatus
        HidService.stop(ctx)
    }

    private fun scheduleConnectTimeout(d: BluetoothDevice) {
        cancelConnectTimeout()
        val r = Runnable {
            if (connectionState == ConnectionState.CONNECTING && connectingAddress == d.address) {
                connectingAddress = null
                connectStartedAt = 0L
                connectionState = if (isRegistered) ConnectionState.READY else ConnectionState.OFFLINE
                status = "Ready"
                lastError = "Connection to ${displayName(d)} timed out. Make sure the PC is awake with Bluetooth on, or unpair on both devices and pair again while this app is open."
            }
        }
        connectTimeoutRunnable = r
        mainHandler.postDelayed(r, 10_000L)
    }

    private fun cancelConnectTimeout() {
        connectTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        connectTimeoutRunnable = null
    }

    fun displayName(d: BluetoothDevice): String {
        customNames[d.address]?.let { return it }
        val btName = if (hasConnectPermission()) runCatching { d.name }.getOrNull() else null
        return btName?.takeIf { it.isNotBlank() } ?: d.address
    }

    fun renameDevice(address: String, newName: String) {
        store.setCustomName(address, newName)
        customNames = store.getCustomNames()
        if (connectedAddress == address) {
            host?.let {
                connectedName = displayName(it)
                status = "Connected · ${displayName(it)}"
                HidService.start(ctx, displayName(it))
            }
        }
    }

    fun toggleFavourite(address: String) {
        val next = if (favouriteAddress == address) null else address
        store.setFavouriteAddress(next)
        favouriteAddress = next
    }

    fun removeDevice(address: String) {
        if (host?.address == address) disconnect()
        if (store.getLastAddress() == address) store.setLastAddress(null)
        if (favouriteAddress == address) {
            store.setFavouriteAddress(null)
            favouriteAddress = null
        }
        val next = removedAddresses + address
        removedAddresses = next
        store.setRemovedAddresses(next)
    }

    fun restoreDevice(address: String) {
        if (address !in removedAddresses) return
        val next = removedAddresses - address
        removedAddresses = next
        store.setRemovedAddresses(next)
    }

    fun setAutoConnect(enabled: Boolean) {
        autoConnectEnabled = enabled
        store.setAutoConnect(enabled)
    }

    fun setHaptics(enabled: Boolean) {
        hapticsEnabled = enabled
        store.setHapticsEnabled(enabled)
    }

    fun setVolumeSlide(enabled: Boolean) {
        volumeSlideEnabled = enabled
        store.setVolumeSlideEnabled(enabled)
    }

    fun saveShortcuts(items: List<ShortcutItem>) {
        shortcuts = items
        store.saveShortcuts(items)
    }

    fun addShortcut(group: String, label: String, keyCode: Int, modifiers: Int) {
        val item = ShortcutItem(
            id = "sc_${System.currentTimeMillis()}",
            group = group,
            label = label,
            keyCode = keyCode,
            modifiers = modifiers
        )
        saveShortcuts(shortcuts + item)
    }

    fun removeShortcut(id: String) {
        saveShortcuts(shortcuts.filterNot { it.id == id })
    }

    fun moveShortcut(id: String, delta: Int) {
        val list = shortcuts.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return
        val item = list.removeAt(idx)
        list.add(target, item)
        saveShortcuts(list)
    }

    fun resetShortcuts() {
        saveShortcuts(store.defaultShortcuts())
    }

    fun vibrateClick(strong: Boolean = false) {
        if (!hapticsEnabled) return
        HidCodec.safeRun {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return@safeRun

            val effect = if (Build.VERSION.SDK_INT >= 29) {
                VibrationEffect.createPredefined(
                    if (strong) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK
                )
            } else {
                VibrationEffect.createOneShot(if (strong) 24L else 10L, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            vibrator.vibrate(effect)
        }
    }

    fun vibrateAlert() {
        HidCodec.safeRun {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return@safeRun
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 120), -1)
            vibrator.vibrate(effect)
        }
    }

    // --- HID Output Reports ---

    private fun send(id: Int, data: ByteArray) {
        val h = host ?: return
        val p = proxy ?: return
        HidCodec.safeRun {
            p.sendReport(h, id, data)
        }
    }

    private fun tap(code: Int, mod: Int) {
        send(1, HidCodec.buildKeyboardReport(code, mod))
        Thread.sleep(10)
        send(1, HidCodec.buildKeyboardReport(0, 0))
        Thread.sleep(10)
    }

    fun key(code: Int, mod: Int = 0) {
        io.execute { HidCodec.safeRun { tap(code, mod) } }
    }

    fun type(text: String) {
        io.execute {
            HidCodec.safeRun {
                text.forEach { c ->
                    HidCodec.charToHid(c)?.let { tap(it.first, it.second) }
                }
            }
        }
    }

    fun charKey(c: Char): Pair<Int, Int>? = HidCodec.charToHid(c)

    fun media(usage: Int) {
        onMediaDispatchForTest?.invoke(usage)
        io.execute {
            HidCodec.safeRun {
                send(3, HidCodec.buildMediaReport(usage))
                Thread.sleep(15)
                send(3, HidCodec.buildMediaReport(0))
            }
        }
    }

    fun move(x: Int, y: Int, wheel: Int = 0) {
        if (x == 0 && y == 0 && wheel == 0) return
        io.execute {
            HidCodec.safeRun {
                send(2, HidCodec.buildMouseReport(buttons, x, y, wheel))
            }
        }
    }

    fun hold(button: Int, down: Boolean) {
        io.execute {
            HidCodec.safeRun {
                buttons = if (down) buttons or button else buttons and button.inv()
                send(2, HidCodec.buildMouseReport(buttons, 0, 0, 0))
            }
        }
    }

    fun click(button: Int) {
        io.execute {
            HidCodec.safeRun {
                buttons = buttons or button
                send(2, HidCodec.buildMouseReport(buttons, 0, 0, 0))
                Thread.sleep(16)
                buttons = buttons and button.inv()
                send(2, HidCodec.buildMouseReport(buttons, 0, 0, 0))
            }
        }
    }

    fun draw(points: List<Pair<Int, Int>>) {
        if (points.size < 2) return
        io.execute {
            HidCodec.safeRun {
                var last = points.first()
                send(2, HidCodec.buildMouseReport(1, 0, 0, 0))
                Thread.sleep(20)
                points.drop(1).forEach { p ->
                    val dx = p.first - last.first
                    val dy = p.second - last.second
                    send(2, HidCodec.buildMouseReport(1, dx, dy, 0))
                    last = p
                    Thread.sleep(16)
                }
                send(2, HidCodec.buildMouseReport(0, 0, 0, 0))
            }
        }
    }

    fun ping() {
        if (host == null) {
            latency = "Connect first"
            return
        }
        latency = "Testing..."
        capsStart = SystemClock.elapsedRealtime()
        pingTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if (capsStart != 0L) {
                capsStart = 0L
                latency = "No LED echo"
            }
        }
        pingTimeoutRunnable = r
        mainHandler.postDelayed(r, 3000L)
        key(0x39)
    }

    private fun led() {
        if (capsStart == 0L) return
        pingTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        pingTimeoutRunnable = null
        val ms = SystemClock.elapsedRealtime() - capsStart
        capsStart = 0L
        latency = "$ms ms"
        key(0x39)
    }
}

private fun Intent.parcelableDevice(key: String): BluetoothDevice? {
    return if (Build.VERSION.SDK_INT >= 33) {
        getParcelableExtra(key, BluetoothDevice::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableExtra(key)
    }
}
