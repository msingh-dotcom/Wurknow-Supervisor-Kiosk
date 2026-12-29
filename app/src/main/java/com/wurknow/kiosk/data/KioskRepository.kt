package com.wurknow.kiosk.data

import android.os.SystemClock
import com.wurknow.kiosk.data.db.EmployeeEntity
import com.wurknow.kiosk.data.db.KioskDatabase
import com.wurknow.kiosk.data.db.OptionEntity
import com.wurknow.kiosk.data.db.PunchAction
import com.wurknow.kiosk.data.db.PunchEntity
import com.wurknow.kiosk.data.net.AuthRequest
import com.wurknow.kiosk.data.net.FacilityDto
import com.wurknow.kiosk.data.net.KioskApi
import com.wurknow.kiosk.data.net.PunchBatch
import com.wurknow.kiosk.data.net.PunchDto
import com.wurknow.kiosk.security.PinHasher
import kotlinx.coroutines.flow.Flow
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.TimeUnit

/** The fields an employee confirms before each punch. */
data class PunchFields(
    val department: String,
    val position: String,
    val client: String,
    val supervisor: String,
    val workOrder: String,
    val workOrderTyped: Boolean = false,
)

enum class Field(val key: String, val label: String) {
    DEPARTMENT("department", "Department"),
    POSITION("position", "Position"),
    CLIENT("client", "Client"),
    SUPERVISOR("supervisor", "Supervisor"),
    WORK_ORDER("workOrder", "Work Order"),
}

sealed interface SyncOutcome {
    data class Done(val sent: Int, val needsReview: Int) : SyncOutcome
    data class Failed(val error: String) : SyncOutcome
    data object NothingToSend : SyncOutcome
}

