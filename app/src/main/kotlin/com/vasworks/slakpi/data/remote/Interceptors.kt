package com.vasworks.slakpi.data.remote

import com.vasworks.slakpi.contract.RefreshRequest
import com.vasworks.slakpi.data.prefs.SessionStore
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.prefs.toSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/** Rewrites placeholder-host requests to the server configured in Settings (changeable at runtime). */
@Singleton
class ServerUrlInterceptor @Inject constructor(settings: SettingsStore) : Interceptor {
    @Volatile private var base: HttpUrl? = null

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            settings.settings.collect { base = it.serverUrl.toHttpUrlOrNull() }
        }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        if (req.url.host != PLACEHOLDER_HOST) return chain.proceed(req)
        val b = base ?: throw IOException("Server URL is not configured")
        val rest = req.url.encodedPath.removePrefix("/")                 // "api/v1/sync/changes"
        val target = b.newBuilder().addEncodedPathSegments(rest).encodedQuery(req.url.encodedQuery).build()
        return chain.proceed(req.newBuilder().url(target).build())
    }
}

@Singleton
class AuthInterceptor @Inject constructor(private val session: SessionStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = session.current()?.takeIf { !it.demo }?.accessToken
        val req = if (token == null) chain.request() else chain.request().newBuilder().header("Authorization", "Bearer $token").build()
        return chain.proceed(req)
    }
}

/**
 * On 401, rotate the refresh token once (serialised, so parallel requests don't burn the single-use token twice),
 * then retry. If the refresh is rejected the session is cleared and the UI returns to the sign-in screen;
 * queued field data stays safely in the outbox.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val session: SessionStore,
    private val authApi: Provider<AuthApi>
) : Authenticator {
    private val lock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (priorResponses(response) >= 2) return null
        synchronized(lock) {
            val cur = session.current() ?: return null
            if (cur.demo) return null
            val sent = response.request.header("Authorization")?.removePrefix("Bearer ")
            // Another request already refreshed while we waited for the lock.
            if (sent != null && sent != cur.accessToken) return retry(response, cur.accessToken)
            val fresh = try {
                runBlocking { authApi.get().refresh(RefreshRequest(cur.refreshToken)) }
            } catch (e: HttpException) {
                if (e.code() == 400 || e.code() == 401 || e.code() == 403) session.clear()
                return null
            } catch (e: IOException) {
                return null   // offline: keep the session, the caller will retry later
            }
            val s = fresh.toSession()
            session.save(s)
            return retry(response, s.accessToken)
        }
    }

    private fun retry(r: Response, token: String) = r.request.newBuilder().header("Authorization", "Bearer $token").build()
    private fun priorResponses(r: Response): Int { var n = 1; var p = r.priorResponse; while (p != null) { n++; p = p.priorResponse }; return n }
}
