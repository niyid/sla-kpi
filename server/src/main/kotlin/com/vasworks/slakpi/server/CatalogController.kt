package com.vasworks.slakpi.server

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.vasworks.slakpi.contract.*
import com.vasworks.slakpi.core.*
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import java.time.LocalTime

/**
 * Catalog administration. Implements what the legacy service layer left as `TODO` (SLA, SLA revisions, specs, KPIs, CSFs, categories).
 * id == 0 creates; otherwise updates. Rows are never deleted – deactivate with active=false so history stays intact.
 */
@RestController
@RequestMapping("/api/v1")
class CatalogController(private val db: Db, private val mapper: ObjectMapper) {
    private val jdbc = db.jdbc

    private inline fun <reified T> body(n: JsonNode): T = runCatching { mapper.treeToValue(n, T::class.java) }.getOrNull() ?: throw invalid("Malformed ${T::class.simpleName}")

    private fun upsert(id: Long, insert: String, update: String, p: Map<String, Any?>): Long =
        if (id == 0L) jdbc.queryForObject("$insert RETURNING id", p, Long::class.java)!!
        else { if (jdbc.update(update, p + ("id" to id)) == 0) throw ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found."); id }

    @PostMapping("/catalog/{kind}")
    fun save(@AuthenticationPrincipal u: AuthUser, @PathVariable kind: String, @RequestBody n: JsonNode): Any {
        u.require(if (kind == "slas") Permission.MANAGE_SLA else Permission.MANAGE_CATALOG)
        val result: Any = when (kind) {
            "clients" -> body<ClientDto>(n).let { d ->
                need(d.clientName.isNotBlank(), "clientName")
                val id = upsert(d.id, "INSERT INTO clients(client_name,active) VALUES (:n,:a)", "UPDATE clients SET client_name=:n, active=:a WHERE id=:id", mapOf("n" to d.clientName.trim(), "a" to d.active))
                jdbc.query("SELECT * FROM clients WHERE id=:id", mapOf("id" to id)) { rs, _ -> rs.client() }.first()
            }
            "sites" -> body<SiteDto>(n).let { d ->
                need(d.siteName.isNotBlank(), "siteName"); need((d.lat == null && d.lon == null) || Geo.isValid(d.lat, d.lon), "lat/lon")
                need(d.geofenceRadiusM in 20..5000, "geofenceRadiusM")
                val a = d.address
                val p = mapOf("c" to d.clientId, "n" to d.siteName.trim(), "lat" to d.lat, "lon" to d.lon, "cl" to d.coordLoc, "r" to d.geofenceRadiusM, "a" to d.active,
                    "pn" to a?.propertyNumber, "st" to a?.streetName, "a1" to a?.areaName1, "a2" to a?.areaName2, "sn" to a?.stateName)
                val id = upsert(d.id,
                    "INSERT INTO sites(client_id,site_name,lat,lon,coord_loc,geofence_radius_m,active,property_number,street_name,area_name1,area_name2,state_name) VALUES (:c,:n,:lat,:lon,:cl,:r,:a,:pn,:st,:a1,:a2,:sn)",
                    "UPDATE sites SET client_id=:c,site_name=:n,lat=:lat,lon=:lon,coord_loc=:cl,geofence_radius_m=:r,active=:a,property_number=:pn,street_name=:st,area_name1=:a1,area_name2=:a2,state_name=:sn WHERE id=:id", p)
                jdbc.query("SELECT * FROM sites WHERE id=:id", mapOf("id" to id)) { rs, _ -> rs.site() }.first()
            }
            "locations" -> body<LocationDto>(n).let { d ->
                need(Regex("[A-Z0-9][A-Z0-9_-]{2,39}").matches(d.locationCode), "locationCode"); need(d.locationName.isNotBlank(), "locationName")
                jdbc.update("INSERT INTO locations(location_code,site_id,location_name,active) VALUES (:c,:s,:n,:a) ON CONFLICT (location_code) DO UPDATE SET site_id=:s, location_name=:n, active=:a",
                    mapOf("c" to d.locationCode, "s" to d.siteId, "n" to d.locationName.trim(), "a" to d.active))
                jdbc.query("SELECT * FROM locations WHERE location_code=:c", mapOf("c" to d.locationCode)) { rs, _ -> rs.location() }.first()
            }
            "categories" -> body<FmCategoryDto>(n).let { d ->
                need(d.categoryName.isNotBlank(), "categoryName")
                val id = upsert(d.id, "INSERT INTO fm_categories(category_name) VALUES (:n)", "UPDATE fm_categories SET category_name=:n WHERE id=:id", mapOf("n" to d.categoryName.trim()))
                jdbc.query("SELECT * FROM fm_categories WHERE id=:id", mapOf("id" to id)) { rs, _ -> rs.category() }.first()
            }
            "csfs" -> body<CsfDto>(n).let { d ->
                need(d.description.isNotBlank(), "description")
                val id = upsert(d.id, "INSERT INTO csfs(description,category_id) VALUES (:d,:c)", "UPDATE csfs SET description=:d, category_id=:c WHERE id=:id", mapOf("d" to d.description.trim(), "c" to d.categoryId))
                jdbc.query("SELECT * FROM csfs WHERE id=:id", mapOf("id" to id)) { rs, _ -> rs.csf() }.first()
            }
            "slas" -> body<SlaDto>(n).let { d ->
                need(d.documentName.isNotBlank(), "documentName"); need(d.compliancePctTarget in 1.0..100.0, "compliancePctTarget")
                val id = upsert(d.id, "INSERT INTO slas(site_id,document_name,compliance_pct_target,active) VALUES (:s,:n,:t,:a)",
                    "UPDATE slas SET site_id=:s, document_name=:n, compliance_pct_target=:t, active=:a WHERE id=:id", mapOf("s" to d.siteId, "n" to d.documentName.trim(), "t" to d.compliancePctTarget, "a" to d.active))
                db.audit(u, "SAVE", "sla", id, "target=${d.compliancePctTarget}")
                jdbc.query("SELECT * FROM slas WHERE id=:id", mapOf("id" to id)) { rs, _ -> rs.sla() }.first()
            }
            "specs" -> body<SpecDto>(n).let { d ->
                need(runCatching { LocalTime.parse(d.periodStart); LocalTime.parse(d.periodEnd) }.isSuccess, "periodStart/periodEnd"); need(d.activeDays.all { it in 1..7 }, "activeDays")
                val id = upsert(d.id, "INSERT INTO specs(location_code,sla_id,csf_id,period_start,period_end,active_days,active) VALUES (:lc,:sla,:csf,:ps,:pe,CAST(:days AS SMALLINT[]),:a)",
                    "UPDATE specs SET location_code=:lc, sla_id=:sla, csf_id=:csf, period_start=:ps, period_end=:pe, active_days=CAST(:days AS SMALLINT[]), active=:a WHERE id=:id",
                    mapOf("lc" to d.locationCode, "sla" to d.slaId, "csf" to d.csfId, "ps" to d.periodStart, "pe" to d.periodEnd, "days" to "{" + d.activeDays.distinct().sorted().joinToString(",") + "}", "a" to d.active))
                jdbc.query("SELECT * FROM specs WHERE id=:id", mapOf("id" to id)) { rs, _ -> rs.spec() }.first()
            }
            "kpis" -> body<KpiDto>(n).let { d ->
                val cmp = runCatching { Comparator.valueOf(d.comparator) }.getOrNull() ?: throw invalid("Unknown comparator", mapOf("comparator" to "invalid"))
                KpiTarget(cmp, d.target, d.upper, d.tolerance, d.warnMargin)          // throws IllegalArgumentException (→ 422) on inconsistent targets
                need(d.description.isNotBlank(), "description")
                val id = upsert(d.id, "INSERT INTO kpis(spec_id,description,unit,comparator,target,upper,tolerance,warn_margin,active) VALUES (:s,:d,:u,:c,:t,:up,:tol,:w,:a)",
                    "UPDATE kpis SET spec_id=:s, description=:d, unit=:u, comparator=:c, target=:t, upper=:up, tolerance=:tol, warn_margin=:w, active=:a WHERE id=:id",
                    mapOf("s" to d.specId, "d" to d.description.trim(), "u" to d.unit, "c" to cmp.name, "t" to d.target, "up" to d.upper, "tol" to d.tolerance, "w" to d.warnMargin, "a" to d.active))
                db.audit(u, "SAVE", "kpi", id, "${cmp.name} ${d.target}")
                jdbc.query("SELECT * FROM kpis WHERE id=:id", mapOf("id" to id)) { rs, _ -> rs.kpi() }.first()
            }
            else -> throw ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Unknown catalog kind.")
        }
        return result
    }

    private fun need(ok: Boolean, field: String) { if (!ok) throw invalid("Invalid value for $field", mapOf(field to "invalid")) }

    @PostMapping("/slas/{id}/revisions")
    @ResponseStatus(HttpStatus.CREATED)
    fun revision(@AuthenticationPrincipal u: AuthUser, @PathVariable id: Long, @RequestBody b: SlaHistoryDto): SlaHistoryDto {
        u.require(Permission.MANAGE_SLA)
        need(b.comment.isNotBlank() && b.comment.length <= 4000, "comment")
        val site = jdbc.queryForList("SELECT site_id FROM slas WHERE id=:id", mapOf("id" to id), Long::class.java).firstOrNull() ?: throw ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found.")
        db.requireSiteAccess(u, site)
        val newId = jdbc.queryForObject(
            "INSERT INTO sla_history(sla_id,entry_date,comment,category_name,author_name) VALUES (:s,:d,:c,:cat,:a) RETURNING id",
            mapOf("s" to id, "d" to System.currentTimeMillis(), "c" to b.comment.trim(), "cat" to b.categoryName?.trim()?.ifBlank { null }, "a" to u.fullName), Long::class.java)!!
        db.audit(u, "REVISION", "sla", id)
        return jdbc.query("SELECT * FROM sla_history WHERE id=:id", mapOf("id" to newId)) { rs, _ -> rs.slaHistory() }.first()
    }
}
