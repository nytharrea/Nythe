package dev.nythe.app.os

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PersistableBundle
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.nythe.app.MainActivity
import dev.nythe.app.R
import dev.nythe.ffi.FfiActivityPollOutcome
import dev.nythe.ffi.FfiAliasActivityEvent
import dev.nythe.ffi.FfiAlertPrefs
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiSessionKind

/**
 * Thin Android OS adapter for opt-in periodic alias activity alerts, local subscription expiry
 * reminders (`14d & 3d` on-device), bounce alerts, and Mailx service notice alerts.
 * Uses Android's built-in JobScheduler (zero extra dependencies, zero hidden WorkManager permissions).
 */
object AliasActivityScheduler {
    private const val JOB_ID = 741901
    private const val EXTRA_INTERVAL_MINUTES = "interval_minutes"
    private const val CHANNEL_ID = "nythe_alias_activity"
    private const val CHANNEL_PLAN_ID = "nythe_plan_and_service"
    private const val GROUP_KEY = "dev.nythe.app.ALIAS_ACTIVITY"
    private const val NOTIFICATION_ID_MASKED = 741900
    private const val NOTIFICATION_ID_SUMMARY = 741901
    private const val NOTIFICATION_ID_EXPIRY = 741902
    private const val NOTIFICATION_ID_BOUNCE = 741903
    private const val NOTIFICATION_ID_NOTICE = 741904
    private const val NOTIFICATION_ID_BASE = 741910
    private const val MAX_INDIVIDUAL_NOTIFICATIONS = 4
    private const val SPAM_BURST_MIN_BLOCKS = 5L
    private const val PREFS_NAME = "nythe_alert_dedupe"
    private const val KEY_LAST_EXPIRY_TOKEN = "last_expiry_token"
    private const val KEY_LAST_BOUNCE_ID = "last_bounce_id"
    private const val KEY_LAST_NOTICE_ID = "last_notice_id"

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Alias Activity",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Notifications when Mailx aliases forward or block new emails"
            }
            manager.createNotificationChannel(channel)
        }
        if (manager.getNotificationChannel(CHANNEL_PLAN_ID) == null) {
            val planChannel = NotificationChannel(
                CHANNEL_PLAN_ID,
                "Plan & Service Notices",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Local subscription expiry reminders, delivery bounces, and Mailx service notices"
            }
            manager.createNotificationChannel(planChannel)
        }
    }

    fun syncFromSnapshot(context: Context, snapshot: FfiAppSnapshot) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val signedIn = snapshot.sessionKind != FfiSessionKind.SIGNED_OUT
        val prefs = snapshot.alertPrefs

        // 100% on-device Local Subscription Expiry Reminder (`14d & 3d` before active_until, zero telemetry)
        if (signedIn && prefs.subscriptionExpiryReminder) {
            checkAndPostSubscriptionExpiryReminder(appContext, snapshot)
        }

        if (!signedIn || !prefs.enabled) {
            scheduler.cancel(JOB_ID)
            return
        }

        val intervalMinutes = prefs.intervalMinutes.toInt().coerceAtLeast(15)
        val existing = scheduler.getPendingJob(JOB_ID)
        val existingMinutes = existing?.extras?.getInt(EXTRA_INTERVAL_MINUTES, -1) ?: -1
        if (existing != null && existingMinutes == intervalMinutes) {
            return
        }

        ensureChannel(appContext)
        val intervalMs = intervalMinutes * 60_000L
        val extras = PersistableBundle().apply {
            putInt(EXTRA_INTERVAL_MINUTES, intervalMinutes)
        }
        val job = JobInfo.Builder(
            JOB_ID,
            ComponentName(appContext, AliasActivityJobService::class.java),
        )
            .setPeriodic(intervalMs)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setExtras(extras)
            .build()

        scheduler.schedule(job)
    }

    private fun checkAndPostSubscriptionExpiryReminder(
        appContext: Context,
        snapshot: FfiAppSnapshot,
    ) {
        if (!hasNotificationPermission(appContext)) return
        val sub = snapshot.subscription ?: return
        val threshold = when {
            sub.shouldWarn3d -> "3d"
            sub.shouldWarn14d -> "14d"
            else -> return
        }
        val token = "${sub.accountId}|${sub.activeUntilIso}|$threshold"
        val sp = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (sp.getString(KEY_LAST_EXPIRY_TOKEN, null) == token) return

        ensureChannel(appContext)
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID_EXPIRY,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val days = sub.daysRemaining.coerceAtLeast(0L)
        val title = if (days <= 3L) {
            "Mailx plan expires in $days ${if (days == 1L) "day" else "days"}"
        } else {
            "Mailx plan renews soon ($days days left)"
        }
        val body = buildString {
            append(sub.planLabel.ifBlank { "Mailx Plan" })
            if (sub.formattedExpiry.isNotBlank()) {
                append(" · Active until ${sub.formattedExpiry}")
            }
        }
        val notification = NotificationCompat.Builder(appContext, CHANNEL_PLAN_ID)
            .setSmallIcon(R.drawable.ic_qs_new_alias)
            .setContentTitle(title)
            .setContentText(body)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        manager.notify(NOTIFICATION_ID_EXPIRY, notification)
        sp.edit().putString(KEY_LAST_EXPIRY_TOKEN, token).apply()
    }

    fun checkAndPostSecondaryAlerts(
        context: Context,
        snapshot: FfiAppSnapshot,
    ) {
        val appContext = context.applicationContext
        if (!hasNotificationPermission(appContext)) return
        val prefs = snapshot.alertPrefs
        val hideDetails = prefs.hideAliasInNotification || snapshot.uiPrefs.appLockEnabled
        val sp = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ensureChannel(appContext)
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (prefs.notifyBounces) {
            val newestBounce = snapshot.deliveryLogs.firstOrNull { log ->
                log.logType == "bounce" || log.logType == "failed_delivery" || log.logType == "deferred_delivery"
            }
            if (newestBounce != null) {
                val lastBounce = sp.getString(KEY_LAST_BOUNCE_ID, null)
                if (lastBounce != null && lastBounce != newestBounce.id) {
                    val openIntent = Intent(appContext, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    val pending = PendingIntent.getActivity(
                        appContext,
                        NOTIFICATION_ID_BOUNCE,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    val title = if (hideDetails) {
                        "Mailx delivery bounce detected"
                    } else {
                        newestBounce.diagnosisTitle.ifBlank { "Mailx delivery bounce" }
                    }
                    val body = if (hideDetails) {
                        "Open Nythe Delivery Logs to inspect details"
                    } else {
                        newestBounce.diagnosisSummary.ifBlank { newestBounce.destination }
                    }
                    val notification = NotificationCompat.Builder(appContext, CHANNEL_PLAN_ID)
                        .setSmallIcon(R.drawable.ic_qs_new_alias)
                        .setContentTitle(title)
                        .setContentText(body)
                        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .setAutoCancel(true)
                        .setContentIntent(pending)
                        .build()
                    manager.notify(NOTIFICATION_ID_BOUNCE, notification)
                }
                sp.edit().putString(KEY_LAST_BOUNCE_ID, newestBounce.id).apply()
            }
        }

        if (prefs.notifyServiceNotices) {
            val newestUnread = snapshot.announcements.firstOrNull { !it.isRead }
            if (newestUnread != null) {
                val lastNotice = sp.getString(KEY_LAST_NOTICE_ID, null)
                if (lastNotice != null && lastNotice != newestUnread.id) {
                    val openIntent = Intent(appContext, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    val pending = PendingIntent.getActivity(
                        appContext,
                        NOTIFICATION_ID_NOTICE,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    val notification = NotificationCompat.Builder(appContext, CHANNEL_PLAN_ID)
                        .setSmallIcon(R.drawable.ic_qs_new_alias)
                        .setContentTitle("Mailx Service Notice")
                        .setContentText(newestUnread.title.ifBlank { newestUnread.excerpt })
                        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .setAutoCancel(true)
                        .setContentIntent(pending)
                        .build()
                    manager.notify(NOTIFICATION_ID_NOTICE, notification)
                }
                sp.edit().putString(KEY_LAST_NOTICE_ID, newestUnread.id).apply()
            }
        }
    }

    fun postActivityNotifications(
        context: Context,
        outcome: FfiActivityPollOutcome,
        prefs: FfiAlertPrefs? = null,
    ): Int {
        val appContext = context.applicationContext
        val filteredEvents = if (prefs?.spamBurstOnly == true) {
            outcome.events.filter { ev ->
                val allowForward = prefs.notifyForwards && ev.newForwards > 0L
                val burstBlocks = prefs.notifyBlocks && ev.newBlocks >= SPAM_BURST_MIN_BLOCKS
                allowForward || burstBlocks
            }
        } else {
            outcome.events
        }
        if (filteredEvents.isEmpty()) return 0
        if (!hasNotificationPermission(appContext)) return 0

        ensureChannel(appContext)
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return 0

        if (outcome.hideDetails) {
            val totalForwards = filteredEvents.sumOf { it.newForwards }
            val totalBlocks = filteredEvents.sumOf { it.newBlocks }
            val aliasCount = filteredEvents.size
            val summary = buildDeltaSummary(totalForwards, totalBlocks) +
                " across $aliasCount ${if (aliasCount == 1) "alias" else "aliases"}"

            val openIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pending = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_ID_MASKED,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_qs_new_alias)
                .setContentTitle("New Mailx alias activity")
                .setContentText(summary)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()

            manager.notify(NOTIFICATION_ID_MASKED, notification)
            return filteredEvents.size
        }

        val displayed = filteredEvents.take(MAX_INDIVIDUAL_NOTIFICATIONS)
        displayed.forEachIndexed { index, event ->
            val detailIntent = Intent(appContext, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_ALIAS_DETAIL
                putExtra(MainActivity.EXTRA_ALIAS_ID, event.aliasId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pending = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_ID_BASE + index,
                detailIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val pauseIntent = Intent(appContext, QuickAliasActionActivity::class.java).apply {
                action = QuickAliasActionActivity.ACTION_TOGGLE_PAUSE_ALIAS
                putExtra(QuickAliasActionActivity.EXTRA_ALIAS_ID, event.aliasId)
                putExtra(QuickAliasActionActivity.EXTRA_ALIAS_EMAIL, event.aliasEmail)
                putExtra(QuickAliasActionActivity.EXTRA_ALIAS_MASKED, event.aliasEmail)
                putExtra(QuickAliasActionActivity.EXTRA_CURRENTLY_PAUSED, false)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pausePending = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_ID_BASE + 100 + index,
                pauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val bodyText = buildEventBody(event)
            val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_qs_new_alias)
                .setContentTitle(event.aliasEmail)
                .setContentText(bodyText)
                .setGroup(GROUP_KEY)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .addAction(0, "Pause Alias", pausePending)
                .build()

            manager.notify(NOTIFICATION_ID_BASE + index, notification)
        }

        if (filteredEvents.size > 1) {
            val totalForwards = filteredEvents.sumOf { it.newForwards }
            val totalBlocks = filteredEvents.sumOf { it.newBlocks }
            val openIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pending = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_ID_SUMMARY,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val inboxStyle = NotificationCompat.InboxStyle()
            filteredEvents.take(5).forEach { ev ->
                inboxStyle.addLine("${ev.aliasEmail} · ${buildDeltaSummary(ev.newForwards, ev.newBlocks)}")
            }
            val summaryNotification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_qs_new_alias)
                .setContentTitle("Mailx alias activity (${filteredEvents.size})")
                .setContentText(buildDeltaSummary(totalForwards, totalBlocks))
                .setStyle(inboxStyle)
                .setGroup(GROUP_KEY)
                .setGroupSummary(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()

            manager.notify(NOTIFICATION_ID_SUMMARY, summaryNotification)
        }

        return filteredEvents.size
    }

    private fun buildEventBody(event: FfiAliasActivityEvent): String {
        val summary = buildDeltaSummary(event.newForwards, event.newBlocks)
        val note = event.aliasNote.trim()
        return if (note.isNotEmpty()) "$summary · $note" else summary
    }

    fun buildDeltaSummary(forwards: Long, blocks: Long): String {
        val parts = buildList {
            if (forwards > 0L) {
                add("$forwards new forwarded ${if (forwards == 1L) "email" else "emails"}")
            }
            if (blocks > 0L) {
                add("$blocks blocked ${if (blocks == 1L) "email" else "emails"}")
            }
        }
        return parts.joinToString(" · ").ifEmpty { "New alias activity" }
    }
}
