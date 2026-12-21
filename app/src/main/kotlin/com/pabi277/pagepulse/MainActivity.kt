package com.pabi277.pagepulse

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pabi277.pagepulse.data.SettingsStore
import com.pabi277.pagepulse.ui.AppRoot
import com.pabi277.pagepulse.ui.home.SharedSeed
import com.pabi277.pagepulse.ui.theme.PagePulseTheme
import com.pabi277.pagepulse.ui.theme.isDarkFor
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * One activity. Handles the launcher intent and the share-target intent
 * (ACTION_SEND → prefill URL on Home), wires persisted theme preferences,
 * then hands off to AppRoot.
 */
class MainActivity : ComponentActivity() {

    private val sharedSeed = MutableStateFlow<SharedSeed?>(null)
    private var seedCounter = 0L

    // Night-mode bit from the last swallowed config change (manifest handles
    // uiMode, so no Activity recreation happens — the theme scope must be
    // told about the flip explicitly). Null → fall back to live configuration.
    private var systemDarkOverride by mutableStateOf<Boolean?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        seedFrom(intent)?.let { sharedSeed.value = it }
        setContent {
            val seed by sharedSeed.collectAsState()
            val store = remember { SettingsStore(applicationContext) }
            var settings by remember { mutableStateOf(store.load()) }
            PagePulseTheme(darkTheme = isDarkFor(settings.themeMode, systemDarkOverride)) {
                AppRoot(
                    sharedSeed = seed,
                    settings = settings,
                    onSettingsChange = { next ->
                        settings = next
                        store.save(next)
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        seedFrom(intent)?.let { sharedSeed.value = it }
    }

    /**
     * The manifest swallows uiMode/locale/fontScale/density changes (so a
     * running audit's WebView survives), so system dark-mode flips arrive
     * here instead of via recreation — record the new night-mode bit so the
     * theme scope recomposes with it (audit fix H1, 2026-12-21).
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        systemDarkOverride =
            (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun seedFrom(intent: Intent?): SharedSeed? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        seedCounter += 1
        return SharedSeed(id = seedCounter, url = text)
    }
}
