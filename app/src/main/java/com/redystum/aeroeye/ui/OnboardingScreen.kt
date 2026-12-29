package com.redystum.aeroeye.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.redystum.aeroeye.ui.theme.AeroEyeTheme

private data class Step(val icon: ImageVector, val title: String, val description: String)

private val steps = listOf(
    Step(
        icon = Icons.Outlined.TouchApp,
        title = "1. Pick an anomaly",
        description = "Choose a problem detected in one of your factories."
    ),
    Step(
        icon = Icons.Outlined.ViewInAr,
        title = "2. Enter VR",
        description = "Inspect the machine through the drone and fix the problem."
    ),
    Step(
        icon = Icons.Outlined.CheckCircle,
        title = "3. Mark it as done",
        description = "Close the anomaly once it is solved. This cannot be undone."
    )
)

/** Everything the user needs to know, on a single screen. */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        val isWide = maxWidth >= WideLayoutMinWidth

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 24.dp)
                .widthIn(max = 920.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AeroEyeMark(modifier = Modifier.width(120.dp))

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Fix factory problems from your headset",
                style = MaterialTheme.typography.displaySmall,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(48.dp))

            if (isWide) {
                Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                    steps.forEach { step ->
                        Column(modifier = Modifier.weight(1f)) {
                            StepIcon(step)
                            Spacer(modifier = Modifier.height(16.dp))
                            StepText(step)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
                    steps.forEach { step ->
                        Row {
                            StepIcon(step)
                            Spacer(modifier = Modifier.width(20.dp))
                            Column(modifier = Modifier.weight(1f)) { StepText(step) }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            PrimaryAction(
                text = "Get started",
                onClick = onFinish,
                modifier = Modifier.width(280.dp)
            )
        }
    }
}

@Composable
private fun StepIcon(step: Step) {
    Icon(
        imageVector = step.icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(36.dp)
    )
}

@Composable
private fun StepText(step: Step) {
    Text(
        text = step.title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = step.description,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Preview(widthDp = 1024, heightDp = 640)
@Composable
private fun OnboardingPreview() {
    AeroEyeTheme {
        OnboardingScreen(onFinish = {})
    }
}
