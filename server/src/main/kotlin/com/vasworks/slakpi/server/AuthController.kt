package com.vasworks.slakpi.server

import com.vasworks.slakpi.contract.*
import com.vasworks.slakpi.core.Role
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val jdbc: NamedParameterJdbcTemplate, private val enc: PasswordEncoder, private val jwt: JwtService, private val props: AppProps
) {
    private val rnd = SecureRandom()
    private val dummyHash = enc.encode("timing-equaliser")   // so unknown usernames cost the same as wrong passwords

    private data class Row(val id: Long, val hash: String, val name: String, val role: String, val clientId: Long?, val active: Boolean, val lockedUntil: Long?)

    private fun find(username: String): Row? = jdbc.query(
        "SELECT id,password_hash,full_name,role,client_id,active,locked_until FROM users WHERE lower(username)=lower(:u)", mapOf("u" to username.trim())
    ) { rs, _ -> Row(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getObject(5) as Long?, rs.getBoolean(6), rs.getObject(7) as Long?) }.firstOrNull()

    @PostMapping("/login")
    fun login(@RequestBody r: LoginRequest): TokenResponse {
        val now = System.currentTimeMillis()
        val u = find(r.username)
        if (u == null) { enc.matches(r.password, dummyHash); throw ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Invalid username or password.") }
        if ((u.lockedUntil ?: 0) > now) throw ApiException(HttpStatus.TOO_MANY_REQUESTS, "LOCKED", "Too many failed attempts. Try again later.")
        if (!u.active || !enc.matches(r.password, u.hash)) {
            // atomic increment; lock when the threshold is reached
            jdbc.update(
                "UPDATE users SET locked_until = CASE WHEN failed_logins + 1 >= :max THEN :until ELSE locked_until END, " +
                    "failed_logins = CASE WHEN failed_logins + 1 >= :max THEN 0 ELSE failed_logins + 1 END WHERE id=:id",
                mapOf("max" to props.maxFailedLogins, "until" to now + props.lockoutMinutes * 60_000, "id" to u.id)
            )
            throw ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Invalid username or password.")
        }
        jdbc.update("UPDATE users SET failed_logins=0, locked_until=NULL WHERE id=:id", mapOf("id" to u.id))
        return tokens(AuthUser(u.id, r.username.trim(), u.name, Role.parse(u.role), u.clientId))
    }

    @PostMapping("/refresh")
    fun refresh(@RequestBody r: RefreshRequest): TokenResponse {
        val h = sha(r.refreshToken)
        data class T(val id: Long, val userId: Long, val exp: Long, val used: Boolean)
        val t = jdbc.query("SELECT id,user_id,expires_at,used FROM refresh_tokens WHERE token_hash=:h", mapOf("h" to h)) { rs, _ ->
            T(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getBoolean(4))
        }.firstOrNull() ?: throw ApiException(HttpStatus.UNAUTHORIZED, "BAD_REFRESH", "Session expired.")
        if (t.used) {   // a rotated token was presented again: assume theft and kill every session for this user
            jdbc.update("DELETE FROM refresh_tokens WHERE user_id=:u", mapOf("u" to t.userId))
            throw ApiException(HttpStatus.UNAUTHORIZED, "REUSED", "Session expired.")
        }
        if (t.exp < System.currentTimeMillis()) throw ApiException(HttpStatus.UNAUTHORIZED, "BAD_REFRESH", "Session expired.")
        jdbc.update("UPDATE refresh_tokens SET used=TRUE WHERE id=:id", mapOf("id" to t.id))
        val u = jdbc.query("SELECT id,username,full_name,role,client_id FROM users WHERE id=:id AND active", mapOf("id" to t.userId)) { rs, _ ->
            AuthUser(rs.getLong(1), rs.getString(2), rs.getString(3), Role.parse(rs.getString(4)), rs.getObject(5) as Long?)
        }.firstOrNull() ?: throw ApiException(HttpStatus.UNAUTHORIZED, "BAD_REFRESH", "Session expired.")
        return tokens(u)
    }

    @PostMapping("/logout")
    fun logout(@AuthenticationPrincipal u: AuthUser): ResponseEntity<Void> {
        jdbc.update("DELETE FROM refresh_tokens WHERE user_id=:u", mapOf("u" to u.id))
        return ResponseEntity.noContent().build()
    }

    private fun tokens(u: AuthUser): TokenResponse {
        val raw = ByteArray(32).also(rnd::nextBytes).let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
        val now = System.currentTimeMillis()
        jdbc.update("DELETE FROM refresh_tokens WHERE user_id=:u AND (expires_at < :now OR used)", mapOf("u" to u.id, "now" to now))
        jdbc.update("INSERT INTO refresh_tokens(user_id,token_hash,expires_at,created_at) VALUES (:u,:h,:e,:n)",
            mapOf("u" to u.id, "h" to sha(raw), "e" to now + props.refreshTtlDays * 86_400_000L, "n" to now))
        return TokenResponse(jwt.issue(u), raw, props.accessTtlSec, UserDto(u.id, u.username, u.fullName, u.role.name, u.clientId))
    }

    private fun sha(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }   // refresh tokens are stored only as hashes
}
