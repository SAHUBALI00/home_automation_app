package com.example.auto_home

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SpeechState(
    val isListening: Boolean = false,
    val rmsDb: Float = 0f,
    val lastHeardText: String? = null,
    val isParsedSuccess: Boolean? = null, // true if parsed, false if failed, null if empty
    val errorMessage: String? = null
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPreferences = application.getSharedPreferences("auto_home_prefs", Context.MODE_PRIVATE)

    val mqttRepository = MqttRepository()

    private val _channelNames = MutableStateFlow(loadChannelNames())
    val channelNames: StateFlow<List<String>> = _channelNames.asStateFlow()

    private val _speechState = MutableStateFlow(SpeechState())
    val speechState: StateFlow<SpeechState> = _speechState.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    // Map of channel index (0..3) to timeout Job
    private val channelTimeoutJobs = mutableMapOf<Int, Job>()

    private val _pendingChannels = MutableStateFlow<Set<Int>>(emptySet())
    val pendingChannels: StateFlow<Set<Int>> = _pendingChannels.asStateFlow()

    private var speechManager: SpeechManager? = null

    init {
        mqttRepository.connect()
        observeDeviceState()
    }

    private fun observeDeviceState() {
        viewModelScope.launch {
            mqttRepository.deviceState.collect { stateData ->
                if (stateData != null) {
                    // Confirmation received from ESP32 state message!
                    // Clear timeouts for all channels
                    channelTimeoutJobs.values.forEach { it.cancel() }
                    channelTimeoutJobs.clear()
                    _pendingChannels.value = emptySet()
                }
            }
        }
    }

    fun initSpeechManager(context: Context) {
        if (speechManager == null) {
            speechManager = SpeechManager(
                context = context,
                onResults = { alternatives ->
                    processSpeechResults(alternatives)
                },
                onError = { error ->
                    _speechState.value = _speechState.value.copy(
                        isListening = false,
                        errorMessage = error
                    )
                }
            )
            // Collect listening & RMS DB states
            viewModelScope.launch {
                speechManager?.isListening?.collect { listening ->
                    _speechState.value = _speechState.value.copy(isListening = listening)
                }
            }
            viewModelScope.launch {
                speechManager?.rmsDb?.collect { rms ->
                    _speechState.value = _speechState.value.copy(rmsDb = rms)
                }
            }
        }
    }

    fun toggleListening() {
        val manager = speechManager ?: return
        if (_speechState.value.isListening) {
            manager.stopListening()
        } else {
            _speechState.value = _speechState.value.copy(errorMessage = null)
            manager.startListening()
        }
    }

    fun processSpeechResults(alternatives: List<String>) {
        if (alternatives.isEmpty()) return

        var matchedAlternative: String? = null
        var matchedCommand: ParsedCommand? = null

        // Try every alternative in the N-best list
        for (alt in alternatives) {
            val parsed = CommandParser.parse(alt)
            if (parsed != null) {
                matchedAlternative = alt
                matchedCommand = parsed
                break
            }
        }

        if (matchedCommand != null && matchedAlternative != null) {
            _speechState.value = _speechState.value.copy(
                lastHeardText = matchedAlternative,
                isParsedSuccess = true,
                errorMessage = null
            )
            executeParsedCommand(matchedCommand)
        } else {
            // First transcription failed to parse
            _speechState.value = _speechState.value.copy(
                lastHeardText = alternatives.first(),
                isParsedSuccess = false,
                errorMessage = "Could not parse command"
            )
        }
    }

    private fun executeParsedCommand(command: ParsedCommand) {
        when (command) {
            is ParsedCommand.SetChannel -> {
                sendChannelCommand(command.ch, command.on)
            }
            is ParsedCommand.AllOff -> {
                sendAllOffCommand()
            }
            is ParsedCommand.Status -> {
                mqttRepository.publishStatusRequest()
            }
        }
    }

    fun sendChannelCommand(channel1Based: Int, on: Boolean) {
        val channelIndex = channel1Based - 1
        if (channelIndex !in 0..3) return

        // 1. Publish command to MQTT (do NOT update UI optimistically!)
        mqttRepository.publishChannelCommand(channel1Based, on)

        // 2. Start 3-second timeout rule
        startTimeoutForChannel(channelIndex)
    }

    fun sendAllOffCommand() {
        mqttRepository.publishAllOff()
        for (i in 0..3) {
            startTimeoutForChannel(i)
        }
    }

    private fun startTimeoutForChannel(channelIndex: Int) {
        channelTimeoutJobs[channelIndex]?.cancel()
        _pendingChannels.value = _pendingChannels.value + channelIndex

        channelTimeoutJobs[channelIndex] = viewModelScope.launch {
            delay(3000L) // 3 seconds timeout
            // Timeout reached without receiving state confirmation
            _pendingChannels.value = _pendingChannels.value - channelIndex
            _userMessage.value = "No response from device"
        }
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }

    fun renameChannel(index: Int, newName: String) {
        val current = _channelNames.value.toMutableList()
        if (index in current.indices) {
            current[index] = newName.ifBlank { "Channel ${index + 1}" }
            _channelNames.value = current
            sharedPreferences.edit()
                .putString("channel_name_$index", current[index])
                .apply()
        }
    }

    private fun loadChannelNames(): List<String> {
        val defaultNames = listOf("Light 1", "Light 2", "Fan", "Socket")
        return List(4) { i ->
            sharedPreferences.getString("channel_name_$i", defaultNames[i]) ?: defaultNames[i]
        }
    }

    override fun onCleared() {
        super.onCleared()
        channelTimeoutJobs.values.forEach { it.cancel() }
        speechManager?.destroy()
        mqttRepository.disconnect()
    }
}
