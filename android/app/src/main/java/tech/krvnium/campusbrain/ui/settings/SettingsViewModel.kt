package tech.krvnium.campusbrain.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.krvnium.campusbrain.data.auth.OpenRouterAuthService
import tech.krvnium.campusbrain.data.auth.OpenRouterKeyStatus
import tech.krvnium.campusbrain.data.security.EncryptedApiKeyStore
import tech.krvnium.campusbrain.data.settings.AiSettings
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.data.settings.AuthMode

 data class SettingsUiState(
    val aiSettings: AiSettings = AiSettings(),
    val isWorking: Boolean = false,
    val message: String? = null,
    val keyStatus: OpenRouterKeyStatus? = null,
    val headlessVerifier: String? = null,
)

class SettingsViewModel(
    private val aiSettingsRepository: AiSettingsRepository,
    private val encryptedApiKeyStore: EncryptedApiKeyStore,
    private val openRouterAuthService: OpenRouterAuthService,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SettingsUiState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            aiSettingsRepository.settings.collect { settings ->
                mutableState.update { it.copy(aiSettings = settings) }
            }
        }
    }

    fun connectWithOAuth(launchAuthUrl: (String) -> Unit) {
        val session = openRouterAuthService.createLoopbackSession()
        mutableState.update {
            it.copy(headlessVerifier = session.verifier, message = null)
        }
        openRouterAuthService.beginLoopbackAuth(session, launchAuthUrl)
    }

    fun completeLoopbackFallback(codeOrUrl: String) {
        viewModelScope.launch {
            perform("Connecting to OpenRouter…") {
                openRouterAuthService.completeLoopbackOrFallback(codeOrUrl)
                aiSettingsRepository.setAuthMode(AuthMode.OPENROUTER_OAUTH)
                mutableState.update { it.copy(headlessVerifier = null) }
                "Connected via OAuth."
            }
        }
    }

    fun beginHeadlessAuth(launchAuthUrl: (String) -> Unit) {
        val session = openRouterAuthService.createHeadlessAuthSession()
        mutableState.update { it.copy(headlessVerifier = session.verifier, message = null) }
        launchAuthUrl(session.authorizationUrl)
    }

    fun completeHeadlessAuth(code: String) {
        val verifier = mutableState.value.headlessVerifier ?: return
        viewModelScope.launch {
            perform("Connecting to OpenRouter…") {
                openRouterAuthService.completeHeadlessAuth(code, verifier)
                aiSettingsRepository.setAuthMode(AuthMode.OPENROUTER_OAUTH)
                mutableState.update { it.copy(headlessVerifier = null) }
                "Connected via OAuth."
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
                aiSettingsRepository.setAuthMode(AuthMode.NONE)
                mutableState.update { it.copy(keyStatus = null, headlessVerifier = null) }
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

    fun setSelectedModelId(modelId: String) {
        viewModelScope.launch { aiSettingsRepository.setSelectedModelId(modelId) }
    }

    fun dismissMessage() {
        mutableState.update { it.copy(message = null) }
    }

    private suspend fun perform(workingMessage: String, action: suspend () -> String) {
        mutableState.update { it.copy(isWorking = true, message = workingMessage) }
        try {
            val result = action()
            mutableState.update { it.copy(isWorking = false, message = result) }
        } catch (exception: Exception) {
            mutableState.update {
                it.copy(isWorking = false, message = exception.message ?: "OpenRouter action failed.")
            }
        }
    }
}
