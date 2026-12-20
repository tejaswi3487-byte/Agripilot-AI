package com.smartagrocare.ai.engine

import android.content.Context
import android.graphics.Bitmap
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

data class LocalizedText(val en: String, val hi: String) {
    fun get(languageTag: String): String = if (languageTag.startsWith("hi")) hi else en
}

data class DiseaseInfo(
    val label: String,
    val crop: LocalizedText,
    val disease: LocalizedText,
    val symptoms: LocalizedText,
    val severity: String,
)

const val MODEL_ASSET = "mobilenetv3_int8.tflite"

data class RawPrediction(val label: String, val confidence: Float)

interface Detector {
    /** True when the app runs without a real model file (demo mode). */
    val isDemo: Boolean
    fun detect(bitmap: Bitmap): List<RawPrediction>
    fun close() {}
}

/** Loads diseases.json from assets. Works without any model file. */
object DiseaseLibrary {
    private var entries: Map<String, DiseaseInfo>? = null
    private val fallback = DiseaseInfo(
        label = "",
        crop = LocalizedText("Unknown", "अज्ञात"),
        disease = LocalizedText("Unknown", "अज्ञात"),
        symptoms = LocalizedText("", ""),
        severity = "low",
    )

    @Synchronized
    fun load(context: Context) {
        if (entries != null) return
        val map = HashMap<String, DiseaseInfo>()
        try {
            val text = context.assets.open("diseases.json").bufferedReader().use { it.readText() }
            val array = JSONObject(text).getJSONArray("entries")
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val label = o.getString("label")
                val crop = o.getJSONObject("crop")
                val disease = o.getJSONObject("disease")
                val symptoms = o.optJSONObject("symptoms")
                map[label] = DiseaseInfo(
                    label = label,
                    crop = LocalizedText(crop.optString("en", label), crop.optString("hi", crop.optString("en", label))),
                    disease = LocalizedText(disease.optString("en", label), disease.optString("hi", disease.optString("en", label))),
                    symptoms = LocalizedText(
                        symptoms?.optString("en", "") ?: "",
                        symptoms?.optString("hi", symptoms?.optString("en", "") ?: "") ?: "",
                    ),
                    severity = o.optString("severity", "low"),
                )
            }
        } catch (_: Throwable) {
            // Keep empty map; fallback info is used.
        }
        entries = map
    }

    fun all(): List<DiseaseInfo> = entries?.values?.toList() ?: emptyList()

    fun find(label: String): DiseaseInfo {
        entries?.get(label)?.let { return it }
        val pretty = label.replace("___", " - ").replace("_", " ")
        return fallback.copy(label = label, disease = LocalizedText(pretty, pretty))
    }
}

/**
 * Demo detector: used when no .tflite model is in assets.
 * It gives a stable top-3 from simple leaf color checks, so the full flow can be shown.
 */
class StubDetector : Detector {
    override val isDemo: Boolean = true

    override fun detect(bitmap: Bitmap): List<RawPrediction> {
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        val stepX = max(1, bitmap.width / 24)
        val stepY = max(1, bitmap.height / 24)
        var y = stepY / 2
        while (y < bitmap.height) {
            var x = stepX / 2
            while (x < bitmap.width) {
                val p = bitmap.getPixel(x, y)
                r += (p shr 16) and 0xFF
                g += (p shr 8) and 0xFF
                b += p and 0xFF
                n++
                x += stepX
            }
            y += stepY
        }
        val avgR = if (n > 0) r.toFloat() / n else 0f
        val avgG = if (n > 0) g.toFloat() / n else 0f
        val avgB = if (n > 0) b.toFloat() / n else 0f
        val greenish = avgG > avgR * 1.08f && avgG > avgB * 1.08f
        val sunlit = avgG > 110f

        val preds = if (greenish && sunlit) {
            listOf(
                RawPrediction("Tomato___healthy", 0.82f),
                RawPrediction("Tomato___Early_blight", 0.11f),
                RawPrediction("Tomato___Bacterial_spot", 0.07f),
            )
        } else {
            listOf(
                RawPrediction("Tomato___Late_blight", 0.78f),
                RawPrediction("Tomato___Early_blight", 0.14f),
                RawPrediction("Potato___Late_blight", 0.08f),
            )
        }
        return preds
    }
}

