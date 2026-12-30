package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CaptureSourceMode
import com.example.model.FrameRateOption
import com.example.model.StreamConfig
import com.example.model.StreamPrivacy
import com.example.model.StreamResolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sk_live_studio_prefs"
)

data class StoredOAuthTokens(
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtEpochMs: Long
) {
    val isExpired: Boolean
        get() = System.currentTimeMillis() >= (expiresAtEpochMs - 60_000L)
}

/**
 * Encrypts OAuth tokens using Android Keystore AES-256-GCM before persisting in DataStore.
 * Also stores non-sensitive stream settings (resolution, FPS, title, audio gains).
 */
class SecureStudioStore(private val context: Context) {

    private companion object {
        const val KEY_ALIAS = "sk_live_studio_oauth_aes_key"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"

        val KEY_ACCESS_TOKEN = stringPreferencesKey("enc_access_token")
        val KEY_REFRESH_TOKEN = stringPreferencesKey("enc_refresh_token")
        val KEY_EXPIRES_AT = stringPreferencesKey("token_expires_at")
        val KEY_PKCE_VERIFIER = stringPreferencesKey("pkce_verifier")
        val KEY_OAUTH_STATE = stringPreferencesKey("oauth_state")

        val KEY_TITLE = stringPreferencesKey("stream_title")
        val KEY_DESCRIPTION = stringPreferencesKey("stream_description")
        val KEY_PRIVACY = stringPreferencesKey("stream_privacy")
        val KEY_RESOLUTION = stringPreferencesKey("stream_resolution")
        val KEY_FPS = stringPreferencesKey("stream_fps")
        val KEY_CAPTURE_MODE = stringPreferencesKey("stream_capture_mode")
        val KEY_LOW_LATENCY = booleanPreferencesKey("stream_low_latency")
        val KEY_MIC_GAIN = floatPreferencesKey("mic_gain")
        val KEY_GAME_GAIN = floatPreferencesKey("game_gain")
        val KEY_NOISE_SUPP = booleanPreferencesKey("noise_suppression")
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? {
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLen = combined[0].toInt()
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    suspend fun saveOAuthSessionPending(verifier: String, state: String) {
        context.studioDataStore.edit { prefs ->
            prefs[KEY_PKCE_VERIFIER] = encrypt(verifier)
            prefs[KEY_OAUTH_STATE] = state
        }
    }

    suspend fun consumeOAuthSessionPending(): Pair<String?, String?> {
        val prefs = context.studioDataStore.data.first()
        val verifier = prefs[KEY_PKCE_VERIFIER]?.let { decrypt(it) }
        val state = prefs[KEY_OAUTH_STATE]
        context.studioDataStore.edit {
            it.remove(KEY_PKCE_VERIFIER)
            it.remove(KEY_OAUTH_STATE)
        }
        return verifier to state
    }

    suspend fun saveTokens(accessToken: String, refreshToken: String?, expiresInSeconds: Long) {
        val expiresAt = System.currentTimeMillis() + expiresInSeconds * 1000L
        context.studioDataStore.edit { prefs ->
            prefs[KEY_ACCESS_TOKEN] = encrypt(accessToken)
            if (refreshToken != null) {
                prefs[KEY_REFRESH_TOKEN] = encrypt(refreshToken)
            }
            prefs[KEY_EXPIRES_AT] = expiresAt.toString()
        }
    }

    suspend fun getTokens(): StoredOAuthTokens? {
        val prefs = context.studioDataStore.data.first()
        val access = prefs[KEY_ACCESS_TOKEN]?.let { decrypt(it) } ?: return null
        val refresh = prefs[KEY_REFRESH_TOKEN]?.let { decrypt(it) }
        val expiresAt = prefs[KEY_EXPIRES_AT]?.toLongOrNull() ?: 0L
        return StoredOAuthTokens(access, refresh, expiresAt)
    }

    suspend fun clearTokens() {
        context.studioDataStore.edit { prefs ->
            prefs.remove(KEY_ACCESS_TOKEN)
            prefs.remove(KEY_REFRESH_TOKEN)
            prefs.remove(KEY_EXPIRES_AT)
            prefs.remove(KEY_PKCE_VERIFIER)
            prefs.remove(KEY_OAUTH_STATE)
        }
    }

    val streamConfigFlow: Flow<StreamConfig> = context.studioDataStore.data.map { prefs ->
        StreamConfig(
            title = prefs[KEY_TITLE] ?: "SK LIVE GAMING • Ranked Push!",
            description = prefs[KEY_DESCRIPTION]
                ?: "Live gaming stream powered by SK LIVE STUDIO. Drop a like and join the chat!",
            privacy = StreamPrivacy.entries.firstOrNull { it.name == prefs[KEY_PRIVACY] }
                ?: StreamPrivacy.PUBLIC,
            resolution = StreamResolution.entries.firstOrNull { it.name == prefs[KEY_RESOLUTION] }
                ?: StreamResolution.P720,
            frameRate = FrameRateOption.entries.firstOrNull { it.name == prefs[KEY_FPS] }
                ?: FrameRateOption.FPS_30,
            captureMode = CaptureSourceMode.entries.firstOrNull { it.name == prefs[KEY_CAPTURE_MODE] }
                ?: CaptureSourceMode.SCREEN_AND_FACECAM,
            lowLatencyEnabled = prefs[KEY_LOW_LATENCY] ?: true,
            micGain = prefs[KEY_MIC_GAIN] ?: 1.0f,
            gameAudioGain = prefs[KEY_GAME_GAIN] ?: 0.85f,
            noiseSuppressionEnabled = prefs[KEY_NOISE_SUPP] ?: true
        )
    }

    suspend fun saveStreamConfig(config: StreamConfig) {
        context.studioDataStore.edit { prefs ->
            prefs[KEY_TITLE] = config.title
            prefs[KEY_DESCRIPTION] = config.description
            prefs[KEY_PRIVACY] = config.privacy.name
            prefs[KEY_RESOLUTION] = config.resolution.name
            prefs[KEY_FPS] = config.frameRate.name
            prefs[KEY_CAPTURE_MODE] = config.captureMode.name
            prefs[KEY_LOW_LATENCY] = config.lowLatencyEnabled
            prefs[KEY_MIC_GAIN] = config.micGain
            prefs[KEY_GAME_GAIN] = config.gameAudioGain
            prefs[KEY_NOISE_SUPP] = config.noiseSuppressionEnabled
        }
    }
}
