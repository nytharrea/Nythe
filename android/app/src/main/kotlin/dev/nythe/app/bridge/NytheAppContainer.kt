package dev.nythe.app.bridge

import android.content.Context
import dev.nythe.ffi.NytheEngineHandle
import java.io.File

/**
 * Pure manual DI container — zero Hilt, zero KAPT, zero reflection.
 */
class NytheAppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val dekManager = KeystoreDekManager(appContext)

    val engine: NytheEngineHandle by lazy {
        val dbFile = File(appContext.noBackupFilesDir, "nythe_vault.db")
        val dek = dekManager.getOrCreateDek()
        try {
            NytheEngineHandle.open(dbFile.absolutePath, dek)
        } finally {
            // Best-effort zeroize Kotlin-side DEK copy immediately after UniFFI transfer
            dek.fill(0)
        }
    }
}
