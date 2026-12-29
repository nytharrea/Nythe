package dev.nythe.app.os

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.PersistableBundle
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.text.Spannable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.widget.RemoteViews
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import dev.nythe.app.R
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiAliasFormat
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiSessionKind
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

internal enum class WidgetListMode(val wire: String, val title: String, val emptyHint: String) {
    PINNED("pinned", "Pinned Aliases", "Pin aliases in Nythe to keep them one tap away"),
    RECENT("recent", "Recent Aliases", "Create your first alias with + New to see it here"),
    ALL("all", "All Aliases", "Create or sync aliases in Nythe to see them here"),
    ;

    companion object {
        fun fromWire(value: String?): WidgetListMode =
            entries.firstOrNull { it.wire == value } ?: PINNED
    }
}

internal enum class WidgetTapMode(val wire: String) {
    TAP_TO_COPY("tap_to_copy"),
    DETAIL_AND_COPY("detail_and_copy"),
    ;

    companion object {
        fun fromWire(value: String?): WidgetTapMode =
            entries.firstOrNull { it.wire == value } ?: DETAIL_AND_COPY
    }
}

internal data class WidgetInstanceConfig(
    val listMode: WidgetListMode = WidgetListMode.PINNED,
    val tapMode: WidgetTapMode = WidgetTapMode.DETAIL_AND_COPY,
    val privacyMasked: Boolean = false,
    val sensitiveClipboard: Boolean = true,
    val focusedAliasId: String = "",
    val statsPeriod90d: Boolean = false,
)

internal data class WidgetDailyBucket(
    val dayLabel: String,
    val forwards: Long,
    val blocks: Long,
)

internal data class WidgetTelemetrySummary(
    val totalAliases: Int = 0,
    val activeCount: Int = 0,
    val rulesCount: Int = 0,
    val defaultFormatLabel: String = "Default · Words",
    val planLabel: String = "",
    val daysRemaining: Long = -1L,
    val total7dForwards: Long = 0L,
    val total7dBlocks: Long = 0L,
    val total7dSentReplied: Long = 0L,
    val total90dForwards: Long = 0L,
    val total90dBlocks: Long = 0L,
    val total90dSentReplied: Long = 0L,
    val daily7d: List<WidgetDailyBucket> = emptyList(),
)

internal data class WidgetAliasEntry(
    val id: String,
    val email: String,
    val maskedEmail: String,
    val note: String,
    val domain: String,
    val enabled: Boolean,
    val paused: Boolean,
    val pinned: Boolean,
    val forwards: Long,
    val blocks: Long,
    val createdAtEpoch: Long,
) {
    fun noteLine(masked: Boolean): String? {
        if (note.isBlank()) return null
        return if (masked) "Hidden note" else note
    }
}

internal data class WidgetSurfaceState(
    val isSignedIn: Boolean,
    val appLockEnabled: Boolean,
    val rows: List<WidgetAliasEntry>,
    val telemetry: WidgetTelemetrySummary = WidgetTelemetrySummary(),
) {
    val latestAlias: WidgetAliasEntry?
        get() = rows.firstOrNull()

    fun rowsForMode(mode: WidgetListMode): List<WidgetAliasEntry> = when (mode) {
        WidgetListMode.PINNED -> rows.filter { it.pinned }
        WidgetListMode.RECENT -> rows
        WidgetListMode.ALL -> rows.sortedWith(
            compareByDescending<WidgetAliasEntry> { it.enabled && !it.paused }
                .thenByDescending { it.pinned }
                .thenByDescending { it.createdAtEpoch },
        )
    }

    fun resolveFocusAlias(focusedAliasId: String): WidgetAliasEntry? {
        if (focusedAliasId.isNotBlank()) {
            rows.firstOrNull { it.id == focusedAliasId }?.let { return it }
        }
        return rows.firstOrNull { it.pinned }
            ?: rows.firstOrNull { it.enabled && !it.paused }
            ?: rows.firstOrNull()
    }
}

