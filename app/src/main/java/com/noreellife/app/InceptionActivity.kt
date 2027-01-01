package com.noreellife.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import java.text.DateFormat
import java.util.Date

/** Saved bait notifications hidden during a session. */
class InceptionActivity : AppCompatActivity() {

    private val timeFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_inception)

        findViewById<MaterialButton>(R.id.buttonInceptionBack).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.buttonInceptionClear).setOnClickListener {
            InceptionLog.clear(this)
            showLog()
        }
    }

    override fun onResume() {
        super.onResume()
        showLog()
    }

    private fun showLog() {
        val list = findViewById<LinearLayout>(R.id.listInception)
        val empty = findViewById<TextView>(R.id.textInceptionEmpty)
        list.removeAllViews()
        val items = InceptionLog.load(this)
        empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        for (item in items) {
            list.addView(bindItem(inflater, list, item))
        }
    }

    private fun bindItem(
        inflater: LayoutInflater,
        parent: LinearLayout,
        item: InceptionLog.Entry
    ): View {
        val view = inflater.inflate(R.layout.item_inception, parent, false)
        view.findViewById<TextView>(R.id.textInceptionTitle).text =
            item.title.ifBlank { getString(R.string.inception_no_title) }
        view.findViewById<TextView>(R.id.textInceptionBody).text =
            item.text.ifBlank { getString(R.string.inception_no_text) }
        view.findViewById<TextView>(R.id.textInceptionMeta).text =
            getString(
                R.string.inception_meta,
                timeFormat.format(Date(item.timeMs)),
                item.packageName
            )
        val dead = view.findViewById<TextView>(R.id.textInceptionDead)
        val openable = item.canOpen && InceptionLog.hasIntent(item.contentKey)
        dead.visibility = if (openable) View.GONE else View.VISIBLE
        view.setOnClickListener { open(item, item.contentKey) }

        val row = view.findViewById<LinearLayout>(R.id.rowInceptionActions)
        row.removeAllViews()
        for (action in item.actions) {
            val button = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
            button.text = action.title
            button.minWidth = 0
            button.setOnClickListener { open(item, action.key) }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.marginEnd = (8 * resources.displayMetrics.density).toInt()
            row.addView(button, params)
        }
        return view
    }

    private fun open(item: InceptionLog.Entry, key: String) {
        if (!InceptionLog.hasIntent(key) || !item.canOpen) {
            InceptionLog.markUnopenable(this, item.id)
            Toast.makeText(this, R.string.inception_cant_open, Toast.LENGTH_SHORT).show()
            showLog()
            return
        }
        if (InceptionLog.send(key)) return
        InceptionLog.markUnopenable(this, item.id)
        Toast.makeText(this, R.string.inception_cant_open, Toast.LENGTH_SHORT).show()
        showLog()
    }
}
