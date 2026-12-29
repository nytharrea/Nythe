package dev.nythe.app.os

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import dev.nythe.app.MainActivity

/**
 * Lightweight Android `ACTION_PROCESS_TEXT` router so users can highlight any email address
 * or Mailx `trackers-report#` link inside any app (browser, mail client, notes) and tap
 * "Nythe" from the system text-selection floating toolbar.
 */
class ProcessTextActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val raw = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim().orEmpty()
        when {
            raw.contains("trackers-report#", ignoreCase = true) -> {
                val forward = Intent(this, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_OPEN_TRACKERS_REPORT
                    putExtra(MainActivity.EXTRA_TRACKERS_PAYLOAD, raw)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(forward)
            }
            else -> {
                val email = EMAIL_REGEX.find(raw)?.value?.trim().orEmpty()
                if (email.isNotEmpty()) {
                    val forward = Intent(this, MainActivity::class.java).apply {
                        action = MainActivity.ACTION_SEND_TO_EMAIL
                        putExtra(MainActivity.EXTRA_TARGET_EMAIL, email)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    startActivity(forward)
                } else {
                    Toast.makeText(
                        this,
                        "Select an email address or Mailx trackers-report link for Nythe",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
        finish()
    }

    private companion object {
        val EMAIL_REGEX = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
    }
}