internal object AmoledWidgetPalette {
    const val TEXT_PRIMARY: Int = 0xFFF3F6FC.toInt()
    const val TEXT_SECONDARY: Int = 0xFF96A0B4.toInt()
    const val TEXT_INK: Int = 0xFF090C12.toInt()
    const val EMERALD: Int = 0xFF34D399.toInt()
    const val AMBER: Int = 0xFFFBBF24.toInt()
    const val SKY: Int = 0xFF60A5FA.toInt()
    const val MUTED: Int = 0xFF64748B.toInt()
    const val TRACK_EMPTY: Int = 0x24FFFFFF
}

/**
 * Event-driven, zero-polling, AES-256-GCM encrypted projection cache and per-widget configuration
 * store for all 5 pure-AMOLED Atelier Nythe home-screen widgets. Updated strictly when Rust's
 * NytheEngine emits a new FfiAppSnapshot.
 *
 * Security invariants:
 * - Reads Rust's unfiltered `widgetAliases` so in-app search/Trash filters never corrupt widgets.
 * - Alias rows and shield telemetry are encrypted at rest inside `noBackupFilesDir/nythe_widget.bin`
 *   under a dedicated Android Keystore AES-256-GCM key (`setUnlockedDeviceRequired(true)` on API 28+).
 * - Legacy plaintext `nythe_widget_surface` SharedPreferences are purged automatically.
 * - Whenever App Lock is enabled or the user is signed out, `nythe_widget.bin` is deleted
 *   immediately so zero alias or telemetry data remains on disk.
 */
object NytheWidgetStore {
    private const val LEGACY_PREFS_SURFACE = "nythe_widget_surface"
    private const val PREFS_META = "nythe_widget_meta"
    private const val PREFS_CONFIG = "nythe_widget_config"

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val WIDGET_KEK_ALIAS = "dev.nythe.app.widget.kek.v1"
    private const val ENCRYPTED_PAYLOAD_FILE = "nythe_widget.bin"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private val PAYLOAD_AAD = "nythe_widget_surface_v3".toByteArray(StandardCharsets.UTF_8)

    private const val KEY_SIGNED_IN = "signed_in"
    private const val KEY_APP_LOCK = "app_lock"
    private const val MAX_ROWS = 40

    @Volatile
    private var lastSyncedFingerprint: String? = null

    @Volatile
    private var previewsPublished: Boolean = false

