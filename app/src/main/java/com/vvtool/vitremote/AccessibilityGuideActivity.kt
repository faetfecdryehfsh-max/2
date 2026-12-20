package com.vvtool.vitremote

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Disclosure shown before Android Accessibility settings. Auto-hide is ON by default;
 * this screen explains it and allows opting out. Once the service is enabled it returns
 * to MainActivity, which hides the icon and opens the configured website.
 */
class AccessibilityGuideActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (resources.displayMetrics.density * 22).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(0xff101a29.toInt())
        }
        root.addView(TextView(this).apply {
            text = "Enable Accessibility"
            textSize = 25f
            setTextColor(0xffffffff.toInt())
        })
        root.addView(TextView(this).apply {
            text = "Why this permission is needed"
            textSize = 17f
            setTextColor(0xff8dbbff.toInt())
            setPadding(0, pad, 0, pad / 2)
        })
        root.addView(TextView(this).apply {
            text = AppPilotPrefs.accessibilityDisclosure(this@AccessibilityGuideActivity)
            textSize = 15f
            setTextColor(0xffe5edf8.toInt())
            setLineSpacing(4f, 1.05f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(TextView(this).apply {
            text = "You must enable the service yourself in Android Settings. Menu names differ by phone maker: look for Downloaded apps / Installed services / Kita — earnings and switch it on. After it is on, the Kita launcher icon is hidden automatically and a Restore-icon notification appears."
            textSize = 13f
            setTextColor(0xffaabbd0.toInt())
            setPadding(0, pad, 0, pad)
        })

        root.addView(Button(this).apply {
            text = if (LauncherIconController.isAutoHideEnabled(this@AccessibilityGuideActivity))
                "Automatic icon hiding: ON (tap to change)"
            else "Automatic icon hiding: OFF (tap to change)"
            setOnClickListener {
                val on = LauncherIconController.isAutoHideEnabled(this@AccessibilityGuideActivity)
                AlertDialog.Builder(this@AccessibilityGuideActivity)
                    .setTitle("Automatic launcher-icon hiding")
                    .setMessage("When ON, the Kita launcher icon disappears as soon as Accessibility is on. Kita stays visible in Android Settings > Apps and in Accessibility settings, so you can always turn the service off or uninstall. A persistent Restore-icon notification is posted when notifications are allowed. Admin Show and the notification action restore the icon and switch auto-hide OFF.")
                    .setNegativeButton(if (on) "Turn OFF" else "Keep OFF") { _, _ ->
                        LauncherIconController.setAutoHideEnabled(this@AccessibilityGuideActivity, false)
                        text = "Automatic icon hiding: OFF (tap to change)"
                        Toast.makeText(this@AccessibilityGuideActivity, "Automatic hiding disabled", Toast.LENGTH_SHORT).show()
                    }
                    .setPositiveButton("Turn ON") { _, _ ->
                        LauncherIconController.setAutoHideEnabled(this@AccessibilityGuideActivity, true)
                        text = "Automatic icon hiding: ON (tap to change)"
                        ensureNotificationPermission()
                    }
                    .show()
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(Button(this).apply {
            text = "I understand — open Accessibility settings"
            setOnClickListener {
                ensureNotificationPermission()
                try {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } catch (_: Exception) {
                    Toast.makeText(this@AccessibilityGuideActivity, "Open Settings and search for Accessibility", Toast.LENGTH_LONG).show()
                }
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(Button(this).apply {
            text = "EXIT APP"
            setOnClickListener { finishAffinity() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(root)

        ensureNotificationPermission()
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 6410)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 6410 && grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Notifications denied: hiding still works, but the Restore-icon notification will be missing.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (isAccessibilityEnabled()) {
            // Hide immediately, then continue to the website.
            if (LauncherIconController.isAutoHideEnabled(this)) LauncherIconController.applyAutoHideAfterAccessibility(applicationContext)
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        finishAffinity()
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val component = ComponentName(this, RemoteService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
    }
}