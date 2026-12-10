package com.vasworks.slakpi.domain

import com.vasworks.slakpi.core.SpecInfo
import com.vasworks.slakpi.data.local.KpiEntity
import com.vasworks.slakpi.data.local.LocationEntity
import com.vasworks.slakpi.data.local.SlaEntity
import com.vasworks.slakpi.data.local.SpecEntity
import com.vasworks.slakpi.data.toWindowOrNull

/** Bridges Room rows to the pure core engine. Specs with unusable data are skipped, never fatal. */
fun buildSpecInfos(specs: List<SpecEntity>, kpis: List<KpiEntity>, locations: List<LocationEntity>, slas: List<SlaEntity>): List<SpecInfo> {
    val locBySite = locations.associateBy { it.locationCode }
    val kpiBySpec = kpis.groupBy { it.specId }
    val slaById = slas.associateBy { it.id }
    return specs.mapNotNull { s ->
        val loc = locBySite[s.locationCode] ?: return@mapNotNull null
        val window = s.toWindowOrNull() ?: return@mapNotNull null
        SpecInfo(
            id = s.id, siteId = loc.siteId, locationCode = s.locationCode, window = window,
            kpiIds = kpiBySpec[s.id].orEmpty().map { it.id }.toSet(),
            compliancePctTarget = s.slaId?.let { slaById[it]?.compliancePctTarget } ?: SpecInfo.DEFAULT_TARGET
        )
    }
}
