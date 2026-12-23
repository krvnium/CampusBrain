package tech.krvnium.campusbrain.data.security

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import tech.krvnium.campusbrain.data.settings.DAILY_LIMIT_REACHED
import tech.krvnium.campusbrain.data.settings.LAST_RATE_LIMIT_RESET_EPOCH
import com.google.crypto.tink.Aead
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import com.google.crypto.tink.aead.AeadKeyTemplates
import java.util.Base64
import kotlinx.coroutines.flow.first
import tech.krvnium.campusbrain.data.settings.aiSettingsDataStore

class EncryptedApiKeyStore(context: Context) {
    private val appContext = context.applicationContext
    private val encryptedKey = stringPreferencesKey("encrypted_openrouter_api_key")
    private val associatedData = "campusbrain.openrouter.api-key.v1".toByteArray(Charsets.UTF_8)

    private val aead: Aead by lazy {
        AndroidKeysetManager.Builder()
            .withSharedPref(appContext, KEYSET_NAME, KEYSET_PREFERENCES)
            .withKeyTemplate(AeadKeyTemplates.AES256_GCM)
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(Aead::class.java)
    }

    suspend fun save(apiKey: String) {
        val ciphertext = aead.encrypt(apiKey.toByteArray(Charsets.UTF_8), associatedData)
        appContext.aiSettingsDataStore.edit { preferences ->
            preferences[encryptedKey] = Base64.getEncoder().encodeToString(ciphertext)
            preferences[DAILY_LIMIT_REACHED] = false
            preferences[LAST_RATE_LIMIT_RESET_EPOCH] = 0L
        }
    }

    suspend fun read(): String? {
        val encoded = appContext.aiSettingsDataStore.data.first()[encryptedKey] ?: return null
        val ciphertext = Base64.getDecoder().decode(encoded)
        return aead.decrypt(ciphertext, associatedData).toString(Charsets.UTF_8)
    }

    suspend fun clear() {
        appContext.aiSettingsDataStore.edit { preferences ->
            preferences.remove(encryptedKey)
            preferences[DAILY_LIMIT_REACHED] = false
            preferences[LAST_RATE_LIMIT_RESET_EPOCH] = 0L
        }
    }

    private companion object {
        const val KEYSET_NAME = "campusbrain_openrouter_keyset"
        const val KEYSET_PREFERENCES = "campusbrain_crypto_keysets"
        const val MASTER_KEY_URI = "android-keystore://campusbrain_openrouter_master_key"
    }
}
