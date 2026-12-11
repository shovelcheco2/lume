package io.github.shovelcheco2.lume.feature.collections

import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

fun interface DeviceAuth {
    fun authenticate(title: String, onResult: (Boolean) -> Unit)
}

@Composable
internal fun rememberDeviceAuth(): DeviceAuth {
    val activity = LocalActivity.current as? FragmentActivity
    return remember(activity) {
        DeviceAuth { title, onResult ->
            if (activity == null) {
                onResult(false)
                return@DeviceAuth
            }
            val authenticators = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
            when (BiometricManager.from(activity).canAuthenticate(authenticators)) {
                BiometricManager.BIOMETRIC_SUCCESS -> Unit
                // No screen lock at all: there is nothing to check the user against, as on an iPhone without a
                // passcode, so the album opens.
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                    onResult(true)
                    return@DeviceAuth
                }
                else -> {
                    onResult(false)
                    return@DeviceAuth
                }
            }
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true)
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onResult(false)
                },
            )
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(title)
                    .setAllowedAuthenticators(authenticators)
                    .build(),
            )
        }
    }
}
