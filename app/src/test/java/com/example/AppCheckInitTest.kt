package com.example

import com.example.data.firebase.formatFirebaseAiError
import com.example.data.firebase.isAppCheckError
import com.example.data.firebase.isPlaceholderRecaptchaKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCheckInitTest {

    @Test
    fun isPlaceholderRecaptchaKey_rejectsBlankAndPlaceholders() {
        assertTrue(isPlaceholderRecaptchaKey(""))
        assertTrue(isPlaceholderRecaptchaKey("   "))
        assertTrue(isPlaceholderRecaptchaKey("YOUR_RECAPTCHA_ENTERPRISE_SITE_KEY"))
        assertTrue(isPlaceholderRecaptchaKey("recaptcha-site-key-pending-publish"))
        assertFalse(isPlaceholderRecaptchaKey("6Ldul00uAAAAANWV71nbFUEUOmNsXRSUlRlojpBp"))
    }

    @Test
    fun isAppCheckError_detectsInvalidTokenAndCauses() {
        assertTrue(isAppCheckError(RuntimeException("Firebase App Check token is invalid.")))
        assertTrue(isAppCheckError(RuntimeException("HTTP 403 app attestation failed")))
        assertTrue(isAppCheckError(RuntimeException("Wrapper error", IllegalStateException("AppCheck token expired"))))
        assertFalse(isAppCheckError(RuntimeException("Socket timeout")))
        assertFalse(isAppCheckError(IllegalArgumentException("Selected file is empty.")))
    }

    @Test
    fun formatFirebaseAiError_givesActionableSecretFreeMessages() {
        val error = RuntimeException("Firebase App Check token is invalid.")
        val debugMsg = formatFirebaseAiError(error, isDebug = true)
        val releaseMsg = formatFirebaseAiError(error, isDebug = false)

        assertTrue(debugMsg.contains("Firebase App Check token is invalid."))
        assertTrue(debugMsg.contains("FIREBASE_APPCHECK_DEBUG_TOKEN"))
        assertTrue(releaseMsg.contains("Firebase App Check token is invalid."))
        assertTrue(releaseMsg.contains("reCAPTCHA Enterprise"))
        assertFalse(debugMsg.contains("AIza"))
        assertFalse(releaseMsg.contains("AIza"))

        assertEquals(
            "Network offline",
            formatFirebaseAiError(RuntimeException("Network offline"), isDebug = true)
        )
    }
}
