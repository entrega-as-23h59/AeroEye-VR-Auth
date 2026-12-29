package com.redystum.aeroeye.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.redystum.aeroeye.data.ActionResult
import com.redystum.aeroeye.data.AeroEyeSession
import com.redystum.aeroeye.data.Anomaly
import com.redystum.aeroeye.data.AnomalyType
import com.redystum.aeroeye.ui.theme.AeroEyeTheme
import com.redystum.aeroeye.ui.theme.TypeNoise
import com.redystum.aeroeye.ui.theme.TypeOil
import com.redystum.aeroeye.ui.theme.TypeSmoke
import com.redystum.aeroeye.ui.theme.TypeTemperature
import com.redystum.aeroeye.ui.theme.TypeUnknown
import kotlinx.coroutines.launch

private val ListPaneWidth = 336.dp

/**
 * List of anomalies next to the details of the selected one. Narrow windows show one at a time:
 * the list first, then the details once an anomaly is tapped.
 */
@Composable
fun AnomalySelectionScreen(
    session: AeroEyeSession,
    accountLabel: String,
    isLoading: Boolean,
    loadError: String?,
    onRetry: () -> Unit,
    onSelect: suspend (Anomaly) -> ActionResult,
    onMarkDone: suspend (Anomaly) -> ActionResult,
    onChangePassword: () -> Unit,
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val anomalies = session.anomalies

    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var doneTarget by remember { mutableStateOf<Anomaly?>(null) }
    var completingId by remember { mutableStateOf<String?>(null) }
    var startingId by remember { mutableStateOf<String?>(null) }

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
        startingId = anomaly.id
        scope.launch {
            val result = onSelect(anomaly)
            startingId = null
            if (result is ActionResult.Failure) {
                snackbarHostState.showSnackbar(result.message)
            }
        }
    }

    val details: @Composable (Anomaly, Modifier) -> Unit = { anomaly, modifier ->
        AnomalyDetails(
            anomaly = anomaly,
            isStarting = startingId == anomaly.id,
            isCompleting = completingId == anomaly.id,
            isBusy = startingId != null || completingId != null,
            onEnterVr = { enterVr(anomaly) },
            onMarkDone = { doneTarget = anomaly },
            modifier = modifier
        )
    }

    val status: @Composable (Modifier) -> Unit = { modifier ->
        ListStatus(
            isLoading = isLoading,
            loadError = loadError,
            onRetry = onRetry,
            modifier = modifier
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val isWide = maxWidth >= WideLayoutMinWidth
        val picked = anomalies.firstOrNull { it.id == selectedId }

        if (isWide) {
            val current = picked ?: anomalies.firstOrNull { !it.done } ?: anomalies.firstOrNull()

            Row(modifier = Modifier.fillMaxSize()) {
                AnomalyListPane(
                    anomalies = anomalies,
                    selectedId = current?.id,
                    accountLabel = accountLabel,
                    onPick = { selectedId = it.id },
                    onChangePassword = onChangePassword,
                    onLogout = onLogout,
                    modifier = Modifier
                        .width(ListPaneWidth)
                        .fillMaxHeight()
                        .background(colors.surfaceContainer)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Start + WindowInsetsSides.Vertical
                            )
                        )
                )

                val paneModifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.End + WindowInsetsSides.Vertical
                        )
                    )
                    .padding(horizontal = 48.dp, vertical = 32.dp)

                if (current != null) details(current, paneModifier) else status(paneModifier)
            }
        } else if (picked != null) {
            BackHandler { selectedId = null }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            ) {
                IconButton(
                    onClick = { selectedId = null },
                    modifier = Modifier
                        .padding(start = 12.dp, top = 8.dp)
                        .size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back to the list",
                        tint = colors.onSurface
                    )
                }
                details(
                    picked,
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                )
            }
        } else {
            AnomalyListPane(
                anomalies = anomalies,
                selectedId = null,
                accountLabel = accountLabel,
                onPick = { selectedId = it.id },
                onChangePassword = onChangePassword,
                onLogout = onLogout,
                emptyContent = { status(Modifier.fillMaxSize().padding(24.dp)) },
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            )
        }

        // Right above the action buttons, so it covers neither them nor the heading
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(start = if (isWide) ListPaneWidth else 0.dp, bottom = 96.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = ItemShape,
                containerColor = colors.surfaceContainerHighest,
                contentColor = colors.onSurface
            )
        }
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
private fun AnomalyListPane(
    anomalies: List<Anomaly>,
    selectedId: String?,
    accountLabel: String,
    onPick: (Anomaly) -> Unit,
    onChangePassword: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    emptyContent: @Composable () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Anomalies",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            AeroEyeMark(modifier = Modifier.width(60.dp))
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (anomalies.isEmpty()) {
                emptyContent()
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(anomalies, key = { it.id }) { anomaly ->
                        AnomalyRow(
                            anomaly = anomaly,
                            selected = anomaly.id == selectedId,
                            onClick = { onPick(anomaly) }
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = colors.outlineVariant)

        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ItemShape)
                    .clickable(role = Role.Button, onClick = onChangePassword)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = accountLabel.ifBlank { "Signed in" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Change password",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.primary
                )
            }
            IconButton(onClick = onLogout, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = "Sign out",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AnomalyRow(anomaly: Anomaly, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ItemShape)
            .background(if (selected) colors.surfaceContainerHighest else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TypeIcon(type = anomaly.type, size = 44.dp)

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = anomaly.machineLabel(),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Anomalies of the same machine look alike, the drone tells them apart
            Text(
                text = "${anomaly.type.label} · ${anomaly.droneLabel()}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (anomaly.done || anomaly.inProgress) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = if (anomaly.done) Icons.Outlined.CheckCircle else Icons.Outlined.Timelapse,
                contentDescription = anomaly.statusLabel(),
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AnomalyDetails(
    anomaly: Anomaly,
    isStarting: Boolean,
    isCompleting: Boolean,
    isBusy: Boolean,
    onEnterVr: () -> Unit,
    onMarkDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme

    Column(modifier = modifier) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypeIcon(type = anomaly.type, size = 56.dp)
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = anomaly.type.label,
                    style = MaterialTheme.typography.titleLarge,
                    color = anomaly.type.accentColor()
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = anomaly.machineLabel(),
                style = MaterialTheme.typography.displaySmall,
                color = colors.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(28.dp))

            Column(modifier = Modifier.widthIn(max = 560.dp)) {
                Fact(label = "Business", value = anomaly.businessName.ifBlank { "Unknown" })
                Fact(label = "Factory", value = anomaly.factoryName.ifBlank { "Unknown" })
                Fact(label = "Drone", value = anomaly.droneLabel())
                Fact(label = "Anomaly", value = "#${anomaly.id}")
                Fact(label = "Status", value = anomaly.statusLabel(), last = true)
            }
        }

        if (!anomaly.done) {
            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PrimaryAction(
                    text = when {
                        isStarting -> "Starting..."
                        anomaly.inProgress -> "Resume VR"
                        else -> "Enter VR"
                    },
                    icon = Icons.Outlined.ViewInAr,
                    enabled = !isBusy,
                    loading = isStarting,
                    onClick = onEnterVr,
                    modifier = Modifier.weight(1f)
                )
                SecondaryAction(
                    text = if (isCompleting) "Saving..." else "Mark as done",
                    enabled = !isBusy,
                    loading = isCompleting,
                    onClick = onMarkDone
                )
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String, last: Boolean = false) {
    val colors = MaterialTheme.colorScheme

    Row(modifier = Modifier.padding(vertical = 13.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
    if (!last) HorizontalDivider(color = colors.outlineVariant)
}

/** Shown instead of the details while there is no anomaly to display. */
@Composable
private fun ListStatus(
    isLoading: Boolean,
    loadError: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.size(40.dp), strokeWidth = 3.dp)
                    Spacer(modifier = Modifier.height(20.dp))
                    StatusMessage("Loading your anomalies...")
                }

                loadError != null -> {
                    StatusIcon(Icons.Outlined.CloudOff, colors.error)
                    StatusTitle("Could not load anomalies")
                    StatusMessage(loadError)
                    Spacer(modifier = Modifier.height(24.dp))
                    PrimaryAction(text = "Try again", onClick = onRetry)
                }

                else -> {
                    StatusIcon(Icons.Outlined.TaskAlt, colors.primary)
                    StatusTitle("Nothing to fix right now")
                    StatusMessage("New anomalies assigned to you will appear here.")
                }
            }
        }
    }
}

