package com.vasworks.slakpi.data.remote

import com.vasworks.slakpi.contract.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Requests are built against this placeholder; [ServerUrlInterceptor] swaps in the user-configured server. */
const val PLACEHOLDER_HOST = "sla-kpi.invalid"
const val PLACEHOLDER_BASE = "http://$PLACEHOLDER_HOST/api/v1/"
fun attachmentUrl(id: Long) = "${PLACEHOLDER_BASE}attachments/$id"

/** Un-authenticated endpoints; uses a client without the token authenticator so refresh can't recurse. */
interface AuthApi {
    @POST("auth/login") suspend fun login(@Body r: LoginRequest): TokenResponse
    @POST("auth/refresh") suspend fun refresh(@Body r: RefreshRequest): TokenResponse
}

interface ApiService {
    @POST("auth/logout") suspend fun logout(): Response<Unit>

    @GET("sync/changes") suspend fun changes(@Query("since") since: Long): SyncPayload

    // Write endpoints return Response<T> so the sync engine can classify HTTP status codes (409 = already stored, etc.).
    @POST("measurements") suspend fun createMeasurement(@Body b: MeasurementCreate): Response<MeasurementDto>
    @POST("measurements/{id}/void") suspend fun voidMeasurement(@Path("id") id: String, @Body b: VoidRequest): Response<MeasurementDto>
    @POST("measurements/{id}/comments") suspend fun addComment(@Path("id") id: String, @Body b: CommentCreate): Response<CommentDto>
    @POST("incidents") suspend fun createIncident(@Body b: IncidentCreate): Response<IncidentDto>
    @POST("incidents/{id}/status") suspend fun changeIncidentStatus(@Path("id") id: String, @Body b: IncidentStatusChange): Response<IncidentDto>

    // Catalog administration (online only)
    @POST("catalog/clients") suspend fun saveClient(@Body b: ClientDto): ClientDto
    @POST("catalog/sites") suspend fun saveSite(@Body b: SiteDto): SiteDto
    @POST("catalog/locations") suspend fun saveLocation(@Body b: LocationDto): LocationDto
    @POST("catalog/specs") suspend fun saveSpec(@Body b: SpecDto): SpecDto
    @POST("catalog/kpis") suspend fun saveKpi(@Body b: KpiDto): KpiDto
    @POST("catalog/slas") suspend fun saveSla(@Body b: SlaDto): SlaDto
    @POST("slas/{id}/revisions") suspend fun addSlaRevision(@Path("id") id: Long, @Body b: SlaHistoryDto): SlaHistoryDto
}
