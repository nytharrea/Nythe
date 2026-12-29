package dev.nythe.app.bridge

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.nythe.app.os.AliasActivityScheduler
import dev.nythe.app.os.NytheWidgetStore
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.NytheEngineHandle
import dev.nythe.ffi.StateObserver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Thin UI adapter collecting immutable Rust snapshots via UniFFI StateObserver into StateFlow.
 * Contains ZERO business logic, networking, JSON, or SQLite code.
 *
 * Cold-start invariant: JNI loading, Android Keystore DEK unwrapping, SQLite opening,
 * Tokio boot, and widget/scheduler synchronization all execute off the UI main thread on
 * Dispatchers.IO while MainActivity holds the native Android SplashScreen smoothly.
 */
class NytheViewModel(
    private val container: NytheAppContainer,
) : ViewModel() {

    private val appContext: Context = container.appContext
    private val engineDeferred = CompletableDeferred<NytheEngineHandle>()

    private val _state = MutableStateFlow<FfiAppSnapshot?>(null)
    val state: StateFlow<FfiAppSnapshot?> = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val engine = container.engine
                engineDeferred.complete(engine)
                val initial = engine.currentState()
                _state.value = initial
                engine.subscribe(
                    object : StateObserver {
                        override fun onStateChanged(snapshot: FfiAppSnapshot) {
                            _state.value = snapshot
                            viewModelScope.launch(Dispatchers.IO) {
                                try {
                                    NytheWidgetStore.syncFromSnapshot(appContext, snapshot)
                                } catch (_: Throwable) {
                                }
                                try {
                                    AliasActivityScheduler.syncFromSnapshot(appContext, snapshot)
                                } catch (_: Throwable) {
                                }
                            }
                        }
                    },
                )
                try {
                    NytheWidgetStore.syncFromSnapshot(appContext, initial)
                } catch (_: Throwable) {
                }
                try {
                    AliasActivityScheduler.syncFromSnapshot(appContext, initial)
                } catch (_: Throwable) {
                }
                engine.dispatch(FfiCommand.Initialize)
            } catch (t: Throwable) {
                if (!engineDeferred.isCompleted) {
                    engineDeferred.completeExceptionally(t)
                }
            }
        }
    }

    fun dispatch(command: FfiCommand) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val engine = engineDeferred.await()
                engine.dispatch(command)
                if (command is FfiCommand.SignOut) {
                    container.dekManager.wipeKeyMaterial()
                    val freshDek = container.dekManager.getOrCreateDek()
                    try {
                        engine.rotateDek(freshDek)
                    } finally {
                        freshDek.fill(0)
                    }
                }
            } catch (t: Throwable) {
                val msg = t.message?.takeIf { it.isNotBlank() } ?: "Unexpected engine error"
                val current = _state.value
                if (current != null) {
                    _state.value = current.copy(
                        isBusy = false,
                        isRefreshing = false,
                        errorBanner = msg,
                    )
                }
            }
        }
    }

    fun checkAliasActivityNow(onResult: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val summary = try {
                val engine = engineDeferred.await()
                val outcome = engine.pollAliasActivity()
                when {
                    outcome.baselineInitialized ->
                        "Baseline saved for ${outcome.checkedAliases} aliases · Alerts ready"
                    outcome.events.isEmpty() ->
                        "Checked ${outcome.checkedAliases} aliases · No new activity"
                    else -> {
                        val snap = engine.currentState()
                        AliasActivityScheduler.postActivityNotifications(appContext, outcome, snap.alertPrefs)
                        val forwards = outcome.events.sumOf { it.newForwards }
                        val blocks = outcome.events.sumOf { it.newBlocks }
                        AliasActivityScheduler.buildDeltaSummary(forwards, blocks)
                    }
                }
            } catch (t: Throwable) {
                t.message?.takeIf { it.isNotBlank() } ?: "Activity check failed"
            }
            withContext(Dispatchers.Main) {
                onResult(summary)
            }
        }
    }

    class Factory(private val container: NytheAppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NytheViewModel(container) as T
        }
    }
}
