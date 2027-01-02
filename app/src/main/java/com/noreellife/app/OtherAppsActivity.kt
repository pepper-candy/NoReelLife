package com.noreellife.app

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

/** Lets the user pick a launchable installed app for a timer-only session. */
class OtherAppsActivity : AppCompatActivity() {

    private val allApps = ArrayList<InstalledApps.AppEntry>()
    private val shownApps = ArrayList<InstalledApps.AppEntry>()
    private lateinit var adapter: AppAdapter
    private lateinit var empty: TextView
    private var loaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_other_apps)

        empty = findViewById(R.id.textOtherAppsEmpty)
        adapter = AppAdapter()
        findViewById<ListView>(R.id.listOtherApps).adapter = adapter

        findViewById<MaterialButton>(R.id.buttonOtherAppsBack).setOnClickListener {
            finish()
        }

        findViewById<EditText>(R.id.inputOtherAppsSearch).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                filter(s?.toString().orEmpty())
            }
        })

        empty.setText(R.string.other_apps_loading)
        empty.visibility = View.VISIBLE
        Thread {
            val apps = InstalledApps.listLaunchable(this)
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                loaded = true
                allApps.clear()
                allApps.addAll(apps)
                filter(findViewById<EditText>(R.id.inputOtherAppsSearch).text.toString())
            }
        }.start()
    }

    private fun choose(app: InstalledApps.AppEntry) {
        val prefs = AppPrefs(this)
        prefs.otherAppPackage = app.packageName
        prefs.otherAppLabel = app.label
        finish()
    }

    private fun filter(query: String) {
        val needle = query.trim().lowercase()
        shownApps.clear()
        if (needle.isEmpty()) {
            shownApps.addAll(allApps)
        } else {
            for (app in allApps) {
                if (app.label.lowercase().contains(needle) ||
                    app.packageName.lowercase().contains(needle)
                ) {
                    shownApps.add(app)
                }
            }
        }
        adapter.notifyDataSetChanged()
        empty.visibility = if (shownApps.isEmpty()) View.VISIBLE else View.GONE
        empty.setText(
            if (!loaded) R.string.other_apps_loading else R.string.other_apps_empty
        )
    }

    private inner class AppAdapter : BaseAdapter() {
        override fun getCount(): Int = shownApps.size
        override fun getItem(position: Int): InstalledApps.AppEntry = shownApps[position]
        override fun getItemId(position: Int): Long = shownApps[position].packageName.hashCode().toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(parent.context)
                .inflate(R.layout.item_other_app, parent, false)
            val app = shownApps[position]
            view.findViewById<ImageView>(R.id.imageOtherAppIcon).setImageDrawable(app.icon)
            view.findViewById<TextView>(R.id.textOtherAppName).text = app.label
            view.setOnClickListener { choose(app) }
            return view
        }
    }
}
