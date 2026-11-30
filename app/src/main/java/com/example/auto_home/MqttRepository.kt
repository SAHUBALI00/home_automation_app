package com.example.auto_home

import com.hivemq.client.mqtt.MqttClient
import com.hivemq.client.mqtt.mqtt3.Mqtt3AsyncClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class BrokerConnectionState {
    Connecting,
    Connected,
    Disconnected
}

enum class DeviceStatus {
    Online,
    Offline,
    Unknown
}

enum class LogDirection {
    SENT,
    RECEIVED
}

data class MqttLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: String,
    val direction: LogDirection,
    val topic: String,
    val payload: String
)

data class DeviceStateData(
    val channels: List<Boolean>, // Index 0..3 corresponds to ch 1..4
    val adc: Int,
    val uptime: Long,
    val fault: Int = 0 // 1..4 if channel fault, 0 if no fault
)

class MqttRepository {

    companion object {
        const val TOPIC_PREFIX = "home/tushar-bpit-xxaa"
        const val TOPIC_CMD = "$TOPIC_PREFIX/cmd"
        const val TOPIC_STATE = "$TOPIC_PREFIX/state"
        const val TOPIC_STATUS = "$TOPIC_PREFIX/status"

        const val BROKER_HOST = "test.mosquitto.org"
        const val BROKER_PORT = 1883
    }

    private val clientId = "auto-home-android-" + UUID.randomUUID().toString().take(8)

    private val client: Mqtt3AsyncClient = MqttClient.builder()
        .useMqttVersion3()
        .identifier(clientId)
        .serverHost(BROKER_HOST)
        .serverPort(BROKER_PORT)
        .automaticReconnectWithDefaultConfig()
        .buildAsync()

    private val _brokerConnectionState = MutableStateFlow(BrokerConnectionState.Disconnected)
    val brokerConnectionState: StateFlow<BrokerConnectionState> = _brokerConnectionState.asStateFlow()

    private val _deviceStatus = MutableStateFlow(DeviceStatus.Unknown)
    val deviceStatus: StateFlow<DeviceStatus> = _deviceStatus.asStateFlow()

    private val _deviceState = MutableStateFlow<DeviceStateData?>(null)
    val deviceState: StateFlow<DeviceStateData?> = _deviceState.asStateFlow()

    private val _mqttLogs = MutableStateFlow<List<MqttLogEntry>>(emptyList())
    val mqttLogs: StateFlow<List<MqttLogEntry>> = _mqttLogs.asStateFlow()

    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun connect() {
        if (_brokerConnectionState.value == BrokerConnectionState.Connected ||
            _brokerConnectionState.value == BrokerConnectionState.Connecting
        ) {
            return
        }

        _brokerConnectionState.value = BrokerConnectionState.Connecting
        addLog(LogDirection.SENT, "connect", "Connecting to $BROKER_HOST:$BROKER_PORT...")

        client.connectWith()
            .send()
            .whenComplete { _, throwable ->
                if (throwable != null) {
                    _brokerConnectionState.value = BrokerConnectionState.Disconnected
                    addLog(LogDirection.RECEIVED, "connect", "Failed: ${throwable.localizedMessage}")
                } else {
                    _brokerConnectionState.value = BrokerConnectionState.Connected
                    addLog(LogDirection.RECEIVED, "connect", "Connected successfully")
                    subscribeToTopics()
                    // Request status right after connecting
                    publishStatusRequest()
                }
            }
    }

    private fun subscribeToTopics() {
        client.subscribeWith()
            .topicFilter(TOPIC_STATE)
            .callback { publish ->
                val payload = String(publish.payloadAsBytes, Charsets.UTF_8)
                addLog(LogDirection.RECEIVED, TOPIC_STATE, payload)
                handleStatePayload(payload)
            }
            .send()

        client.subscribeWith()
            .topicFilter(TOPIC_STATUS)
            .callback { publish ->
                val payload = String(publish.payloadAsBytes, Charsets.UTF_8).trim()
                addLog(LogDirection.RECEIVED, TOPIC_STATUS, payload)
                handleStatusPayload(payload)
            }
            .send()
    }

    private fun handleStatePayload(payload: String) {
        try {
            val obj = JSONObject(payload)
            val chArray = obj.getJSONArray("ch")
            val channels = mutableListOf<Boolean>()
            for (i in 0 until chArray.length()) {
                channels.add(chArray.getInt(i) == 1)
            }
            while (channels.size < 4) {
                channels.add(false)
            }
            val adc = obj.optInt("adc", 0)
            val uptime = if (obj.has("up")) obj.optLong("up", 0L) else obj.optLong("uptime", 0L)
            val fault = obj.optInt("fault", 0)

            val stateData = DeviceStateData(
                channels = channels.take(4),
                adc = adc,
                uptime = uptime,
                fault = fault
            )
            _deviceState.value = stateData

            // Receiving state confirms ESP32 is online
            if (_deviceStatus.value != DeviceStatus.Online) {
                _deviceStatus.value = DeviceStatus.Online
            }
        } catch (e: Exception) {
            addLog(LogDirection.RECEIVED, TOPIC_STATE, "JSON parse error: ${e.message}")
        }
    }

    private fun handleStatusPayload(payload: String) {
        when (payload.lowercase()) {
            "online" -> _deviceStatus.value = DeviceStatus.Online
            "offline" -> _deviceStatus.value = DeviceStatus.Offline
            else -> {}
        }
    }

    fun publishChannelCommand(ch: Int, on: Boolean) {
        val payload = "{\"ch\":$ch,\"val\":${if (on) 1 else 0}}"
        publishToCmd(payload)
    }

    fun publishAllOff() {
        val payload = "{\"cmd\":\"all_off\"}"
        publishToCmd(payload)
    }

    fun publishStatusRequest() {
        val payload = "{\"cmd\":\"status\"}"
        publishToCmd(payload)
    }

    private fun publishToCmd(payload: String) {
        addLog(LogDirection.SENT, TOPIC_CMD, payload)
        if (!client.state.isConnected) {
            addLog(LogDirection.SENT, TOPIC_CMD, "Warning: Client not connected to broker")
            return
        }

        client.publishWith()
            .topic(TOPIC_CMD)
            .payload(payload.toByteArray(Charsets.UTF_8))
            .send()
            .whenComplete { _, throwable ->
                if (throwable != null) {
                    addLog(LogDirection.SENT, TOPIC_CMD, "Publish error: ${throwable.localizedMessage}")
                }
            }
    }

    private fun addLog(direction: LogDirection, topic: String, payload: String) {
        val entry = MqttLogEntry(
            timestamp = timeFormatter.format(Date()),
            direction = direction,
            topic = topic,
            payload = payload
        )
        val currentLogs = _mqttLogs.value.toMutableList()
        currentLogs.add(0, entry) // newest first
        if (currentLogs.size > 20) {
            _mqttLogs.value = currentLogs.take(20)
        } else {
            _mqttLogs.value = currentLogs
        }
    }

    fun disconnect() {
        try {
            if (client.state.isConnected) {
                client.disconnect()
            }
        } catch (e: Exception) {
            // Safe cleanup
        }
    }
}
