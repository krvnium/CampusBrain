package tech.krvnium.campusbrain

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import org.koin.android.ext.android.inject
import tech.krvnium.campusbrain.data.auth.OAuthCallbackRelay
import tech.krvnium.campusbrain.ui.navigation.AppNavigation
import tech.krvnium.campusbrain.ui.theme.CampusBrainTheme
import tech.krvnium.campusbrain.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    private val oauthCallbackRelay: OAuthCallbackRelay by inject()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        oauthCallbackRelay.receive(intent.dataString)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        oauthCallbackRelay.receive(intent?.dataString)
        enableEdgeToEdge()

        setContent {
            var themeMode by rememberSaveable { mutableStateOf(ThemeMode.SYSTEM) }

            CampusBrainTheme(themeMode = themeMode) {
                AppNavigation(
                    themeMode = themeMode,
                    onThemeModeChange = { themeMode = it },
                )
            }
        }
    }
}
