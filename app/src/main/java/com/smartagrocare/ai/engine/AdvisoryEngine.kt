package com.smartagrocare.ai.engine

import android.content.Context
import com.smartagrocare.ai.data.db.ScanRecord
import com.smartagrocare.ai.data.db.SensorReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject

/** One block of the advisory. */
data class AdvisorySection(val title: String, val body: String)

/** A ready advisory in one language, plus the full text used for TTS and saving. */
data class Advisory(
    val sections: List<AdvisorySection>,
    val fullText: String,
    val organicText: String,
    val chemicalText: String,
    val preventionText: String,
    val isHindi: Boolean,
)

enum class QuestionChip { DOSE, ORGANIC, NEXT_CROP }

/** Optional LLM hook. The app works fully without any LLM. */
interface LlmEngine {
    fun stream(prompt: String): Flow<String>
}

/** Streams a canned answer. Used only for tests and demos without a real model. */
class FakeLlmEngine : LlmEngine {
    override fun stream(prompt: String): Flow<String> = flow {
        emit("ऑफ़लाइन सलाह: ")
        emit("पत्ती की फोटो और लक्षण देखें। ")
        emit("दवा की मात्रा KVK से पूछें।")
    }
}

/** Skeleton for a llama.cpp engine. No model is bundled, so the template engine is used. */
class LlamaEngine(private val modelPath: String) : LlmEngine {
    val isAvailable: Boolean get() = modelPath.isNotEmpty()
    override fun stream(prompt: String): Flow<String> = flow {
        // Not enabled in this build. Template advisories are always available offline.
    }
}

object AdvisoryEngine {

    private var data: JSONObject? = null

    @Synchronized
    private fun loadData(context: Context): JSONObject {
        data?.let { return it }
        val parsed = try {
            val text = context.assets.open("advisories.json").bufferedReader().use { it.readText() }
            JSONObject(text)
        } catch (_: Throwable) {
            JSONObject()
        }
        data = parsed
        return parsed
    }

    private fun entryFor(context: Context, label: String): JSONObject {
        val root = loadData(context)
        val entries = root.optJSONObject("entries")
        return entries?.optJSONObject(label) ?: root.optJSONObject("fallback") ?: JSONObject()
    }

    private fun localizedArray(obj: JSONObject?, lang: String): List<String> {
        if (obj == null) return emptyList()
        val key = if (lang.startsWith("hi")) "hi" else "en"
        val primary = obj.optJSONArray(key) ?: obj.optJSONArray("en") ?: return emptyList()
        return arrayToText(primary)
    }

    private fun localizedString(obj: JSONObject?, lang: String): String {
        if (obj == null) return ""
        val key = if (lang.startsWith("hi")) "hi" else "en"
        val fallback = obj.optString("en", "")
        return obj.optString(key, fallback).ifEmpty { fallback }
    }

    private fun arrayToText(array: JSONArray): List<String> {
        val list = ArrayList<String>()
        for (i in 0 until array.length()) {
            val s = array.optString(i, "")
            if (s.isNotEmpty()) list.add(s)
        }
        return list
    }

    private fun bullets(lines: List<String>): String = lines.joinToString("\n") { "• $it" }

    private fun fmt(v: Float): String =
        if (v == v.toLong().toFloat()) v.toLong().toString() else "%.1f".format(v)

    private fun soilLine(sensor: SensorReading, isHindi: Boolean): String {
        val parts = ArrayList<String>()
        sensor.ph?.let { parts.add((if (isHindi) "पीएच " else "pH ") + fmt(it)) }
        sensor.nitrogen?.let { parts.add((if (isHindi) "नाइट्रोजन " else "Nitrogen ") + fmt(it)) }
        sensor.phosphorus?.let { parts.add((if (isHindi) "फॉस्फोरस " else "Phosphorus ") + fmt(it)) }
        sensor.potassium?.let { parts.add((if (isHindi) "पोटैशियम " else "Potassium ") + fmt(it)) }
        sensor.moisture?.let { parts.add((if (isHindi) "नमी " else "Moisture ") + fmt(it) + "%") }
        if (parts.isEmpty()) return ""
        val prefix = if (isHindi) "मिट्टी डेटा: " else "Soil data: "
        return prefix + parts.joinToString(" · ")
    }

