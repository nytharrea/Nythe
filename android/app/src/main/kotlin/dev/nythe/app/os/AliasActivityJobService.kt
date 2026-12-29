package dev.nythe.app.os

import android.app.job.JobParameters
import android.app.job.JobService
import dev.nythe.app.NytheApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Thin Android JobService delegating periodic alias activity polling to the Rust core engine.
 */
class AliasActivityJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        activeJob = serviceScope.launch {
            try {
                val app = application as? NytheApplication ?: return@launch
                val engine = app.container.engine
                val outcome = engine.pollAliasActivity()
                val snapshot = engine.currentState()
                if (outcome.events.isNotEmpty()) {
                    AliasActivityScheduler.postActivityNotifications(
                        context = applicationContext,
                        outcome = outcome,
                        prefs = snapshot.alertPrefs,
                    )
                    NytheWidgetStore.syncFromSnapshot(applicationContext, snapshot)
                }
                AliasActivityScheduler.checkAndPostSecondaryAlerts(applicationContext, snapshot)
            } catch (_: Throwable) {
                // Silent failure on transient network outage; next periodic cycle retries cleanly
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        activeJob = null
        return false
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
