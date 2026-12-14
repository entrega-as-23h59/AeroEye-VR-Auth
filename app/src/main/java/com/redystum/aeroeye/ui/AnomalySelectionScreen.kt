package com.redystum.aeroeye.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.redystum.aeroeye.data.AeroEyeSession
import com.redystum.aeroeye.data.Anomaly
import com.redystum.aeroeye.data.AnomalyType
import com.redystum.aeroeye.ui.theme.AeroEyeTheme

@Composable
fun AnomalySelectionScreen(
    session: AeroEyeSession,
    accountLabel: String,
    onSelect: (Anomaly) -> Unit,
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = 0.14f),
                        colors.background
                    ),
                    radius = 1100f
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1200.dp)
                .align(Alignment.TopCenter)
        ) {
            Header(accountLabel = accountLabel, onLogout = onLogout)

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Choose an anomaly",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = when (session.anomalies.size) {
                    0 -> "No anomalies are assigned to this account"
                    1 -> "1 anomaly assigned to you"
                    else -> "${session.anomalies.size} anomalies assigned to you"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))

            if (session.anomalies.isEmpty()) {
                EmptyState()
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(session.anomalies, key = { it.id }) { anomaly ->
                        AnomalyCard(anomaly = anomaly, onClick = { onSelect(anomaly) })
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(accountLabel: String, onLogout: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.primaryContainer)
                .border(1.dp, colors.primary.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.FlightTakeoff,
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "AeroEye VR",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Text(
                text = if (accountLabel.isBlank()) "Signed in" else "Signed in as $accountLabel",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }

        IconButton(onClick = onLogout) {
            Icon(
                imageVector = Icons.Outlined.Logout,
                contentDescription = "Sign out",
                tint = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AnomalyCard(anomaly: Anomaly, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val accent = anomaly.type.accentColor()

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = anomaly.type.icon(),
                    contentDescription = anomaly.type.label,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = anomaly.businessName.ifBlank { "Unknown business" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                MetaRow(
                    icon = Icons.Outlined.Factory,
                    text = anomaly.factoryName.ifBlank { "Unknown factory" }
                )

                Spacer(modifier = Modifier.height(2.dp))

                MetaRow(
                    icon = Icons.Outlined.PrecisionManufacturing,
                    text = anomaly.machine.ifBlank { "Unknown machine" }
                )

                Spacer(modifier = Modifier.height(10.dp))

                TypePill(type = anomaly.type, accent = accent)
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MetaRow(icon: ImageVector, text: String) {
    val colors = MaterialTheme.colorScheme

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TypePill(type: AnomalyType, accent: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = type.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
    }
}

@Composable
private fun EmptyState() {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Outlined.Inbox,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Nothing to fix right now",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Anomalies will appear here once the server assigns them.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

private fun AnomalyType.icon(): ImageVector = when (this) {
    AnomalyType.TEMPERATURE -> Icons.Outlined.Thermostat
    AnomalyType.NOISE -> Icons.Outlined.GraphicEq
    AnomalyType.SMOKE -> Icons.Outlined.Cloud
    AnomalyType.OIL_LEAKAGE -> Icons.Outlined.WaterDrop
    AnomalyType.UNKNOWN -> Icons.Outlined.WarningAmber
}

private fun AnomalyType.accentColor(): Color = when (this) {
    AnomalyType.TEMPERATURE -> Color(0xFFFF8A65)
    AnomalyType.NOISE -> Color(0xFF64B5F6)
    AnomalyType.SMOKE -> Color(0xFF90A4AE)
    AnomalyType.OIL_LEAKAGE -> Color(0xFFFFD54F)
    AnomalyType.UNKNOWN -> Color(0xFFB39DDB)
}

@Preview(showBackground = true, widthDp = 1000, heightDp = 620)
@Composable
private fun AnomalySelectionPreview() {
    AeroEyeTheme(darkTheme = true) {
        AnomalySelectionScreen(
            session = AeroEyeSession(
                laravelSessionToken = "preview-token",
                anomalies = listOf(
                    Anomaly(
                        id = "1",
                        businessName = "Northline Manufacturing",
                        factoryName = "Porto Plant",
                        machine = "CNC Mill 04",
                        type = AnomalyType.TEMPERATURE,
                        movementSocketUrl = "",
                        drawSocketUrl = "",
                        videoWebrtcUrl = ""
                    ),
                    Anomaly(
                        id = "2",
                        businessName = "Northline Manufacturing",
                        factoryName = "Braga Plant",
                        machine = "Hydraulic Press 12",
                        type = AnomalyType.OIL_LEAKAGE,
                        movementSocketUrl = "",
                        drawSocketUrl = "",
                        videoWebrtcUrl = ""
                    ),
                    Anomaly(
                        id = "3",
                        businessName = "Atlantic Foods",
                        factoryName = "Matosinhos Facility",
                        machine = "Oven Line 3",
                        type = AnomalyType.SMOKE,
                        movementSocketUrl = "",
                        drawSocketUrl = "",
                        videoWebrtcUrl = ""
                    ),
                    Anomaly(
                        id = "4",
                        businessName = "Volt Dynamics",
                        factoryName = "Aveiro Works",
                        machine = "Compressor 02",
                        type = AnomalyType.NOISE,
                        movementSocketUrl = "",
                        drawSocketUrl = "",
                        videoWebrtcUrl = ""
                    )
                )
            ),
            accountLabel = "pilot@aeroeye.com",
            onSelect = {},
            onLogout = {}
        )
    }
}
