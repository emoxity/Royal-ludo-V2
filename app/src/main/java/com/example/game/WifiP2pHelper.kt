package com.example.game

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pGroup
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceInfo
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.ArrayDeque
import kotlin.random.Random

interface WifiP2pCallbacks {
    fun onHostGroupReady(ssid: String, password: String, hostIp: String, transport: String)
    fun onClientGroupConnected(groupOwnerIp: String, port: Int, network: Network?)
    fun onNearbyRoomsChanged(rooms: List<NearbyRoom>)
    fun onStatus(message: String)
    fun onError(message: String)
}

/**
 * Zapya-style offline peer-to-peer transport layer:
 * - Primary: Android Wi-Fi Direct (WifiP2pManager) with DNS-SD room advertising & discovery.
 * - Fallback: Local-Only Hotspot (WifiManager.startLocalOnlyHotspot) on API 26+.
 * - Same-network discovery: NSD (NsdManager) for `_royalludo._tcp.`.
 * - QR auto-join: WifiP2pConfig (API 29+) for Wi-Fi Direct or WifiNetworkSpecifier (API 29+) for LOHS.
 *
 * Never uses cellular interfaces (rmnet/ccmni/pdp) for Host IP detection.
 */
class WifiP2pHelper(
    context: Context,
    private val callbacks: WifiP2pCallbacks,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val wifiP2pManager: WifiP2pManager? =
        appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null

    private val wifiManager: WifiManager? =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager: ConnectivityManager? =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val nsdManager: NsdManager? =
        appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private var receiverRegistered = false
    private var isHostMode = false
    private var isDiscovering = false
    private var awaitingClientConnection = false
    private var pendingClientPort = HotspotConstants.TCP_PORT

    private var localServiceInfo: WifiP2pDnsSdServiceInfo? = null
    private var serviceRequest: WifiP2pDnsSdServiceRequest? = null
    private var lohsReservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var activeNetworkCallback: ConnectivityManager.NetworkCallback? = null

    private var nsdRegistrationListener: NsdManager.RegistrationListener? = null
    private var nsdDiscoveryListener: NsdManager.DiscoveryListener? = null
    private val nsdResolveQueue = ArrayDeque<NsdServiceInfo>()
    private var nsdResolving = false

    private var hostRoomCode = ""
    private var hostDisplayName = "Host"
    private var hostModeLabel = "2P"
    private var hostSsid = ""
    private var hostPassword = ""
    private var hostIp = HotspotConstants.P2P_DEFAULT_HOST_IP
    private var hostTransport = "P2P"
    private var hostGroupEmitted = false

    private val discoveredRooms = LinkedHashMap<String, NearbyRoom>()
    private val txtRecordsByDevice = HashMap<String, Map<String, String>>()

    private val p2pReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    val ch = channel ?: return
                    val mgr = wifiP2pManager ?: return
                    if (!hasNearbyPermissions(appContext)) return
                    requestP2pConnectionInfo(mgr, ch)
                }
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(
                        WifiP2pManager.EXTRA_WIFI_STATE,
                        WifiP2pManager.WIFI_P2P_STATE_DISABLED,
                    )
                    if (state == WifiP2pManager.WIFI_P2P_STATE_DISABLED && (isHostMode || isDiscovering)) {
                        callbacks.onStatus("Wi-Fi is turned off. Please enable Wi-Fi for offline play.")
                    }
                }
            }
        }
    }

    private fun ensureChannel(): WifiP2pManager.Channel? {
        val mgr = wifiP2pManager ?: return null
        if (channel == null) {
            channel = mgr.initialize(appContext, Looper.getMainLooper()) {
                // Channel disconnected unexpectedly
                channel = null
            }
        }
        return channel
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                p2pReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    private fun unregisterReceiverIfNeeded() {
        if (!receiverRegistered) return
        runCatching { appContext.unregisterReceiver(p2pReceiver) }
        receiverRegistered = false
    }

    // ---------------------------------------------------------------------------------------------
    // HOST FLOW: Wi-Fi Direct Group -> fallback to Local-Only Hotspot
    // ---------------------------------------------------------------------------------------------

    @SuppressLint("MissingPermission")
    fun startHostGroup(
        roomCode: String,
        hostName: String,
        modeLabel: String,
        port: Int = HotspotConstants.TCP_PORT,
    ) {
        stopAll()
        if (!hasNearbyPermissions(appContext)) {
            callbacks.onError("Nearby Wi-Fi permission is required to create an offline room.")
            return
        }

        isHostMode = true
        hostRoomCode = roomCode
        hostDisplayName = hostName.trim().take(16).ifBlank { "Host" }
        hostModeLabel = modeLabel
        hostGroupEmitted = false
        hostIp = HotspotConstants.P2P_DEFAULT_HOST_IP
        hostTransport = "P2P"

        val generatedPass = generatePassphrase()
        val desiredNetworkName = "DIRECT-RL-${roomCode.take(4).uppercase()}"
        hostSsid = desiredNetworkName
        hostPassword = generatedPass

        registerReceiverIfNeeded()
        callbacks.onStatus("Creating offline Wi-Fi Direct room…")

        val mgr = wifiP2pManager
        val ch = ensureChannel()
        if (mgr == null || ch == null) {
            startLocalOnlyHotspotFallback(port)
            return
        }

        // Remove any stale P2P group first, then create a fresh group.
        mgr.removeGroup(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                createP2pGroupInternal(mgr, ch, desiredNetworkName, generatedPass, port)
            }

            override fun onFailure(reason: Int) {
                // No existing group or busy — still attempt to create a fresh group
                createP2pGroupInternal(mgr, ch, desiredNetworkName, generatedPass, port)
            }
        })
    }

    @SuppressLint("MissingPermission")
    private fun createP2pGroupInternal(
        mgr: WifiP2pManager,
        ch: WifiP2pManager.Channel,
        desiredSsid: String,
        desiredPassword: String,
        port: Int,
    ) {
        if (!isHostMode) return

        val onGroupCreated = object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                callbacks.onStatus("Offline room ready. Waiting for players…")
                fetchHostGroupAndInfo(mgr, ch, port, retriesLeft = 5)
            }

            override fun onFailure(reason: Int) {
                // Retry with system-managed default group if custom config failed on API 29+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    mgr.createGroup(ch, object : WifiP2pManager.ActionListener {
                        override fun onSuccess() {
                            callbacks.onStatus("Offline room ready. Waiting for players…")
                            fetchHostGroupAndInfo(mgr, ch, port, retriesLeft = 5)
                        }

                        override fun onFailure(fallbackReason: Int) {
                            startLocalOnlyHotspotFallback(port)
                        }
                    })
                } else {
                    startLocalOnlyHotspotFallback(port)
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val config = runCatching {
                WifiP2pConfig.Builder()
                    .setNetworkName(desiredSsid)
                    .setPassphrase(desiredPassword)
                    .build()
            }.getOrNull()

            if (config != null) {
                mgr.createGroup(ch, config, onGroupCreated)
                return
            }
        }
        mgr.createGroup(ch, onGroupCreated)
    }

    @SuppressLint("MissingPermission")
    private fun fetchHostGroupAndInfo(
        mgr: WifiP2pManager,
        ch: WifiP2pManager.Channel,
        port: Int,
        retriesLeft: Int,
    ) {
        if (!isHostMode || !hasNearbyPermissions(appContext)) return
        mgr.requestGroupInfo(ch) { group: WifiP2pGroup? ->
            if (group != null) {
                if (!group.networkName.isNullOrBlank()) hostSsid = group.networkName
                if (!group.passphrase.isNullOrBlank()) hostPassword = group.passphrase
            }
            mgr.requestConnectionInfo(ch) { info: WifiP2pInfo? ->
                val goIp = info?.groupOwnerAddress?.hostAddress
                if (!goIp.isNullOrBlank()) {
                    hostIp = goIp
                }
                val hasBoth = !goIp.isNullOrBlank() && !group?.networkName.isNullOrBlank()
                if (hasBoth || retriesLeft <= 0) {
                    emitAndAdvertiseHostGroup(port)
                } else {
                    mainHandler.postDelayed({
                        fetchHostGroupAndInfo(mgr, ch, port, retriesLeft - 1)
                    }, 350L)
                }
            }
        }
    }

    private fun emitAndAdvertiseHostGroup(port: Int) {
        if (!isHostMode) return
        hostTransport = "P2P"
        val resolvedIp = hostIp.ifBlank { HotspotConstants.P2P_DEFAULT_HOST_IP }
        hostIp = resolvedIp
        if (!hostGroupEmitted) {
            hostGroupEmitted = true
            callbacks.onHostGroupReady(
                ssid = hostSsid,
                password = hostPassword,
                hostIp = resolvedIp,
                transport = "P2P",
            )
            registerP2pDnsSdService(port)
            registerNsdService(port)
        } else {
            callbacks.onHostGroupReady(
                ssid = hostSsid,
                password = hostPassword,
                hostIp = resolvedIp,
                transport = "P2P",
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerP2pDnsSdService(port: Int) {
        val mgr = wifiP2pManager ?: return
        val ch = channel ?: return
        if (!hasNearbyPermissions(appContext)) return

        val record = mapOf(
            "name" to hostDisplayName,
            "room" to hostRoomCode,
            "mode" to hostModeLabel,
            "ip" to hostIp,
            "port" to port.toString(),
            "tr" to hostTransport,
            "ssid" to hostSsid,
            "pw" to hostPassword,
        )
        val instanceName = "${HotspotConstants.SERVICE_INSTANCE_PREFIX}$hostRoomCode"
        val info = WifiP2pDnsSdServiceInfo.newInstance(
            instanceName,
            HotspotConstants.SERVICE_TYPE_P2P,
            record,
        )
        localServiceInfo = info
        mgr.addLocalService(ch, info, object : WifiP2pManager.ActionListener {
            override fun onSuccess() = Unit
            override fun onFailure(reason: Int) = Unit
        })
    }

    @SuppressLint("MissingPermission")
    private fun startLocalOnlyHotspotFallback(port: Int) {
        if (!isHostMode) return
        val wm = wifiManager
        if (wm == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            callbacks.onError("Wi-Fi Direct is unavailable on this device. Please turn on Wi-Fi.")
            return
        }
        callbacks.onStatus("Starting Local-Only Hotspot…")
        runCatching {
            wm.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation?) {
                        super.onStarted(reservation)
                        if (reservation == null || !isHostMode) {
                            reservation?.close()
                            return
                        }
                        lohsReservation = reservation
                        val (ssid, pass) = extractHotspotCredentials(reservation)
                        val gwIp = findLocalOnlyHotspotGatewayIp()
                        hostSsid = ssid
                        hostPassword = pass
                        hostIp = gwIp
                        hostTransport = "LOHS"
                        hostGroupEmitted = true
                        callbacks.onHostGroupReady(
                            ssid = ssid,
                            password = pass,
                            hostIp = gwIp,
                            transport = "LOHS",
                        )
                        callbacks.onStatus("Local Hotspot active · share QR to join!")
                        registerNsdService(port)
                    }

                    override fun onStopped() {
                        super.onStopped()
                        lohsReservation = null
                    }

                    override fun onFailed(reason: Int) {
                        super.onFailed(reason)
                        callbacks.onError("Could not start offline hotspot (code $reason). Ensure Wi-Fi & Location are ON.")
                    }
                },
                mainHandler,
            )
        }.onFailure { err ->
            callbacks.onError("Could not start offline room: ${err.message ?: "check Wi-Fi permissions"}")
        }
    }

    @Suppress("DEPRECATION")
    private fun extractHotspotCredentials(
        reservation: WifiManager.LocalOnlyHotspotReservation,
    ): Pair<String, String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cfg = reservation.softApConfiguration
            val ssid = cfg.ssid?.trim('"').orEmpty()
            val pw = cfg.passphrase.orEmpty()
            ssid to pw
        } else {
            val cfg = reservation.wifiConfiguration
            val ssid = cfg?.SSID?.trim('"').orEmpty()
            val pw = cfg?.preSharedKey.orEmpty()
            ssid to pw
        }
    }

    private fun findLocalOnlyHotspotGatewayIp(): String {
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val n = nif.name.lowercase()
                if (n.contains("rmnet") || n.contains("ccmni") || n.contains("pdp")) continue
                if (n.contains("ap0") || n.contains("softap") || n.contains("swlan") || n.contains("p2p") || n.contains("tether")) {
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val a = addrs.nextElement()
                        if (a is Inet4Address && !a.isLoopbackAddress) {
                            val ip = a.hostAddress.orEmpty()
                            if (ip.startsWith("192.168.") || ip.startsWith("172.")) {
                                return ip
                            }
                        }
                    }
                }
            }
        }
        return HotspotConstants.LOHS_DEFAULT_HOST_IP
    }

    // ---------------------------------------------------------------------------------------------
    // CLIENT FLOW: Live Nearby Discovery (Wi-Fi Direct DNS-SD + NSD)
    // ---------------------------------------------------------------------------------------------

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        if (!hasNearbyPermissions(appContext)) {
            callbacks.onError("Nearby Wi-Fi permission is required to scan for rooms.")
            return
        }
        stopDiscoveryOnly()
        isDiscovering = true
        discoveredRooms.clear()
        txtRecordsByDevice.clear()
        callbacks.onNearbyRoomsChanged(emptyList())
        registerReceiverIfNeeded()
        callbacks.onStatus("Scanning for nearby Royal Ludo rooms…")

        val mgr = wifiP2pManager
        val ch = ensureChannel()
        if (mgr != null && ch != null) {
            val txtListener = WifiP2pManager.DnsSdTxtRecordListener { _, record, device ->
                if (device == null || record == null) return@DnsSdTxtRecordListener
                val room = record["room"].orEmpty()
                if (room.isBlank()) return@DnsSdTxtRecordListener
                txtRecordsByDevice[device.deviceAddress] = record
                upsertRoom(
                    NearbyRoom(
                        id = "p2p_${device.deviceAddress}",
                        hostName = record["name"]?.ifBlank { device.deviceName } ?: device.deviceName.ifBlank { "Host" },
                        roomCode = room,
                        modeLabel = record["mode"].orEmpty(),
                        deviceAddress = device.deviceAddress,
                        ip = record["ip"]?.ifBlank { HotspotConstants.P2P_DEFAULT_HOST_IP }
                            ?: HotspotConstants.P2P_DEFAULT_HOST_IP,
                        port = record["port"]?.toIntOrNull() ?: HotspotConstants.TCP_PORT,
                        transport = record["tr"]?.ifBlank { "P2P" } ?: "P2P",
                        ssid = record["ssid"].orEmpty(),
                        password = record["pw"].orEmpty(),
                    ),
                )
            }

            val servListener = WifiP2pManager.DnsSdServiceResponseListener { instanceName, _, srcDevice ->
                if (srcDevice == null) return@DnsSdServiceResponseListener
                if (!instanceName.startsWith(HotspotConstants.SERVICE_INSTANCE_PREFIX, ignoreCase = true)) {
                    return@DnsSdServiceResponseListener
                }
                val txt = txtRecordsByDevice[srcDevice.deviceAddress]
                val roomCode = txt?.get("room")
                    ?: instanceName.removePrefix(HotspotConstants.SERVICE_INSTANCE_PREFIX)
                val name = txt?.get("name")?.ifBlank { srcDevice.deviceName }
                    ?: srcDevice.deviceName.ifBlank { "Royal Ludo Host" }
                upsertRoom(
                    NearbyRoom(
                        id = "p2p_${srcDevice.deviceAddress}",
                        hostName = name,
                        roomCode = roomCode,
                        modeLabel = txt?.get("mode").orEmpty(),
                        deviceAddress = srcDevice.deviceAddress,
                        ip = txt?.get("ip")?.ifBlank { HotspotConstants.P2P_DEFAULT_HOST_IP }
                            ?: HotspotConstants.P2P_DEFAULT_HOST_IP,
                        port = txt?.get("port")?.toIntOrNull() ?: HotspotConstants.TCP_PORT,
                        transport = txt?.get("tr")?.ifBlank { "P2P" } ?: "P2P",
                        ssid = txt?.get("ssid").orEmpty(),
                        password = txt?.get("pw").orEmpty(),
                    ),
                )
            }

            mgr.setDnsSdResponseListeners(ch, servListener, txtListener)
            val req = WifiP2pDnsSdServiceRequest.newInstance()
            serviceRequest = req
            mgr.clearServiceRequests(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    mgr.addServiceRequest(ch, req, object : WifiP2pManager.ActionListener {
                        override fun onSuccess() {
                            mgr.discoverServices(ch, object : WifiP2pManager.ActionListener {
                                override fun onSuccess() = Unit
                                override fun onFailure(reason: Int) {
                                    // Still fall back to peer discovery
                                    mgr.discoverPeers(ch, null)
                                }
                            })
                        }

                        override fun onFailure(reason: Int) {
                            mgr.discoverPeers(ch, null)
                        }
                    })
                }

                override fun onFailure(reason: Int) {
                    mgr.discoverPeers(ch, null)
                }
            })
        }

        // Also listen via NSD for hosts on Local-Only Hotspot or same Wi-Fi LAN
        startNsdDiscovery()
    }

    private fun upsertRoom(room: NearbyRoom) {
        mainHandler.post {
            discoveredRooms[room.id] = room
            callbacks.onNearbyRoomsChanged(discoveredRooms.values.toList())
        }
    }

    private fun removeRoom(id: String) {
        mainHandler.post {
            if (discoveredRooms.remove(id) != null) {
                callbacks.onNearbyRoomsChanged(discoveredRooms.values.toList())
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // CLIENT AUTO-CONNECT: Tap Nearby Room or Scan QR Code
    // ---------------------------------------------------------------------------------------------

    @SuppressLint("MissingPermission")
    fun connectToNearbyRoom(room: NearbyRoom) {
        if (!hasNearbyPermissions(appContext)) {
            callbacks.onError("Nearby Wi-Fi permission is required to join.")
            return
        }
        awaitingClientConnection = true
        pendingClientPort = room.port
        registerReceiverIfNeeded()

        if (room.transport == "NSD" && room.ip.isNotBlank()) {
            awaitingClientConnection = false
            callbacks.onStatus("Connecting to ${room.hostName}…")
            callbacks.onClientGroupConnected(room.ip, room.port, null)
            return
        }

        val mgr = wifiP2pManager
        val ch = ensureChannel()
        if (room.deviceAddress.isNotBlank() && mgr != null && ch != null) {
            callbacks.onStatus("Connecting to ${room.hostName} via Wi-Fi Direct…")
            val config = WifiP2pConfig().apply {
                deviceAddress = room.deviceAddress
                wps.setup = WpsInfo.PBC
                groupOwnerIntent = 0 // Keep Host as Group Owner
            }
            mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    callbacks.onStatus("Handshaking with ${room.hostName}…")
                }

                override fun onFailure(reason: Int) {
                    if (room.ssid.isNotBlank() && room.password.isNotBlank()) {
                        connectByWifiCredentials(room.ssid, room.password, room.ip, room.port)
                    } else {
                        awaitingClientConnection = false
                        callbacks.onError("Could not connect to ${room.hostName} (code $reason). Try scanning QR.")
                    }
                }
            })
            return
        }

        if (room.ssid.isNotBlank() && room.password.isNotBlank()) {
            connectByWifiCredentials(room.ssid, room.password, room.ip, room.port)
        } else {
            awaitingClientConnection = false
            callbacks.onClientGroupConnected(room.ip, room.port, null)
        }
    }

    @SuppressLint("MissingPermission")
    fun connectFromQr(payload: QrPayload) {
        pendingClientPort = payload.port
        registerReceiverIfNeeded()

        if (payload.ssid.isBlank() || payload.password.isBlank()) {
            // Direct IP fallback (e.g. already joined the Host's hotspot)
            awaitingClientConnection = false
            callbacks.onClientGroupConnected(payload.ip, payload.port, null)
            return
        }

        if (!hasNearbyPermissions(appContext)) {
            callbacks.onError("Nearby Wi-Fi permission is required to auto-connect.")
            return
        }

        awaitingClientConnection = true

        // If QR belongs to a Wi-Fi Direct group (API 29+), try WifiP2pConfig auto-connect first.
        if (payload.transport == "P2P" &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            payload.ssid.startsWith("DIRECT-")
        ) {
            val mgr = wifiP2pManager
            val ch = ensureChannel()
            if (mgr != null && ch != null) {
                val p2pCfg = runCatching {
                    WifiP2pConfig.Builder()
                        .setNetworkName(payload.ssid)
                        .setPassphrase(payload.password)
                        .build()
                }.getOrNull()
                if (p2pCfg != null) {
                    callbacks.onStatus("Joining Host's Wi-Fi Direct group…")
                    mgr.connect(ch, p2pCfg, object : WifiP2pManager.ActionListener {
                        override fun onSuccess() {
                            callbacks.onStatus("Connected to Wi-Fi Direct · opening game room…")
                        }

                        override fun onFailure(reason: Int) {
                            // Fall back to WifiNetworkSpecifier (works on devices where direct group connect fails)
                            connectByWifiCredentials(payload.ssid, payload.password, payload.ip, payload.port)
                        }
                    })
                    return
                }
            }
        }

        connectByWifiCredentials(payload.ssid, payload.password, payload.ip, payload.port)
    }

    private fun connectByWifiCredentials(
        ssid: String,
        password: String,
        targetIp: String,
        port: Int,
    ) {
        val cm = connectivityManager
        if (cm == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            awaitingClientConnection = false
            callbacks.onClientGroupConnected(targetIp, port, null)
            return
        }

        releaseNetworkCallback()
        callbacks.onStatus("Joining $ssid…")

        val specifier = WifiNetworkSpecifier.Builder()
            .setSsid(ssid)
            .setWpa2Passphrase(password)
            .build()

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(specifier)
            .build()

        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                super.onAvailable(network)
                if (!awaitingClientConnection) return
                awaitingClientConnection = false
                mainHandler.post {
                    callbacks.onStatus("Joined offline network · connecting to room…")
                    callbacks.onClientGroupConnected(targetIp, port, network)
                }
            }

            override fun onUnavailable() {
                super.onUnavailable()
                if (!awaitingClientConnection) return
                awaitingClientConnection = false
                mainHandler.post {
                    callbacks.onError("Could not join $ssid automatically. Make sure you're close to the Host.")
                }
            }
        }
        activeNetworkCallback = cb
        runCatching {
            cm.requestNetwork(request, cb, 20_000)
        }.onFailure { err ->
            awaitingClientConnection = false
            callbacks.onError("Wi-Fi auto-join failed: ${err.message ?: "unavailable"}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestP2pConnectionInfo(mgr: WifiP2pManager, ch: WifiP2pManager.Channel) {
        mgr.requestConnectionInfo(ch) { info: WifiP2pInfo? ->
            if (info == null || !info.groupFormed) return@requestConnectionInfo
            val goIp = info.groupOwnerAddress?.hostAddress
            if (isHostMode && info.isGroupOwner && !goIp.isNullOrBlank()) {
                hostIp = goIp
                if (hostGroupEmitted) {
                    callbacks.onHostGroupReady(
                        ssid = hostSsid,
                        password = hostPassword,
                        hostIp = goIp,
                        transport = "P2P",
                    )
                }
            } else if (awaitingClientConnection && !goIp.isNullOrBlank()) {
                awaitingClientConnection = false
                callbacks.onStatus("Wi-Fi Direct linked ($goIp) · joining game…")
                callbacks.onClientGroupConnected(goIp, pendingClientPort, null)
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // NSD (Network Service Discovery) for same Wi-Fi / Local-Only Hotspot
    // ---------------------------------------------------------------------------------------------

    private fun registerNsdService(port: Int) {
        val nsd = nsdManager ?: return
        unregisterNsdService()
        val info = NsdServiceInfo().apply {
            serviceName = "${HotspotConstants.SERVICE_INSTANCE_PREFIX}$hostRoomCode"
            serviceType = HotspotConstants.SERVICE_TYPE_NSD
            setPort(port)
            setAttribute("name", hostDisplayName)
            setAttribute("room", hostRoomCode)
            setAttribute("mode", hostModeLabel)
            setAttribute("ip", hostIp)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo?) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo?) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
        }
        nsdRegistrationListener = listener
        runCatching {
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterNsdService() {
        val nsd = nsdManager ?: return
        nsdRegistrationListener?.let { listener ->
            runCatching { nsd.unregisterService(listener) }
        }
        nsdRegistrationListener = null
    }

    private fun startNsdDiscovery() {
        val nsd = nsdManager ?: return
        stopNsdDiscovery()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String?) = Unit
            override fun onServiceFound(service: NsdServiceInfo?) {
                if (service == null) return
                if (!service.serviceName.startsWith(HotspotConstants.SERVICE_INSTANCE_PREFIX, ignoreCase = true)) {
                    return
                }
                enqueueNsdResolve(service)
            }

            override fun onServiceLost(service: NsdServiceInfo?) {
                if (service == null) return
                removeRoom("nsd_${service.serviceName}")
            }

            override fun onDiscoveryStopped(serviceType: String?) = Unit
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                runCatching { nsd.stopServiceDiscovery(this) }
            }

            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {
                runCatching { nsd.stopServiceDiscovery(this) }
            }
        }
        nsdDiscoveryListener = listener
        runCatching {
            nsd.discoverServices(HotspotConstants.SERVICE_TYPE_NSD, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun enqueueNsdResolve(service: NsdServiceInfo) {
        synchronized(nsdResolveQueue) {
            nsdResolveQueue.addLast(service)
            if (!nsdResolving) {
                resolveNextNsd()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveNextNsd() {
        val nsd = nsdManager ?: return
        val next = synchronized(nsdResolveQueue) {
            if (nsdResolveQueue.isEmpty()) {
                nsdResolving = false
                return
            }
            nsdResolving = true
            nsdResolveQueue.removeFirst()
        }
        runCatching {
            nsd.resolveService(
                next,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {
                        resolveNextNsd()
                    }

                    override fun onServiceResolved(serviceInfo: NsdServiceInfo?) {
                        if (serviceInfo != null) {
                            val attrs = serviceInfo.attributes
                            val nameBytes = attrs["name"]
                            val roomBytes = attrs["room"]
                            val modeBytes = attrs["mode"]
                            val ipBytes = attrs["ip"]
                            val hostName = nameBytes?.let { String(it, Charsets.UTF_8) }
                                ?.ifBlank { serviceInfo.serviceName }
                                ?: serviceInfo.serviceName
                            val roomCode = roomBytes?.let { String(it, Charsets.UTF_8) }
                                ?.ifBlank {
                                    serviceInfo.serviceName.removePrefix(HotspotConstants.SERVICE_INSTANCE_PREFIX)
                                }
                                ?: serviceInfo.serviceName.removePrefix(HotspotConstants.SERVICE_INSTANCE_PREFIX)
                            val mode = modeBytes?.let { String(it, Charsets.UTF_8) }.orEmpty()
                            val resolvedIp = serviceInfo.host?.hostAddress
                                ?: ipBytes?.let { String(it, Charsets.UTF_8) }
                                ?: HotspotConstants.P2P_DEFAULT_HOST_IP
                            if (resolvedIp.isNotBlank()) {
                                upsertRoom(
                                    NearbyRoom(
                                        id = "nsd_${serviceInfo.serviceName}",
                                        hostName = hostName,
                                        roomCode = roomCode,
                                        modeLabel = mode,
                                        ip = resolvedIp,
                                        port = if (serviceInfo.port > 0) serviceInfo.port else HotspotConstants.TCP_PORT,
                                        transport = "NSD",
                                    ),
                                )
                            }
                        }
                        resolveNextNsd()
                    }
                },
            )
        }.onFailure {
            resolveNextNsd()
        }
    }

    private fun stopNsdDiscovery() {
        val nsd = nsdManager ?: return
        nsdDiscoveryListener?.let { listener ->
            runCatching { nsd.stopServiceDiscovery(listener) }
        }
        nsdDiscoveryListener = null
        synchronized(nsdResolveQueue) {
            nsdResolveQueue.clear()
            nsdResolving = false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopDiscoveryOnly() {
        isDiscovering = false
        stopNsdDiscovery()
        val mgr = wifiP2pManager
        val ch = channel
        if (mgr != null && ch != null && hasNearbyPermissions(appContext)) {
            serviceRequest?.let { req ->
                runCatching { mgr.removeServiceRequest(ch, req, null) }
            }
            serviceRequest = null
            runCatching { mgr.stopPeerDiscovery(ch, null) }
        }
    }

    private fun releaseNetworkCallback() {
        val cb = activeNetworkCallback ?: return
        activeNetworkCallback = null
        runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
    }

    @SuppressLint("MissingPermission")
    fun stopAll() {
        isHostMode = false
        awaitingClientConnection = false
        hostGroupEmitted = false
        stopDiscoveryOnly()
        unregisterNsdService()
        releaseNetworkCallback()

        lohsReservation?.let { res ->
            runCatching { res.close() }
        }
        lohsReservation = null

        val mgr = wifiP2pManager
        val ch = channel
        if (mgr != null && ch != null && hasNearbyPermissions(appContext)) {
            localServiceInfo?.let { svc ->
                runCatching { mgr.removeLocalService(ch, svc, null) }
            }
            localServiceInfo = null
            runCatching { mgr.cancelConnect(ch, null) }
            runCatching { mgr.removeGroup(ch, null) }
        }
        discoveredRooms.clear()
        txtRecordsByDevice.clear()
        unregisterReceiverIfNeeded()
    }

    fun release() {
        stopAll()
        channel = null
    }

    private fun generatePassphrase(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789"
        return (1..10).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }
}
