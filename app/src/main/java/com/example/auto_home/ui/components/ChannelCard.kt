package com.example.auto_home.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ChannelCard(
    channelIndex: Int, // 0..3
    name: String,
    isOn: Boolean,
    hasFault: Boolean = false,
    isEnabled: Boolean, // false if offline
    isPending: Boolean, // true if waiting for 3s response timeout
    onToggle: (Boolean) -> Unit,
    onRenameClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardColor by animateColorAsState(
        targetValue = when {
            !isEnabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            hasFault -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
            isOn -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        label = "cardColor"
    )

    val icon = getChannelIcon(channelIndex, name)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isOn && isEnabled) 4.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (hasFault) Icons.Default.Warning else icon,
                        contentDescription = name,
                        tint = when {
                            hasFault -> MaterialTheme.colorScheme.error
                            isOn && isEnabled -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hasFault) MaterialTheme.colorScheme.onErrorContainer else if (isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    IconButton(
                        onClick = onRenameClick,
                        enabled = isEnabled,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Rename",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (isPending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val stateText = when {
                    hasFault -> "STATE: LOAD NOT CONNECTED"
                    isOn -> "STATE: ON"
                    else -> "STATE: OFF"
                }

                val stateTextColor = when {
                    hasFault -> MaterialTheme.colorScheme.error
                    isOn && isEnabled -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                Text(
                    text = stateText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = stateTextColor
                )

                Switch(
                    checked = isOn,
                    onCheckedChange = { onToggle(it) },
                    enabled = isEnabled && !isPending
                )
            }
        }
    }
}

private fun getChannelIcon(index: Int, name: String): ImageVector {
    val lower = name.lowercase()
    return when {
        lower.contains("fan") || lower.contains("cooler") -> Icons.Default.Air
        lower.contains("plug") || lower.contains("socket") || lower.contains("charger") -> Icons.Default.Power
        lower.contains("light") || lower.contains("lamp") || lower.contains("bulb") -> Icons.Default.Lightbulb
        else -> when (index) {
            0 -> Icons.Default.Lightbulb
            1 -> Icons.Default.Lightbulb
            2 -> Icons.Default.Air
            else -> Icons.Default.PowerSettingsNew
        }
    }
}
