package com.vasworks.slakpi.server

import com.vasworks.slakpi.contract.*
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component
import java.sql.ResultSet

/** Row mappers (SQL → shared DTOs) and small DB helpers. */
@Component
class Db(val jdbc: NamedParameterJdbcTemplate) {
    fun audit(u: AuthUser?, action: String, entity: String, id: Any?, detail: String? = null) {
        jdbc.update("INSERT INTO audit_log(at,user_id,action,entity,entity_id,detail) VALUES (:at,:u,:a,:e,:i,:d)",
            mapOf("at" to System.currentTimeMillis(), "u" to u?.id, "a" to action, "e" to entity, "i" to id?.toString(), "d" to detail))
    }

    /** Which client a record belongs to – used to scope MEMBER users. */
    fun siteClient(siteId: Long): Long? = jdbc.queryForList("SELECT client_id FROM sites WHERE id=:i", mapOf("i" to siteId), Long::class.java).firstOrNull()

    fun requireSiteAccess(u: AuthUser, siteId: Long) {
        val c = siteClient(siteId) ?: throw ApiException(org.springframework.http.HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found.")
        if (u.clientId != null && u.clientId != c) throw ApiException(org.springframework.http.HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found.")   // 404, not 403: don't reveal existence
    }

    fun siteOfLocation(code: String): Long? = jdbc.queryForList("SELECT site_id FROM locations WHERE location_code=:c", mapOf("c" to code), Long::class.java).firstOrNull()
}

private fun ResultSet.l(c: String): Long? = getLong(c).takeUnless { wasNull() }
private fun ResultSet.d(c: String): Double? = getDouble(c).takeUnless { wasNull() }

fun ResultSet.client() = ClientDto(getLong("id"), getString("client_name"), getBoolean("active"))
fun ResultSet.site() = SiteDto(
    getLong("id"), getLong("client_id"), getString("site_name"), d("lat"), d("lon"), getString("coord_loc"), getInt("geofence_radius_m"), getBoolean("active"),
    AddressDto(getString("property_number"), getString("street_name"), getString("area_name1"), getString("area_name2"), getString("state_name"))
)
fun ResultSet.location() = LocationDto(getString("location_code"), getLong("site_id"), getString("location_name"), getBoolean("active"))
fun ResultSet.category() = FmCategoryDto(getLong("id"), getString("category_name"))
fun ResultSet.csf() = CsfDto(getLong("id"), getString("description"), l("category_id"))
fun ResultSet.sla() = SlaDto(getLong("id"), getLong("site_id"), getString("document_name"), getDouble("compliance_pct_target"), getBoolean("active"))
fun ResultSet.slaHistory() = SlaHistoryDto(getLong("id"), getLong("sla_id"), getLong("entry_date"), getString("comment"), getString("category_name"), getString("author_name"))
fun ResultSet.spec() = SpecDto(
    getLong("id"), getString("location_code"), l("sla_id"), l("csf_id"), getString("period_start"), getString("period_end"),
    (getArray("active_days").array as Array<*>).map { (it as Number).toInt() }, getBoolean("active")
)
fun ResultSet.kpi() = KpiDto(
    getLong("id"), getLong("spec_id"), getString("description"), getString("unit"), getString("comparator"), getDouble("target"), d("upper"),
    getDouble("tolerance"), getDouble("warn_margin"), getBoolean("active")
)
fun ResultSet.measurement() = MeasurementDto(
    getString("id"), getLong("kpi_id"), getString("location_code"), getDouble("value"), d("target_on_day"), getString("status"), getString("notes"),
    getString("external_measurer_name"), getLong("measured_at"), l("measurer_id"), getString("measurer_name"), d("lat"), d("lon"),
    getFloat("accuracy_m").takeUnless { wasNull() }, getObject("on_site") as Boolean?, getBoolean("outside_window"),
    l("photo_id"), l("signature_id"), getBoolean("voided"), getString("void_reason"), getLong("updated_at")
)
fun ResultSet.comment() = CommentDto(getString("id"), getString("measurement_id"), getString("text"), l("author_id"), getString("author_name"), getLong("noted_at"), getLong("updated_at"))
fun ResultSet.incident() = IncidentDto(
    getString("id"), getString("location_code"), getString("title"), getString("comments"), getString("severity"), getString("status"), getLong("reported_at"),
    l("reporter_id"), getString("reporter_name"), l("acknowledged_at"), l("resolved_at"), getString("resolution_note"), d("lat"), d("lon"), l("photo_id"), getLong("updated_at")
)
