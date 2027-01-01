package com.noreellife.app

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Start screen. Shows the app name and the saved defaults.
 */
class StartActivity : AppCompatActivity() {

    private lateinit var prefs: AppPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_start)

        prefs = AppPrefs(this)
        // Make sure a first launch already has the defaults stored on the phone.
        prefs.saveDefaultsIfNeeded()

        findViewById<Button>(R.id.buttonSetup).setOnClickListener {
            startActivity(Intent(this, SetupActivity::class.java))
        }
        findViewById<Button>(R.id.buttonSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh the summary every time we come back from setup or settings.
        findViewById<TextView>(R.id.textSummary).text = prefs.summaryText()
    }
}
