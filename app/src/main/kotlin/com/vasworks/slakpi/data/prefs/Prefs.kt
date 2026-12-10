package com.vasworks.slakpi.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.vasworks.slakpi.BuildConfig
import com.vasworks.slakpi.contract.TokenResponse
import com.vasworks.slakpi.contract.UserDto
import com.vasworks.slakpi.core.Role
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class Session(
    val accessToken: String, val refreshToken: String, val expiresAtMs: Long, val user: UserDto, val demo: Boolean = false
) {
    val role: Role get() = Role.parse(user.role)
}

fun TokenResponse.toSession(now: Long = System.currentTimeMillis()) =
    Session(accessToken, refreshToken, now + expiresInSec * 1000, user)

/** Tokens live only in EncryptedSharedPreferences (Android Keystore–backed). */
@Singleton
class SessionStore @Inject constructor(@ApplicationContext private val ctx: Context, private val json: Json) {
    private val prefs: SharedPreferences = createPrefs()
    private val state = MutableStateFlow(load())
    val session: StateFlow<Session?> = state

    fun current(): Session? = state.value

    fun save(s: Session) {
        prefs.edit().putString(KEY, json.encodeToString(Session.serializer(), s)).apply()
        state.value = s
    }

    fun clear() {
        prefs.edit().clear().apply()
        state.value = null
    }

    private fun load(): Session? = prefs.getString(KEY, null)?.let {
        runCatching { json.decodeFromString(Session.serializer(), it) }.getOrNull()
    }

    private fun createPrefs(): SharedPreferences {
        fun create(): SharedPreferences {
            val key = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            return EncryptedSharedPreferences.create(
                ctx, FILE, key,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
        // A restored/cloned device can hold an undecryptable file (Keystore key is gone): start clean instead of crashing.
        return try { create() } catch (e: Exception) { ctx.deleteSharedPreferences(FILE); create() }
    }

    private companion object { const val FILE = "session_secure"; const val KEY = "session" }
}

data class AppSettings(
    val serverUrl: String = BuildConfig.DEFAULT_SERVER_URL,
    val radiusM: Int = 200,                     // legacy matchSites used a fixed 200 m
    val biometricLock: Boolean = false,
    val lockTimeoutSec: Int = 120,
    val demoMode: Boolean = false,
    val retentionDays: Int = 180,
    val zoneId: String = ZoneId.systemDefault().id,
    val remindersEnabled: Boolean = true,
    val lastUserId: Long? = null
) {
    val zone: ZoneId get() = runCatching { ZoneId.of(zoneId) }.getOrDefault(ZoneId.systemDefault())
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("settings")

@Singleton
class SettingsStore @Inject constructor(@ApplicationContext private val ctx: Context) {
    private object K {
        val server = stringPreferencesKey("server"); val radius = intPreferencesKey("radius")
        val bio = booleanPreferencesKey("bio"); val lockSec = intPreferencesKey("lock_sec")
        val demo = booleanPreferencesKey("demo"); val retention = intPreferencesKey("retention")
        val zone = stringPreferencesKey("zone"); val reminders = booleanPreferencesKey("reminders")
        val lastUser = longPreferencesKey("last_user"); val cursor = longPreferencesKey("cursor")
        val lastSync = longPreferencesKey("last_sync"); val notified = stringPreferencesKey("notified")
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            serverUrl = this[K.server] ?: d.serverUrl, radiusM = this[K.radius] ?: d.radiusM,
            biometricLock = this[K.bio] ?: d.biometricLock, lockTimeoutSec = this[K.lockSec] ?: d.lockTimeoutSec,
            demoMode = this[K.demo] ?: d.demoMode, retentionDays = this[K.retention] ?: d.retentionDays,
            zoneId = this[K.zone] ?: d.zoneId, remindersEnabled = this[K.reminders] ?: d.remindersEnabled,
            lastUserId = this[K.lastUser]
        )
    }

    val settings: Flow<AppSettings> = ctx.dataStore.data.map { it.toSettings() }

    suspend fun update(t: (AppSettings) -> AppSettings) {
        ctx.dataStore.edit { p ->
            val n = t(p.toSettings())
            p[K.server] = n.serverUrl; p[K.radius] = n.radiusM; p[K.bio] = n.biometricLock; p[K.lockSec] = n.lockTimeoutSec
            p[K.demo] = n.demoMode; p[K.retention] = n.retentionDays; p[K.zone] = n.zoneId; p[K.reminders] = n.remindersEnabled
            if (n.lastUserId != null) p[K.lastUser] = n.lastUserId else p.remove(K.lastUser)
        }
    }

    val cursor: Flow<Long> = ctx.dataStore.data.map { it[K.cursor] ?: 0L }
    val lastSyncAt: Flow<Long> = ctx.dataStore.data.map { it[K.lastSync] ?: 0L }
    suspend fun cursorNow(): Long = cursor.first()
    suspend fun setCursor(v: Long) { ctx.dataStore.edit { it[K.cursor] = v } }
    suspend fun markSynced(at: Long) { ctx.dataStore.edit { it[K.lastSync] = at } }
    suspend fun resetSync() { ctx.dataStore.edit { it.remove(K.cursor); it.remove(K.lastSync) } }

    /** Reminder de-duplication: keys like "spec:12:2026-12-09:CLOSING_SOON". */
    suspend fun wasNotified(key: String): Boolean = ctx.dataStore.data.map { it[K.notified].orEmpty() }.first().split('|').contains(key)
    suspend fun markNotified(key: String) {
        ctx.dataStore.edit { p ->
            val keep = p[K.notified].orEmpty().split('|').filter { it.isNotBlank() }.takeLast(200)
            p[K.notified] = (keep + key).joinToString("|")
        }
    }
}

/** Accepts "kpi.example.com", "http://10.0.2.2:8080" etc. Returns a normalised base URL ending in '/', or null. */
object ServerUrl {
    fun normalize(raw: String): String? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        if (!s.contains("://")) s = "https://$s"
        val url = runCatching { java.net.URI(s) }.getOrNull() ?: return null
        if (url.host.isNullOrBlank() || (url.scheme != "https" && url.scheme != "http")) return null
        return s.trimEnd('/') + "/"
    }
}
