package com.example.data.connectors

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Device-local, per-user token & OAuth PKCE verifier store.
 * Excluded from Android Auto Backup & device transfer in backup_rules.xml / data_extraction_rules.xml.
 * Tokens are never written to Firestore or shared across accounts.
 */
class ConnectorTokenStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveAccessToken(uid: String, providerKey: String, accessToken: String) {
        prefs.edit().putString("${uid}_tok_$providerKey", accessToken.trim()).apply()
    }

    fun getAccessToken(uid: String, providerKey: String): String =
        prefs.getString("${uid}_tok_$providerKey", "").orEmpty()

    fun hasAccessToken(uid: String, providerKey: String): Boolean =
        getAccessToken(uid, providerKey).isNotBlank()

    fun clearAccessToken(uid: String, providerKey: String) {
        prefs.edit().remove("${uid}_tok_$providerKey").apply()
    }

    fun saveIcsFeedUrl(uid: String, url: String) {
        prefs.edit().putString("${uid}_ics_url", url.trim()).apply()
    }

    fun getIcsFeedUrl(uid: String): String =
        prefs.getString("${uid}_ics_url", "").orEmpty()

    fun clearIcsFeedUrl(uid: String) {
        prefs.edit().remove("${uid}_ics_url").apply()
    }

    fun savePendingPkce(uid: String, providerKey: String, state: String, verifier: String) {
        prefs.edit()
            .putString("${uid}_pkce_provider", providerKey)
            .putString("${uid}_pkce_state", state)
            .putString("${uid}_pkce_verifier", verifier)
            .apply()
    }

    fun consumePendingPkce(uid: String, returnedState: String): Pair<String, String>? {
        val savedState = prefs.getString("${uid}_pkce_state", "").orEmpty()
        val provider = prefs.getString("${uid}_pkce_provider", "").orEmpty()
        val verifier = prefs.getString("${uid}_pkce_verifier", "").orEmpty()
        if (savedState.isBlank() || savedState != returnedState || provider.isBlank() || verifier.isBlank()) {
            return null
        }
        prefs.edit()
            .remove("${uid}_pkce_provider")
            .remove("${uid}_pkce_state")
            .remove("${uid}_pkce_verifier")
            .apply()
        return provider to verifier
    }

    fun clearAllForUser(uid: String) {
        val prefix = "${uid}_"
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.apply()
    }

    companion object {
        const val PREFS_NAME = "razaberry_connector_tokens"
        const val OAUTH_REDIRECT_URI = "razaberry://oauth/callback"

        fun generatePkcePair(): Triple<String, String, String> {
            val rnd = SecureRandom()
            val stateBytes = ByteArray(16).also { rnd.nextBytes(it) }
            val verifierBytes = ByteArray(32).also { rnd.nextBytes(it) }
            val state = base64Url(stateBytes)
            val verifier = base64Url(verifierBytes)
            val challengeBytes = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
            val challenge = base64Url(challengeBytes)
            return Triple(state, verifier, challenge)
        }

        private fun base64Url(bytes: ByteArray): String =
            Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}
