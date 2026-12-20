package com.pabi277.pagepulse.screenshots

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.pabi277.pagepulse.data.AuditIndex
import com.pabi277.pagepulse.data.AuditRecord
import com.pabi277.pagepulse.ui.AppRoot
import com.pabi277.pagepulse.ui.home.HistoryStatus
import com.pabi277.pagepulse.ui.home.HomeViewModel
import com.pabi277.pagepulse.ui.theme.PagePulseTheme
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Phase-2 Visual Pass evidence: real Compose renders, recorded by Roborazzi
 * in CI (`-Proborazzi.test.record=true`) and committed under
 * docs/visual-pass/phase-2/ by the workflow's screenshot step.
 * Frame = 390×844 phone (the UI reference size).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class HomeScreensRoboTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun resetState() {
        // Fresh history AND clipboard per test: Robolectric shadows can
        // persist across methods, and a leftover clip changes Home's UI
        // (banner), which perturbed the typing test's ordering.
        File(RuntimeEnvironment.getApplication().filesDir, "audits").deleteRecursively()
        val cm = RuntimeEnvironment.getApplication()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.clearPrimaryClip()
    }

    private fun appVm() = HomeViewModel(RuntimeEnvironment.getApplication())

    private fun waitFor(vm: HomeViewModel, status: HistoryStatus) {
        compose.waitUntil(timeoutMillis = 10_000) {
            vm.state.value.historyStatus == status
        }
    }

    @Test
    fun homeContent() {
        val now = System.currentTimeMillis()
        AuditIndex(File(RuntimeEnvironment.getApplication().filesDir, "audits")).write(
            listOf(
                AuditRecord("a", "https://news.ycombinator.com", now, 78, 12),
                AuditRecord("b", "https://example.com/pricing", now - 60_000, 91, 3),
                AuditRecord("c", "https://staging.internal.tools", now - 3_600_000, null, 27),
            ),
        )
        val vm = appVm()
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        waitFor(vm, HistoryStatus.READY)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase2-home-content.png")
    }

    @Test
    fun homeEmpty() {
        val vm = appVm()
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        waitFor(vm, HistoryStatus.READY)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase2-home-empty.png")
    }

    @Test
    fun homeError() {
        val dir = File(RuntimeEnvironment.getApplication().filesDir, "audits").apply { mkdirs() }
        File(dir, "index.json").writeText("{ corrupt")
        val vm = appVm()
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        waitFor(vm, HistoryStatus.ERROR)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase2-home-error.png")
    }

    @Test
    fun auditPendingAfterTypingUrl() {
        val vm = appVm()
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        waitFor(vm, HistoryStatus.READY)
        // Re-query the node after each step: recomposition between click
        // and input made the stale handle drop text (flaked once in CI).
        compose.onNode(hasSetTextAction()).performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performTextInput("example.com")
        // The interaction must actually land in state — a no-op capture
        // would silently produce a wrong Visual-Pass frame (bit us once).
        compose.waitUntil(timeoutMillis = 15_000) {
            vm.state.value.urlInput == "example.com"
        }
        compose.onNodeWithText("Audit page").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Audit engine lands in phase 4.", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase2-audit-pending.png")
    }

    @Test
    fun homeClipboardBanner() {
        val app = RuntimeEnvironment.getApplication()
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("url", "https://clipboard.example.org/pricing"))
        val vm = appVm()
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        waitFor(vm, HistoryStatus.READY)
        compose.waitUntil(timeoutMillis = 10_000) {
            vm.state.value.clipboardSuggestion != null
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase2-home-clipboard.png")
    }

    @Test
    fun homeLoadingState() {
        // Deterministic: drive the LOADING state directly instead of racing
        // the index read (the racy first attempt captured READY instead).
        compose.setContent {
            PagePulseTheme {
                com.pabi277.pagepulse.ui.home.HomeScreen(
                    state = com.pabi277.pagepulse.ui.home.HomeUiState(
                        historyStatus = HistoryStatus.LOADING,
                    ),
                    onUrlChange = {}, onAudit = {}, onWatchManual = {},
                    onClipboardUse = {}, onClipboardDismiss = {},
                    onOpenRecord = {}, onDeleteRecord = {}, onRetryHistory = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase2-home-loading.png")
    }

    @Test
    fun homeContentDark() {
        val now = System.currentTimeMillis()
        AuditIndex(File(RuntimeEnvironment.getApplication().filesDir, "audits")).write(
            listOf(AuditRecord("a", "https://news.ycombinator.com", now, 78, 12)),
        )
        val vm = appVm()
        compose.setContent {
            PagePulseTheme(darkTheme = true) { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        waitFor(vm, HistoryStatus.READY)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase2-home-dark.png")
    }

    @Test
    fun homeContentLargeFont() {
        val now = System.currentTimeMillis()
        AuditIndex(File(RuntimeEnvironment.getApplication().filesDir, "audits")).write(
            listOf(AuditRecord("a", "https://news.ycombinator.com", now, 78, 12)),
        )
        val vm = appVm()
        compose.setContent {
            // 200% system font scale — the state from the UI reference.
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = LocalDensity.current.density,
                    fontScale = 2f,
                ),
            ) {
                PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
            }
        }
        waitFor(vm, HistoryStatus.READY)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase2-home-largefont.png")
    }
}
