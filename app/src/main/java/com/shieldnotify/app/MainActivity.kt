package com.shieldnotify.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.shieldnotify.app.data.PinManager
import com.shieldnotify.app.presentation.AppListViewModel
import com.shieldnotify.app.presentation.screens.MainScreen
import com.shieldnotify.app.presentation.security.PinLockScreen
import com.shieldnotify.app.presentation.theme.ShieldNotifyTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var pinManager: PinManager

    private val viewModel: AppListViewModel by viewModels()

    private var unlocked by mutableStateOf(false)

    /** Re-lock the settings UI as soon as the screen goes dark. */
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                unlocked = false
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))

        setContent {
            ShieldNotifyTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val isPinSet by pinManager.isPinSet.collectAsState(initial = null)

                    LaunchedEffect(isPinSet) {
                        if (isPinSet == false && !unlocked) {
                            authenticateOrAllowWhenUnsecured { success -> if (success) unlocked = true }
                        }
                    }

                    when (isPinSet) {
                        null -> LoadingScreen()

                        else -> if (unlocked) {
                            MainScreen(viewModel = viewModel)
                        } else if (isPinSet == true) {
                            PinLockScreen(
                                pinManager = pinManager,
                                title = "ShieldNotify",
                                subtitle = "Enter your PIN to continue",
                                onUnlocked = { unlocked = true },
                                onBiometric = { onResult -> authenticateDevice(onResult) },
                                onForgotPin = { authenticateDevice { success -> if (success) unlocked = true } }
                            )
                        } else {
                            UnsecuredGate(
                                onUnlock = { unlocked = true },
                                authenticate = { authenticateOrAllowWhenUnsecured(it) }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        unregisterReceiver(screenOffReceiver)
        super.onDestroy()
    }

    /**
     * Strict device authentication. Returns false - never true - when the device
     * has no credential enrolled, so a missing lock screen can never bypass the
     * ShieldNotify PIN.
     */
    private fun authenticateDevice(onResult: (Boolean) -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onResult(false)
            return
        }

        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onResult(false)
                }
            }
        )

        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock ShieldNotify")
                .setSubtitle("Authenticate to access privacy settings")
                .setAllowedAuthenticators(authenticators)
                .build()
        )
    }

    /**
     * Only for the "no PIN configured yet" state, preserving the pre-PIN behaviour:
     * a device with no credential at all has nothing to verify against, so the app
     * stays usable. Never used once a PIN exists.
     */
    private fun authenticateOrAllowWhenUnsecured(onResult: (Boolean) -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onResult(true)
            return
        }
        authenticateDevice(onResult)
    }
}

@Composable
private fun LoadingScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun UnsecuredGate(onUnlock: () -> Unit, authenticate: ((Boolean) -> Unit) -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Locked",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Set up an app PIN to stop using your phone password",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(32.dp))
            Button(onClick = { authenticate { success -> if (success) onUnlock() } }) {
                Text("Unlock")
            }
        }
    }
}
