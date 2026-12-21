package com.pabi277.pagepulse.reaudit

import android.app.Application
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pabi277.pagepulse.audit.AuditEngine
import com.pabi277.pagepulse.audit.Phase
import com.pabi277.pagepulse.audit.RunMode
import com.pabi277.pagepulse.audit.WebViewFactory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Headless scheduled re-audit: runs the full scripted pipeline on an
 * application-context WebView, then notifies with the score delta vs the
 * score recorded when scheduling. The audit folder/report pipeline is the
 * same as an on-screen run.
 */
class ReauditWorker(
    app: Application,
    params: WorkerParameters,
) : CoroutineWorker(app, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.Main.immediate) {
        val url = inputData.getString(KEY_URL) ?: return@withContext Result.failure()
        val auditId = inputData.getString(KEY_AUDIT_ID) ?: return@withContext Result.failure()
        val previous = inputData.getInt(KEY_PREVIOUS_SCORE, -1).takeIf { it >= 0 }
        runAudit(url, auditId, previous)
    }

    /** Full scripted pipeline on a headless WebView, awaiting a terminal phase. */
    private suspend fun runAudit(
        url: String,
        auditId: String,
        previous: Int?,
    ): Result = suspendCancellableCoroutine { cont ->
            var resumed = false
            fun finish(result: Result) {
                if (resumed) return
                resumed = true
                cont.resume(result)
            }
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            var engineRef: AuditEngine? = null
            val cleanup = {
                engineRef?.detach() // destroys the WebView too
                engineRef = null
                scope.cancel()
                ScheduleStore(applicationContext).clear(auditId)
            }
            val engine = AuditEngine(
                scope = scope,
                storageRoot = File(applicationContext.filesDir, "audits"),
                onUpdate = { state ->
                    when (state.phase) {
                        Phase.DONE -> {
                            val score = state.score
                            if (score == null) {
                                cleanup()
                                finish(Result.failure())
                            } else {
                                NotificationHelper.notifyScore(
                                    context = applicationContext,
                                    id = auditId.hashCode(),
                                    title = "PagePulse re-audit",
                                    text = ScoreDelta.message(previous, score, url),
                                )
                                cleanup()
                                finish(Result.success())
                            }
                        }
                        Phase.ERROR -> {
                            cleanup()
                            finish(Result.failure())
                        }
                        else -> Unit
                    }
                },
            )
            engineRef = engine
            val webView = WebViewFactory.create(applicationContext) { }
        engine.attach(webView)
        engine.start(url, RunMode.SCRIPTED)
        cont.invokeOnCancellation { cleanup() }
    }

    companion object {
        const val KEY_URL = "url"
        const val KEY_AUDIT_ID = "auditId"
        const val KEY_PREVIOUS_SCORE = "previousScore"
    }
}
