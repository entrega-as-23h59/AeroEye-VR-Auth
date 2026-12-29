package com.redystum.aeroeye.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.redystum.aeroeye.data.ActionResult
import com.redystum.aeroeye.ui.theme.AeroEyeTheme
import kotlinx.coroutines.launch

/** Asks the server to email the signed-in user a link to choose a new password. */
@Composable
fun ChangePasswordScreen(
    email: String,
    onSendEmail: suspend () -> ActionResult,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var isSending by remember { mutableStateOf(false) }
    var isSent by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun send() {
        if (isSending) return
        isSending = true
        errorMessage = null
        scope.launch {
            when (val result = onSendEmail()) {
                is ActionResult.Success -> isSent = true
                is ActionResult.Failure -> errorMessage = result.message
            }
            isSending = false
        }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 64.dp)
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = if (isSent) Icons.Outlined.MarkEmailRead else Icons.Outlined.LockReset,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(64.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = if (isSent) "Check your email" else "Change your password",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            val address = email.ifBlank { "your email" }
            Text(
                text = if (isSent) {
                    "We sent a link to $address. Open it to choose a new password. " +
                        "If you can't find it, look in your spam folder."
                } else {
                    "We'll send a link to $address. Open it to choose a new password."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            AnimatedVisibility(visible = errorMessage != null) {
                ErrorMessage(text = errorMessage.orEmpty())
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (isSent) {
                PrimaryAction(
                    text = "Back to anomalies",
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { send() },
                    enabled = !isSending,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (isSending) "Sending..." else "Send again")
                }
            } else {
                PrimaryAction(
                    text = if (isSending) "Sending..." else "Send email",
                    onClick = { send() },
                    loading = isSending,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .size(48.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                tint = colors.onSurface
            )
        }
    }
}

@Preview(widthDp = 1024, heightDp = 640)
@Composable
private fun ChangePasswordPreview() {
    AeroEyeTheme {
        ChangePasswordScreen(
            email = "pilot@aeroeye.com",
            onSendEmail = { ActionResult.Success },
            onBack = {}
        )
    }
}