@Composable
private fun StatusIcon(icon: ImageVector, tint: Color) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(56.dp)
    )
    Spacer(modifier = Modifier.height(20.dp))
}

@Composable
private fun StatusTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun StatusMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 420.dp)
    )
}

@Composable
private fun MarkDoneDialog(
    anomaly: Anomaly,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mark as done?") },
        text = {
            Text(
                text = "The ${anomaly.type.label.lowercase()} problem on " +
                    "${anomaly.machine.ifBlank { "this machine" }} " +
                    "(${anomaly.droneLabel()}, anomaly #${anomaly.id}) will be closed. " +
                    "This cannot be undone.",
                style = MaterialTheme.typography.bodyLarge
            )
        },
        confirmButton = {
            Button(onClick = onConfirm, modifier = Modifier.height(48.dp)) {
                Text("Yes, it's done")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun TypeIcon(type: AnomalyType, size: Dp) {
    val accent = type.accentColor()

    Box(
        modifier = Modifier
            .size(size)
            .clip(ItemShape)
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = type.icon(),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(size / 2)
        )
    }
}

private fun Anomaly.machineLabel(): String = machine.ifBlank { "Unknown machine" }

private fun Anomaly.droneLabel(): String = droneId?.let { "Drone $it" } ?: "No drone"

private fun Anomaly.statusLabel(): String = when {
    done -> "Done"
    inProgress -> "In progress"
    else -> "Waiting"
}

private fun AnomalyType.icon(): ImageVector = when (this) {
    AnomalyType.TEMPERATURE -> Icons.Outlined.Thermostat
    AnomalyType.NOISE -> Icons.Outlined.GraphicEq
    AnomalyType.SMOKE -> Icons.Outlined.Cloud
    AnomalyType.OIL_LEAKAGE -> Icons.Outlined.WaterDrop
    AnomalyType.UNKNOWN -> Icons.Outlined.WarningAmber
}

private fun AnomalyType.accentColor(): Color = when (this) {
    AnomalyType.TEMPERATURE -> TypeTemperature
    AnomalyType.NOISE -> TypeNoise
    AnomalyType.SMOKE -> TypeSmoke
    AnomalyType.OIL_LEAKAGE -> TypeOil
    AnomalyType.UNKNOWN -> TypeUnknown
}

@Preview(widthDp = 1024, heightDp = 640)
@Composable
private fun AnomalySelectionPreview() {
    fun sample(id: String, machine: String, type: AnomalyType, inProgress: Boolean = false) = Anomaly(
        id = id,
        businessName = "Northline Manufacturing",
        factoryName = "Porto Plant",
        machine = machine,
        type = type,
        movementSocketUrl = "",
        drawSocketUrl = "",
        videoWebrtcUrl = "",
        inProgress = inProgress,
        droneId = "3"
    )

    AeroEyeTheme {
        AnomalySelectionScreen(
            session = AeroEyeSession(
                laravelSessionToken = "preview-token",
                anomalies = listOf(
                    sample("1", "CNC Mill 04", AnomalyType.TEMPERATURE),
                    sample("2", "Hydraulic Press 12", AnomalyType.OIL_LEAKAGE, inProgress = true),
                    sample("3", "Oven Line 3", AnomalyType.SMOKE),
                    sample("4", "Compressor 02", AnomalyType.NOISE)
                )
            ),
            accountLabel = "pilot@aeroeye.com",
            isLoading = false,
            loadError = null,
            onRetry = {},
            onSelect = { ActionResult.Success },
            onMarkDone = { ActionResult.Success },
            onChangePassword = {},
            onLogout = {}
        )
    }
}
