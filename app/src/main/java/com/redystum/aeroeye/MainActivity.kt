package com.redystum.aeroeye

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redystum.aeroeye.data.AeroEyeApi
import com.redystum.aeroeye.data.ActionResult
import com.redystum.aeroeye.data.AeroEyeSession
import com.redystum.aeroeye.data.AnomaliesResult
import com.redystum.aeroeye.data.Anomaly
import com.redystum.aeroeye.data.LoginResult
import com.redystum.aeroeye.data.UnitySessionConfig
import com.redystum.aeroeye.ui.AnomalySelectionScreen
import com.redystum.aeroeye.ui.OnboardingScreen
import com.redystum.aeroeye.ui.theme.AeroEyeTheme
import com.unity3d.player.UnityPlayerGameActivity
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val api = AeroEyeApi()

    private val preferences by lazy {
        getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val showOnboardingFirst = !preferences.getBoolean(KEY_ONBOARDING_SEEN, false)
        val storedSession = readStoredSession()
        setContent {
            AeroEyeTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AeroEyeApp(
                        initialSession = storedSession,
                        showOnboardingInitially = showOnboardingFirst,
                        onOnboardingFinished = {
                            preferences.edit().putBoolean(KEY_ONBOARDING_SEEN, true).apply()
                        },
                        onLogin = { email, password -> api.login(email, password) },
                        onLoadAnomalies = { session ->
                            api.fetchAnomalies(session.laravelSessionToken)
                        },
                        onStartAnomaly = { session, anomaly ->
                            api.startAnomaly(session.laravelSessionToken, anomaly.id)
                        },
                        onMarkAnomalyDone = { session, anomaly ->
                            api.resolveAnomaly(session.laravelSessionToken, anomaly.id)
                        },
                        onAnomalySelected = { session, anomaly ->
                            launchUnityWithSession(session, anomaly)
                        },
                        onSessionStored = { session -> storeSession(session) },
                        onSessionCleared = { clearStoredSession() }
                    )
                }
            }
        }
    }

    private fun readStoredSession(): AeroEyeSession? {
        val token = preferences.getString(KEY_SESSION_TOKEN, null)
            ?.takeIf { it.isNotBlank() }
            ?: return null

        return AeroEyeSession(
            laravelSessionToken = token,
            accountName = preferences.getString(KEY_ACCOUNT_NAME, "").orEmpty(),
            accountEmail = preferences.getString(KEY_ACCOUNT_EMAIL, "").orEmpty()
        )
    }

    private fun storeSession(session: AeroEyeSession) {
        preferences.edit()
            .putString(KEY_SESSION_TOKEN, session.laravelSessionToken)
            .putString(KEY_ACCOUNT_NAME, session.accountName)
            .putString(KEY_ACCOUNT_EMAIL, session.accountEmail)
            .apply()
    }

    private fun clearStoredSession() {
        preferences.edit()
            .remove(KEY_SESSION_TOKEN)
            .remove(KEY_ACCOUNT_NAME)
            .remove(KEY_ACCOUNT_EMAIL)
            .apply()
    }

    private fun launchUnityWithSession(session: AeroEyeSession, anomaly: Anomaly) {
        val config = UnitySessionConfig.from(session, anomaly)
        if (config.movementSocketUrl.isBlank()) {
            Log.e("AeroEye", "REVERB_APP_KEY is not set in AeroEyeStreams, the drone cannot be moved")
        }
        Log.i("AeroEye", "Launching anomaly ${config.anomalyId} (${config.anomalyType}) with drone ${config.droneId}")
        val intent = Intent(this, UnityPlayerGameActivity::class.java).apply {
            putExtra("MOVEMENT_SOCKET_URL", config.movementSocketUrl)
            putExtra("DRAW_SOCKET_URL", config.drawSocketUrl)
            putExtra("VIDEO_WEBRTC_URL", config.videoWebrtcUrl)
            putExtra("LARAVEL_SESSION_TOKEN", config.laravelSessionToken)
            // Unity saves the annotations with PUT {API_BASE_URL}/api/anomalies/{ANOMALY_ID}
            putExtra("API_BASE_URL", config.apiBaseUrl)
            putExtra("ANOMALY_ID", config.anomalyId)
            putExtra("DRONE_ID", config.droneId)
            putExtra("ANOMALY_TYPE", config.anomalyType)
            putExtra("BUSINESS_NAME", config.businessName)
            putExtra("FACTORY_NAME", config.factoryName)
            putExtra("MACHINE", config.machine)
        }
        // MainActivity is kept alive so the user can pick another anomaly after VR.
        startActivity(intent)
    }

    companion object {
        private const val PREFERENCES_NAME = "aeroeye_preferences"
        private const val KEY_ONBOARDING_SEEN = "onboarding_seen"
        private const val KEY_SESSION_TOKEN = "session_token"
        private const val KEY_ACCOUNT_NAME = "account_name"
        private const val KEY_ACCOUNT_EMAIL = "account_email"
    }
}

