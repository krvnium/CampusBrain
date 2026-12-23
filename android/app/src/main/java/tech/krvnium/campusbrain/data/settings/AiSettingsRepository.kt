package tech.krvnium.campusbrain.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

const val DEFAULT_MODEL_ID = "google/gemma-4-26b-a4b-it:free"
const val ALTERNATE_MODEL_ID = "google/gemma-4-31b-it:free"

internal val AUTH_MODE = stringPreferencesKey("auth_mode")
internal val SELECTED_MODEL_ID = stringPreferencesKey("selected_model_id")
internal val LAST_RATE_LIMIT_RESET_EPOCH = longPreferencesKey("last_rate_limit_reset_epoch")
internal val DAILY_LIMIT_REACHED = booleanPreferencesKey("daily_limit_reached")

/** Authentication mode metadata; the actual API key is stored separately as encrypted ciphertext. */
enum class AuthMode {
    NONE,
    OPENROUTER_OAUTH,
    PERSONAL_KEY,
}

data class AiSettings(
    val authMode: AuthMode = AuthMode.NONE,
    val selectedModelId: String = DEFAULT_MODEL_ID,
    val lastRateLimitResetEpoch: Long = 0L,
    val dailyLimitReached: Boolean = false,
)

interface AiSettingsRepository {
    val settings: Flow<AiSettings>
    suspend fun setAuthMode(mode: AuthMode)
    suspend fun setSelectedModelId(modelId: String)
    suspend fun setDailyRequestTracking(lastResetEpoch: Long, limitReached: Boolean)
}

class DataStoreAiSettingsRepository(context: Context) : AiSettingsRepository {
    private val dataStore = context.applicationContext.aiSettingsDataStore

    override val settings: Flow<AiSettings> = dataStore.data.map { preferences ->
        AiSettings(
            authMode = preferences[AUTH_MODE]
                ?.let { stored -> AuthMode.entries.firstOrNull { it.name == stored } }
                ?: AuthMode.NONE,
            selectedModelId = preferences[SELECTED_MODEL_ID] ?: DEFAULT_MODEL_ID,
            lastRateLimitResetEpoch = preferences[LAST_RATE_LIMIT_RESET_EPOCH] ?: 0L,
            dailyLimitReached = preferences[DAILY_LIMIT_REACHED] ?: false,
        )
    }

    override suspend fun setAuthMode(mode: AuthMode) {
        dataStore.edit {
            it[AUTH_MODE] = mode.name
            it[DAILY_LIMIT_REACHED] = false
            it[LAST_RATE_LIMIT_RESET_EPOCH] = 0L
        }
    }

    override suspend fun setSelectedModelId(modelId: String) {
        dataStore.edit {
            it[SELECTED_MODEL_ID] = modelId.trim()
            it[DAILY_LIMIT_REACHED] = false
            it[LAST_RATE_LIMIT_RESET_EPOCH] = 0L
        }
    }

    override suspend fun setDailyRequestTracking(lastResetEpoch: Long, limitReached: Boolean) {
        dataStore.edit {
            it[LAST_RATE_LIMIT_RESET_EPOCH] = lastResetEpoch
            it[DAILY_LIMIT_REACHED] = limitReached
        }
    }
}
