package com.vasworks.slakpi.server

import com.vasworks.slakpi.contract.*
import com.vasworks.slakpi.core.*
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Base64
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
class FieldController(private val db: Db, private val props: AppProps) {
    private val jdbc = db.jdbc
    private val zone = ZoneId.of(props.zone)

    private fun uuid(s: String) = runCatching { UUID.fromString(s) }.getOrNull()?.toString() ?: throw invalid("id must be a UUID")
    private fun measurement(id: String) = jdbc.query("SELECT * FROM measurements WHERE id = CAST(:id AS UUID)", mapOf("id" to id)) { rs, _ -> rs.measurement() }.firstOrNull()
    private fun incident(id: String) = jdbc.query("SELECT * FROM incidents WHERE id = CAST(:id AS UUID)", mapOf("id" to id)) { rs, _ -> rs.incident() }.firstOrNull()
    private fun notFound(): Nothing = throw ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found.")

    private fun storeImage(b64: String?, siteId: Long, png: Boolean, maxBytes: Int, field: String): Long? {
        if (b64.isNullOrBlank()) return null
        val bytes = runCatching { Base64.getMimeDecoder().decode(b64) }.getOrNull() ?: throw invalid("$field is not valid base64", mapOf(field to "invalid"))
        if (bytes.size > maxBytes) throw invalid("$field is too large (max ${maxBytes / 1024} KB)", mapOf(field to "too large"))
        // Verify the magic bytes rather than trusting the client: we serve these back to other users.
        val ok = if (png) bytes.size > 8 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() && bytes[2] == 'N'.code.toByte() && bytes[3] == 'G'.code.toByte()
        else bytes.size > 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        if (!ok) throw invalid("$field is not a valid ${if (png) "PNG" else "JPEG"} image", mapOf(field to "invalid"))
        val kh = GeneratedKeyHolder()
        jdbc.update("INSERT INTO attachments(site_id,content_type,data,created_at) VALUES (:s,:t,:d,:n)",
            MapSqlParameterSource(mapOf("s" to siteId, "t" to if (png) "image/png" else "image/jpeg", "d" to bytes, "n" to System.currentTimeMillis())), kh, arrayOf("id"))
        return kh.key!!.toLong()
    }

    // ------------------------------------------------------------------------------------------------ measurements
    private data class KpiCtx(val kpi: KpiTarget, val locationCode: String, val siteId: Long, val window: ScheduleWindow?, val siteLat: Double?, val siteLon: Double?, val radius: Int, val targetValue: Double)

    private fun kpiCtx(id: Long): KpiCtx? = jdbc.query(
        """SELECT k.comparator,k.target,k.upper,k.tolerance,k.warn_margin, sp.location_code, sp.period_start, sp.period_end, sp.active_days,
                  l.site_id, s.lat, s.lon, s.geofence_radius_m
           FROM kpis k JOIN specs sp ON sp.id=k.spec_id JOIN locations l ON l.location_code=sp.location_code JOIN sites s ON s.id=l.site_id
           WHERE k.id=:id AND k.active AND sp.active AND l.active AND s.active""", mapOf("id" to id)
    ) { rs, _ ->
        val upper = rs.getDouble("upper").takeUnless { rs.wasNull() }
        val days = (rs.getArray("active_days").array as Array<*>).map { java.time.DayOfWeek.of((it as Number).toInt()) }.toSet()
        KpiCtx(
            KpiTarget(Comparator.valueOf(rs.getString("comparator")), rs.getDouble("target"), upper, rs.getDouble("tolerance"), rs.getDouble("warn_margin")),
            rs.getString("location_code"), rs.getLong("site_id"),
            runCatching { ScheduleWindow(LocalTime.parse(rs.getString("period_start")), LocalTime.parse(rs.getString("period_end")), days) }.getOrNull(),
            rs.getDouble("lat").takeUnless { rs.wasNull() }, rs.getDouble("lon").takeUnless { rs.wasNull() }, rs.getInt("geofence_radius_m"), rs.getDouble("target")
        )
    }.firstOrNull()

    @PostMapping("/measurements")
    fun createMeasurement(@AuthenticationPrincipal u: AuthUser, @RequestBody b: MeasurementCreate): ResponseEntity<MeasurementDto> {
        u.require(Permission.MEASURE)
        val id = uuid(b.id)
        measurement(id)?.let { ex ->
            db.siteOfLocation(ex.locationCode)?.let { db.requireSiteAccess(u, it) }
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ex)               // idempotent retry
        }
        val ctx = kpiCtx(b.kpiId) ?: throw invalid("Unknown or inactive KPI", mapOf("kpiId" to "unknown"))
        if (ctx.locationCode != b.locationCode) throw invalid("KPI does not belong to this location", mapOf("locationCode" to "mismatch"))
        db.requireSiteAccess(u, ctx.siteId)

