package com.wurknow.kiosk.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PunchDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(punch: PunchEntity)

    @Query("SELECT * FROM punches WHERE syncState = 'WAITING' ORDER BY tabletTimeUtc ASC LIMIT :limit")
    suspend fun waiting(limit: Int): List<PunchEntity>

    @Query("UPDATE punches SET syncState = 'SYNCED', syncedAtUtc = :at, lastError = NULL WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>, at: Long)

    @Query("UPDATE punches SET syncState = 'NEEDS_REVIEW', lastError = :reason WHERE id = :id")
    suspend fun markNeedsReview(id: String, reason: String)

    @Query("UPDATE punches SET attempts = attempts + 1, lastError = :error WHERE id IN (:ids)")
    suspend fun recordFailure(ids: List<String>, error: String)

    @Query("SELECT COUNT(*) FROM punches WHERE syncState = 'WAITING'")
    fun observeWaitingCount(): Flow<Int>

    @Query("SELECT * FROM punches ORDER BY tabletTimeUtc DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<PunchEntity>>

    @Query("SELECT * FROM punches WHERE employeeId = :employeeId ORDER BY tabletTimeUtc DESC LIMIT 1")
    suspend fun lastFor(employeeId: String): PunchEntity?

    @Query("SELECT * FROM punches WHERE employeeId = :employeeId AND tabletTimeUtc >= :since ORDER BY tabletTimeUtc ASC")
    fun observeSince(employeeId: String, since: Long): Flow<List<PunchEntity>>

    /** Synced punches are kept 7 days for Punch Details, then purged. Waiting punches are never purged. */
    @Query("DELETE FROM punches WHERE syncState = 'SYNCED' AND syncedAtUtc < :before")
    suspend fun purgeSynced(before: Long)

    @Query("DELETE FROM punches")
    suspend fun wipe()
}

@Dao
interface EmployeeDao {
    @Query("SELECT * FROM employees WHERE facilityId = :facilityId AND pinHash = :pinHash LIMIT 1")
    suspend fun byPinHash(facilityId: String, pinHash: String): EmployeeEntity?

    @Query("DELETE FROM employees WHERE facilityId = :facilityId")
    suspend fun deleteFacility(facilityId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(employees: List<EmployeeEntity>)

    @Transaction
    suspend fun replaceFacility(facilityId: String, employees: List<EmployeeEntity>) {
        deleteFacility(facilityId)
        insertAll(employees)
    }

    @Query("DELETE FROM employees")
    suspend fun wipe()
}

@Dao
interface OptionDao {
    @Query("SELECT value FROM options WHERE facilityId = :facilityId AND field = :field ORDER BY sort, value")
    suspend fun values(facilityId: String, field: String): List<String>

    @Query("DELETE FROM options WHERE facilityId = :facilityId")
    suspend fun deleteFacility(facilityId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(options: List<OptionEntity>)

    @Transaction
    suspend fun replaceFacility(facilityId: String, options: List<OptionEntity>) {
        deleteFacility(facilityId)
        insertAll(options)
    }

    @Query("DELETE FROM options")
    suspend fun wipe()
}
