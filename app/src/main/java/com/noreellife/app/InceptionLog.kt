package com.noreellife.app

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.os.Parcel
import android.service.notification.StatusBarNotification
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Saved bait notifications that were hidden during a session.
 * Cleared only when the user taps Clear. Not cleared when a session ends.
 */
object InceptionLog {

    private const val FILE_NAME = "inception_log.json"
    private val liveIntents = HashMap<String, PendingIntent>()

    data class Action(
        val title: String,
        val key: String
    )

    data class Entry(
        val id: String,
        val timeMs: Long,
        val packageName: String,
        val title: String,
        val text: String,
        val contentKey: String,
        val actions: List<Action>,
        val canOpen: Boolean
    )

    fun saveHiddenBait(context: Context, sbn: StatusBarNotification) {
        val n = sbn.notification
        val id = UUID.randomUUID().toString()
        val contentKey = "$id-content"
        remember(contentKey, n.contentIntent)
        val actions = ArrayList<Action>()
        n.actions?.forEachIndexed { index, action ->
            val title = action.title?.toString().orEmpty().ifBlank { "Action ${index + 1}" }
            val key = "$id-action-$index"
            remember(key, action.actionIntent)
            actions.add(Action(title, key))
        }
        val entry = Entry(
            id = id,
            timeMs = sbn.postTime,
            packageName = sbn.packageName.orEmpty(),
            title = extra(n, Notification.EXTRA_TITLE),
            text = listOf(
                extra(n, Notification.EXTRA_TEXT),
                extra(n, Notification.EXTRA_BIG_TEXT)
            ).firstOrNull { it.isNotBlank() }.orEmpty(),
            contentKey = contentKey,
            actions = actions,
            canOpen = n.contentIntent != null || actions.any { liveIntents.containsKey(it.key) }
        )
        val items = load(context).toMutableList()
        items.add(0, entry)
        write(context, items)
    }

    fun load(context: Context): List<Entry> {
        val file = file(context)
        if (!file.exists()) return emptyList()
        return try {
            val raw = file.readText()
            if (raw.isBlank()) emptyList() else parse(JSONArray(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clear(context: Context) {
        liveIntents.clear()
        storedBytes.clear()
        write(context, emptyList())
    }

    fun markUnopenable(context: Context, id: String) {
        val items = load(context).map {
            if (it.id == id) it.copy(canOpen = false) else it
        }
        write(context, items)
    }

    fun send(key: String): Boolean {
        val intent = liveIntents[key] ?: pendingFromStore(key) ?: return false
        return try {
            intent.send()
            true
        } catch (_: PendingIntent.CanceledException) {
            liveIntents.remove(key)
            false
        } catch (_: Exception) {
            false
        }
    }

    fun hasIntent(key: String): Boolean {
        return liveIntents.containsKey(key) || pendingFromStore(key) != null
    }

    private fun remember(key: String, intent: PendingIntent?) {
        if (intent == null) return
        liveIntents[key] = intent
        storedBytes[key] = parcel(intent)
    }

    private fun extra(n: Notification, key: String): String {
        return n.extras.getCharSequence(key)?.toString().orEmpty()
    }

    private fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    private fun write(context: Context, items: List<Entry>) {
        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("timeMs", item.timeMs)
            obj.put("packageName", item.packageName)
            obj.put("title", item.title)
            obj.put("text", item.text)
            obj.put("contentKey", item.contentKey)
            obj.put("canOpen", item.canOpen)
            obj.put("contentBytes", storedBytes[item.contentKey].orEmpty())
            val acts = JSONArray()
            for (action in item.actions) {
                val a = JSONObject()
                a.put("title", action.title)
                a.put("key", action.key)
                a.put("bytes", storedBytes[action.key].orEmpty())
                acts.put(a)
            }
            obj.put("actions", acts)
            array.put(obj)
        }
        file(context).writeText(array.toString())
    }

    private fun parse(array: JSONArray): List<Entry> {
        val out = ArrayList<Entry>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val actions = ArrayList<Action>()
            val acts = obj.optJSONArray("actions")
            if (acts != null) {
                for (j in 0 until acts.length()) {
                    val a = acts.getJSONObject(j)
                    val key = a.optString("key")
                    val bytes = a.optString("bytes")
                    if (bytes.isNotBlank()) storedBytes[key] = bytes
                    actions.add(Action(a.optString("title"), key))
                }
            }
            val contentKey = obj.optString("contentKey")
            val contentBytes = obj.optString("contentBytes")
            if (contentBytes.isNotBlank()) storedBytes[contentKey] = contentBytes
            out.add(
                Entry(
                    id = obj.optString("id"),
                    timeMs = obj.optLong("timeMs"),
                    packageName = obj.optString("packageName"),
                    title = obj.optString("title"),
                    text = obj.optString("text"),
                    contentKey = contentKey,
                    actions = actions,
                    canOpen = obj.optBoolean("canOpen", true)
                )
            )
        }
        return out
    }

    private fun parcel(intent: PendingIntent): String {
        val parcel = Parcel.obtain()
        return try {
            intent.writeToParcel(parcel, 0)
            Base64.encodeToString(parcel.marshall(), Base64.NO_WRAP)
        } catch (_: Exception) {
            ""
        } finally {
            parcel.recycle()
        }
    }

    private fun pendingFromStore(key: String): PendingIntent? {
        val raw = storedBytes[key] ?: return null
        if (raw.isBlank()) return null
        val parcel = Parcel.obtain()
        return try {
            val bytes = Base64.decode(raw, Base64.NO_WRAP)
            parcel.unmarshall(bytes, 0, bytes.size)
            parcel.setDataPosition(0)
            PendingIntent.CREATOR.createFromParcel(parcel)
        } catch (_: Exception) {
            null
        } finally {
            parcel.recycle()
        }
    }

    private val storedBytes = HashMap<String, String>()
}
