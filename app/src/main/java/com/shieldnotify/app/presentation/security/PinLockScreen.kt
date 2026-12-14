package com.shieldnotify.app.presentation.security

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.shieldnotify.app.data.PinManager
import com.shieldnotify.app.data.PinVerification
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * PIN gate for both the app itself and individual locked apps.
 *
 * @param onBiometric optional host callback that shows the device biometric prompt
 *                    and reports the result back. Nothing is unlocked here - the
 *                    caller decides.
 */
@Composable
fun PinLockScreen(
    pinManager: PinManager,
    title: String,
    subtitle: String,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    onBiometric: ((onResult: (Boolean) -> Unit) -> Unit)? = null,
    onForgotPin: (() -> Unit)? = null,
    footer: @Composable ColumnScope.() -> Unit = {}
) {
    val scope = rememberCoroutineScope()

    var entered by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }
    var lockedOutUntil by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(lockedOutUntil) {
        while (lockedOutUntil > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(200)
        }
        now = System.currentTimeMillis()
    }

    LaunchedEffect(Unit) {
        val remaining = pinManager.lockoutRemainingMillis()
        if (remaining > 0) {
            lockedOutUntil = System.currentTimeMillis() + remaining
            errorText = "Too many attempts"
        }
    }

    val lockoutSeconds = ((lockedOutUntil - now).coerceAtLeast(0L) + 999L) / 1000L
    val isLockedOut = lockoutSeconds > 0L

    fun submit(pin: String) {
        if (verifying) return
        scope.launch {
            verifying = true
            when (val result = pinManager.verifyPin(pin)) {
                PinVerification.Success, PinVerification.NotSet -> onUnlocked()

                is PinVerification.Wrong -> {
                    entered = ""
                    errorText = if (result.attemptsLeft <= 2) {
                        "Incorrect PIN · ${result.attemptsLeft} attempts left"
                    } else {
                        "Incorrect PIN"
                    }
                }

                is PinVerification.LockedOut -> {
                    entered = ""
                    errorText = "Too many attempts"
                    lockedOutUntil = System.currentTimeMillis() + result.remainingMillis
                }
            }
            verifying = false
        }
    }

    PinScreen(
        title = title,
        subtitle = if (isLockedOut) "Try again in ${lockoutSeconds}s" else subtitle,
        entered = entered,
        errorText = errorText,
        modifier = modifier,
        enabled = !isLockedOut,
        biometricEnabled = onBiometric != null,
        onBiometric = {
            onBiometric?.invoke { success ->
                if (success) {
                    onUnlocked()
                } else {
                    errorText = "Fingerprint not recognised"
                }
            }
        },
        onDigit = { digit ->
            if (!isLockedOut && entered.length < PinManager.PIN_LENGTH) {
                errorText = null
                val next = entered + digit
                entered = next
                if (next.length == PinManager.PIN_LENGTH) submit(next)
            }
        },
        onBackspace = { entered = entered.dropLast(1) },
        footer = {
            footer()
            if (onForgotPin != null) {
                TextButton(onClick = onForgotPin) {
                    Text(
                        text = "Forgot PIN? Use phone unlock",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    )
}
