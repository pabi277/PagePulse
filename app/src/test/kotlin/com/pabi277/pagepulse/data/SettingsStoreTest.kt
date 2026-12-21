package com.pabi277.pagepulse.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `defaults include 480 and desktop 1280`() {
        val store = SettingsStore(RuntimeEnvironment.getApplication())
        val defaults = store.load()
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
        assertTrue(480 in defaults.selectedWidths)
        assertTrue(1280 in defaults.selectedWidths)
        assertTrue(defaults.doubleBackToExit)
        assertTrue(defaults.inlineBase64Shots)
    }

    @Test
    fun `save and reload round trips all settings`() {
        val store = SettingsStore(RuntimeEnvironment.getApplication())
        val custom = AppSettings(
            themeMode = ThemeMode.DARK,
            selectedWidths = setOf(360, 480, 1440),
            loadTimeoutSeconds = 60,
            reauditHours = 12L,
            desktopUserAgent = false,
            doubleBackToExit = false,
            inlineBase64Shots = false,
        )
        store.save(custom)
        val loaded = store.load()
        assertEquals(ThemeMode.DARK, loaded.themeMode)
        assertEquals(setOf(360, 480, 1440), loaded.selectedWidths)
        assertEquals(60, loaded.loadTimeoutSeconds)
        assertEquals(12L, loaded.reauditHours)
        assertFalse(loaded.desktopUserAgent)
        assertFalse(loaded.doubleBackToExit)
        assertFalse(loaded.inlineBase64Shots)
    }

    @Test
    fun `directoryBytes sums nested files`() {
        val dir = tmp.newFolder("audits")
        val sub = File(dir, "a1/shots").apply { mkdirs() }
        File(sub, "w360.png").writeBytes(ByteArray(120))
        File(dir, "index.json").writeBytes(ByteArray(30))
        assertEquals(150L, SettingsStore.directoryBytes(dir))
    }
}
