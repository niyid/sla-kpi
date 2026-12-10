package com.vasworks.slakpi.server

import com.vasworks.slakpi.core.Permission
import com.vasworks.slakpi.core.Role
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.web.filter.OncePerRequestFilter
import java.util.Date

data class AuthUser(val id: Long, val username: String, val fullName: String, val role: Role, val clientId: Long?) {
    fun require(p: Permission) { if (!role.can(p)) throw ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Your role can't do that.") }
}

@Service
class JwtService(private val props: AppProps) {
    private val key = Keys.hmacShaKeyFor(props.jwtSecret.toByteArray())

    fun issue(u: AuthUser): String = Jwts.builder()
        .subject(u.id.toString()).claim("u", u.username).claim("n", u.fullName).claim("r", u.role.name).claim("c", u.clientId)
        .issuedAt(Date()).expiration(Date(System.currentTimeMillis() + props.accessTtlSec * 1000)).signWith(key).compact()

    fun parse(token: String): AuthUser? = try {
        val c = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).payload
        AuthUser(c.subject.toLong(), c["u"] as String, c["n"] as String, Role.parse(c["r"] as String), (c["c"] as? Number)?.toLong())
    } catch (e: JwtException) { null } catch (e: IllegalArgumentException) { null }
}

@Component
class JwtFilter(private val jwt: JwtService) : OncePerRequestFilter() {
    override fun doFilterInternal(req: HttpServletRequest, res: HttpServletResponse, chain: FilterChain) {
        val h = req.getHeader("Authorization")
        if (h != null && h.startsWith("Bearer ")) jwt.parse(h.substring(7))?.let {
            SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken(it, null, emptyList())
        }
        chain.doFilter(req, res)
    }
}

@Configuration
@EnableWebSecurity
class SecurityConfig(private val jwtFilter: JwtFilter) {
    @Bean
    fun chain(http: HttpSecurity): SecurityFilterChain = http
        .csrf { it.disable() }                                    // stateless bearer-token API: no cookies, so no CSRF surface
        .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
        .authorizeHttpRequests {
            it.requestMatchers("/api/v1/auth/login", "/api/v1/auth/refresh", "/actuator/health").permitAll()
                .anyRequest().authenticated()                     // incl. /attachments/** – the legacy /download/** was permitAll
        }
        .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter::class.java)
        .exceptionHandling {
            it.authenticationEntryPoint { _, res, _ ->
                res.status = 401; res.contentType = "application/json"
                res.writer.write("""{"code":"UNAUTHENTICATED","message":"Sign in required."}""")
            }
        }
        .headers { h -> h.contentTypeOptions { }; h.frameOptions { it.deny() }; h.httpStrictTransportSecurity { it.includeSubDomains(true).maxAgeInSeconds(31536000) } }
        .build()
}
