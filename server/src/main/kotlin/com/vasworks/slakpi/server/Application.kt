package com.vasworks.slakpi.server

import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder

@ConfigurationProperties("slakpi")
data class AppProps(
    val jwtSecret: String, val accessTtlSec: Long = 900, val refreshTtlDays: Long = 30,
    val zone: String = "Africa/Lagos", val maxFailedLogins: Int = 5, val lockoutMinutes: Long = 15
) {
    init { require(jwtSecret.toByteArray().size >= 32) { "SLAKPI_JWT_SECRET must be at least 32 bytes" } }
}

@SpringBootApplication
@EnableConfigurationProperties(AppProps::class)
class SlaKpiServer {
    @Bean fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder(12)

    /** First-run convenience: set SLAKPI_BOOTSTRAP_ADMIN_PASSWORD once to create an `admin` user; unset it afterwards. */
    @Bean
    fun bootstrapAdmin(jdbc: NamedParameterJdbcTemplate, enc: PasswordEncoder) = ApplicationRunner {
        val pw = System.getenv("SLAKPI_BOOTSTRAP_ADMIN_PASSWORD") ?: return@ApplicationRunner
        val none = jdbc.queryForObject("SELECT COUNT(*) FROM users", emptyMap<String, Any>(), Long::class.java) == 0L
        if (none) {
            require(pw.length >= 12) { "Bootstrap admin password must be at least 12 characters" }
            jdbc.update("INSERT INTO users(username,password_hash,full_name,role) VALUES ('admin',:h,'Administrator','ADMIN')", mapOf("h" to enc.encode(pw)))
        }
    }
}

fun main(args: Array<String>) { runApplication<SlaKpiServer>(*args) }