        val v = MeasurementValidator.validate(
            MeasurementInput(b.kpiId, b.value, b.notes, b.photoBase64 != null, emptyList(), b.externalMeasurerName), ValidationPolicy(photoRequiredOnFail = false)
        )
        if (!v.isValid) throw invalid("Validation failed", v.errors.mapKeys { it.key.name.lowercase() })
        val now = System.currentTimeMillis()
        if (b.measuredAt > now + 5 * 60_000 || b.measuredAt < now - 90 * 86_400_000L) throw invalid("measuredAt is outside the accepted range", mapOf("measuredAt" to "out of range"))

        val status = KpiEvaluator.evaluate(b.value, ctx.kpi)                           // authoritative: never trust the client's verdict
        val outside = ctx.window?.contains(Instant.ofEpochMilli(b.measuredAt), zone)?.not() ?: false
        val onSite = when (SiteVerifier.verify(if (b.lat != null && b.lon != null) GeoFix(b.lat!!, b.lon!!, b.accuracyM) else null, ctx.siteLat, ctx.siteLon, ctx.radius.toDouble())) {
            is SiteVerification.Within -> true; is SiteVerification.Outside -> false; else -> null
        }
        val photo = storeImage(b.photoBase64, ctx.siteId, false, 1_048_576, "photoBase64")
        val sig = storeImage(b.signatureBase64, ctx.siteId, true, 262_144, "signatureBase64")

