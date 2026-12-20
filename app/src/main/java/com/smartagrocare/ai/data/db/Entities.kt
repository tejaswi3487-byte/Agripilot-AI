package com.smartagrocare.ai.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_records")
data class ScanRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val cropEn: String,
    val cropHi: String,
    val diseaseEn: String,
    val diseaseHi: String,
    val confidence: Float,
    val isDemo: Boolean,
    val photoPath: String,
    val thumbPath: String,
    val sha256: String,
    val topPredictionsJson: String,
    val timestamp: Long,
)

@Entity(tableName = "advisory_records")
data class AdvisoryRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scanId: Long,
    val languageTag: String,
    val text: String,
    val createdAt: Long,
)

@Entity(tableName = "sensor_readings")
data class SensorReading(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scanId: Long?,
    val ph: Float? = null,
    val nitrogen: Float? = null,
    val phosphorus: Float? = null,
    val potassium: Float? = null,
    val moisture: Float? = null,
    val source: String = "manual",
    val createdAt: Long = System.currentTimeMillis(),
)