    fun syncFromSnapshot(context: Context, snapshot: FfiAppSnapshot) {
        val appContext = context.applicationContext
        purgeLegacyPlaintextPrefs(appContext)

        val isSignedIn = snapshot.sessionKind != FfiSessionKind.SIGNED_OUT
        val appLock = snapshot.uiPrefs.appLockEnabled

        val rows: List<WidgetAliasEntry> = if (!isSignedIn || appLock) {
            emptyList()
        } else {
            snapshot.widgetAliases.take(MAX_ROWS).map { row ->
                WidgetAliasEntry(
                    id = row.id,
                    email = row.email,
                    maskedEmail = row.maskedEmail,
                    note = row.note.trim(),
                    domain = row.domain,
                    enabled = row.enabled,
                    paused = row.paused,
                    pinned = row.pinned,
                    forwards = row.forwards,
                    blocks = row.blocks,
                    createdAtEpoch = row.createdAtEpoch,
                )
            }
        }

        val telemetry: WidgetTelemetrySummary = if (!isSignedIn || appLock) {
            WidgetTelemetrySummary()
        } else {
            val formatLabel = when (snapshot.defaults.defaultAliasFormat) {
                FfiAliasFormat.WORDS -> "Default · Words"
                FfiAliasFormat.RANDOM -> "Default · Random"
                FfiAliasFormat.UUID -> "Default · UUID"
                FfiAliasFormat.CUSTOM -> "Default · Custom"
                FfiAliasFormat.WILDCARD -> "Default · Wildcard"
            }
            val sub = snapshot.subscription
            WidgetTelemetrySummary(
                totalAliases = snapshot.totalAliases.toInt(),
                activeCount = snapshot.activeCount.toInt(),
                rulesCount = snapshot.rules.size,
                defaultFormatLabel = formatLabel,
                planLabel = sub?.planLabel.orEmpty(),
                daysRemaining = sub?.daysRemaining ?: -1L,
                total7dForwards = snapshot.stats.total7dForwards,
                total7dBlocks = snapshot.stats.total7dBlocks,
                total7dSentReplied = snapshot.stats.total7dSends + snapshot.stats.total7dReplies,
                total90dForwards = snapshot.stats.total90dForwards,
                total90dBlocks = snapshot.stats.total90dBlocks,
                total90dSentReplied = snapshot.stats.total90dSends + snapshot.stats.total90dReplies,
                daily7d = snapshot.stats.daily7d.takeLast(7).map { b ->
                    WidgetDailyBucket(
                        dayLabel = b.dayLabel,
                        forwards = b.forwards,
                        blocks = b.blocks,
                    )
                },
            )
        }

        val fingerprint = buildString {
            append(isSignedIn).append('|').append(appLock)
                .append('|').append(telemetry.totalAliases).append('|').append(telemetry.activeCount)
                .append('|').append(telemetry.rulesCount).append('|').append(telemetry.defaultFormatLabel)
                .append('|').append(telemetry.planLabel).append('|').append(telemetry.daysRemaining)
                .append('|').append(telemetry.total7dForwards).append('|').append(telemetry.total7dBlocks)
                .append('|').append(telemetry.total7dSentReplied).append('|').append(telemetry.total90dForwards)
                .append('|').append(telemetry.total90dBlocks).append('|').append(telemetry.total90dSentReplied)
            for (b in telemetry.daily7d) {
                append('|').append(b.dayLabel).append(':').append(b.forwards).append('/').append(b.blocks)
            }
            for (r in rows) {
                append('|').append(r.id).append('\u001F').append(r.email)
                    .append('\u001F').append(r.maskedEmail).append('\u001F').append(r.note)
                    .append('\u001F').append(r.enabled).append('\u001F').append(r.paused)
                    .append('\u001F').append(r.pinned).append('\u001F').append(r.forwards)
                    .append('\u001F').append(r.blocks).append('\u001F').append(r.createdAtEpoch)
            }
        }

        if (lastSyncedFingerprint == fingerprint) {
            return
        }
        lastSyncedFingerprint = fingerprint

        appContext.getSharedPreferences(PREFS_META, Context.MODE_PRIVATE).edit().apply {
            putBoolean(KEY_SIGNED_IN, isSignedIn)
            putBoolean(KEY_APP_LOCK, appLock)
            apply()
        }

        if (!isSignedIn || appLock) {
            deleteEncryptedPayloadFile(appContext)
        } else {
            writeEncryptedPayload(appContext, rows, telemetry)
        }

        if (!previewsPublished) {
            previewsPublished = true
            updateGeneratedWidgetPreviews(appContext)
        }

        notifyAllWidgets(appContext)
    }

    internal fun readState(context: Context): WidgetSurfaceState {
        val appContext = context.applicationContext
        purgeLegacyPlaintextPrefs(appContext)

        val meta = appContext.getSharedPreferences(PREFS_META, Context.MODE_PRIVATE)
        val isSignedIn = meta.getBoolean(KEY_SIGNED_IN, false)
        val appLock = meta.getBoolean(KEY_APP_LOCK, false)

        if (!isSignedIn || appLock) {
            return WidgetSurfaceState(
                isSignedIn = isSignedIn,
                appLockEnabled = appLock,
                rows = emptyList(),
                telemetry = WidgetTelemetrySummary(),
            )
        }

        val (rows, telemetry) = readEncryptedPayload(appContext)
        return WidgetSurfaceState(
            isSignedIn = true,
            appLockEnabled = false,
            rows = rows,
            telemetry = telemetry,
        )
    }

    private fun purgeLegacyPlaintextPrefs(context: Context) {
        val legacyFile = File(context.dataDir, "shared_prefs/$LEGACY_PREFS_SURFACE.xml")
        if (legacyFile.exists()) {
            try {
                context.deleteSharedPreferences(LEGACY_PREFS_SURFACE)
            } catch (_: Exception) {
                // Ignore if already removed
            }
        }
    }