    private fun soilTip(sensor: SensorReading, isHindi: Boolean): String? {
        val ph = sensor.ph
        val moisture = sensor.moisture
        return when {
            ph != null && ph < 6.0f -> if (isHindi) "मिट्टी तेज़ाबी है; सुधार की सलाह KVK से लें।"
            else "Soil is acidic. Ask your KVK for the right correction."
            ph != null && ph > 8.0f -> if (isHindi) "मिट्टी क्षारीय है; सुधार की सलाह KVK से लें।"
            else "Soil is alkaline. Ask your KVK for the right correction."
            moisture != null && moisture < 25f -> if (isHindi) "नमी कम है; समय पर सिंचाई करें।"
            else "Moisture is low. Irrigate in time."
            moisture != null && moisture > 70f -> if (isHindi) "नमी ज्यादा है; खेत में पानी जमा न होने दें।"
            else "Moisture is high. Do not let water stand in the field."
            sensor.nitrogen != null || sensor.phosphorus != null || sensor.potassium != null ->
                if (isHindi) "मिट्टी डेटा देखकर खाद की मात्रा KVK से पुष्टि करें।"
                else "Check the soil values and confirm fertilizer doses with your KVK."
            else -> null
        }
    }

    fun generate(
        context: Context,
        scan: ScanRecord,
        languageTag: String,
        sensor: SensorReading? = null,
    ): Advisory {
        DiseaseLibrary.load(context)
        val isHindi = languageTag.startsWith("hi")
        val entry = entryFor(context, scan.label)
        val crop = if (isHindi) scan.cropHi else scan.cropEn
        val disease = if (isHindi) scan.diseaseHi else scan.diseaseEn
        val symptoms = DiseaseLibrary.find(scan.label).symptoms.get(languageTag)

        val organic = localizedArray(entry.optJSONObject("organic"), languageTag)
        val chemical = localizedArray(entry.optJSONObject("chemical"), languageTag)
        val prevention = localizedArray(entry.optJSONObject("prevention"), languageTag)
        val warning = localizedString(entry.optJSONObject("warning"), languageTag).ifEmpty {
            if (isHindi) "सलाह जानकारी के लिए है। रसायन की मात्रा के लिए कृषि अधिकारी से पूछें।"
            else "Advisory is informational. Ask an agriculture officer for chemical doses."
        }

        val soil = sensor?.let { soilLine(it, isHindi) }.orEmpty()
        val tip = sensor?.let { soilTip(it, isHindi) }
        val problemBody = "$crop · $disease\n$symptoms" + if (soil.isNotEmpty()) "\n$soil" else ""
        val actionLines = listOfNotNull(tip) + organic + chemical
        val actionBody = if (actionLines.isEmpty()) {
            if (isHindi) "इस रोग के लिए तुरंत कोई दवा नहीं चाहिए। नियमित देखभाल जारी रखें।"
            else "No immediate spray is needed for this case. Continue normal care."
        } else bullets(actionLines)
        val preventionBody = if (prevention.isEmpty()) {
            if (isHindi) "हफ्ते में एक बार पत्ते जाँचें और साफ खेती रखें।"
            else "Check leaves once a week and keep the field clean."
        } else bullets(prevention)

        val titles = if (isHindi) {
            listOf("समस्या", "तुरंत उपाय", "रोकथाम", "चेतावनी")
        } else {
            listOf("Problem", "Immediate action", "Prevention", "Warning")
        }
        val sections = listOf(
            AdvisorySection(titles[0], problemBody),
            AdvisorySection(titles[1], actionBody),
            AdvisorySection(titles[2], preventionBody),
            AdvisorySection(titles[3], warning),
        )
        val fullText = sections.joinToString("\n\n") { "${it.title}\n${it.body}" }
        return Advisory(
            sections = sections,
            fullText = fullText,
            organicText = if (organic.isEmpty()) actionBody else bullets(organic),
            chemicalText = if (chemical.isEmpty()) {
                if (isHindi) "इस रोग के लिए दवा की जरूरत नहीं दिखी।" else "No medicine is needed for this case."
            } else bullets(chemical),
            preventionText = preventionBody,
            isHindi = isHindi,
        )
    }

    fun answer(advisory: Advisory, question: QuestionChip): String {
        val hi = advisory.isHindi
        return when (question) {
            QuestionChip.DOSE -> {
                if (hi) {
                    "${advisory.chemicalText}\n\nदवा की मात्रा और दोबारा छिड़काव का अंतर हमेशा कृषि विज्ञान केंद्र (KVK) से पुष्टि करें।"
                } else {
                    "${advisory.chemicalText}\n\nAlways confirm the dose and spray gap with your KVK."
                }
            }
            QuestionChip.ORGANIC -> {
                advisory.organicText
            }
            QuestionChip.NEXT_CROP -> {
                if (hi) {
                    "${advisory.preventionText}\n\nअगली बार प्रतिरोधी किस्म चुनें और फसल चक्र अपनाएँ।"
                } else {
                    "${advisory.preventionText}\n\nNext time choose a resistant variety and follow crop rotation."
                }
            }
        }
    }
}
