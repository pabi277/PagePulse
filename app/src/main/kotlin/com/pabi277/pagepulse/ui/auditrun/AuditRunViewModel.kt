package com.pabi277.pagepulse.ui.auditrun

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pabi277.pagepulse.audit.AuditEngine
import com.pabi277.pagepulse.audit.AuditRunState
import com.pabi277.pagepulse.audit.Phase
import com.pabi277.pagepulse.audit.RunMode
import com.pabi277.pagepulse.audit.ShotRecord
import com.pabi277.pagepulse.audit.capture.WebViewCapture
import com.pabi277.pagepulse.audit.crawl.CrawlMode
import com.pabi277.pagepulse.data.AuditIndex
import com.pabi277.pagepulse.data.AuditRecord
import com.pabi277.pagepulse.data.SettingsStore
import com.pabi277.pagepulse.ui.share.ShareUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One ViewModel per audit/inspector session (AppRoot keys it by runSeq).
 * Wires user preferences, clipboard copy, screenshot Gallery save/share,
 * and multi-page crawl launches into [AuditEngine].
 */
class AuditRunViewModel(app: Application) : AndroidViewModel(app) {

    private val index = AuditIndex(File(app.filesDir, "audits"))
    private val settingsStore = SettingsStore(app)

    private val _state = MutableStateFlow(AuditRunState())
    val state: StateFlow<AuditRunState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 4)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private val _consoleOpenSeq = MutableStateFlow(0)
    val consoleOpenSeq: StateFlow<Int> = _consoleOpenSeq.asStateFlow()

    private val _galleryOpenSeq = MutableStateFlow(0)
    val galleryOpenSeq: StateFlow<Int> = _galleryOpenSeq.asStateFlow()

    val engine = AuditEngine(
        scope = viewModelScope,
        storageRoot = File(app.filesDir, "audits"),
        onUpdate = { snapshot -> _state.value = snapshot },
    )

    sealed interface Event {
        data object Cancelled : Event
    }

    init {
        val prefs = settingsStore.load()
        engine.configure(
            widths = prefs.selectedWidths,
            timeoutSeconds = prefs.loadTimeoutSeconds,
            desktopUa = prefs.desktopUserAgent,
            inlineBase64Shots = prefs.inlineBase64Shots,
        )
        engine.onCopyText = { text -> copyToClipboard(text) }
        engine.onOpenConsoleTab = { _consoleOpenSeq.value += 1 }
        engine.onOpenGallery = { _galleryOpenSeq.value += 1 }
        engine.onReportUpdated = { s -> persist(s) }
        viewModelScope.launch {
            var announced = false
            _state.collect { s ->
                if (announced) return@collect
                when (s.phase) {
                    Phase.DONE -> {
                        announced = true
                        persist(s)
                    }
                    Phase.CANCELLED -> {
                        announced = true
                        _events.tryEmit(Event.Cancelled)
                    }
                    else -> Unit
                }
            }
        }
    }

    fun start(
        url: String,
        mode: RunMode,
        crawlMode: CrawlMode = CrawlMode.SINGLE,
        customUrls: List<String> = emptyList(),
    ) = engine.start(url, mode, crawlMode, customUrls)

    fun cancel() = engine.cancel()

    fun finishManual() = engine.finishManual()

    fun saveShotToGallery(shot: ShotRecord) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                WebViewCapture.saveToGallery(app, File(shot.path), "pagepulse-${shot.name}")
            }
            val msg = if (ok) "Saved to Pictures/PagePulse" else "Could not save screenshot"
            Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun shareShot(shot: ShotRecord) {
        ShareUtils.shareImage(getApplication(), File(shot.path))
    }

    fun copyToClipboard(text: String) {
        val app = getApplication<Application>()
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("PagePulse", text))
        Toast.makeText(app, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun openReport(): Boolean {
        val id = _state.value.auditId ?: return false
        return ShareUtils.openAuditReport(getApplication(), id)
    }

    fun shareReport(): Boolean {
        val id = _state.value.auditId ?: return false
        return ShareUtils.shareAuditZip(getApplication(), id)
    }

    override fun onCleared() {
        engine.detach()
        super.onCleared()
    }

    private fun persist(s: AuditRunState) {
        val id = s.auditId ?: return
        val findingCount = s.findings.size + s.transcript.count { !it.ok }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                index.upsert(
                    AuditRecord(
                        id = id,
                        url = s.url,
                        createdAtEpochMs = System.currentTimeMillis(),
                        feelScore = s.score,
                        findingCount = findingCount,
                        title = s.pageTitle,
                    ),
                )
            }
        }
    }
}
