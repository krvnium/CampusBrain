package tech.krvnium.campusbrain.data.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Retains an OAuth callback until the settings flow is ready to handle it. */
class OAuthCallbackRelay {
    private val mutableCallbackUri = MutableStateFlow<String?>(null)
    val callbackUri: StateFlow<String?> = mutableCallbackUri.asStateFlow()

    fun receive(uri: String?) {
        if (uri != null) mutableCallbackUri.value = uri
    }

    fun consume(uri: String) {
        if (mutableCallbackUri.value == uri) mutableCallbackUri.value = null
    }
}
