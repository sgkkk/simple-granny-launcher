package ua.kandove.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast

class PinShortcutActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val launcherApps = getSystemService(LauncherApps::class.java)
        val request = launcherApps?.getPinItemRequest(intent)
        if (request == null || request.requestType != LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) {
            finish()
            return
        }

        val info = request.shortcutInfo
        if (info == null) {
            finish()
            return
        }

        val label = (info.shortLabel ?: info.longLabel ?: info.id).toString().trim()

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.pin_dialog_title))
            .setMessage(getString(R.string.pin_dialog_message, label))
            .setPositiveButton(getString(R.string.btn_add)) { _, _ ->
                if (request.accept()) {
                    HomeStore.addOrUpdateShortcut(
                        context = this,
                        label = label,
                        packageName = info.`package`,
                        shortcutId = info.id
                    )
                    Toast.makeText(
                        this,
                        getString(R.string.toast_shortcut_added, label),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                finish()
            }
            .setNegativeButton(getString(R.string.btn_cancel)) { _, _ ->
                finish()
            }
            .setOnCancelListener { finish() }
            .show()
    }
}
