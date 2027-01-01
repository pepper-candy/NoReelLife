package com.noreellife.app

import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.switchmaterial.SwitchMaterial

/**
 * Settings the user can change. Defaults match the requested taste.
 *
 * Nothing here hides notifications or draws an overlay yet.
 * The switches are stored so a later version can use them.
 *
 * There is no switch that blocks the home feed. The home feed stays allowed
 * because that is how DMs are reached.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: AppPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        prefs = AppPrefs(this)

        bindSwitch(R.id.switchNoReelClickable, prefs.noReelClickable) {
            prefs.noReelClickable = it
        }
        bindSwitch(R.id.switchDmLinkIsNormal, prefs.dmLinkIsNormalMessage) {
            prefs.dmLinkIsNormalMessage = it
        }
        bindSwitch(R.id.switchSharedReelIsSpam, prefs.sharedReelInDmIsSpam) {
            prefs.sharedReelInDmIsSpam = it
        }
        bindSwitch(R.id.switchOverlaySoft, prefs.overlayTimerIsSoftReminder) {
            prefs.overlayTimerIsSoftReminder = it
        }
        bindSwitch(R.id.switchGuideSoft, prefs.guideBackToDmsIsSoftReminder) {
            prefs.guideBackToDmsIsSoftReminder = it
        }
        bindSwitch(R.id.switchHideBait, prefs.hideBaitNotifications) {
            prefs.hideBaitNotifications = it
        }
        bindSwitch(R.id.switchKeepUseful, prefs.keepUsefulNotifications) {
            prefs.keepUsefulNotifications = it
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
