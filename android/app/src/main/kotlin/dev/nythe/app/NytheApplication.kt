package dev.nythe.app

import android.app.Application
import dev.nythe.app.bridge.NytheAppContainer
import dev.nythe.app.bridge.NytheShortcuts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NytheApplication : Application() {
    lateinit var container: NytheAppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = NytheAppContainer(this)
        // Offload launcher shortcut registration and Rust engine warm-up off the UI main thread.
        appScope.launch {
            try {
                NytheShortcuts.register(this@NytheApplication)
            } catch (_: Throwable) {
                // Best-effort shortcut registration
            }
        }
        appScope.launch {
            try {
                container.engine
            } catch (_: Throwable) {
                // Lazily retried by ViewModel if needed
            }
        }
    }
}
