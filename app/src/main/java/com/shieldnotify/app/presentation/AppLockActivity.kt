package com.shieldnotify.app.presentation

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import com.shieldnotify.app.presentation.theme.ShieldNotifyTheme

object AppLockState {
    var temporarilyUnlockedPackage: String? = null
    var unlockTimeMillis: Long = 0
}

class AppLockActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val targetPackage = intent.getStringExtra("EXTRA_PACKAGE_NAME") ?: return finish()

        val biometricManager = BiometricManager.from(this)
        val canAuthenticate = biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        
        if (canAuthenticate != BiometricManager.BIOMETRIC_SUCCESS) {
            unlockAndFinish(targetPackage)
            return
        }

        setContent {
            ShieldNotifyTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var showRetry by remember { mutableStateOf(false) }

                    LaunchedEffect(Unit) {
                        showBiometricPrompt(targetPackage) { success ->
                            if (!success) {
                                showRetry = true
                            }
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
            }
        }
    }

    private fun showBiometricPrompt(targetPackage: String, onResult: (Boolean) -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt = BiometricPrompt(this, executor,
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
            })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("App Locked")
            .setSubtitle("Authenticate to open")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    private fun unlockAndFinish(targetPackage: String) {
        AppLockState.temporarilyUnlockedPackage = targetPackage
        AppLockState.unlockTimeMillis = System.currentTimeMillis()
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