        jdbc.update(
            """INSERT INTO measurements(id,kpi_id,location_code,value,target_on_day,status,notes,external_measurer_name,measured_at,measurer_id,measurer_name,
                 lat,lon,accuracy_m,on_site,outside_window,photo_id,signature_id)
               VALUES (CAST(:id AS UUID),:k,:lc,:v,:t,:st,:n,:ext,:at,:uid,:un,:lat,:lon,:acc,:on,:out,:ph,:sg)""",
            mapOf("id" to id, "k" to b.kpiId, "lc" to b.locationCode, "v" to b.value, "t" to ctx.targetValue, "st" to status.name, "n" to b.notes.trim(),
                "ext" to b.externalMeasurerName?.trim()?.ifBlank { null }, "at" to b.measuredAt, "uid" to u.id, "un" to u.fullName,
                "lat" to b.lat, "lon" to b.lon, "acc" to b.accuracyM, "on" to onSite, "out" to outside, "ph" to photo, "sg" to sig)
        )
        db.audit(u, "CREATE", "measurement", id, status.name)
        return ResponseEntity.status(HttpStatus.CREATED).body(measurement(id))
    }

    @PostMapping("/measurements/{id}/void")
    fun voidMeasurement(@AuthenticationPrincipal u: AuthUser, @PathVariable id: String, @RequestBody b: VoidRequest): MeasurementDto {
        u.require(Permission.VOID_MEASUREMENT)
        if (b.reason.trim().length < 3) throw invalid("A reason is required", mapOf("reason" to "required"))
        val m = measurement(uuid(id)) ?: notFound()
        db.siteOfLocation(m.locationCode)?.let { db.requireSiteAccess(u, it) }
        if (!m.voided) {
            jdbc.update("UPDATE measurements SET voided=TRUE, void_reason=:r WHERE id=CAST(:id AS UUID)", mapOf("r" to b.reason.trim(), "id" to m.id))
            db.audit(u, "VOID", "measurement", m.id, b.reason.trim())
        }
        return measurement(m.id)!!
    }

    @PostMapping("/measurements/{id}/comments")
    fun addComment(@AuthenticationPrincipal u: AuthUser, @PathVariable id: String, @RequestBody b: CommentCreate): ResponseEntity<CommentDto> {
        u.require(Permission.COMMENT)
        val cid = uuid(b.id)
        val m = measurement(uuid(id)) ?: notFound()
        db.siteOfLocation(m.locationCode)?.let { db.requireSiteAccess(u, it) }
        if (b.text.isBlank() || b.text.length > 4000) throw invalid("Comment must be 1–4000 characters", mapOf("text" to "invalid"))
        val ex = jdbc.query("SELECT * FROM comments WHERE id=CAST(:id AS UUID)", mapOf("id" to cid)) { rs, _ -> rs.comment() }.firstOrNull()
        if (ex != null) return ResponseEntity.status(HttpStatus.CONFLICT).body(ex)
        jdbc.update("INSERT INTO comments(id,measurement_id,text,author_id,author_name,noted_at) VALUES (CAST(:id AS UUID),CAST(:m AS UUID),:t,:a,:an,:n)",
            mapOf("id" to cid, "m" to m.id, "t" to b.text.trim(), "a" to u.id, "an" to u.fullName, "n" to b.notedAt))
        db.audit(u, "COMMENT", "measurement", m.id)
        return ResponseEntity.status(HttpStatus.CREATED).body(jdbc.query("SELECT * FROM comments WHERE id=CAST(:id AS UUID)", mapOf("id" to cid)) { rs, _ -> rs.comment() }.first())
    }

    // ------------------------------------------------------------------------------------------------ incidents
    @PostMapping("/incidents")
    fun createIncident(@AuthenticationPrincipal u: AuthUser, @RequestBody b: IncidentCreate): ResponseEntity<IncidentDto> {
        u.require(Permission.REPORT_INCIDENT)
        val id = uuid(b.id)
        incident(id)?.let { return ResponseEntity.status(HttpStatus.CONFLICT).body(it) }
        val site = db.siteOfLocation(b.locationCode) ?: throw invalid("Unknown location", mapOf("locationCode" to "unknown"))
        db.requireSiteAccess(u, site)
        val sev = runCatching { Severity.valueOf(b.severity) }.getOrNull() ?: throw invalid("Unknown severity", mapOf("severity" to "invalid"))
        if (b.title.trim().length !in 3..140) throw invalid("Title must be 3–140 characters", mapOf("title" to "invalid"))
        if (b.comments.length > 8000) throw invalid("Details are too long", mapOf("comments" to "too long"))
        val photo = storeImage(b.photoBase64, site, false, 1_048_576, "photoBase64")
        jdbc.update(
            "INSERT INTO incidents(id,location_code,title,comments,severity,reported_at,reporter_id,reporter_name,lat,lon,photo_id) " +
                "VALUES (CAST(:id AS UUID),:lc,:t,:c,:s,:r,:u,:un,:lat,:lon,:p)",
            mapOf("id" to id, "lc" to b.locationCode, "t" to b.title.trim(), "c" to b.comments.trim(), "s" to sev.name, "r" to b.reportedAt, "u" to u.id, "un" to u.fullName, "lat" to b.lat, "lon" to b.lon, "p" to photo)
        )
        db.audit(u, "CREATE", "incident", id, sev.name)
        return ResponseEntity.status(HttpStatus.CREATED).body(incident(id))
    }

    @PostMapping("/incidents/{id}/status")
    fun changeStatus(@AuthenticationPrincipal u: AuthUser, @PathVariable id: String, @RequestBody b: IncidentStatusChange): IncidentDto {
        u.require(Permission.RESOLVE_INCIDENT)
        val i = incident(uuid(id)) ?: notFound()
        db.siteOfLocation(i.locationCode)?.let { db.requireSiteAccess(u, it) }
        val to = runCatching { IncidentStatus.valueOf(b.status) }.getOrNull() ?: throw invalid("Unknown status", mapOf("status" to "invalid"))
        val from = IncidentStatus.valueOf(i.status)
        if (from == to) return i                                                    // idempotent retry
        if (!IncidentWorkflow.canTransition(u.role, from, to)) throw invalid("Can't move an incident from $from to $to")
        val at = b.changedAt?.coerceIn(i.reportedAt, System.currentTimeMillis() + 60_000) ?: System.currentTimeMillis()
        jdbc.update(
            """UPDATE incidents SET status=:s,
                 acknowledged_at = CASE WHEN :s='ACKNOWLEDGED' THEN :at ELSE acknowledged_at END,
                 resolved_at = CASE WHEN :s='RESOLVED' THEN :at WHEN :s='OPEN' THEN NULL ELSE resolved_at END,
                 resolution_note = COALESCE(:note, resolution_note) WHERE id=CAST(:id AS UUID)""",
            mapOf("s" to to.name, "at" to at, "note" to b.note?.trim()?.ifBlank { null }, "id" to i.id)
        )
        db.audit(u, "STATUS", "incident", i.id, "$from->$to")
        return incident(i.id)!!
    }

    // ------------------------------------------------------------------------------------------------ attachments
    @GetMapping("/attachments/{id}")
    fun attachment(@AuthenticationPrincipal u: AuthUser, @PathVariable id: Long): ResponseEntity<ByteArray> {
        val row = jdbc.query("SELECT site_id,content_type,data FROM attachments WHERE id=:id", mapOf("id" to id)) { rs, _ -> Triple(rs.getLong(1), rs.getString(2), rs.getBytes(3)) }.firstOrNull() ?: notFound()
        db.requireSiteAccess(u, row.first)
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(row.second))
            .cacheControl(CacheControl.maxAge(java.time.Duration.ofDays(1)).cachePrivate()).header("X-Content-Type-Options", "nosniff").body(row.third)
    }
}
