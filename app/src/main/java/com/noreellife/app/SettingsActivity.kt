package com.noreellife.app

import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.switchmaterial.SwitchMaterial

/**
 * Settings the user can change. Defaults match the requested taste.
 *
 * A session that is already running will use these values on the next screen read.
 * There is no switch that blocks the home feed.
 *
 * If a toggle needs a permission that is off, the setting is still saved,
 * and the user is sent to the permissions page. Other features keep running.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: AppPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        prefs = AppPrefs(this)

        bindSwitch(R.id.switchNoReelClickable, prefs.noReelClickable) {
            prefs.noReelClickable = it
            if (it && !PermissionHelper.isAccessibilityOn(this)) {
                PermissionHelper.openGuide(this, PermissionHelper.FOCUS_ACCESSIBILITY)
            }
        }
        bindSwitch(R.id.switchDmLinkIsNormal, prefs.dmLinkIsNormalMessage) {
            prefs.dmLinkIsNormalMessage = it
        }
        bindSwitch(R.id.switchSharedReelIsSpam, prefs.sharedReelInDmIsSpam) {
            prefs.sharedReelInDmIsSpam = it
            if (it && !PermissionHelper.isAccessibilityOn(this)) {
                PermissionHelper.openGuide(this, PermissionHelper.FOCUS_ACCESSIBILITY)
            }
        }
        bindSwitch(R.id.switchOverlaySoft, prefs.overlayTimerIsSoftReminder) {
            prefs.overlayTimerIsSoftReminder = it
            if (prefs.sessionIsActive()) {
                OverlayTimerService.start(this)
            }
            if (it && !PermissionHelper.canDrawOverlay(this)) {
                PermissionHelper.openGuide(this, PermissionHelper.FOCUS_OVERLAY)
            }
        }
        bindSwitch(R.id.switchGuideSoft, prefs.guideBackToDmsIsSoftReminder) {
            prefs.guideBackToDmsIsSoftReminder = it
            if (!it) SessionUiState.guideMessage = null
            if (it) {
                when {
                    !PermissionHelper.isAccessibilityOn(this) ->
                        PermissionHelper.openGuide(this, PermissionHelper.FOCUS_ACCESSIBILITY)
                    !PermissionHelper.canDrawOverlay(this) ->
                        PermissionHelper.openGuide(this, PermissionHelper.FOCUS_OVERLAY)
                }
            }
        }
        bindSwitch(R.id.switchHideBait, prefs.hideBaitNotifications) {
            prefs.hideBaitNotifications = it
            if (it && !PermissionHelper.isNotificationListenerOn(this)) {
                PermissionHelper.openGuide(this, PermissionHelper.FOCUS_NOTIFICATION)
            }
        }
        bindSwitch(R.id.switchKeepUseful, prefs.keepUsefulNotifications) {
            prefs.keepUsefulNotifications = it
            if (!it && !PermissionHelper.isNotificationListenerOn(this)) {
                PermissionHelper.openGuide(this, PermissionHelper.FOCUS_NOTIFICATION)
            }
        }

        findViewById<Button>(R.id.buttonBack).setOnClickListener {
            finish()
        }
    }

    private fun bindSwitch(id: Int, current: Boolean, onChange: (Boolean) -> Unit) {
        val sw = findViewById<SwitchMaterial>(id)
        sw.isChecked = current
        sw.setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
    }
}
