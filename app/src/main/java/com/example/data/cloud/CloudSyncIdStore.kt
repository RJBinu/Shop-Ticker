package com.example.data.cloud

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID
import org.json.JSONObject

class CloudSyncIdStore(context: Context, uid: String) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        "daycart_cloud_sync_${sanitizeKey(uid)}",
        Context.MODE_PRIVATE
    )

    var lastSyncedAtMs: Long
        get() = prefs.getLong(KEY_LAST_SYNCED_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SYNCED_AT, value).apply()

    var lastKnownRevision: Int
        get() = prefs.getInt(KEY_LAST_REVISION, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_REVISION, value).apply()

    var hasCompletedInitialSync: Boolean
        get() = prefs.getBoolean(KEY_INITIAL_SYNC_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_INITIAL_SYNC_DONE, value).apply()

    fun loadMap(bucket: String): MutableMap<Long, String> {
        val raw = prefs.getString("map_$bucket", null) ?: return mutableMapOf()
        val result = mutableMapOf<Long, String>()
        runCatching {
            val json = JSONObject(raw)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val localId = key.toLongOrNull() ?: continue
                val syncId = json.optString(key, "").takeIf { it.isNotBlank() } ?: continue
                result[localId] = syncId
            }
        }
        return result
    }

    fun saveMap(bucket: String, map: Map<Long, String>) {
        val json = JSONObject()
        for ((localId, syncId) in map) {
            json.put(localId.toString(), syncId)
        }
        prefs.edit().putString("map_$bucket", json.toString()).apply()
    }

    fun loadKnownSet(bucket: String): MutableSet<String> {
        return prefs.getStringSet("known_$bucket", emptySet())?.toMutableSet() ?: mutableSetOf()
    }

    fun saveKnownSet(bucket: String, ids: Set<String>) {
        prefs.edit().putStringSet("known_$bucket", ids.toSet()).apply()
    }

    fun getOrAssign(
        bucket: String,
        prefix: String,
        localId: Long,
        map: MutableMap<Long, String>
    ): String {
        val existing = map[localId]
        if (!existing.isNullOrBlank()) return existing
        val generated = "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        map[localId] = generated
        return generated
    }

    fun reverseMap(map: Map<Long, String>): Map<String, Long> =
        map.entries.associate { (localId, syncId) -> syncId to localId }

    private fun sanitizeKey(uid: String): String =
        uid.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifEmpty { "default" }

    companion object {
        const val BUCKET_LISTS = "lists"
        const val BUCKET_ITEMS = "items"
        const val BUCKET_NOTES = "notes"
        const val BUCKET_AUDITS = "audits"
        const val BUCKET_TEMPLATES = "templates"
        const val BUCKET_TEMPLATE_ITEMS = "template_items"
        const val BUCKET_CATEGORIES = "categories"
        const val BUCKET_WORKSPACES = "workspaces"

        private const val KEY_LAST_SYNCED_AT = "last_synced_at_ms"
        private const val KEY_LAST_REVISION = "last_known_revision"
        private const val KEY_INITIAL_SYNC_DONE = "initial_sync_done"
    }
}
