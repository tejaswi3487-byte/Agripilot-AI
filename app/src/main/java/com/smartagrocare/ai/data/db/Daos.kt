package com.smartagrocare.ai.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(scan: ScanRecord): Long

    @Query("SELECT * FROM scan_records ORDER BY timestamp DESC")
    fun all(): Flow<List<ScanRecord>>

    @Query("SELECT * FROM scan_records WHERE id = :id")
    suspend fun byId(id: Long): ScanRecord?

    @Delete
    suspend fun delete(scan: ScanRecord)

    @Query("DELETE FROM scan_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM scan_records")
    suspend fun count(): Int
}

@Dao
interface AdvisoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(advisory: AdvisoryRecord): Long

    @Query("SELECT * FROM advisory_records WHERE scanId = :scanId ORDER BY createdAt DESC LIMIT 1")
    suspend fun forScan(scanId: Long): AdvisoryRecord?

    @Query("SELECT * FROM advisory_records WHERE scanId = :scanId AND languageTag = :languageTag ORDER BY createdAt DESC LIMIT 1")
    suspend fun forScanLang(scanId: Long, languageTag: String): AdvisoryRecord?

    @Query("UPDATE advisory_records SET text = :text WHERE id = :id")
    suspend fun updateText(id: Long, text: String)

    @Query("DELETE FROM advisory_records WHERE scanId = :scanId")
    suspend fun deleteForScan(scanId: Long)
}

@Dao
interface SensorDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reading: SensorReading): Long

    @Query("SELECT * FROM sensor_readings WHERE scanId = :scanId ORDER BY createdAt DESC LIMIT 1")
    suspend fun forScan(scanId: Long): SensorReading?

    @Query("SELECT * FROM sensor_readings ORDER BY createdAt DESC LIMIT 1")
    fun latest(): Flow<SensorReading?>

    @Query("SELECT * FROM sensor_readings ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestOnce(): SensorReading?

    @Query("DELETE FROM sensor_readings WHERE scanId = :scanId")
    suspend fun deleteForScan(scanId: Long)
}
