package com.termiusx.ui.security

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.termiusx.R
import com.termiusx.ssh.HostKeyVerificationPrompt
import com.termiusx.ssh.KeyboardInteractivePrompt
import com.termiusx.ui.PinVerifyResult
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

@Composable
fun BiometricLockOverlay(
    authError: String?,
    hasPin: Boolean = false,
    biometricAvailable: Boolean = true,
    onUnlockClick: () -> Unit,
    onVerifyPin: suspend (String) -> PinVerifyResult = { PinVerifyResult.Incorrect(0) }
) {
    val appName = stringResource(R.string.app_name)
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    var appeared by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (appeared || reducedMotion) 1f else 0.90f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "lock_icon_scale"
    )

    LaunchedEffect(Unit) { appeared = true }

    fun submitPin(code: String) {
        if (code.length < 4 || isVerifying) return
        isVerifying = true
        scope.launch {
            try {
                when (val result = onVerifyPin(code)) {
                    PinVerifyResult.Unlocked -> {
                        pinError = null
                        pinInput = ""
                    }
                    is PinVerifyResult.Incorrect -> {
                        pinError = if (result.remainingAttempts > 0) {
                            "Incorrect passcode. ${result.remainingAttempts} attempts remaining."
                        } else {
                            "Incorrect passcode. Try again."
                        }
                        pinInput = ""
                    }
                    is PinVerifyResult.LockedOut -> {
                        pinError = "Too many attempts. Wait ${result.retryAfterSeconds}s or use biometrics."
                        pinInput = ""
                    }
                }
            } finally {
                isVerifying = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 400.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(94.dp)
                    .scale(scale),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_splash_mark),
                        contentDescription = appName,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(60.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Locked",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = "$appName Locked",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hasPin) {
                    "Enter your passcode${if (biometricAvailable) " or use biometrics" else ""} to unlock $appName."
                } else {
                    "Use biometrics or your device lock to unlock $appName."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            val displayedError = pinError ?: authError
            if (!displayedError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = displayedError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (hasPin) {
                // PIN dots indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    repeat(6) { idx ->
                        val filled = idx < pinInput.length
                        Box(
                            modifier = Modifier
                                .size(if (filled) 14.dp else 12.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                        )
                    }
                }

                // Tactile M3 Expressive Numeric Keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    rows.forEach { rowDigits ->
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            rowDigits.forEach { digit ->
                                PinPadButton(label = digit) {
                                    if (!isVerifying && pinInput.length < 6) {
                                        pinError = null
                                        pinInput += digit
                                        if (pinInput.length == 6) {
                                            submitPin(pinInput)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (biometricAvailable) {
                            Surface(
                                onClick = onUnlockClick,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(64.dp).testTag("btn_unlock_biometric")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Fingerprint, contentDescription = "Unlock with biometrics", modifier = Modifier.size(28.dp))
                                }
                            }
                        } else {
                            Spacer(Modifier.size(64.dp))
                        }
                        PinPadButton(label = "0") {
                            if (!isVerifying && pinInput.length < 6) {
                                pinError = null
                                pinInput += "0"
                                if (pinInput.length == 6) {
                                    submitPin(pinInput)
                                }
                            }
                        }
                        Surface(
                            onClick = { if (!isVerifying && pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1) },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete digit", modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }

                if (pinInput.length >= 4) {
                    FilledTonalButton(
                        onClick = { submitPin(pinInput) },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_submit_pin")
                    ) {
                        Icon(Icons.Filled.Pin, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Unlock with PIN")
                    }
                }
            } else {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onUnlockClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("btn_unlock_biometric")
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Unlock $appName",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Text(
                text = "Local encrypted vault • Protected by Android Keystore",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PinPadButton(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        modifier = Modifier.size(64.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun KeyboardInteractiveDialog(
    prompt: KeyboardInteractivePrompt,
    onSubmit: (Array<String>) -> Unit,
    onCancel: () -> Unit
) {
    val answers = remember(prompt) {
        mutableStateListOf<String>().apply {
            repeat(prompt.prompts.size) { add("") }
        }
    }
    val visibilityOverrides = remember(prompt) {
        mutableStateListOf<Boolean>().apply {
            prompt.echoFlags.forEach { add(it) }
        }
    }

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        icon = {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = prompt.title.ifBlank { "Authentication Required" },
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = prompt.hostLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (prompt.instruction.isNotBlank()) {
                    Text(
                        text = prompt.instruction,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                prompt.prompts.forEachIndexed { idx, label ->
                    val isVisible = visibilityOverrides.getOrElse(idx) { false }
                    val isOtpHint = label.contains("code", ignoreCase = true) ||
                        label.contains("otp", ignoreCase = true) ||
                        label.contains("token", ignoreCase = true) ||
                        label.contains("verification", ignoreCase = true)
                    OutlinedTextField(
                        value = answers.getOrElse(idx) { "" },
                        onValueChange = { if (idx < answers.size) answers[idx] = it },
                        label = { Text(label.trim().trimEnd(':').ifBlank { "Response ${idx + 1}" }) },
                        singleLine = true,
                        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isOtpHint) KeyboardType.NumberPassword else KeyboardType.Text
                        ),
                        trailingIcon = {
                            IconButton(onClick = {
                                if (idx < visibilityOverrides.size) {
                                    visibilityOverrides[idx] = !visibilityOverrides[idx]
                                }
                            }) {
                                Icon(
                                    imageVector = if (isVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (isVisible) "Hide response" else "Show response"
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_kbi_$idx")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(answers.toTypedArray()) },
                shape = CircleShape,
                modifier = Modifier.testTag("btn_submit_kbi")
            ) {
                Text("Verify")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, shape = CircleShape) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun HostKeyVerificationDialog(
    prompt: HostKeyVerificationPrompt,
    onDecision: (trusted: Boolean) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(prompt.fingerprintSha256) { mutableStateOf(false) }
    var acknowledgedMismatch by remember(prompt.fingerprintSha256) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { onDecision(false) },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        icon = {
            Icon(
                imageVector = if (prompt.isMismatchWarning) Icons.Filled.Warning else Icons.Filled.Security,
                contentDescription = null,
                tint = if (prompt.isMismatchWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = if (prompt.isMismatchWarning) "Host Key Changed!" else "Verify Host Authenticity",
                style = MaterialTheme.typography.headlineSmall,
                color = if (prompt.isMismatchWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (prompt.isMismatchWarning) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Possible Man-in-the-Middle attack or server reinstall. Only accept if you intentionally rotated keys on ${prompt.hostAddress}:${prompt.port}.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Text(
                        text = "First connection to ${prompt.hostAddress}:${prompt.port}. Verify the server's ${prompt.keyType} fingerprint before trusting this host.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Incoming (${prompt.keyType})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(prompt.fingerprintSha256))
                                    copied = true
                                },
                                modifier = Modifier.testTag("btn_copy_host_fingerprint")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy SHA-256 fingerprint",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = prompt.fingerprintSha256,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (prompt.isMismatchWarning) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        if (copied) {
                            Text(
                                text = "Fingerprint copied",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (prompt.previousFingerprint != null) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Text(
                                text = "Previously Trusted",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = prompt.previousFingerprint,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (prompt.isMismatchWarning) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { acknowledgedMismatch = !acknowledgedMismatch }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = acknowledgedMismatch,
                            onCheckedChange = { acknowledgedMismatch = it }
                        )
                        Text(
                            text = "I verified this key change is expected",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDecision(true) },
                enabled = !prompt.isMismatchWarning || acknowledgedMismatch,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (prompt.isMismatchWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    contentColor = if (prompt.isMismatchWarning) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("btn_trust_host_key")
            ) {
                Text(
                    text = if (prompt.isMismatchWarning) "Trust New Key" else "Trust & Connect",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onDecision(false) },
                shape = CircleShape,
                modifier = Modifier.testTag("btn_reject_host_key")
            ) {
                Text("Cancel")
            }
        }
    )
}
