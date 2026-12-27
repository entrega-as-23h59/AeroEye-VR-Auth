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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.redystum.aeroeye.data.ActionResult
import com.redystum.aeroeye.data.AeroEyeSession
import com.redystum.aeroeye.data.Anomaly
import com.redystum.aeroeye.data.AnomalyType
import com.redystum.aeroeye.ui.theme.AeroEyeTheme
import kotlinx.coroutines.launch

private val DoneColor = Color(0xFF81C784)

@Composable
fun AnomalySelectionScreen(
    session: AeroEyeSession,
    accountLabel: String,
    isLoading: Boolean,
    loadError: String?,
    onRetry: () -> Unit,
    onSelect: suspend (Anomaly) -> ActionResult,
    onMarkDone: suspend (Anomaly) -> ActionResult,
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var enterTarget by remember { mutableStateOf<Anomaly?>(null) }
    var doneTarget by remember { mutableStateOf<Anomaly?>(null) }
    var completingId by remember { mutableStateOf<String?>(null) }
    var startingId by remember { mutableStateOf<String?>(null) }

    val total = session.anomalies.size
    val pending = session.anomalies.count { !it.done }
    val subtitle = when {
        isLoading && total == 0 -> "Fetching anomalies assigned to you..."
        loadError != null && total == 0 -> "Anomalies could not be loaded"
        total == 0 -> "No anomalies are assigned to this account"
        pending == 0 -> "All $total anomalies are marked as done"
        pending == total -> if (total == 1) "1 anomaly assigned to you" else "$total anomalies assigned to you"
        else -> "$pending of $total anomalies still pending"
    }

    fun markAsDone(anomaly: Anomaly) {
        if (completingId != null) return
        doneTarget = null
        completingId = anomaly.id
        scope.launch {
            val result = onMarkDone(anomaly)
            completingId = null
            snackbarHostState.showSnackbar(
                when (result) {
                    is ActionResult.Success -> "Anomaly resolved"
                    is ActionResult.Failure -> result.message
                }
            )
        }
    }

    fun enterVr(anomaly: Anomaly) {
        if (startingId != null) return
        enterTarget = null
        startingId = anomaly.id
        scope.launch {
            val result = onSelect(anomaly)
            startingId = null
            if (result is ActionResult.Failure) {
                snackbarHostState.showSnackbar(result.message)
            }
        }
    }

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
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))

            when {
                isLoading && session.anomalies.isEmpty() -> LoadingState()
                loadError != null && session.anomalies.isEmpty() ->
                    LoadErrorState(message = loadError, onRetry = onRetry)
                session.anomalies.isEmpty() -> EmptyState()
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(session.anomalies, key = { it.id }) { anomaly ->
                        AnomalyCard(
                            anomaly = anomaly,
                            isCompleting = completingId == anomaly.id,
                            isStarting = startingId == anomaly.id,
                            onEnter = { if (!anomaly.done) enterTarget = anomaly },
                            onRequestMarkDone = { doneTarget = anomaly }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    enterTarget?.let { anomaly ->
        EnterVrDialog(
            anomaly = anomaly,
            onDismiss = { enterTarget = null },
            onConfirm = { enterVr(anomaly) }
        )
    }

    doneTarget?.let { anomaly ->
        MarkDoneDialog(
            anomaly = anomaly,
            onDismiss = { doneTarget = null },
            onConfirm = { markAsDone(anomaly) }
        )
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
private fun AnomalyCard(
    anomaly: Anomaly,
    isCompleting: Boolean,
    isStarting: Boolean,
    onEnter: () -> Unit,
    onRequestMarkDone: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accent = anomaly.type.accentColor()

    Card(
        onClick = onEnter,
        enabled = !anomaly.done && !isCompleting && !isStarting,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceContainer,
            disabledContainerColor = colors.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, colors.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.alpha(if (anomaly.done) 0.55f else 1f)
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
                        text = anomaly.businessName.ifBlank { "Anomaly #${anomaly.id}" },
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

                    Spacer(modifier = Modifier.height(2.dp))

                    MetaRow(icon = Icons.Outlined.Flight, text = anomaly.droneLabel())
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (isStarting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = if (anomaly.done) Icons.Outlined.CheckCircle else Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = if (anomaly.done) DoneColor else colors.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                TypePill(type = anomaly.type, accent = accent)

                Spacer(modifier = Modifier.weight(1f))

                if (anomaly.done) {
                    DoneBadge()
                } else {
                    MarkDoneButton(isCompleting = isCompleting, onClick = onRequestMarkDone)
                }
            }
        }
    }
}

@Composable
private fun MarkDoneButton(isCompleting: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = !isCompleting,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
    ) {
        if (isCompleting) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Saving...", style = MaterialTheme.typography.labelMedium)
        } else {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Mark as done", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun DoneBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(DoneColor.copy(alpha = 0.14f))
            .border(1.dp, DoneColor.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = DoneColor,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Done",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = DoneColor
        )
    }
}

/** Anomalies of the same machine look alike, so show which drone each one belongs to. */
private fun Anomaly.droneLabel(): String =
    (droneId?.let { "Drone $it" } ?: "No drone") + " · Anomaly #$id"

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
private fun EnterVrDialog(
    anomaly: Anomaly,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.ViewInAr,
                contentDescription = null,
                tint = colors.primary
            )
        },
        title = { Text("Enter VR mode?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "You're about to enter VR mode for " +
                        "${anomaly.businessName.ifBlank { "this business" }} to fix a " +
                        "${anomaly.type.label.lowercase()} anomaly."
                )
                Text(
                    text = anomaly.droneLabel(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface
                )
                Text(
                    text = "Factory: ${anomaly.factoryName.ifBlank { "Unknown" }}\n" +
                        "Machine: ${anomaly.machine.ifBlank { "Unknown" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Icon(
                    imageVector = Icons.Outlined.ViewInAr,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Continue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun MarkDoneDialog(
    anomaly: Anomaly,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = colors.error
            )
        },
        title = { Text("Mark as done?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "You're about to mark the ${anomaly.type.label.lowercase()} anomaly on " +
                        "${anomaly.machine.ifBlank { "this machine" }} as done."
                )
                Text(
                    text = "${anomaly.businessName.ifBlank { "Unknown business" }} · " +
                        anomaly.factoryName.ifBlank { "Unknown factory" },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = "This action is irreversible.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.error
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.error,
                    contentColor = colors.onError
                )
            ) {
                Text("Mark as done")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun LoadingState() {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                strokeWidth = 3.dp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Loading your anomalies...",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LoadErrorState(message: String, onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = colors.error,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Could not load anomalies",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onRetry) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Try again")
            }
        }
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
                        videoWebrtcUrl = "",
                        done = true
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
            isLoading = false,
            loadError = null,
            onRetry = {},
            onSelect = { ActionResult.Success },
            onMarkDone = { ActionResult.Success },
            onLogout = {}
        )
    }
}
