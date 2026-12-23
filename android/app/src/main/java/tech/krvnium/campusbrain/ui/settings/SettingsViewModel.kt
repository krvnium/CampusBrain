package tech.krvnium.campusbrain.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.krvnium.campusbrain.data.auth.OAuthCallbackRelay
import tech.krvnium.campusbrain.data.auth.OpenRouterAuthService
import tech.krvnium.campusbrain.data.auth.OpenRouterKeyStatus
import tech.krvnium.campusbrain.data.security.EncryptedApiKeyStore
import tech.krvnium.campusbrain.data.settings.AiSettings
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.data.settings.AuthMode

data class SettingsUiState(
    val aiSettings: AiSettings = AiSettings(),
    val modelIdDraft: String = AiSettings().selectedModelId,
    val isWorking: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val keyStatus: OpenRouterKeyStatus? = null,
)

internal fun missingVerifierUiState(state: SettingsUiState): SettingsUiState =
    state.copy(isWorking = false, message = OpenRouterAuthService.MISSING_VERIFIER_MESSAGE, isError = true)

class SettingsViewModel(
    private val aiSettingsRepository: AiSettingsRepository,
    private val encryptedApiKeyStore: EncryptedApiKeyStore,
    private val openRouterAuthService: OpenRouterAuthService,
    private val oauthCallbackRelay: OAuthCallbackRelay,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SettingsUiState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            aiSettingsRepository.settings.collect { settings ->
                mutableState.update { current ->
                    current.copy(
                        aiSettings = settings,
                        modelIdDraft = if (current.modelIdDraft.trim() == current.aiSettings.selectedModelId) {
                            settings.selectedModelId
                        } else {
                            current.modelIdDraft
                        },
                    )
                }
            }
        }
        viewModelScope.launch {
            oauthCallbackRelay.callbackUri.collect { callbackUri ->
                if (callbackUri != null) {
                    oauthCallbackRelay.consume(callbackUri)
                    connectWithCode(callbackUri)
                }
            }
        }
    }

    fun connectWithOAuth(launchAuthUrl: (String) -> Unit) {
        viewModelScope.launch {
            perform("Opening OpenRouter…") {
                val session = openRouterAuthService.createOAuthSession()
                launchAuthUrl(session.authorizationUrl)
                "Waiting for OpenRouter authorization…"
            }
        }
    }

    fun connectWithCode(codeOrUrl: String) {
        viewModelScope.launch {
            perform("Connecting to OpenRouter…") {
                openRouterAuthService.completePendingAuth(codeOrUrl)
                aiSettingsRepository.setAuthMode(AuthMode.OPENROUTER_OAUTH)
                OpenRouterAuthService.CONNECTED_MESSAGE
            }
        }
    }

    fun savePersonalKey(key: String) {
        viewModelScope.launch {
            perform("Saving encrypted API key…") {
                require(key.startsWith("sk-or-v1-") && key.isNotBlank()) {
                    "Enter a valid OpenRouter API key."
                }
                encryptedApiKeyStore.save(key.trim())
                aiSettingsRepository.setAuthMode(AuthMode.PERSONAL_KEY)
                "Personal API key saved securely."
            }
        }
    }

    fun clearKey() {
        viewModelScope.launch {
            perform("Disconnecting…") {
                encryptedApiKeyStore.clear()
                openRouterAuthService.clearPendingAuth()
                aiSettingsRepository.setAuthMode(AuthMode.NONE)
                mutableState.update { it.copy(keyStatus = null) }
                "OpenRouter disconnected and key cleared."
            }
        }
    }

    fun checkKeyStatus() {
        viewModelScope.launch {
            perform("Checking key status…") {
                val status = openRouterAuthService.checkKeyStatus()
                mutableState.update { it.copy(keyStatus = status) }
                buildString {
                    append("Key is valid")
                    status.label?.let { append(" · $it") }
                    status.limitRemaining?.let { append(" · $it remaining") }
                }
            }
        }
    }

    fun updateModelIdDraft(modelId: String) {
        mutableState.update { it.copy(modelIdDraft = modelId) }
    }

    fun saveModelId() {
        val modelId = mutableState.value.modelIdDraft.trim()
        if (modelId.isBlank() || modelId == mutableState.value.aiSettings.selectedModelId) return

        viewModelScope.launch {
            mutableState.update { it.copy(isWorking = true, message = null, isError = false) }
            try {
                aiSettingsRepository.setSelectedModelId(modelId)
                mutableState.update { current ->
                    current.copy(
                        aiSettings = current.aiSettings.copy(
                            selectedModelId = modelId,
                            dailyLimitReached = false,
                            lastRateLimitResetEpoch = 0L,
                        ),
                        modelIdDraft = modelId,
                        isWorking = false,
                        message = "Model saved.",
                        isError = false,
                    )
                }
                delay(2_000L)
                mutableState.update { current ->
                    if (current.message == "Model saved.") current.copy(message = null) else current
                }
            } catch (exception: Exception) {
                mutableState.update { current ->
                    current.copy(
                        isWorking = false,
                        message = exception.message ?: "Model could not be saved.",
                        isError = true,
                    )
                }
            }
        }
    }

    fun dismissMessage() {
        mutableState.update { it.copy(message = null, isError = false) }
    }

    private suspend fun perform(workingMessage: String, action: suspend () -> String) {
        mutableState.update { it.copy(isWorking = true, message = workingMessage, isError = false) }
        try {
            val result = action()
            mutableState.update { it.copy(isWorking = false, message = result, isError = false) }
        } catch (exception: Exception) {
            mutableState.update { current ->
                if (exception.message == OpenRouterAuthService.MISSING_VERIFIER_MESSAGE) {
                    missingVerifierUiState(current)
                } else {
                    current.copy(
                        isWorking = false,
                        message = exception.message ?: "OpenRouter action failed.",
                        isError = true,
                    )
                }
            }
        }
    }
}