class KioskRepository(
    private val db: KioskDatabase,
    private val api: KioskApi,
    val session: SessionStore,
) {
    // ---- Supervisor (needs a connection the first time) ----

    suspend fun supervisorSignIn(login: String, password: String): Result<Unit> = runCatching {
        val res = api.auth(AuthRequest(login.trim(), password, session.deviceId))
        session.token = res.token
        session.supervisorName = res.supervisorName
        val salt = PinHasher.newSalt()
        session.supervisorSecretSalt = salt
        session.supervisorSecretHash = PinHasher.hash(password, salt)
    }

    suspend fun facilities(): Result<List<FacilityDto>> = runCatching { api.facilities() }

    /** Downloads employees and choices for the facility, so the kiosk can work offline afterwards. */
    suspend fun startKiosk(facility: FacilityDto): Result<Unit> = runCatching {
        val snap = api.snapshot(facility.id)
        db.employees().replaceFacility(facility.id, snap.employees.map {
            EmployeeEntity(
                id = it.id, facilityId = facility.id, firstName = it.firstName, lastName = it.lastName,
                department = it.department, pinHash = it.pinHash, defaultPosition = it.position,
                defaultClient = it.client, defaultSupervisor = it.supervisor, defaultWorkOrder = it.workOrder,
            )
        })
        val options = buildList {
            fun add(field: Field, values: List<String>) =
                values.forEachIndexed { i, v -> add(OptionEntity(facility.id, field.key, v, i)) }
            add(Field.DEPARTMENT, snap.departments)
            add(Field.POSITION, snap.positions)
            add(Field.CLIENT, snap.clients)
            add(Field.SUPERVISOR, snap.supervisors)
            add(Field.WORK_ORDER, snap.workOrders)
        }
        db.options().replaceFacility(facility.id, options)
        session.pinSalt = snap.pinSalt
        session.allowTypedWorkOrders = snap.allowTypedWorkOrders
        session.facilityId = facility.id
        session.facilityName = facility.name
    }

    /** Works offline: checks against the hash saved at sign-in. */
    fun checkSupervisorPassword(password: String): Boolean {
        val salt = session.supervisorSecretSalt ?: return false
        val hash = session.supervisorSecretHash ?: return false
        return PinHasher.matches(password, salt, hash)
    }

    fun exitKiosk() = session.signOut()

    // ---- Employee (works offline) ----

    suspend fun findByPin(pin: String): EmployeeEntity? {
        val facility = session.facilityId ?: return null
        val salt = session.pinSalt ?: return null
        return db.employees().byPinHash(facility, PinHasher.hash(pin, salt))
    }

    suspend fun options(field: Field): List<String> =
        db.options().values(session.facilityId.orEmpty(), field.key)

    suspend fun lastPunch(employeeId: String): PunchEntity? = db.punches().lastFor(employeeId)

    /** Starting values for the confirm card: the last punch's choices, or the employee's assignment. */
    suspend fun defaultFields(employee: EmployeeEntity): PunchFields {
        val last = lastPunch(employee.id)
        return if (last != null) {
            PunchFields(last.department, last.position, last.client, last.supervisor, last.workOrder, last.workOrderTyped)
        } else {
            PunchFields(employee.department, employee.defaultPosition, employee.defaultClient,
                employee.defaultSupervisor, employee.defaultWorkOrder)
        }
    }

    /** Saves the punch on the tablet. This never needs a connection. */
    suspend fun savePunch(employee: EmployeeEntity, action: PunchAction, fields: PunchFields): PunchEntity {
        val punch = PunchEntity(
            id = UUID.randomUUID().toString(),
            employeeId = employee.id,
            employeeName = employee.fullName,
            facilityId = session.facilityId.orEmpty(),
            deviceId = session.deviceId,
            action = action,
            department = fields.department,
            position = fields.position,
            client = fields.client,
            supervisor = fields.supervisor,
            workOrder = fields.workOrder,
            workOrderTyped = fields.workOrderTyped,
            tabletTimeUtc = System.currentTimeMillis(),
            timeZone = ZoneId.systemDefault().id,
            uptimeMs = SystemClock.elapsedRealtime(),
        )
        db.punches().insert(punch)
        return punch
    }

    fun waitingCount(): Flow<Int> = db.punches().observeWaitingCount()
    fun recentPunches(limit: Int = 50): Flow<List<PunchEntity>> = db.punches().observeRecent(limit)
    fun punchesSince(employeeId: String, since: Long): Flow<List<PunchEntity>> =
        db.punches().observeSince(employeeId, since)

    // ---- Sync ----

    /** Sends waiting punches oldest first, in batches of 100. Safe to repeat: the server de-duplicates by id. */
    suspend fun syncOnce(): SyncOutcome {
        var sent = 0
        var review = 0
        while (true) {
            val batch = db.punches().waiting(BATCH_SIZE)
            if (batch.isEmpty()) break
            val result = try {
                api.upload(PunchBatch(session.deviceId, batch.map { it.toDto() }))
            } catch (e: Exception) {
                db.punches().recordFailure(batch.map { it.id }, e.message ?: e.javaClass.simpleName)
                return if (sent == 0 && review == 0) SyncOutcome.Failed(e.message ?: "Connection problem")
                else SyncOutcome.Done(sent, review)
            }
            val ok = result.accepted + result.duplicates
            if (ok.isNotEmpty()) db.punches().markSynced(ok, System.currentTimeMillis())
            result.rejected.forEach { db.punches().markNeedsReview(it.id, it.reason) }
            sent += ok.size
            review += result.rejected.size
            // A server that answers but handles none of the batch would loop forever: stop and retry later.
            val handled = ok.size + result.rejected.size
            if (handled == 0) {
                db.punches().recordFailure(batch.map { it.id }, "Server did not acknowledge the batch")
                return SyncOutcome.Failed("Server did not acknowledge the batch")
            }
            if (batch.size < BATCH_SIZE) break
        }
        session.lastSyncUtc = System.currentTimeMillis()
        db.punches().purgeSynced(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(KEEP_SYNCED_DAYS))
        return if (sent == 0 && review == 0) SyncOutcome.NothingToSend else SyncOutcome.Done(sent, review)
    }

    private fun PunchEntity.toDto() = PunchDto(
        id = id, employeeId = employeeId, facilityId = facilityId, action = action.name,
        department = department, position = position, client = client, supervisor = supervisor,
        workOrder = workOrder, workOrderTyped = workOrderTyped, tabletTimeUtc = tabletTimeUtc,
        timeZone = timeZone, uptimeMs = uptimeMs,
    )

    companion object {
        const val BATCH_SIZE = 100
        const val KEEP_SYNCED_DAYS = 7L
    }
}
