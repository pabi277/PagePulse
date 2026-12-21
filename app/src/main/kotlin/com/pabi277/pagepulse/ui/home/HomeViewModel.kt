package com.pabi277.pagepulse.ui.home

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pabi277.pagepulse.data.AuditIndex
import com.pabi277.pagepulse.data.AuditRecord
import com.pabi277.pagepulse.data.UrlValidator
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

enum class HistoryStatus { LOADING, READY, ERROR }

data class HomeUiState(
    val urlInput: String = "",
    val clipboardSuggestion: String? = null,
    val history: List<AuditRecord> = emptyList(),
    val historyStatus: HistoryStatus = HistoryStatus.LOADING,
)

/** Share-target payload: monotonically id'd so each intent is consumed once. */
data class SharedSeed(val id: Long, val url: String)

/**
 * Home state: URL field, clipboard/share suggestions, past-audit index.
 * Manual construction via the default factory (AndroidViewModel) — no DI
 * framework (docs/DECISIONS.md).
 */
class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val index = AuditIndex(File(app.filesDir, "audits"))

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 4)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    sealed interface Event {
        data class RunAudit(val url: String) : Event
        data class WatchManual(val url: String) : Event
    }

    init {
        refreshHistory()
        refreshClipboard()
    }

    fun onUrlChange(input: String) {
        _state.update { it.copy(urlInput = input) }
    }

    fun onAuditClick() {
        val url = UrlValidator.normalize(_state.value.urlInput) ?: return
        _state.update { it.copy(urlInput = url) }
        _events.tryEmit(Event.RunAudit(url))
    }

    fun onManualClick() {
        val url = UrlValidator.normalize(_state.value.urlInput) ?: return
        _state.update { it.copy(urlInput = url) }
        _events.tryEmit(Event.WatchManual(url))
    }

    fun onClipboardUse() {
        val suggestion = _state.value.clipboardSuggestion ?: return
        _state.update { it.copy(urlInput = suggestion, clipboardSuggestion = null) }
    }

    fun onClipboardDismiss() {
        _state.update { it.copy(clipboardSuggestion = null) }
    }

    fun onSharedSeed(seed: SharedSeed) {
        val url = UrlValidator.normalize(seed.url) ?: return
        _state.update { it.copy(urlInput = url, clipboardSuggestion = null) }
    }

    fun refreshHistory() {
        viewModelScope.launch {
            _state.update { it.copy(historyStatus = HistoryStatus.LOADING) }
            val result = withContext(Dispatchers.IO) {
                try {
                    Result.success(index.read())
                } catch (e: IOException) {
                    Result.failure(e)
                } catch (e: SerializationException) {
                    Result.failure(e)
                }
            }
            result.fold(
                onSuccess = { records ->
                    _state.update { it.copy(history = records, historyStatus = HistoryStatus.READY) }
                },
                onFailure = {
                    _state.update { it.copy(historyStatus = HistoryStatus.ERROR) }
                },
            )
        }
    }

    fun onDeleteRecord(record: AuditRecord) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    index.delete(record.id)
                    Result.success(Unit)
                } catch (e: IOException) {
                    Result.failure(e)
                }
            }.fold(
                onSuccess = {
                    _state.update { s -> s.copy(history = s.history.filterNot { it.id == record.id }) }
                },
                onFailure = {
                    _state.update { it.copy(historyStatus = HistoryStatus.ERROR) }
                },
            )
        }
    }

    fun refreshClipboard() {
        viewModelScope.launch {
            val url = withContext(Dispatchers.Default) { clipboardUrl() }
            _state.update { s ->
                if (url != null && url != s.urlInput && url != s.clipboardSuggestion) {
                    s.copy(clipboardSuggestion = url)
                } else {
                    s
                }
            }
        }
    }

    private fun clipboardUrl(): String? {
        val cm = getApplication<Application>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        val text = clip.getItemAt(0).coerceToText(getApplication<Application>())?.toString() ?: return null
        return UrlValidator.normalize(text)
    }
}
