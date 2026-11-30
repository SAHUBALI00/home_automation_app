package com.example.auto_home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auto_home.DeviceStatus
import com.example.auto_home.HomeViewModel
import com.example.auto_home.ui.components.ChannelCard
import com.example.auto_home.ui.components.ChannelRenameDialog
import com.example.auto_home.ui.components.LogPanel
import com.example.auto_home.ui.components.StatusHeader
import com.example.auto_home.ui.components.VoiceButton

@Composable
fun MainScreen(
    viewModel: HomeViewModel,
    onRequestPermission: () -> Unit
) {
    val brokerState by viewModel.mqttRepository.brokerConnectionState.collectAsState()
    val deviceStatus by viewModel.mqttRepository.deviceStatus.collectAsState()
    val deviceStateData by viewModel.mqttRepository.deviceState.collectAsState()
    val channelNames by viewModel.channelNames.collectAsState()
    val speechState by viewModel.speechState.collectAsState()
    val userMessage by viewModel.userMessage.collectAsState()
    val pendingChannels by viewModel.pendingChannels.collectAsState()
    val logs by viewModel.mqttRepository.mqttLogs.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    var renameChannelIndex by remember { mutableStateOf<Int?>(null) }

    val isControlsEnabled = deviceStatus == DeviceStatus.Online

    LaunchedEffect(userMessage) {
        userMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearUserMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header & App Title
            Text(
                text = "Smart Home Voice Control",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Text(
                text = "ESP32 MQTT Automation • Minor Project",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Status Bar (Broker & Device Status + Offline Banner)
            StatusHeader(
                brokerState = brokerState,
                deviceStatus = deviceStatus
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 4 Channel Cards (2x2 or Column layout)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (i in 0..3) {
                    val channelName = channelNames.getOrElse(i) { "Channel ${i + 1}" }
                    val isOn = deviceStateData?.channels?.getOrNull(i) ?: false
                    val hasFault = (deviceStateData?.fault == i + 1)
                    val isPending = pendingChannels.contains(i)

                    ChannelCard(
                        channelIndex = i,
                        name = channelName,
                        isOn = isOn,
                        hasFault = hasFault,
                        isEnabled = isControlsEnabled,
                        isPending = isPending,
                        onToggle = { newOnState ->
                            viewModel.sendChannelCommand(i + 1, newOnState)
                        },
                        onRenameClick = {
                            renameChannelIndex = i
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Current Reading (ADC & Uptime)
            SensorReadingCard(
                adc = deviceStateData?.adc ?: 0,
                uptimeSeconds = deviceStateData?.uptime ?: 0L
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Last Heard Transcription Section
            LastHeardCard(
                lastHeard = speechState.lastHeardText,
                isParsedSuccess = speechState.isParsedSuccess,
                errorMessage = speechState.errorMessage
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Action Buttons Row (Mic & All Off)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoiceButton(
                    isListening = speechState.isListening,
                    rmsDb = speechState.rmsDb,
                    isEnabled = isControlsEnabled,
                    onClick = {
                        onRequestPermission()
                        viewModel.toggleListening()
                    }
                )

                Button(
                    onClick = { viewModel.sendAllOffCommand() },
                    enabled = isControlsEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerOff,
                        contentDescription = "All Off"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "All Off",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Collapsible Log Panel
            LogPanel(logs = logs)
        }
    }

    // Rename Channel Dialog
    renameChannelIndex?.let { index ->
        ChannelRenameDialog(
            initialName = channelNames.getOrElse(index) { "Channel ${index + 1}" },
            onDismiss = { renameChannelIndex = null },
            onSave = { newName ->
                viewModel.renameChannel(index, newName)
            }
        )
    }
}

@Composable
private fun SensorReadingCard(
    adc: Int,
    uptimeSeconds: Long
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Current Sensor (ADC)",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$adc raw",
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "ESP32 Uptime",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatUptime(uptimeSeconds),
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun LastHeardCard(
    lastHeard: String?,
    isParsedSuccess: Boolean?,
    errorMessage: String?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Last Heard Speech",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))

            if (lastHeard.isNullOrBlank()) {
                Text(
                    text = "No voice commands issued yet.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isParsedSuccess == true) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isParsedSuccess == true) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "\"$lastHeard\"",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isParsedSuccess == true) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                    )
                }
                if (isParsedSuccess == false && !errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 2.dp, start = 24.dp)
                    )
                }
            }
        }
    }
}

private fun formatUptime(seconds: Long): String {
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hrs > 0) {
        "${hrs}h ${mins}m ${secs}s"
    } else if (mins > 0) {
        "${mins}m ${secs}s"
    } else {
        "${secs}s"
    }
}