@Composable
fun AeroEyeApp(
    onLogin: suspend (String, String) -> LoginResult,
    onLoadAnomalies: suspend (AeroEyeSession) -> AnomaliesResult,
    onStartAnomaly: suspend (AeroEyeSession, Anomaly) -> ActionResult,
    onMarkAnomalyDone: suspend (AeroEyeSession, Anomaly) -> ActionResult,
    onAnomalySelected: (AeroEyeSession, Anomaly) -> Unit,
    initialSession: AeroEyeSession? = null,
    showOnboardingInitially: Boolean = false,
    onOnboardingFinished: () -> Unit = {},
    onSessionStored: (AeroEyeSession) -> Unit = {},
    onSessionCleared: () -> Unit = {}
) {
    var showOnboarding by rememberSaveable { mutableStateOf(showOnboardingInitially) }
    var session by remember { mutableStateOf(initialSession) }
    var sessionNotice by remember { mutableStateOf<String?>(null) }
    var isLoadingAnomalies by remember { mutableStateOf(false) }
    var anomaliesError by remember { mutableStateOf<String?>(null) }
    var loadAttempt by remember { mutableStateOf(0) }

    fun finishOnboarding() {
        onOnboardingFinished()
        showOnboarding = false
    }

    fun signOut(notice: String? = null) {
        session = null
        sessionNotice = notice
        anomaliesError = null
        isLoadingAnomalies = false
        onSessionCleared()
    }

    val currentSession = session

    LaunchedEffect(currentSession?.laravelSessionToken, loadAttempt) {
        val activeSession = currentSession ?: return@LaunchedEffect
        isLoadingAnomalies = true
        anomaliesError = null

        when (val result = onLoadAnomalies(activeSession)) {
            is AnomaliesResult.Success -> {
                if (session?.laravelSessionToken == activeSession.laravelSessionToken) {
                    session = activeSession.copy(anomalies = result.anomalies)
                }
            }

            is AnomaliesResult.Unauthorized -> {
                if (session?.laravelSessionToken == activeSession.laravelSessionToken) {
                    session = null
                    sessionNotice = "Your session expired. Please sign in again."
                    onSessionCleared()
                }
            }

            is AnomaliesResult.Failure -> {
                if (session?.laravelSessionToken == activeSession.laravelSessionToken) {
                    anomaliesError = result.message
                }
            }
        }

        isLoadingAnomalies = false
    }

    if (showOnboarding) {
        OnboardingScreen(onFinish = { finishOnboarding() })
    } else if (currentSession == null) {
        LoginScreen(
            onLogin = onLogin,
            initialError = sessionNotice,
            onOpenOnboarding = { showOnboarding = true },
            onAuthenticated = { authenticatedSession ->
                sessionNotice = null
                session = authenticatedSession
                onSessionStored(authenticatedSession)
            }
        )
    } else {
        AnomalySelectionScreen(
            session = currentSession,
            accountLabel = currentSession.accountName.ifBlank { currentSession.accountEmail },
            isLoading = isLoadingAnomalies,
            loadError = anomaliesError,
            onRetry = { loadAttempt++ },
            onSelect = { anomaly ->
                val activeSession = session
                if (activeSession == null) {
                    ActionResult.Failure("Session expired. Please sign in again.")
                } else if (anomaly.droneId == null) {
                    ActionResult.Failure("This anomaly has no drone")
                } else {
                    // The server answers 409 when starting an anomaly already in progress.
                    val result = if (anomaly.inProgress) {
                        ActionResult.Success
                    } else {
                        onStartAnomaly(activeSession, anomaly)
                    }
                    if (result is ActionResult.Success) {
                        session = activeSession.copy(
                            anomalies = activeSession.anomalies.map {
                                if (it.id == anomaly.id) it.copy(inProgress = true) else it
                            }
                        )
                        onAnomalySelected(activeSession, anomaly)
                    }
                    result
                }
            },
            onMarkDone = { anomaly ->
                val activeSession = session
                if (activeSession == null) {
                    ActionResult.Failure("Session expired. Please sign in again.")
                } else {
                    val result = onMarkAnomalyDone(activeSession, anomaly)
                    if (result is ActionResult.Success) {
                        session = activeSession.copy(
                            anomalies = activeSession.anomalies.filterNot { it.id == anomaly.id }
                        )
                    }
                    result
                }
            },
            onLogout = { signOut() }
        )
    }
}

