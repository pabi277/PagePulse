package com.pabi277.pagepulse.screenshots

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.pabi277.pagepulse.audit.AuditRunState
import com.pabi277.pagepulse.audit.checks.Severity
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.Phase
import com.pabi277.pagepulse.audit.RunMode
import com.pabi277.pagepulse.audit.TranscriptEntry
import com.pabi277.pagepulse.data.AuditIndex
import com.pabi277.pagepulse.data.AuditRecord
import com.pabi277.pagepulse.reaudit.ScheduleStore
import com.pabi277.pagepulse.ui.AppRoot
import com.pabi277.pagepulse.ui.auditrun.AuditRunScreen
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
        RuntimeEnvironment.getApplication()
            .getSharedPreferences("reaudit", 0).edit().clear().commit()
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
    fun auditPendingScreen() {
        // Deterministic frame: drive the state machine directly (the UI
        // input pipeline has its own strict test below).
        val vm = appVm()
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        waitFor(vm, HistoryStatus.READY)
        vm.onUrlChange("example.com")
        vm.onAuditClick()
        // The real audit-run screen replaces the old placeholder: wait for
        // its loading phase label (Robolectric's WebView never finishes
        // loading, so the run legitimately sits in LOADING here).
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithText("Loading page", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase2-audit-run.png")
    }

    @Test
    fun auditWalkFrame() {
        // State-driven frame: mid-walk checklist + live transcript.
        compose.setContent {
            PagePulseTheme {
                AuditRunScreen(
                    state = AuditRunState(
                        url = "https://news.ycombinator.com",
                        mode = RunMode.SCRIPTED,
                        phase = Phase.WALKING,
                        widthDp = 360,
                        transcript = listOf(
                            TranscriptEntry(0, "load", note = "https://news.ycombinator.com"),
                            TranscriptEntry(1200, "observe", note = "no horizontal overflow"),
                            TranscriptEntry(2400, "scroll", target = "0.25", note = "scrolled to 25%"),
                            TranscriptEntry(3600, "find-menu", note = "no safe menu candidate", ok = false),
                            TranscriptEntry(4800, "tap-menu", note = "no safe menu candidate found"),
                        ),
                    ),
                    onBack = {}, onCancel = {}, onFinishManual = {}, onWebViewReady = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase3-walk.png")
    }

    @Test
    fun auditManualFrame() {
        compose.setContent {
            PagePulseTheme {
                AuditRunScreen(
                    state = AuditRunState(
                        url = "https://example.com",
                        mode = RunMode.MANUAL,
                        phase = Phase.MANUAL,
                    ),
                    onBack = {}, onCancel = {}, onFinishManual = {}, onWebViewReady = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase3-manual.png")
    }


    @Test
    fun auditScoreFrame() {
        // Phase 4 Visual-Pass frame: the DONE screen with the Feel Score,
        // its dim chips, and the gated findings list.
        compose.setContent {
            PagePulseTheme {
                AuditRunScreen(
                    state = AuditRunState(
                        url = "https://news.ycombinator.com",
                        mode = RunMode.SCRIPTED,
                        phase = Phase.DONE,
                        widthDp = 1280,
                        score = 74,
                        findings = listOf(
                            Finding(
                                "motion-transition-all", "motion", Severity.ERROR,
                                "3 rule(s) use banned \u0060transition: all\u0060 (animates layout properties)",
                            ),
                            Finding(
                                "overflow-360", "spacing", Severity.ERROR,
                                "Horizontal overflow at 360dp (1184px content vs 360px viewport)",
                                widthDp = 360,
                            ),
                            Finding(
                                "a11y-img-alt", "consistency", Severity.WARN,
                                "4 of 19 images missing alt text",
                            ),
                            Finding(
                                "viewport-meta", "spacing", Severity.WARN,
                                "No viewport meta tag \u2014 mobile layout uncontrolled",
                                widthDp = 390,
                            ),
                        ),
                        transcript = listOf(
                            TranscriptEntry(0, "load", note = "https://news.ycombinator.com"),
                            TranscriptEntry(900, "checks", note = "layout + motion + a11y done"),
                        ),
                    ),
                    onBack = {}, onCancel = {}, onFinishManual = {}, onWebViewReady = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase4-score.png")
    }


    @Test
    fun auditReportFrame() {
        // Phase 5 Visual-Pass frame: DONE screen with report actions.
        compose.setContent {
            PagePulseTheme {
                AuditRunScreen(
                    state = AuditRunState(
                        url = "https://news.ycombinator.com",
                        mode = RunMode.SCRIPTED,
                        phase = Phase.DONE,
                        widthDp = 1280,
                        score = 74,
                        reportReady = true,
                        findings = listOf(
                            Finding(
                                "motion-transition-all", "motion", Severity.ERROR,
                                "3 rule(s) use banned transition: all (animates layout properties)",
                            ),
                        ),
                        transcript = listOf(
                            TranscriptEntry(0, "load", note = "https://news.ycombinator.com"),
                            TranscriptEntry(2400, "capture", target = "1280dp",
                                note = "screenshot saved"),
                        ),
                    ),
                    onBack = {}, onCancel = {}, onFinishManual = {}, onWebViewReady = {},
                    onOpenReport = {}, onShareReport = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Open report").assertExists()
        compose.onNodeWithText("Share report").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase5-report.png")
    }


    @Test
    fun phase6HistoryFrame() {
        // Trend delta (+16 on the newer same-URL run) + scheduled clock icon.
        val now = System.currentTimeMillis()
        AuditIndex(File(RuntimeEnvironment.getApplication().filesDir, "audits")).write(
            listOf(
                AuditRecord("r1", "https://news.ycombinator.com", now - 86_400_000, 62, 9),
                AuditRecord("r2", "https://news.ycombinator.com", now, 78, 12),
                AuditRecord("r3", "https://example.com/pricing", now - 3_600_000, 91, 3),
            ),
        )
        ScheduleStore(RuntimeEnvironment.getApplication()).set("r2", now + 3_600_000)
        val vm = appVm()
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        waitFor(vm, HistoryStatus.READY)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase6-history.png")
    }

    @Test
    fun phase6ScheduleDialogFrame() {
        val now = System.currentTimeMillis()
        AuditIndex(File(RuntimeEnvironment.getApplication().filesDir, "audits")).write(
            listOf(AuditRecord("s1", "https://example.com/pricing", now, 91, 3)),
        )
        val vm = appVm()
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        waitFor(vm, HistoryStatus.READY)
        compose.onNodeWithContentDescription("Schedule re-audit").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Schedule re-audit?", substring = false)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase6-schedule-dialog.png")
    }


    @Test
    fun phase7DarkDoneFrame() {
        // Dark-theme completeness for the phase-5/6 surfaces (report actions).
        compose.setContent {
            PagePulseTheme(darkTheme = true) {
                AuditRunScreen(
                    state = AuditRunState(
                        url = "https://news.ycombinator.com",
                        mode = RunMode.SCRIPTED,
                        phase = Phase.DONE,
                        widthDp = 1280,
                        score = 74,
                        reportReady = true,
                        findings = emptyList(),
                        transcript = listOf(
                            TranscriptEntry(0, "load", note = "https://news.ycombinator.com"),
                        ),
                    ),
                    onBack = {}, onCancel = {}, onFinishManual = {}, onWebViewReady = {},
                    onOpenReport = {}, onShareReport = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase7-dark-done.png")
    }

    @Test
    fun phase7LargeFontHistoryFrame() {
        // 200% font: trend delta + schedule icon + score chip must survive.
        val now = System.currentTimeMillis()
        AuditIndex(File(RuntimeEnvironment.getApplication().filesDir, "audits")).write(
            listOf(
                AuditRecord("r1", "https://news.ycombinator.com", now - 86_400_000, 62, 9),
                AuditRecord("r2", "https://news.ycombinator.com", now, 78, 12),
            ),
        )
        ScheduleStore(RuntimeEnvironment.getApplication()).set("r2", now + 3_600_000)
        val vm = appVm()
        compose.setContent {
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
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase7-largefont-history.png")
    }

    @Test
    fun phase7MotionFrame() {
        // Mid-crossfade of the calm-but-alive screen transition (200 ms spec,
        // captured at +100 ms on a manual clock — deterministic).
        compose.mainClock.autoAdvance = false
        val vm = appVm()
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onNode(hasSetTextAction()).performClick()
        compose.mainClock.advanceTimeBy(250)
        compose.onNode(hasSetTextAction()).performTextInput("example.com")
        compose.mainClock.advanceTimeBy(250)
        compose.onNodeWithText("Audit page").performClick()
        compose.mainClock.advanceTimeBy(100)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/phase7-motion.png")
    }

    @Test
    fun urlFieldAcceptsTyping() {
        // Strict end-to-end input check, isolated from the frame tests so
        // a flake here can't poison Visual-Pass evidence.
        val vm = appVm()
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        waitFor(vm, HistoryStatus.READY)
        compose.onNode(hasSetTextAction()).performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performTextInput("example.com")
        try {
            compose.waitUntil(timeoutMillis = 15_000) {
                vm.state.value.urlInput == "example.com"
            }
        } catch (e: Throwable) {
            val nodes = compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size
            throw AssertionError(
                "typing did not land: urlInput='${vm.state.value.urlInput}' " +
                    "history=${vm.state.value.historyStatus} " +
                    "editableNodes=$nodes " +
                    "clipboard='${vm.state.value.clipboardSuggestion}'",
                e,
            )
        }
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
