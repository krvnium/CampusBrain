package tech.krvnium.campusbrain.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.browser.customtabs.CustomTabsIntent
import org.koin.androidx.compose.koinViewModel
import tech.krvnium.campusbrain.data.settings.AuthMode
import tech.krvnium.campusbrain.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var personalKey by remember { mutableStateOf("") }
    var personalKeyExpanded by remember { mutableStateOf(false) }
    var fallbackCode by remember { mutableStateOf("") }
    var fallbackExpanded by remember { mutableStateOf(false) }
    var modelDraft by rememberSaveable { mutableStateOf(state.aiSettings.selectedModelId) }

    LaunchedEffect(state.aiSettings.selectedModelId) {
        modelDraft = state.aiSettings.selectedModelId
    }
    LaunchedEffect(state.message) {
        if (state.message == tech.krvnium.campusbrain.data.auth.OpenRouterAuthService.CONNECTED_MESSAGE) {
            fallbackCode = ""
        }
    }

    val launchAuthUrl: (String) -> Unit = { url ->
        try {
            val customTabsIntent = CustomTabsIntent.Builder().build()
            customTabsIntent.intent.putExtra(
                "android.support.customtabs.extra.SESSION",
                null as android.os.Bundle?,
            )
            customTabsIntent.launchUrl(context, Uri.parse(url))
        } catch (_: Exception) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text("Appearance", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                "Choose how CampusBrain looks on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = themeMode == mode,
                                    role = Role.RadioButton,
                                    onClick = { onThemeModeChange(mode) },
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = themeMode == mode, onClick = null)
                            Text(
                                text = mode.displayName,
                                modifier = Modifier.padding(start = 12.dp),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("AI Connection (OpenRouter)", style = MaterialTheme.typography.titleLarge)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Privacy: PDFs stay on this device. Only retrieved text snippets are sent to OpenRouter when you ask a question.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    ConnectionBadge(state.aiSettings.authMode)
                    Button(
                        onClick = { viewModel.connectWithOAuth(launchAuthUrl) },
                        enabled = !state.isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Connect with OpenRouter (OAuth)")
                    }
                    OutlinedButton(
                        onClick = {
                            fallbackExpanded = !fallbackExpanded
                            fallbackCode = ""
                        },
                        enabled = !state.isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (fallbackExpanded) "Hide callback/code fallback" else "Having trouble? Paste callback URL or code")
                    }
                    if (fallbackExpanded) {
                        OutlinedTextField(
                            value = fallbackCode,
                            onValueChange = { fallbackCode = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Callback URL or single-use OAuth code") },
                            singleLine = false,
                        )
                        Button(
                            onClick = { viewModel.connectWithCode(fallbackCode) },
                            enabled = fallbackCode.isNotBlank() && !state.isWorking,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (state.isWorking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.size(8.dp))
                            }
                            Text(if (state.isWorking) "Connecting…" else "Connect with Code")
                        }
                    }
                    state.message?.let { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.isError) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                        )
                    }

                    OutlinedButton(
                        onClick = { personalKeyExpanded = !personalKeyExpanded },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (personalKeyExpanded) "Hide Personal API Key" else "Use Personal API Key")
                    }
                    if (personalKeyExpanded) {
                        OutlinedTextField(
                            value = personalKey,
                            onValueChange = { personalKey = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("OpenRouter API key") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    viewModel.savePersonalKey(personalKey)
                                    personalKey = ""
                                },
                                enabled = personalKey.isNotBlank() && !state.isWorking,
                            ) {
                                Text("Save")
                            }
                            TextButton(
                                onClick = {
                                    viewModel.clearKey()
                                    personalKey = ""
                                },
                                enabled = !state.isWorking,
                            ) {
                                Text("Clear")
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = viewModel::checkKeyStatus,
                        enabled = state.aiSettings.authMode != AuthMode.NONE && !state.isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Check Key Status")
                    }
                    OutlinedButton(
                        onClick = viewModel::clearKey,
                        enabled = state.aiSettings.authMode != AuthMode.NONE && !state.isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Disconnect / Clear Key")
                    }
                    state.keyStatus?.let { status ->
                        Text(
                            buildString {
                                append("Key status verified")
                                status.label?.let { append(" · Label: $it") }
                                status.limit?.let { append(" · Limit: $it") }
                                status.limitRemaining?.let { append(" · Remaining: $it") }
                                status.isFreeTier?.let { append(" · Free tier: $it") }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Text("Model", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("OpenRouter model ID") },
                        singleLine = true,
                        maxLines = 1,
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                        enabled = !state.isWorking,
                    )
                    Text(
                        "Default: openrouter/free — enter any OpenRouter model ID",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { viewModel.saveModelId(modelDraft) },
                        enabled = modelDraft.trim().isNotBlank() &&
                            modelDraft.trim() != state.aiSettings.selectedModelId &&
                            !state.isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Save Model")
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionBadge(authMode: AuthMode) {
    val label = when (authMode) {
        AuthMode.NONE -> "Not Connected"
        AuthMode.OPENROUTER_OAUTH -> "Connected via OAuth"
        AuthMode.PERSONAL_KEY -> "Personal Key"
    }
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
        Text(label, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

private val ThemeMode.displayName: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "System"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }
