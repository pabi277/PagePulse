package com.pabi277.pagepulse.a11y

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertHasClickAction
import com.pabi277.pagepulse.audit.AuditRunState
import com.pabi277.pagepulse.audit.Phase
import com.pabi277.pagepulse.audit.RunMode
import com.pabi277.pagepulse.data.AuditIndex
import com.pabi277.pagepulse.data.AuditRecord
import com.pabi277.pagepulse.ui.AppRoot
import com.pabi277.pagepulse.ui.auditrun.AuditRunScreen
import com.pabi277.pagepulse.ui.home.HistoryStatus
import com.pabi277.pagepulse.ui.home.HomeViewModel
import com.pabi277.pagepulse.ui.theme.PagePulseTheme
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * TalkBack sweep: interactive controls carry descriptions and meet the
 * 48 dp touch-target floor; score chips speak their value.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class A11ySemanticsTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun resetState() {
        File(RuntimeEnvironment.getApplication().filesDir, "audits").deleteRecursively()
    }

    private fun minTouchPx(): Int = (48 * compose.density.density).toInt()

    @Test
    fun `history controls have descriptions and touch targets`() {
        val now = System.currentTimeMillis()
        val root = File(RuntimeEnvironment.getApplication().filesDir, "audits")
        AuditIndex(root).write(
            listOf(AuditRecord("a1", "https://example.com", now, 78, 4)),
        )
        File(root, "a1").mkdirs()
        File(root, "a1/report.zip").writeBytes(byteArrayOf(0x50, 0x4b))
        val vm = HomeViewModel(RuntimeEnvironment.getApplication())
        compose.setContent {
            PagePulseTheme { AppRoot(sharedSeed = null, viewModel = vm) }
        }
        compose.waitUntil(timeoutMillis = 10_000) {
            vm.state.value.historyStatus == HistoryStatus.READY
        }

        val schedule = compose.onNodeWithContentDescription("Schedule re-audit")
        schedule.assertExists()
        schedule.assertHasClickAction()
        val scheduleBounds = schedule.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "schedule target ${scheduleBounds.width}x${scheduleBounds.height}",
            scheduleBounds.width >= minTouchPx() && scheduleBounds.height >= minTouchPx(),
        )

        val share = compose.onNodeWithContentDescription("Share report")
        share.assertExists()
        share.assertHasClickAction()

        // Score chip speaks its value, not a bare number.
        compose.onNodeWithContentDescription("Feel score 78").assertExists()
    }

    @Test
    fun `done screen actions are reachable and described by text`() {
        compose.setContent {
            PagePulseTheme {
                AuditRunScreen(
                    state = AuditRunState(
                        url = "https://example.com",
                        mode = RunMode.SCRIPTED,
                        phase = Phase.DONE,
                        score = 74,
                        reportReady = true,
                    ),
                    onBack = {}, onCancel = {}, onFinishManual = {}, onWebViewReady = {},
                    onOpenReport = {}, onShareReport = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Open report").assertHasClickAction()
        compose.onNodeWithText("Share report").assertHasClickAction()
        compose.onNodeWithText("Done — Feel Score 74").assertExists()
    }
}
