package com.wurknow.kiosk.data.net

import com.wurknow.kiosk.security.PinHasher
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Sample backend so the app runs with no server. Sample PINs: Ryan Tim 1234, Grace Kim 2222,
 * Kevin Osei 3333, Ana Morales 4444. Turn [online] off from Sync status to try offline punching.
 */
object FakeKioskApi : KioskApi {
    @Volatile var online: Boolean = true

    private const val SALT = "demo-facility-salt"
    private val received = mutableSetOf<String>()

    private fun requireOnline() {
        if (!online) throw IOException("Simulated: no connection")
    }

    override suspend fun auth(body: AuthRequest): AuthResponse {
        delay(400); requireOnline()
        if (body.password.isBlank()) throw IllegalArgumentException("Wrong email or password")
        return AuthResponse(token = "demo-token", supervisorName = "Maria Lopez", clientName = "ABC demo client")
    }

    override suspend fun facilities(): List<FacilityDto> {
        delay(300); requireOnline()
        return listOf(
            FacilityDto("riverside", "ABC Riverside Plant", "Riverside, CA"),
            FacilityDto("ontario", "ABC Ontario DC", "Ontario, CA"),
            FacilityDto("fontana", "ABC Fontana Warehouse", "Fontana, CA"),
            FacilityDto("corona", "ABC Corona Kitchen", "Corona, CA"),
            FacilityDto("irvine", "ABC Irvine Hub", "Irvine, CA"),
            FacilityDto("pomona", "ABC Pomona Depot", "Pomona, CA"),
        )
    }

    override suspend fun snapshot(facilityId: String): SnapshotDto {
        delay(500); requireOnline()
        fun emp(id: String, first: String, last: String, dept: String, pin: String, pos: String) = EmployeeDto(
            id = id, firstName = first, lastName = last, department = dept,
            pinHash = PinHasher.hash(pin, SALT), position = pos, client = "ABC demo client",
            supervisor = "Maria Lopez", workOrder = "WO-10421",
        )
        return SnapshotDto(
            facilityId = facilityId,
            pinSalt = SALT,
            employees = listOf(
                emp("e-ryan", "Ryan", "Tim", "qa", "1234", "Packer"),
                emp("e-grace", "Grace", "Kim", "qa", "2222", "Line Lead"),
                emp("e-kevin", "Kevin", "Osei", "Sanitation", "3333", "Loader"),
                emp("e-ana", "Ana", "Morales", "Production", "4444", "Machine Operator"),
            ),
            departments = listOf("qa", "Production", "Shipping", "Receiving", "Sanitation"),
            positions = listOf("Packer", "Machine Operator", "Forklift Driver", "Line Lead", "Assembler", "Picker",
                "Shipping Clerk", "Receiving Clerk", "Quality Inspector", "Sanitation Tech", "Loader"),
            clients = listOf("ABC demo client", "ABC Riverside Plant", "ABC Ontario DC"),
            supervisors = listOf("Maria Lopez", "James Carter", "Priya Nair"),
            workOrders = listOf("WO-10421", "WO-10458", "WO-10502", "WO-10517"),
        )
    }

    override suspend fun upload(body: PunchBatch): PunchBatchResult {
        delay(600); requireOnline()
        val accepted = mutableListOf<String>()
        val duplicates = mutableListOf<String>()
        body.punches.forEach { if (received.add(it.id)) accepted += it.id else duplicates += it.id }
        return PunchBatchResult(accepted = accepted, duplicates = duplicates)
    }

    override suspend fun heartbeat(deviceId: String, body: HeartbeatDto) {
        requireOnline()
    }
}
