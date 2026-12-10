package com.vasworks.slakpi.data.repo

import androidx.room.withTransaction
import com.vasworks.slakpi.contract.LoginRequest
import com.vasworks.slakpi.contract.UserDto
import com.vasworks.slakpi.core.Role
import com.vasworks.slakpi.data.local.AppDatabase
import com.vasworks.slakpi.data.prefs.ServerUrl
import com.vasworks.slakpi.data.prefs.Session
import com.vasworks.slakpi.data.prefs.SessionStore
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.prefs.toSession
import com.vasworks.slakpi.data.remote.ApiService
import com.vasworks.slakpi.data.remote.AuthApi
import com.vasworks.slakpi.data.sync.SyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AuthResult {
    object Ok : AuthResult
    data class Error(val message: String) : AuthResult
}

@Singleton
class AuthRepository @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val ctx: android.content.Context,
    private val authApi: AuthApi, private val api: ApiService, private val sessions: SessionStore,
    private val settings: SettingsStore, private val db: AppDatabase, private val sync: SyncManager, private val demo: DemoSeeder
) {
    val session = sessions.session

    suspend fun login(serverUrl: String, username: String, password: String): AuthResult {
        val url = ServerUrl.normalize(serverUrl) ?: return AuthResult.Error("Enter a valid server address.")
        if (username.isBlank() || password.isEmpty()) return AuthResult.Error("Enter your username and password.")
        settings.update { it.copy(serverUrl = url, demoMode = false) }
        return try {
            val t = authApi.login(LoginRequest(username.trim(), password, deviceId()))
            val pending = db.outbox().totalCount()
            val last = settings.settings.first().lastUserId
            if (pending > 0 && last != null && last != t.user.id)
                return AuthResult.Error("This device has unsynced data from another user. They must sign in and sync first.")
            if (last != null && last != t.user.id) wipeLocal()
            settings.update { it.copy(lastUserId = t.user.id) }
            sessions.save(t.toSession())
            sync.requestSync()
            AuthResult.Ok
        } catch (e: HttpException) {
            AuthResult.Error(when (e.code()) { 401 -> "Invalid username or password."; 429 -> "Too many attempts. Try again later."; else -> "Server error (${e.code()})." })
        } catch (e: IOException) {
            AuthResult.Error("Can't reach the server. Check the address and your connection.")
        }
    }

    suspend fun startDemo(role: Role) {
        wipeLocal()
        settings.update { it.copy(demoMode = true, lastUserId = null) }
        demo.seed()
        sessions.save(Session("demo", "demo", Long.MAX_VALUE,
            UserDto(1, role.name.lowercase(), "Demo ${role.name.lowercase().replaceFirstChar { it.uppercase() }}", role.name), demo = true))
    }

    /** @return number of un-synced items that blocked sign-out (0 = signed out). Pass force to discard them. */
    suspend fun logout(force: Boolean = false): Int {
        val pending = if (sessions.current()?.demo == true) 0 else db.outbox().totalCount()
        if (pending > 0 && !force) return pending
        runCatching { if (sessions.current()?.demo == false) api.logout() }
        sync.cancelAll()
        sessions.clear()
        wipeLocal()
        settings.update { it.copy(demoMode = false, lastUserId = null) }
        sync.schedulePeriodic()
        return 0
    }

    /** Shared devices: signing out removes cached client data from the phone. */
    private suspend fun wipeLocal() = withContext(Dispatchers.IO) {
        db.clearAllTables()
        settings.resetSync()
        java.io.File(ctx.filesDir, "evidence").deleteRecursively()
    }

    private fun deviceId(): String = UUID.nameUUIDFromBytes(android.os.Build.MODEL.toByteArray()).toString()
}