/** On-device LiteRT detector. Model asset: assets/mobilenetv3_int8.tflite */
class TfLiteDetector(context: Context, modelAsset: String = MODEL_ASSET) : Detector {
    override val isDemo: Boolean = false

    private val interpreter: Interpreter
    private val labels: List<String>
    private val inputSize: Int

    init {
        val bytes = context.assets.open(modelAsset).use { it.readBytes() }
        val modelBuffer = ByteBuffer.allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())
            .apply {
                put(bytes)
                rewind()
            }
        val options = Interpreter.Options().apply {
            numThreads = 2
            setUseXNNPACK(true)
        }
        interpreter = Interpreter(modelBuffer, options)
        labels = context.assets.open("labels.txt").bufferedReader().use { reader ->
            reader.readLines().map { it.trim() }.filter { it.isNotEmpty() }
        }
        val shape = interpreter.getInputTensor(0).shape() // [1, H, W, 3]
        inputSize = if (shape.size >= 3 && shape[1] > 0) shape[1] else ImagePreprocessor.INPUT_SIZE
    }

    override fun detect(bitmap: Bitmap): List<RawPrediction> {
        val outputSize = interpreter.getOutputTensor(0).shape().last().coerceAtLeast(labels.size.coerceAtLeast(1))
        val output = Array(1) { FloatArray(max(labels.size, outputSize)) }
        interpreter.run(ImagePreprocessor.toInputBuffer(bitmap, inputSize), output)
        val values = output[0].copyOf(labels.size.coerceAtMost(output[0].size))
        val probs = toProbabilities(values)
        return probs.indices
            .sortedByDescending { probs[it] }
            .take(3)
            .map { RawPrediction(labels.getOrElse(it) { "class_$it" }, probs[it]) }
    }

    override fun close() {
        interpreter.close()
    }

    /** Applies softmax only when the output is not already a probability vector. */
    private fun toProbabilities(values: FloatArray): FloatArray {
        if (values.isEmpty()) return values
        val sum = values.sum()
        val minV = values.min()
        val maxV = values.max()
        val looksLikeProbs = minV >= 0f && maxV <= 1.0001f && sum > 0.98f && sum < 1.02f
        if (looksLikeProbs) return values
        val m = maxV.toDouble()
        val exps = DoubleArray(values.size) { exp(values[it].toDouble() - m) }
        val total = exps.sum().coerceAtLeast(1e-9)
        return FloatArray(values.size) { (exps[it] / total).toFloat() }
    }
}

object DetectorProvider {

    fun hasModel(context: Context): Boolean = try {
        context.assets.open(MODEL_ASSET).use { true }
    } catch (_: Throwable) {
        false
    }

    /** Uses the real LiteRT model when present. [forceDemo] (Settings, Demo mode) always uses the stub. */
    fun create(context: Context, forceDemo: Boolean = false): Detector {
        if (forceDemo || !hasModel(context)) return StubDetector()
        return try {
            TfLiteDetector(context)
        } catch (_: Throwable) {
            StubDetector()
        }
    }
}

data class ScoredPrediction(
    val label: String,
    val confidence: Float,
    val info: DiseaseInfo,
)

fun confidenceLevel(confidence: Float): ConfidenceLevel = when {
    confidence >= 0.70f -> ConfidenceLevel.HIGH
    confidence >= 0.40f -> ConfidenceLevel.MEDIUM
    else -> ConfidenceLevel.LOW
}

enum class ConfidenceLevel { HIGH, MEDIUM, LOW }

@Suppress("unused")
private fun clamp01(v: Float) = min(1f, max(0f, v))
