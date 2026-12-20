package com.smartagrocare.ai.data

import android.content.Context
import android.graphics.Bitmap
import com.smartagrocare.ai.data.db.AdvisoryRecord
import com.smartagrocare.ai.data.db.AppDatabase
import com.smartagrocare.ai.data.db.ScanRecord
import com.smartagrocare.ai.data.db.SensorReading
import com.smartagrocare.ai.engine.ImagePreprocessor
import com.smartagrocare.ai.engine.ScoredPrediction
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

class ScanRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = AppDatabase.get(appContext)
    private val scanDao = db.scanDao()
    private val advisoryDao = db.advisoryDao()
    private val sensorDao = db.sensorDao()

    val scans: Flow<List<ScanRecord>> = scanDao.all()

    /**
     * Saves the photo, a 256x256 thumbnail (under 20 KB), the SHA-256 hash, and the scan record.
     * Safe to call from a background thread.
     */
    suspend fun saveScan(
        bitmap: Bitmap,
        predictions: List<ScoredPrediction>,
        isDemo: Boolean,
        timestamp: Long = System.currentTimeMillis(),
    ): Long {
        val top = predictions.first()
        val scansDir = File(appContext.filesDir, "scans").apply { mkdirs() }

        // Full photo (max 1024 px side, JPEG)
        val photoFile = File(scansDir, "photo_$timestamp.jpg")
        val photoBytes = compressJpeg(bitmap, 85)
        photoFile.writeBytes(photoBytes)
        val hash = sha256(photoBytes)

        // 256x256 thumbnail, under 20 KB
        val thumbFile = File(scansDir, "thumb_$timestamp.jpg")
        val thumbBitmap = ImagePreprocessor.centerCropSquare(bitmap, 256)
        var quality = 75
        var thumbBytes = compressJpeg(thumbBitmap, quality)
        while (thumbBytes.size > 20 * 1024 && quality > 30) {
            quality -= 10
            thumbBytes = compressJpeg(thumbBitmap, quality)
        }
        thumbFile.writeBytes(thumbBytes)

        val json = JSONArray()
        predictions.take(3).forEach { p ->
            json.put(
                JSONObject()
                    .put("label", p.label)
                    .put("confidence", p.confidence.toDouble())
                    .put("cropEn", p.info.crop.en)
                    .put("cropHi", p.info.crop.hi)
                    .put("diseaseEn", p.info.disease.en)
                    .put("diseaseHi", p.info.disease.hi)
            )
        }

        val record = ScanRecord(
            label = top.label,
            cropEn = top.info.crop.en,
            cropHi = top.info.crop.hi,
            diseaseEn = top.info.disease.en,
            diseaseHi = top.info.disease.hi,
            confidence = top.confidence,
            isDemo = isDemo,
            photoPath = photoFile.absolutePath,
            thumbPath = thumbFile.absolutePath,
            sha256 = hash,
            topPredictionsJson = json.toString(),
            timestamp = timestamp,
        )
        return scanDao.insert(record)
    }

    suspend fun saveAdvisory(scanId: Long, languageTag: String, text: String): Long {
        return advisoryDao.insert(
            AdvisoryRecord(
                scanId = scanId,
                languageTag = languageTag,
                text = text,
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun advisoryFor(scanId: Long): AdvisoryRecord? = advisoryDao.forScan(scanId)

    /** Saves the advisory, or updates the saved text when the content changed. */
    suspend fun saveAdvisoryIfMissing(scanId: Long, languageTag: String, text: String): Long? {
        val existing = advisoryDao.forScanLang(scanId, languageTag)
        if (existing != null) {
            if (existing.text != text) advisoryDao.updateText(existing.id, text)
            return existing.id
        }
        return saveAdvisory(scanId, languageTag, text)
    }

    /** Saves the current soil reading (not tied to a scan yet). */
    suspend fun saveSensorReading(reading: SensorReading): Long =
        sensorDao.insert(reading.copy(scanId = null, source = "manual"))

    fun latestSensorReading(): Flow<SensorReading?> = sensorDao.latest()

    suspend fun latestSensorOnce(): SensorReading? = sensorDao.latestOnce()

    /** Copies the current soil reading onto a saved scan. */
    suspend fun attachSensorToScan(scanId: Long): SensorReading? {
        val latest = sensorDao.latestOnce() ?: return null
        val copy = latest.copy(id = 0, scanId = scanId, createdAt = System.currentTimeMillis())
        sensorDao.insert(copy)
        return copy
    }

    suspend fun sensorFor(scanId: Long): SensorReading? = sensorDao.forScan(scanId)

    suspend fun scanById(id: Long): ScanRecord? = scanDao.byId(id)

    suspend fun deleteScan(record: ScanRecord) {
        try {
            File(record.photoPath).delete()
            File(record.thumbPath).delete()
        } catch (_: Throwable) {
        }
        advisoryDao.deleteForScan(record.id)
        sensorDao.deleteForScan(record.id)
        scanDao.delete(record)
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