@Composable
fun LoginScreen(
    onLogin: suspend (String, String) -> LoginResult,
    onAuthenticated: (AeroEyeSession) -> Unit,
    onOpenOnboarding: () -> Unit = {},
    initialError: String? = null
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf(initialError) }

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme

    fun submitLogin() {
        if (isLoading || email.isBlank() || password.isBlank()) return
        focusManager.clearFocus()
        isLoading = true
        errorMessage = null
        scope.launch {
            when (val result = onLogin(email.trim(), password)) {
                is LoginResult.Success -> {
                    isLoading = false
                    onAuthenticated(result.session)
                }

                is LoginResult.Failure -> {
                    isLoading = false
                    errorMessage = result.message
                }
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
                    radius = 900f
                )
            )
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
            border = BorderStroke(1.dp, colors.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Brand Badge
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer)
                        .border(1.dp, colors.primary.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FlightTakeoff,
                        contentDescription = "AeroEye Logo",
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "AeroEye VR",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Sign in to review and fix your factory anomalies",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Email Field
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        if (errorMessage != null) errorMessage = null
                    },
                    label = { Text("Email / Username") },
                    placeholder = { Text("pilot@aeroeye.com") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Email,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceContainerHigh,
                        unfocusedContainerColor = colors.surfaceContainerLow
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Password Field
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        if (errorMessage != null) errorMessage = null
                    },
                    label = { Text("Password") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceContainerHigh,
                        unfocusedContainerColor = colors.surfaceContainerLow
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submitLogin() }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Animated Error Banner
                AnimatedVisibility(visible = errorMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.errorContainer)
                            .border(
                                1.dp,
                                colors.error.copy(alpha = 0.4f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = colors.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorMessage ?: "",
                            color = colors.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Primary sign in button
                Button(
                    onClick = { submitLogin() },
                    enabled = !isLoading && email.isNotBlank() && password.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = colors.onPrimary,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Authenticating...",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Login,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Sign In",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Re-open the onboarding walkthrough
                TextButton(
                    onClick = onOpenOnboarding,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "View onboarding",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 800, heightDp = 600)
@Composable
fun LoginScreenPreview() {
    AeroEyeTheme(darkTheme = true) {
        LoginScreen(
            onLogin = { _, _ -> LoginResult.Failure("Invalid credentials") },
            onAuthenticated = { }
        )
    }
}
