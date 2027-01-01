package com.noreellife.app

import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial

/** Session length and what this session allows. Saved as you change it. */
class SetupActivity : AppCompatActivity() {

    private lateinit var prefs: AppPrefs
    private lateinit var durationLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)

        prefs = AppPrefs(this)
        durationLabel = findViewById(R.id.textDuration)

        showDuration()

        findViewById<MaterialButton>(R.id.buttonMinus).setOnClickListener {
            prefs.durationMinutes = prefs.durationMinutes - 1
            showDuration()
        }
        findViewById<MaterialButton>(R.id.buttonPlus).setOnClickListener {
            prefs.durationMinutes = prefs.durationMinutes + 1
            showDuration()
        }

        bindSwitch(R.id.checkStories, prefs.allowStories) { prefs.allowStories = it }
        bindSwitch(R.id.checkPostingStories, prefs.allowPostingStories) { prefs.allowPostingStories = it }
        bindSwitch(R.id.checkDms, prefs.allowDms) { prefs.allowDms = it }
        bindSwitch(R.id.checkOpeningReels, prefs.allowOpeningReels) { prefs.allowOpeningReels = it }

        findViewById<MaterialButton>(R.id.buttonSave).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.buttonStartFromSetup).setOnClickListener {
            SessionController(this).startSession()
            Toast.makeText(this, R.string.session_started, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun showDuration() {
        durationLabel.text = getString(R.string.duration_minutes, prefs.durationMinutes)
    }

    private fun bindSwitch(id: Int, current: Boolean, onChange: (Boolean) -> Unit) {
        val box = findViewById<SwitchMaterial>(id)
        box.isChecked = current
        box.setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
    }
}