    private fun deleteEncryptedPayloadFile(context: Context) {
        val file = File(context.noBackupFilesDir, ENCRYPTED_PAYLOAD_FILE)
        if (file.exists()) {
            try {
                file.delete()
            } catch (_: Exception) {
                // Ignore if already removed
            }
        }
    }

    private fun writeEncryptedPayload(
        context: Context,
        rows: List<WidgetAliasEntry>,
        telemetry: WidgetTelemetrySummary,
    ) {
        try {
            val rowsArr = JSONArray()
            for (r in rows) {
                rowsArr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("e", r.email)
                        put("m", r.maskedEmail)
                        put("n", r.note)
                        put("d", r.domain)
                        put("en", r.enabled)
                        put("pa", r.paused)
                        put("pi", r.pinned)
                        put("fw", r.forwards)
                        put("bk", r.blocks)
                        put("ts", r.createdAtEpoch)
                    },
                )
            }
            val dailyArr = JSONArray()
            for (b in telemetry.daily7d) {
                dailyArr.put(
                    JSONObject().apply {
                        put("l", b.dayLabel)
                        put("f", b.forwards)
                        put("b", b.blocks)
                    },
                )
            }
            val telObj = JSONObject().apply {
                put("ta", telemetry.totalAliases)
                put("ac", telemetry.activeCount)
                put("rc", telemetry.rulesCount)
                put("fmt", telemetry.defaultFormatLabel)
                put("pl", telemetry.planLabel)
                put("dr", telemetry.daysRemaining)
                put("f7", telemetry.total7dForwards)
                put("b7", telemetry.total7dBlocks)
                put("s7", telemetry.total7dSentReplied)
                put("f90", telemetry.total90dForwards)
                put("b90", telemetry.total90dBlocks)
                put("s90", telemetry.total90dSentReplied)
                put("d7", dailyArr)
            }
            val root = JSONObject().apply {
                put("v", 3)
                put("rows", rowsArr)
                put("tel", telObj)
            }

            val plaintext = root.toString().toByteArray(StandardCharsets.UTF_8)
            val key = getOrCreateWidgetKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            cipher.updateAAD(PAYLOAD_AAD)
            val iv = cipher.iv
            val ct = cipher.doFinal(plaintext)

