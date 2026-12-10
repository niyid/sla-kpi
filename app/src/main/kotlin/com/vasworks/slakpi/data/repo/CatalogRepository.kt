package com.vasworks.slakpi.data.repo

import com.vasworks.slakpi.contract.*
import com.vasworks.slakpi.core.Geo
import com.vasworks.slakpi.data.local.AppDatabase
import com.vasworks.slakpi.data.local.SiteEntity
import com.vasworks.slakpi.data.prefs.SessionStore
import com.vasworks.slakpi.data.remote.ApiService
import com.vasworks.slakpi.data.sync.SyncManager
import com.vasworks.slakpi.data.toEntity
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogRepository @Inject constructor(
    private val db: AppDatabase, private val api: ApiService, private val sessions: SessionStore, private val sync: SyncManager
) {
    private val dao = db.catalog()

    fun clients() = dao.observeClients()
    fun sites() = dao.observeSites()
    fun site(id: Long) = dao.observeSite(id)
    fun locations(siteId: Long) = dao.observeLocations(siteId)
    fun location(code: String) = dao.observeLocation(code)
    fun kpisForLocation(code: String) = dao.observeKpisForLocation(code)
    fun specsForLocation(code: String) = dao.observeSpecsForLocation(code)
    fun slasForSite(siteId: Long) = dao.observeSlasForSite(siteId)
    fun slaHistory(slaId: Long) = dao.observeSlaHistory(slaId)
    fun categories() = dao.observeCategories()
    suspend fun getLocation(code: String) = dao.getLocation(code)

    /** Offline "sites near me": coarse box query in SQL, exact haversine in core. */
    suspend fun sitesNear(lat: Double, lon: Double, radiusM: Double): List<Geo.Located<SiteEntity>> {
        if (!Geo.isValid(lat, lon)) return emptyList()
        val b = Geo.boundingBox(lat, lon, radiusM)
        return Geo.nearby(dao.sitesInBox(b.minLat, b.maxLat, b.minLon, b.maxLon, if (b.wraps) 1 else 0), lat, lon, radiusM) { it.lat to it.lon }
    }

    // ---- administration: online only, server is authoritative; the saved record is cached locally on success ----
    private suspend fun <T> online(block: suspend () -> T): Result<T> {
        if (sessions.current()?.demo == true) return Result.failure(IllegalStateException("Catalog editing is disabled in demo mode."))
        return try { Result.success(block()) }
        catch (e: CancellationException) { throw e }
        catch (e: HttpException) { Result.failure(IllegalStateException(when (e.code()) { 403 -> "You don't have permission to do that."; 422 -> "The server rejected these values."; else -> "Server error (${e.code()})." })) }
        catch (e: IOException) { Result.failure(IllegalStateException("You're offline. Catalog changes need a connection.")) }
    }

    suspend fun saveClient(d: ClientDto) = online { api.saveClient(d).also { dao.upsertClients(listOf(it.toEntity())) } }
    suspend fun saveSite(d: SiteDto) = online { api.saveSite(d).also { dao.upsertSites(listOf(it.toEntity())) } }
    suspend fun saveLocation(d: LocationDto) = online { api.saveLocation(d).also { dao.upsertLocations(listOf(it.toEntity())) } }
    suspend fun saveSpec(d: SpecDto) = online { api.saveSpec(d).also { dao.upsertSpecs(listOf(it.toEntity())) } }
    suspend fun saveKpi(d: KpiDto) = online { api.saveKpi(d).also { dao.upsertKpis(listOf(it.toEntity())) } }
    suspend fun saveSla(d: SlaDto) = online { api.saveSla(d).also { dao.upsertSlas(listOf(it.toEntity())) } }
    suspend fun addSlaRevision(slaId: Long, comment: String, category: String?) =
        online { api.addSlaRevision(slaId, SlaHistoryDto(slaId = slaId, comment = comment, categoryName = category)).also { dao.upsertSlaHistory(listOf(it.toEntity())) } }
}
