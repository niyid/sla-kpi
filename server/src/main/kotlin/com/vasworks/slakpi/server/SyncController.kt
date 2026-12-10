package com.vasworks.slakpi.server

import com.vasworks.slakpi.contract.SyncPayload
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.sql.ResultSet

/**
 * Incremental, at-least-once pull keyed on a strictly increasing `seq` (maintained by DB trigger).
 * Staff see everything; MEMBER users (client_id set) only their client's sites and everything beneath them.
 */
@RestController
@RequestMapping("/api/v1/sync")
class SyncController(private val db: Db) {
    private val jdbc = db.jdbc
    private companion object {
        const val PAGE = 1000
        const val OVERLAP = 50L                 // re-deliver a few rows: protects against out-of-order commit visibility
        const val INITIAL_DAYS = 90L
        const val SCOPE = "(CAST(:cid AS BIGINT) IS NULL OR s.client_id = CAST(:cid AS BIGINT))"
        const val LOC_SITE = "JOIN locations l ON l.location_code = %s JOIN sites s ON s.id = l.site_id"
    }

    private fun <T> q(sql: String, p: Map<String, Any?>, m: (ResultSet) -> T): List<Pair<Long, T>> =
        jdbc.query(sql, p) { rs, _ -> rs.getLong("seq") to m(rs) }

    @GetMapping("/changes")
    fun changes(@AuthenticationPrincipal u: AuthUser, @RequestParam(defaultValue = "0") since: Long): SyncPayload {
        val initial = since <= 0
        val p = mapOf<String, Any?>(
            "since" to maxOf(0L, since - OVERLAP), "cid" to u.clientId, "lim" to PAGE,
            "minTime" to System.currentTimeMillis() - INITIAL_DAYS * 86_400_000L, "initial" to initial
        )
        val clients = q("SELECT s.* FROM clients s WHERE s.seq > :since AND (CAST(:cid AS BIGINT) IS NULL OR s.id = CAST(:cid AS BIGINT)) ORDER BY s.seq", p) { it.client() }
        val sites = q("SELECT s.* FROM sites s WHERE s.seq > :since AND $SCOPE ORDER BY s.seq", p) { it.site() }
        val locations = q("SELECT l.* FROM locations l JOIN sites s ON s.id = l.site_id WHERE l.seq > :since AND $SCOPE ORDER BY l.seq", p) { it.location() }
        val categories = q("SELECT * FROM fm_categories WHERE seq > :since ORDER BY seq", p) { it.category() }
        val csfs = q("SELECT * FROM csfs WHERE seq > :since ORDER BY seq", p) { it.csf() }
        val slas = q("SELECT a.* FROM slas a JOIN sites s ON s.id = a.site_id WHERE a.seq > :since AND $SCOPE ORDER BY a.seq", p) { it.sla() }
        val hist = q("SELECT h.* FROM sla_history h JOIN slas a ON a.id = h.sla_id JOIN sites s ON s.id = a.site_id WHERE h.seq > :since AND $SCOPE ORDER BY h.seq", p) { it.slaHistory() }
        val specs = q("SELECT sp.* FROM specs sp ${LOC_SITE.format("sp.location_code")} WHERE sp.seq > :since AND $SCOPE ORDER BY sp.seq", p) { it.spec() }
        val kpis = q("SELECT k.* FROM kpis k JOIN specs sp ON sp.id = k.spec_id ${LOC_SITE.format("sp.location_code")} WHERE k.seq > :since AND $SCOPE ORDER BY k.seq", p) { it.kpi() }
        val ms = q(
            "SELECT m.* FROM measurements m ${LOC_SITE.format("m.location_code")} WHERE m.seq > :since AND $SCOPE AND (NOT :initial OR m.measured_at >= :minTime) ORDER BY m.seq LIMIT :lim", p
        ) { it.measurement() }
        val incidents = q(
            "SELECT i.* FROM incidents i ${LOC_SITE.format("i.location_code")} WHERE i.seq > :since AND $SCOPE " +
                "AND (NOT :initial OR i.reported_at >= :minTime OR i.status IN ('OPEN','ACKNOWLEDGED')) ORDER BY i.seq LIMIT :lim", p
        ) { it.incident() }
        val comments = q(
            "SELECT c.* FROM comments c JOIN measurements m ON m.id = c.measurement_id ${LOC_SITE.format("m.location_code")} " +
                "WHERE c.seq > :since AND $SCOPE AND (NOT :initial OR m.measured_at >= :minTime) ORDER BY c.seq LIMIT :lim", p
        ) { it.comment() }

        // Capped tables can leave rows behind, so the cursor may only advance as far as the earliest capped table's last row.
        val capped = listOf(ms, incidents, comments).filter { it.size >= PAGE }
        val hasMore = capped.isNotEmpty()
        val all = listOf(clients, sites, locations, categories, csfs, slas, hist, specs, kpis, ms, incidents, comments)
        val cursor = if (hasMore) capped.minOf { it.last().first } else maxOf(since, all.maxOf { l -> l.maxOfOrNull { it.first } ?: 0L })

        return SyncPayload(
            cursor = cursor, full = initial, hasMore = hasMore,
            clients = clients.map { it.second }, sites = sites.map { it.second }, locations = locations.map { it.second },
            categories = categories.map { it.second }, csfs = csfs.map { it.second }, slas = slas.map { it.second },
            slaHistory = hist.map { it.second }, specs = specs.map { it.second }, kpis = kpis.map { it.second },
            measurements = ms.map { it.second }, incidents = incidents.map { it.second }, comments = comments.map { it.second }
        )
    }
}
