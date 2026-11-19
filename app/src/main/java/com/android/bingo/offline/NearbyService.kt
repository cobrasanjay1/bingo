package com.android.bingo.offline

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.android.bingo.backend.models.WsMessage
import com.android.bingo.ui.NearbyHost
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Thin wrapper around Google's Nearby Connections API. It discovers and connects
 * phones over Bluetooth / BLE / Wi-Fi Direct with NO internet, using a star
 * topology (one host, up to 4 guests), and moves [WsMessage] JSON between them.
 *
 * Requires Google Play services on the device.
 */
class NearbyService(context: Context) {

    interface Listener {
        fun onHostFound(host: NearbyHost) {}
        fun onHostLost(endpointId: String) {}
        fun onPeerConnected(endpointId: String, name: String) {}
        fun onPeerDisconnected(endpointId: String) {}
        fun onMessage(fromEndpointId: String, message: WsMessage) {}
        fun onError(message: String) {}
    }

    var listener: Listener? = null

    private val appContext = context.applicationContext
    private val client: ConnectionsClient = Nearby.getConnectionsClient(appContext)
    private val json = Json { ignoreUnknownKeys = true }
    private val connected = LinkedHashSet<String>()
    private val pendingNames = HashMap<String, String>()
    private var acceptPolicy: () -> Boolean = { true }

    private val lifecycle = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            if (!acceptPolicy()) {
                client.rejectConnection(endpointId)
                return
            }
            pendingNames[endpointId] = info.endpointName
            client.acceptConnection(endpointId, payloads)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (result.status.isSuccess) {
                connected += endpointId
                listener?.onPeerConnected(endpointId, pendingNames[endpointId] ?: "Player")
            } else {
                pendingNames.remove(endpointId)
                listener?.onError("Could not connect (${result.status.statusMessage ?: result.status.statusCode}).")
            }
        }

        override fun onDisconnected(endpointId: String) {
            pendingNames.remove(endpointId)
            if (connected.remove(endpointId)) listener?.onPeerDisconnected(endpointId)
        }
    }

    private val payloads = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            runCatching { json.decodeFromString<WsMessage>(String(bytes, Charsets.UTF_8)) }
                .onSuccess { listener?.onMessage(endpointId, it) }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    private val discovery = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            listener?.onHostFound(NearbyHost(endpointId, info.endpointName))
        }

        override fun onEndpointLost(endpointId: String) {
            listener?.onHostLost(endpointId)
        }
    }

    /** Host side. [canAccept] is asked for every incoming connection (room full / game started). */
    fun startAdvertising(name: String, canAccept: () -> Boolean) {
        acceptPolicy = canAccept
        val options = AdvertisingOptions.Builder().setStrategy(Strategy.P2P_STAR).build()
        client.startAdvertising(name, SERVICE_ID, lifecycle, options)
            .addOnFailureListener { listener?.onError("Could not start hosting: ${it.message}") }
    }

    fun stopAdvertising() = client.stopAdvertising()

    /** Guest side. */
    fun startDiscovery() {
        val options = DiscoveryOptions.Builder().setStrategy(Strategy.P2P_STAR).build()
        client.startDiscovery(SERVICE_ID, discovery, options)
            .addOnFailureListener { listener?.onError("Could not search for games: ${it.message}") }
    }

    fun stopDiscovery() = client.stopDiscovery()

    fun requestConnection(myName: String, endpointId: String) {
        acceptPolicy = { true }
        client.requestConnection(myName, endpointId, lifecycle)
            .addOnFailureListener { listener?.onError("Could not join: ${it.message}") }
    }

    fun disconnect(endpointId: String) {
        connected.remove(endpointId)
        client.disconnectFromEndpoint(endpointId)
    }

    fun send(endpointId: String, message: WsMessage) {
        client.sendPayload(endpointId, Payload.fromBytes(json.encodeToString(message).toByteArray(Charsets.UTF_8)))
    }

    fun broadcast(message: WsMessage) {
        if (connected.isEmpty()) return
        client.sendPayload(connected.toList(), Payload.fromBytes(json.encodeToString(message).toByteArray(Charsets.UTF_8)))
    }

    fun stopAll() {
        listener = null
        connected.clear()
        pendingNames.clear()
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
    }

    companion object {
        const val SERVICE_ID = "com.android.bingo.nearby"

        /** Runtime permissions Nearby Connections needs on this Android version. */
        fun requiredPermissions(): Array<String> = buildList {
            if (Build.VERSION.SDK_INT >= 31) {
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }.toTypedArray()

        fun hasPermissions(context: Context): Boolean = requiredPermissions().all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

        fun isBluetoothEnabled(context: Context): Boolean {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            return manager?.adapter?.isEnabled ?: true
        }
    }
}
