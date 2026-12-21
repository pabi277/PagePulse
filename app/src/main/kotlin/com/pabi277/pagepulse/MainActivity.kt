package com.pabi277.pagepulse

import android.content.Intent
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

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        seedFrom(intent)?.let { sharedSeed.value = it }
        setContent {
            val seed by sharedSeed.collectAsState()
            val store = remember { SettingsStore(applicationContext) }
            var settings by remember { mutableStateOf(store.load()) }
            PagePulseTheme(darkTheme = isDarkFor(settings.themeMode)) {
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

    private fun seedFrom(intent: Intent?): SharedSeed? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        seedCounter += 1
        return SharedSeed(id = seedCounter, url = text)
    }
}
