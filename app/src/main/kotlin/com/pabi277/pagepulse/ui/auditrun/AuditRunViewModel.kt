package com.pabi277.pagepulse.ui.auditrun

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pabi277.pagepulse.audit.AuditEngine
import com.pabi277.pagepulse.audit.AuditRunState
import com.pabi277.pagepulse.audit.Phase
import com.pabi277.pagepulse.audit.RunMode
import com.pabi277.pagepulse.data.AuditIndex
import com.pabi277.pagepulse.data.AuditRecord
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
 * One ViewModel per audit run (AppRoot keys it with a run sequence, so a
 * re-run always gets a fresh engine). Finished/Cancelled are one-shot
 * navigation events.
 */
class AuditRunViewModel(app: Application) : AndroidViewModel(app) {

    private val index = AuditIndex(File(app.filesDir, "audits"))

    private val _state = MutableStateFlow(AuditRunState())
    val state: StateFlow<AuditRunState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 4)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    val engine = AuditEngine(
        scope = viewModelScope,
        storageRoot = File(app.filesDir, "audits"),
        onUpdate = { snapshot -> _state.value = snapshot },
    )

    sealed interface Event {
        data object Cancelled : Event
    }

    init {
        viewModelScope.launch {
            var announced = false
            _state.collect { s ->
                if (announced) return@collect
                when (s.phase) {
                    Phase.DONE -> {
                        // Stay on the DONE screen (score + report actions);
                        // the user backs out when ready.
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

    fun start(url: String, mode: RunMode) = engine.start(url, mode)

    fun cancel() = engine.cancel()

    fun finishManual() = engine.finishManual()

    /** Open the generated report.html in a browser. */
    fun openReport(): Boolean {
        val id = _state.value.auditId ?: return false
        return ShareUtils.openAuditReport(getApplication(), id)
    }

    /** Share the report ZIP via the system share sheet. */
    fun shareReport(): Boolean {
        val id = _state.value.auditId ?: return false
        return ShareUtils.shareAuditZip(getApplication(), id)
    }

    override fun onCleared() {
        engine.detach()
        super.onCleared()
    }

    /** Provisional history row; phase 4 replaces counts with real findings. */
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
                        title = null,
                    ),
                )
            }
        }
    }
}
