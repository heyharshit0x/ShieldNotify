package com.shieldnotify.app.presentation

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.shieldnotify.app.data.PinManager
import com.shieldnotify.app.presentation.security.PinLockScreen
import com.shieldnotify.app.presentation.theme.ShieldNotifyTheme
import dagger.hilt.android.AndroidEntryPoint
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

object AppLockState {
    val unlockedPackages: MutableSet<String> = ConcurrentHashMap.newKeySet()
    @Volatile
    var activeUnlockedPackage: String? = null
}

@AndroidEntryPoint
class AppLockActivity : FragmentActivity() {

    @Inject
    lateinit var pinManager: PinManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val targetPackage = intent.getStringExtra("EXTRA_PACKAGE_NAME") ?: return finish()
        val targetLabel = appLabel(targetPackage)

        setContent {
            ShieldNotifyTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val isPinSet by pinManager.isPinSet.collectAsState(initial = null)

                    when (isPinSet) {
                        null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }

                        true -> PinLockScreen(
                            pinManager = pinManager,
                            title = "App Locked",
                            subtitle = "$targetLabel is protected",
                            onUnlocked = { unlockAndFinish(targetPackage) },
                            onBiometric = { onResult -> authenticateDevice(onResult) },
                            footer = {
                                TextButton(onClick = { goHome() }) {
                                    Text(
                                        text = "Close app",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        )

                        false -> LegacyBiometricGate(targetPackage)
                    }
                }
            }
        }
    }

    /**
     * Pre-PIN behaviour, kept for devices where no app PIN has been configured yet.
     */
    @Composable
    private fun LegacyBiometricGate(targetPackage: String) {
        var showRetry by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            showBiometricPrompt(targetPackage) { success ->
                if (!success) showRetry = true
            }
        }

        if (showRetry) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("App Locked", style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(onClick = {
                        showBiometricPrompt(targetPackage) { success ->
                            if (!success) showRetry = true
                        }
                    }) {
                        Text("Retry Unlock")
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    TextButton(onClick = { goHome() }) {
                        Text("Close App")
                    }
                }
            }
        }
    }

    /**
     * Strict device authentication used as a shortcut next to the PIN pad.
     * A device without any enrolled credential simply reports failure here.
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
                .setTitle("Unlock $targetTitle")
                .setSubtitle("Authenticate to open")
                .setAllowedAuthenticators(authenticators)
                .build()
        )
    }

    private val targetTitle: String
        get() = intent.getStringExtra("EXTRA_PACKAGE_NAME")?.let { appLabel(it) } ?: "app"

    private fun showBiometricPrompt(targetPackage: String, onResult: (Boolean) -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            unlockAndFinish(targetPackage)
            return
        }

        val biometricPrompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    unlockAndFinish(targetPackage)
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                        goHome()
                    }
                    onResult(false)
                }
            }
        )

        biometricPrompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("App Locked")
                .setSubtitle("Authenticate to open")
                .setAllowedAuthenticators(authenticators)
                .build()
        )
    }

    private fun appLabel(packageName: String): String = runCatching {
        val info = packageManager.getApplicationInfo(packageName, 0)
        packageManager.getApplicationLabel(info).toString()
    }.getOrDefault("This app")

    private fun unlockAndFinish(targetPackage: String) {
        AppLockState.unlockedPackages.add(targetPackage)
        AppLockState.activeUnlockedPackage = targetPackage
        finish()
    }

    private fun goHome() {
        val startMain = Intent(Intent.ACTION_MAIN)
        startMain.addCategory(Intent.CATEGORY_HOME)
        startMain.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        startActivity(startMain)
        finish()
    }

    override fun onBackPressed() {
        goHome()
    }
}
