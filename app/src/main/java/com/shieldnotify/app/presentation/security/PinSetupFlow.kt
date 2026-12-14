package com.shieldnotify.app.presentation.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.shieldnotify.app.data.PinManager
import com.shieldnotify.app.data.PinVerification
import kotlinx.coroutines.launch

enum class PinSetupMode { CREATE, CHANGE, REMOVE }

private enum class PinStep { CURRENT, NEW, CONFIRM }

/**
 * Three-step PIN management flow: prove the current PIN (change/remove), choose a
 * new 4-digit PIN, confirm it.
 */
@Composable
fun PinSetupFlow(
    mode: PinSetupMode,
    verifyPin: suspend (String) -> PinVerification,
    savePin: suspend (String) -> Boolean,
    clearPin: suspend () -> Unit,
    onFinished: () -> Unit,
    onCancel: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(if (mode == PinSetupMode.CREATE) PinStep.NEW else PinStep.CURRENT) }
    var entered by remember { mutableStateOf("") }
    var pendingPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun reset(newStep: PinStep, error: String?) {
        entered = ""
        errorText = error
        step = newStep
    }

    fun submit(pin: String) {
        if (busy) return
        scope.launch {
            busy = true
            when (step) {
                PinStep.CURRENT -> when (val result = verifyPin(pin)) {
                    PinVerification.Success -> {
                        if (mode == PinSetupMode.REMOVE) {
                            clearPin()
                            onFinished()
                        } else {
                            reset(PinStep.NEW, null)
                        }
                    }

                    PinVerification.NotSet -> reset(PinStep.NEW, null)

                    is PinVerification.Wrong -> reset(
                        PinStep.CURRENT,
                        if (result.attemptsLeft <= 2) "Incorrect PIN · ${result.attemptsLeft} attempts left" else "Incorrect PIN"
                    )

                    is PinVerification.LockedOut -> reset(
                        PinStep.CURRENT,
                        "Too many attempts · wait ${result.remainingMillis / 1000}s"
                    )
                }

                PinStep.NEW -> {
                    pendingPin = pin
                    reset(PinStep.CONFIRM, null)
                }

                PinStep.CONFIRM -> {
                    if (pin == pendingPin) {
                        if (savePin(pin)) {
                            onFinished()
                        } else {
                            pendingPin = ""
                            reset(PinStep.NEW, "Could not save the PIN. Try again.")
                        }
                    } else {
                        pendingPin = ""
                        reset(PinStep.NEW, "PINs didn't match. Start again.")
                    }
                }
            }
            busy = false
        }
    }

    val title = when (step) {
        PinStep.CURRENT -> if (mode == PinSetupMode.REMOVE) "Confirm PIN to remove" else "Enter current PIN"
        PinStep.NEW -> if (mode == PinSetupMode.CREATE) "Create your PIN" else "Choose a new PIN"
        PinStep.CONFIRM -> "Confirm your PIN"
    }
    val subtitle = when (step) {
        PinStep.CURRENT -> "Verify it's you before continuing"
        PinStep.NEW -> "${PinManager.PIN_LENGTH} digits. Yours alone - not your phone password."
        PinStep.CONFIRM -> "Enter the same ${PinManager.PIN_LENGTH} digits again"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
    ) {
        PinScreen(
            title = title,
            subtitle = subtitle,
            entered = entered,
            errorText = errorText,
            onDigit = { digit ->
                if (!busy && entered.length < PinManager.PIN_LENGTH) {
                    errorText = null
                    val next = entered + digit
                    entered = next
                    if (next.length == PinManager.PIN_LENGTH) submit(next)
                }
            },
            onBackspace = { entered = entered.dropLast(1) },
            footer = {
                if (step == PinStep.CONFIRM) {
                    TextButton(onClick = {
                        pendingPin = ""
                        reset(PinStep.NEW, null)
                    }) {
                        Text("Start over", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    TextButton(onClick = onCancel) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        )
    }
}
