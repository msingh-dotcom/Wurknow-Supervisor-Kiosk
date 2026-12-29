package com.wurknow.kiosk.data.net

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Kiosk endpoints as proposed in the requirements doc. Names and shapes are proposals:
 * confirm them with the WurkNow backend team before release.
 */
interface KioskApi {
    @POST("kiosk/auth")
    suspend fun auth(@Body body: AuthRequest): AuthResponse

    @GET("kiosk/facilities")
    suspend fun facilities(): List<FacilityDto>

    @GET("kiosk/facilities/{id}/snapshot")
    suspend fun snapshot(@Path("id") facilityId: String): SnapshotDto

    @POST("kiosk/punches")
    suspend fun upload(@Body body: PunchBatch): PunchBatchResult

    @POST("kiosk/devices/{id}/heartbeat")
    suspend fun heartbeat(@Path("id") deviceId: String, @Body body: HeartbeatDto)
}

@Serializable data class AuthRequest(val login: String, val password: String, val deviceId: String)

@Serializable data class AuthResponse(val token: String, val supervisorName: String, val clientName: String)

@Serializable data class FacilityDto(val id: String, val name: String, val city: String)

/** Everything the kiosk needs to work offline for one facility. */
@Serializable
data class SnapshotDto(
    val facilityId: String,
    /** Facility-wide salt; each employee's pinHash = PBKDF2(pin, pinSalt). PINs are unique within a facility. */
    val pinSalt: String,
    val employees: List<EmployeeDto>,
    val departments: List<String>,
    val positions: List<String>,
    val clients: List<String>,
    val supervisors: List<String>,
    val workOrders: List<String>,
    val allowTypedWorkOrders: Boolean = true,
)

@Serializable
data class EmployeeDto(
    val id: String,
    val firstName: String,
    val lastName: String,
    val department: String,
    val pinHash: String,
    val position: String,
    val client: String,
    val supervisor: String,
    val workOrder: String,
)

@Serializable data class PunchBatch(val deviceId: String, val punches: List<PunchDto>)

@Serializable
data class PunchDto(
    val id: String,
    val employeeId: String,
    val facilityId: String,
    val action: String,
    val department: String,
    val position: String,
    val client: String,
    val supervisor: String,
    val workOrder: String,
    val workOrderTyped: Boolean,
    val tabletTimeUtc: Long,
    val timeZone: String,
    val uptimeMs: Long,
)

@Serializable
data class PunchBatchResult(
    val accepted: List<String> = emptyList(),
    val duplicates: List<String> = emptyList(),
    val rejected: List<Rejection> = emptyList(),
)

@Serializable data class Rejection(val id: String, val reason: String)

@Serializable
data class HeartbeatDto(
    val appVersion: String,
    val waiting: Int,
    val batteryPercent: Int,
    val clockOffsetMs: Long?,
)
