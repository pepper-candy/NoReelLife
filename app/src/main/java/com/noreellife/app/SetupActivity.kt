package com.noreellife.app

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Session setup: how long the session lasts, and what Instagram use is allowed.
 * Choices are saved as soon as they change.
 */
class SetupActivity : AppCompatActivity() {

    private lateinit var prefs: AppPrefs
    private lateinit var durationLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)

        prefs = AppPrefs(this)
        durationLabel = findViewById(R.id.textDuration)

        showDuration()

        findViewById<Button>(R.id.buttonMinus).setOnClickListener {
            prefs.durationMinutes = prefs.durationMinutes - 1
            showDuration()
        }
        findViewById<Button>(R.id.buttonPlus).setOnClickListener {
            prefs.durationMinutes = prefs.durationMinutes + 1
            showDuration()
        }

        bindCheck(R.id.checkStories, prefs.allowStories) { prefs.allowStories = it }
        bindCheck(R.id.checkPostingStories, prefs.allowPostingStories) { prefs.allowPostingStories = it }
        bindCheck(R.id.checkDms, prefs.allowDms) { prefs.allowDms = it }
        bindCheck(R.id.checkOpeningReels, prefs.allowOpeningReels) { prefs.allowOpeningReels = it }

        findViewById<Button>(R.id.buttonSave).setOnClickListener {
            // Values are already saved on each change. This just goes back.
            finish()
        }
        findViewById<Button>(R.id.buttonStartFromSetup).setOnClickListener {
            val session = SessionController(this)
            if (!PermissionHelper.hasRequiredControls(this)) {
                Toast.makeText(this, R.string.need_permissions_first, Toast.LENGTH_LONG).show()
                startActivity(Intent(this, PermissionsActivity::class.java))
                return@setOnClickListener
            }
            session.startSession()
            Toast.makeText(this, R.string.session_started, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun showDuration() {
        durationLabel.text = getString(R.string.duration_minutes, prefs.durationMinutes)
    }

    private fun bindCheck(id: Int, current: Boolean, onChange: (Boolean) -> Unit) {
        val box = findViewById<CheckBox>(id)
        box.isChecked = current
        box.setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
    }
}
