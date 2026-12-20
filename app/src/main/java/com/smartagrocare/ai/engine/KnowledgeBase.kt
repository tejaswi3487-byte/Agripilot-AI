package com.smartagrocare.ai.engine

import android.content.Context
import org.json.JSONObject

enum class KnowledgeCategory { CROPS, DISEASES, SCHEMES }

data class KnowledgeEntry(
    val id: String,
    val category: KnowledgeCategory,
    val title: LocalizedText,
    val body: LocalizedText,
    val detail: LocalizedText,
)

/** Offline knowledge base: crops and schemes from assets/knowledge.json, diseases from diseases.json. */
object KnowledgeBase {

    private var cached: List<KnowledgeEntry>? = null

    @Synchronized
    fun load(context: Context): List<KnowledgeEntry> {
        cached?.let { return it }
        DiseaseLibrary.load(context)
        val list = ArrayList<KnowledgeEntry>()

        // Diseases come from the same list the detector uses.
        DiseaseLibrary.all().forEach { info ->
            val sevEn = when (info.severity) {
                "high" -> "High"
                "medium" -> "Medium"
                else -> "Low"
            }
            val sevHi = when (info.severity) {
                "high" -> "ज्यादा"
                "medium" -> "मध्यम"
                else -> "कम"
            }
            list.add(
                KnowledgeEntry(
                    id = "disease_${info.label}",
                    category = KnowledgeCategory.DISEASES,
                    title = LocalizedText("${info.crop.en} · ${info.disease.en}", "${info.crop.hi} · ${info.disease.hi}"),
                    body = info.symptoms,
                    detail = LocalizedText(
                        "Severity: $sevEn. ${info.symptoms.en}\nTake a photo scan to get the full advisory for this disease.",
                        "गंभीरता: $sevHi। ${info.symptoms.hi}\nइस रोग की पूरी सलाह के लिए फोटो स्कैन करें।",
                    ),
                )
            )
        }

        try {
            val text = context.assets.open("knowledge.json").bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            list.addAll(parseCategory(root.optJSONArray("crops"), KnowledgeCategory.CROPS))
            list.addAll(parseCategory(root.optJSONArray("schemes"), KnowledgeCategory.SCHEMES))
        } catch (_: Throwable) {
            // Keep the disease entries even when the extra data is missing.
        }
        cached = list
        return list
    }

    private fun parseCategory(array: org.json.JSONArray?, category: KnowledgeCategory): List<KnowledgeEntry> {
        if (array == null) return emptyList()
        val out = ArrayList<KnowledgeEntry>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            out.add(
                KnowledgeEntry(
                    id = o.optString("id", "${category.name.lowercase()}_$i"),
                    category = category,
                    title = localized(o.optJSONObject("title")),
                    body = localized(o.optJSONObject("body")),
                    detail = localized(o.optJSONObject("detail")),
                )
            )
        }
        return out
    }

    private fun localized(obj: JSONObject?): LocalizedText {
        if (obj == null) return LocalizedText("", "")
        return LocalizedText(obj.optString("en", ""), obj.optString("hi", obj.optString("en", "")))
    }

    /** Filters by category (null = all) and query in Hindi or English. Empty query shows all. */
    fun search(
        entries: List<KnowledgeEntry>,
        category: KnowledgeCategory?,
        query: String,
    ): List<KnowledgeEntry> {
        val q = query.trim().lowercase()
        return entries.filter { e ->
            val categoryOk = category == null || e.category == category
            if (!categoryOk) return@filter false
            if (q.isEmpty()) return@filter true
            e.title.en.lowercase().contains(q) ||
                e.title.hi.lowercase().contains(q) ||
                e.body.en.lowercase().contains(q) ||
                e.body.hi.lowercase().contains(q) ||
                e.detail.en.lowercase().contains(q) ||
                e.detail.hi.lowercase().contains(q)
        }
    }
}
