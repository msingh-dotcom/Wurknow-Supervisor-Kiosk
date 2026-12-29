package com.wurknow.kiosk.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PunchAction(val label: String) {
    PUNCH_IN("Punch In"),
    MEAL_START("Meal Start"),
    MEAL_END("Meal End"),
    TRANSFER("Transfer"),
    PUNCH_OUT("Punch Out"),
}

enum class SyncState { WAITING, SYNCED, NEEDS_REVIEW }

/** One punch, written on the tablet first. The id is made here and is the server's de-duplication key. */
@Entity(
    tableName = "punches",
    indices = [Index("syncState"), Index("employeeId", "tabletTimeUtc")],
)
data class PunchEntity(
    @PrimaryKey val id: String,
    val employeeId: String,
    val employeeName: String,
    val facilityId: String,
    val deviceId: String,
    val action: PunchAction,
    val department: String,
    val position: String,
    val client: String,
    val supervisor: String,
    val workOrder: String,
    val workOrderTyped: Boolean,
    val tabletTimeUtc: Long,
    val timeZone: String,
    val uptimeMs: Long,
    val syncState: SyncState = SyncState.WAITING,
    val attempts: Int = 0,
    val lastError: String? = null,
    val syncedAtUtc: Long? = null,
)

/** Employees of the kiosk's facility, from the last snapshot. PINs are stored only as hashes. */
@Entity(
    tableName = "employees",
    indices = [Index(value = ["facilityId", "pinHash"], unique = true)],
)
data class EmployeeEntity(
    @PrimaryKey val id: String,
    val facilityId: String,
    val firstName: String,
    val lastName: String,
    val department: String,
    val pinHash: String,
    val defaultPosition: String,
    val defaultClient: String,
    val defaultSupervisor: String,
    val defaultWorkOrder: String,
) {
    val fullName: String get() = "$firstName $lastName"
    val initials: String get() = "${firstName.take(1)}${lastName.take(1)}".uppercase()
}

/** Choices shown on the confirm card: one row per field and value. */
@Entity(tableName = "options", primaryKeys = ["facilityId", "field", "value"])
data class OptionEntity(
    val facilityId: String,
    val field: String,
    val value: String,
    val sort: Int,
)