            val target = File(context.noBackupFilesDir, ENCRYPTED_PAYLOAD_FILE)
            val tmp = File(context.noBackupFilesDir, "$ENCRYPTED_PAYLOAD_FILE.tmp")
            tmp.writeBytes(iv + ct)
            if (!tmp.renameTo(target)) {
                target.writeBytes(iv + ct)
                tmp.delete()
            }
        } catch (_: Exception) {
            // Keystore unavailable while device is locked; fail safely without writing plaintext
        }
    }

    private fun readEncryptedPayload(context: Context): Pair<List<WidgetAliasEntry>, WidgetTelemetrySummary> {
        val file = File(context.noBackupFilesDir, ENCRYPTED_PAYLOAD_FILE)
        if (!file.exists()) return emptyList<WidgetAliasEntry>() to WidgetTelemetrySummary()
        return try {
            val raw = file.readBytes()
            if (raw.size <= GCM_IV_BYTES) return emptyList<WidgetAliasEntry>() to WidgetTelemetrySummary()
            val iv = raw.copyOfRange(0, GCM_IV_BYTES)
            val ct = raw.copyOfRange(GCM_IV_BYTES, raw.size)
            val key = getOrCreateWidgetKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(PAYLOAD_AAD)
            val plain = cipher.doFinal(ct)
            val root = JSONObject(String(plain, StandardCharsets.UTF_8))

            val arr = root.optJSONArray("rows") ?: JSONArray()
            val rows = buildList(arr.length().coerceAtMost(MAX_ROWS)) {
                for (i in 0 until arr.length().coerceAtMost(MAX_ROWS)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val email = obj.optString("e", "")
                    if (email.isNotBlank()) {
                        add(
                            WidgetAliasEntry(
                                id = obj.optString("id", ""),
                                email = email,
                                maskedEmail = obj.optString("m", "").ifBlank { email },
                                note = obj.optString("n", ""),
                                domain = obj.optString("d", ""),
                                enabled = obj.optBoolean("en", true),
                                paused = obj.optBoolean("pa", false),
                                pinned = obj.optBoolean("pi", false),
                                forwards = obj.optLong("fw", 0L),
                                blocks = obj.optLong("bk", 0L),
                                createdAtEpoch = obj.optLong("ts", 0L),
                            ),
                        )
                    }
                }
            }

            val telObj = root.optJSONObject("tel")
            val dailyArr = telObj?.optJSONArray("d7") ?: JSONArray()
            val daily = buildList(dailyArr.length().coerceAtMost(7)) {
                for (i in 0 until dailyArr.length().coerceAtMost(7)) {
                    val b = dailyArr.optJSONObject(i) ?: continue
                    add(
                        WidgetDailyBucket(
                            dayLabel = b.optString("l", ""),
                            forwards = b.optLong("f", 0L),
                            blocks = b.optLong("b", 0L),
                        ),
                    )
                }
            }
            val telemetry = if (telObj != null) {
                WidgetTelemetrySummary(
                    totalAliases = telObj.optInt("ta", rows.size),
                    activeCount = telObj.optInt("ac", rows.count { it.enabled && !it.paused }),
                    rulesCount = telObj.optInt("rc", 0),
                    defaultFormatLabel = telObj.optString("fmt", "Default · Words"),
                    planLabel = telObj.optString("pl", ""),
                    daysRemaining = telObj.optLong("dr", -1L),
                    total7dForwards = telObj.optLong("f7", 0L),
                    total7dBlocks = telObj.optLong("b7", 0L),
                    total7dSentReplied = telObj.optLong("s7", 0L),
                    total90dForwards = telObj.optLong("f90", 0L),
                    total90dBlocks = telObj.optLong("b90", 0L),
                    total90dSentReplied = telObj.optLong("s90", 0L),
                    daily7d = daily,
                )
            } else {
                WidgetTelemetrySummary(
                    totalAliases = rows.size,
                    activeCount = rows.count { it.enabled && !it.paused },
                )
            }

            rows to telemetry
        } catch (_: Exception) {
            // Device locked, invalidated key, or older v2 format -> fail closed until next snapshot
            emptyList<WidgetAliasEntry>() to WidgetTelemetrySummary()
        }
    }

    private fun getOrCreateWidgetKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(WIDGET_KEK_ALIAS, null) as? SecretKey)?.let { return it }
        return try {
            generateWidgetKey(unlockedDeviceRequired = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        } catch (_: Exception) {
            generateWidgetKey(unlockedDeviceRequired = false)
        }
    }

    private fun generateWidgetKey(unlockedDeviceRequired: Boolean): SecretKey {
        val spec = KeyGenParameterSpec.Builder(
            WIDGET_KEK_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (unlockedDeviceRequired && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            spec.setUnlockedDeviceRequired(true)
        }

        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(spec.build())
        return gen.generateKey()
    }

    /**
     * Publishes pure-AMOLED synthetic widget picker previews on Android 15+ (`API 35+`) so real
     * user aliases and telemetry are never exposed inside the launcher picker.
     */
    private fun updateGeneratedWidgetPreviews(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        try {
            val manager = AppWidgetManager.getInstance(context)
            val previews = listOf(
                QuickCreateWidgetProvider::class.java to R.layout.widget_quick_bar_preview,
                PinnedAliasesWidgetProvider::class.java to R.layout.widget_smart_list_preview,
                ShieldPulseWidgetProvider::class.java to R.layout.widget_shield_pulse_preview,
                SingleAliasWidgetProvider::class.java to R.layout.widget_single_alias_preview,
                CommandStripWidgetProvider::class.java to R.layout.widget_command_strip_preview,
            )
            for ((providerClass, layoutRes) in previews) {
                manager.setWidgetPreview(
                    ComponentName(context, providerClass),
                    AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                    RemoteViews(context.packageName, layoutRes),
                )
            }
        } catch (_: Exception) {
            // Optional API 35 preview update; ignore OEM launcher failures
        }
    }

    internal fun readConfig(context: Context, appWidgetId: Int): WidgetInstanceConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_CONFIG, Context.MODE_PRIVATE)
        val p = "w_${appWidgetId}_"
        return WidgetInstanceConfig(
            listMode = WidgetListMode.fromWire(prefs.getString("${p}mode", null)),
            tapMode = WidgetTapMode.fromWire(prefs.getString("${p}tap", null)),
            privacyMasked = prefs.getBoolean("${p}mask", false),
            sensitiveClipboard = prefs.getBoolean("${p}sensitive_clip", true),
            focusedAliasId = prefs.getString("${p}focus_id", "").orEmpty(),
            statsPeriod90d = prefs.getBoolean("${p}stats_90d", false),
        )
    }

    internal fun saveConfig(context: Context, appWidgetId: Int, config: WidgetInstanceConfig) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_CONFIG, Context.MODE_PRIVATE)
        val p = "w_${appWidgetId}_"
        prefs.edit()
            .putString("${p}mode", config.listMode.wire)
            .putString("${p}tap", config.tapMode.wire)
            .putBoolean("${p}mask", config.privacyMasked)
            .putBoolean("${p}sensitive_clip", config.sensitiveClipboard)
            .putString("${p}focus_id", config.focusedAliasId)
            .putBoolean("${p}stats_90d", config.statsPeriod90d)
            .apply()
    }

    internal fun togglePrivacyMask(context: Context, appWidgetId: Int): WidgetInstanceConfig {
        val next = readConfig(context, appWidgetId).let { it.copy(privacyMasked = !it.privacyMasked) }
        saveConfig(context, appWidgetId, next)
        return next
    }

    internal fun toggleStatsPeriod(context: Context, appWidgetId: Int): WidgetInstanceConfig {
        val next = readConfig(context, appWidgetId).let { it.copy(statsPeriod90d = !it.statsPeriod90d) }
        saveConfig(context, appWidgetId, next)
        return next
    }

    internal fun deleteConfig(context: Context, appWidgetId: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_CONFIG, Context.MODE_PRIVATE)
        val p = "w_${appWidgetId}_"
        prefs.edit()
            .remove("${p}mode")
            .remove("${p}tap")
            .remove("${p}mask")
            .remove("${p}translucent")
            .remove("${p}sensitive_clip")
            .remove("${p}focus_id")
            .remove("${p}stats_90d")
            .apply()
    }

    internal fun copyAliasToClipboard(
        context: Context,
        email: String,
        sensitive: Boolean,
    ) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText("Mailx Alias", email)
        if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        cm.setPrimaryClip(clip)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            Toast.makeText(context, "Copied $email", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Formats an alias email as a Spannable with local-part in crisp AMOLED white and `@domain`
     * always colored using Nythe's deterministic dark domain tint.
     */
    internal fun coloredEmailSpannable(
        email: String,
        maskedEmail: String,
        domain: String,
        masked: Boolean,
    ): CharSequence {
        val raw = if (masked) {
            if (maskedEmail.isNotBlank() && maskedEmail != email) {
                maskedEmail
            } else {
                val at = email.indexOf('@')
                if (at > 2) "${email.take(2)}••••${email.substring(at)}" else email
            }
        } else {
            email
        }
        val atIdx = raw.indexOf('@')
        if (atIdx <= 0 || atIdx >= raw.length - 1) return raw

        val resolvedDomain = domain.ifBlank { raw.substring(atIdx + 1) }
        val domainColor = NytheTokens.domainTint(resolvedDomain, darkTheme = true).toArgb()
        return SpannableString(raw).apply {
            setSpan(
                ForegroundColorSpan(AmoledWidgetPalette.TEXT_PRIMARY),
                0,
                atIdx,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            setSpan(
                ForegroundColorSpan(domainColor),
                atIdx,
                raw.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
    }

    internal fun trafficSpannable(forwards: Long, blocks: Long): CharSequence {
        val sb = SpannableStringBuilder()
        val fwdText = "↗${formatCompactCount(forwards)}"
        sb.append(fwdText)
        sb.setSpan(
            ForegroundColorSpan(AmoledWidgetPalette.EMERALD),
            0,
            fwdText.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        if (blocks > 0L) {
            val start = sb.length
            val blkText = " ⊘${formatCompactCount(blocks)}"
            sb.append(blkText)
            sb.setSpan(
                ForegroundColorSpan(AmoledWidgetPalette.AMBER),
                start,
                sb.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        return sb
    }

    internal fun spineDrawableFor(entry: WidgetAliasEntry): Int = when {
        entry.paused -> R.drawable.bg_widget_spine_amber
        !entry.enabled -> R.drawable.bg_widget_spine_muted
        else -> R.drawable.bg_widget_spine_emerald
    }

    internal fun statusDotColor(entry: WidgetAliasEntry): Int = when {
        entry.paused -> AmoledWidgetPalette.AMBER
        !entry.enabled -> AmoledWidgetPalette.MUTED
        else -> AmoledWidgetPalette.EMERALD
    }

    internal fun formatCompactCount(value: Long): String {
        val abs = if (value < 0L) 0L else value
        return when {
            abs >= 1_000_000L -> String.format(Locale.US, "%.1fM", abs / 1_000_000.0)
            abs >= 10_000L -> String.format(Locale.US, "%.0fK", abs / 1_000.0)
            abs >= 1_000L -> String.format(Locale.US, "%.1fK", abs / 1_000.0)
            else -> abs.toString()
        }
    }

    /**
     * Draws a crisp anti-aliased emerald/amber split pill ratio bar onto a lightweight Bitmap for
     * RemoteViews ImageView rendering.
     */
    internal fun renderRatioBarBitmap(
        context: Context,
        forwards: Long,
        blocks: Long,
        widthDp: Int,
        heightDp: Int,
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val w = (widthDp * density).toInt().coerceAtLeast(40)
        val h = (heightDp * density).toInt().coerceAtLeast(8)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = h / 2f

        val safeFwd = forwards.coerceAtLeast(0L)
        val safeBlk = blocks.coerceAtLeast(0L)
        val total = safeFwd + safeBlk
        if (total <= 0L) {
            paint.color = AmoledWidgetPalette.TRACK_EMPTY
            canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)
            return bmp
        }

        val gapPx = if (safeFwd > 0L && safeBlk > 0L) (3f * density) else 0f
        val usable = (w - gapPx).coerceAtLeast(1f)
        val minSeg = (h * 1.15f).coerceAtMost(usable * 0.25f)

        if (safeBlk == 0L) {
            paint.color = AmoledWidgetPalette.EMERALD
            canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)
        } else if (safeFwd == 0L) {
            paint.color = AmoledWidgetPalette.AMBER
            canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)
        } else {
            val rawFwd = usable * (safeFwd.toFloat() / total.toFloat())
            val fwdW = rawFwd.coerceIn(minSeg, usable - minSeg)
            paint.color = AmoledWidgetPalette.EMERALD
            canvas.drawRoundRect(RectF(0f, 0f, fwdW, h.toFloat()), radius, radius, paint)
            paint.color = AmoledWidgetPalette.AMBER
            canvas.drawRoundRect(RectF(fwdW + gapPx, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)
        }
        return bmp
    }

    /**
     * Draws a crisp 7-day stacked rounded pill sparkline (emerald forwards bottom + amber blocks top)
     * with weekday initials underneath, highlighting the latest day in sky blue.
     */
    internal fun renderSparkline7dBitmap(
        context: Context,
        buckets: List<WidgetDailyBucket>,
        widthDp: Int,
        heightDp: Int,
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val w = (widthDp * density).toInt().coerceAtLeast(120)
        val h = (heightDp * density).toInt().coerceAtLeast(64)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val displayBuckets = if (buckets.size >= 7) {
            buckets.takeLast(7)
        } else {
            val padLabels = listOf("M", "T", "W", "T", "F", "S", "S")
            val missing = 7 - buckets.size
            val prefix = (0 until missing).map { idx -> WidgetDailyBucket(padLabels[idx], 0L, 0L) }
            prefix + buckets
        }

        val maxTotal = displayBuckets.maxOfOrNull { (it.forwards + it.blocks).coerceAtLeast(0L) }
            ?.coerceAtLeast(1L) ?: 1L

        val labelBand = 14f * density
        val topPad = 3f * density
        val barAreaBottom = h - labelBand
        val barAreaHeight = (barAreaBottom - topPad).coerceAtLeast(12f * density)

        val colW = w.toFloat() / 7f
        val pillW = (colW * 0.46f).coerceIn(5f * density, 10f * density)
        val pillRadius = pillW / 2f
        val stackGap = 2f * density

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 9.5f * density
            typeface = Typeface.MONOSPACE
        }

        displayBuckets.forEachIndexed { idx, bucket ->
            val cx = colW * idx + colW / 2f
            val left = cx - pillW / 2f
            val right = cx + pillW / 2f
            val fwd = bucket.forwards.coerceAtLeast(0L)
            val blk = bucket.blocks.coerceAtLeast(0L)
            val sum = fwd + blk

            if (sum <= 0L) {
                barPaint.color = AmoledWidgetPalette.TRACK_EMPTY
                val dotH = (4f * density).coerceAtMost(barAreaHeight)
                canvas.drawRoundRect(
                    RectF(left, barAreaBottom - dotH, right, barAreaBottom),
                    pillRadius,
                    pillRadius,
                    barPaint,
                )
            } else {
                val totalH = (barAreaHeight * (sum.toFloat() / maxTotal.toFloat()))
                    .coerceAtLeast(6f * density)
                val minPart = 3.5f * density
                if (fwd > 0L && blk > 0L) {
                    val avail = (totalH - stackGap).coerceAtLeast(minPart * 2f)
                    val fwdH = (avail * (fwd.toFloat() / sum.toFloat())).coerceIn(minPart, avail - minPart)
                    val blkH = (avail - fwdH).coerceAtLeast(minPart)

                    val fwdTop = barAreaBottom - fwdH
                    barPaint.color = AmoledWidgetPalette.EMERALD
                    canvas.drawRoundRect(RectF(left, fwdTop, right, barAreaBottom), pillRadius, pillRadius, barPaint)

                    val blkBottom = fwdTop - stackGap
                    val blkTop = (blkBottom - blkH).coerceAtLeast(topPad)
                    barPaint.color = AmoledWidgetPalette.AMBER
                    canvas.drawRoundRect(RectF(left, blkTop, right, blkBottom), pillRadius, pillRadius, barPaint)
                } else if (fwd > 0L) {
                    barPaint.color = AmoledWidgetPalette.EMERALD
                    canvas.drawRoundRect(
                        RectF(left, (barAreaBottom - totalH).coerceAtLeast(topPad), right, barAreaBottom),
                        pillRadius,
                        pillRadius,
                        barPaint,
                    )
                } else {
                    barPaint.color = AmoledWidgetPalette.AMBER
                    canvas.drawRoundRect(
                        RectF(left, (barAreaBottom - totalH).coerceAtLeast(topPad), right, barAreaBottom),
                        pillRadius,
                        pillRadius,
                        barPaint,
                    )
                }
            }

            val initial = bucket.dayLabel.trim().take(1).uppercase(Locale.US).ifBlank { "·" }
            val isToday = idx == displayBuckets.lastIndex
            textPaint.color = if (isToday) AmoledWidgetPalette.SKY else AmoledWidgetPalette.TEXT_SECONDARY
            textPaint.isFakeBoldText = isToday
            canvas.drawText(initial, cx, h - 2f * density, textPaint)
        }

        return bmp
    }

    @Suppress("DEPRECATION")
    fun notifyAllWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)

        fun broadcastUpdate(providerClass: Class<*>, notifyListView: Boolean = false) {
            val ids = manager.getAppWidgetIds(ComponentName(appContext, providerClass))
            if (ids.isEmpty()) return
            if (notifyListView && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_alias_list)
            }
            appContext.sendBroadcast(
                Intent(appContext, providerClass).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                },
            )
        }

        broadcastUpdate(QuickCreateWidgetProvider::class.java)
        broadcastUpdate(PinnedAliasesWidgetProvider::class.java, notifyListView = true)
        broadcastUpdate(ShieldPulseWidgetProvider::class.java)
        broadcastUpdate(SingleAliasWidgetProvider::class.java)
        broadcastUpdate(CommandStripWidgetProvider::class.java)
    }
}
