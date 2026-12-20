package com.smartagrocare.ai.engine

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.smartagrocare.ai.R
import com.smartagrocare.ai.data.db.ScanRecord
import com.smartagrocare.ai.data.db.SensorReading
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    /** Creates a multi-page PDF report in filesDir/reports and returns the file. */
    fun export(
        context: Context,
        scan: ScanRecord,
        advisoryText: String,
        sensor: SensorReading?,
        languageTag: String,
    ): File {
        val isHindi = languageTag.startsWith("hi")
        val doc = PdfDocument()
        val paint = Paint().apply { isAntiAlias = true }
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN + 20f
        val maxWidth = PAGE_WIDTH - 2 * MARGIN

        fun newPage() {
            doc.finishPage(page)
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN + 20f
        }

        fun drawText(text: String, size: Float, bold: Boolean, color: Int, gap: Float = 6f) {
            paint.textSize = size
            paint.typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
            paint.color = color
            for (rawLine in text.split("\n")) {
                if (rawLine.isEmpty()) {
                    y += size * 0.7f
                    continue
                }
                var line = rawLine
                while (line.isNotEmpty()) {
                    val count = paint.breakText(line, true, maxWidth, null).coerceAtLeast(1)
                    val part = line.substring(0, count)
                    if (y > PAGE_HEIGHT - MARGIN - 16f) newPage()
                    canvas.drawText(part, MARGIN, y, paint)
                    y += size * 1.4f
                    line = line.substring(part.length)
                }
            }
            y += gap
        }

        val primary = Color.rgb(27, 94, 32)
        val dark = Color.rgb(26, 28, 26)
        val grey = Color.rgb(90, 96, 90)

        drawText(context.getString(R.string.app_name), 22f, true, primary, 4f)
        drawText(context.getString(R.string.detail_title), 12f, false, grey, 12f)

        val crop = if (isHindi) scan.cropHi else scan.cropEn
        val disease = if (isHindi) scan.diseaseHi else scan.diseaseEn
        drawText("$crop · $disease", 18f, true, dark, 2f)
        drawText("${scan.cropEn} · ${scan.diseaseEn}", 11f, false, grey, 10f)

        val dateText = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.forLanguageTag(languageTag))
            .format(Date(scan.timestamp))
        val level = confidenceLevel(scan.confidence)
        val word = when (level) {
            ConfidenceLevel.HIGH -> context.getString(R.string.confidence_good)
            ConfidenceLevel.MEDIUM -> context.getString(R.string.confidence_medium)
            ConfidenceLevel.LOW -> context.getString(R.string.confidence_low)
        }
        val confidenceLine = "${context.getString(R.string.confidence_label)}: $word · ${(scan.confidence * 100).toInt()}%"
        drawText(dateText, 11f, false, dark, 2f)
        drawText(confidenceLine + if (scan.isDemo) " · ${context.getString(R.string.demo_mode)}" else "", 11f, false, dark, 10f)

        if (sensor != null) {
            val parts = ArrayList<String>()
            sensor.ph?.let { parts.add("${context.getString(R.string.soil_ph_short)} ${formatValue(it)}") }
            sensor.nitrogen?.let { parts.add("${context.getString(R.string.soil_n_short)} ${formatValue(it)}") }
            sensor.phosphorus?.let { parts.add("${context.getString(R.string.soil_p_short)} ${formatValue(it)}") }
            sensor.potassium?.let { parts.add("${context.getString(R.string.soil_k_short)} ${formatValue(it)}") }
            sensor.moisture?.let { parts.add("${context.getString(R.string.soil_moisture_short)} ${formatValue(it)}%") }
            if (parts.isNotEmpty()) {
                drawText("${context.getString(R.string.soil_data)}: ${parts.joinToString(" · ")}", 11f, true, dark, 10f)
            }
        }

        drawText(context.getString(R.string.advisory_title), 15f, true, primary, 4f)
        if (advisoryText.isNotBlank()) {
            drawText(advisoryText, 11f, false, dark, 12f)
        }

        drawText("${context.getString(R.string.sha256_label)}:", 10f, true, grey, 2f)
        drawText(scan.sha256, 9f, false, grey, 12f)
        drawText(context.getString(R.string.disclaimer), 9f, false, grey, 0f)

        doc.finishPage(page)
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val file = File(dir, "scan_${scan.id}.pdf")
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }

    private fun formatValue(v: Float): String =
        if (v == v.toLong().toFloat()) v.toLong().toString() else "%.1f".format(v)
}
