package com.fatix.arti.data

/** Bahasa yang didukung mesin terjemahan on-device. [approxMb] hanyalah perkiraan ukuran model. */
data class Lang(val code: String, val name: String, val speechTag: String, val approxMb: Int = 30)

object Languages {
    const val AUTO = "auto"

    val all: List<Lang> = listOf(
        Lang("af", "Afrikaans", "af-ZA"),
        Lang("sq", "Albania", "sq-AL"),
        Lang("ar", "Arab", "ar-SA"),
        Lang("be", "Belarusia", "be-BY"),
        Lang("bn", "Bengali", "bn-BD"),
        Lang("bg", "Bulgaria", "bg-BG"),
        Lang("ca", "Katalan", "ca-ES"),
        Lang("zh", "Mandarin (Tionghoa)", "zh-CN"),
        Lang("hr", "Kroasia", "hr-HR"),
        Lang("cs", "Ceko", "cs-CZ"),
        Lang("da", "Denmark", "da-DK"),
        Lang("nl", "Belanda", "nl-NL"),
        Lang("en", "Inggris", "en-US"),
        Lang("eo", "Esperanto", "eo"),
        Lang("et", "Estonia", "et-EE"),
        Lang("fi", "Finlandia", "fi-FI"),
        Lang("fr", "Prancis", "fr-FR"),
        Lang("gl", "Galisia", "gl-ES"),
        Lang("ka", "Georgia", "ka-GE"),
        Lang("de", "Jerman", "de-DE"),
        Lang("el", "Yunani", "el-GR"),
        Lang("gu", "Gujarati", "gu-IN"),
        Lang("ht", "Kreol Haiti", "ht"),
        Lang("he", "Ibrani", "he-IL"),
        Lang("hi", "Hindi", "hi-IN"),
        Lang("hu", "Hungaria", "hu-HU"),
        Lang("is", "Islandia", "is-IS"),
        Lang("id", "Indonesia", "id-ID"),
        Lang("ga", "Irlandia", "ga-IE"),
        Lang("it", "Italia", "it-IT"),
        Lang("ja", "Jepang", "ja-JP"),
        Lang("kn", "Kannada", "kn-IN"),
        Lang("ko", "Korea", "ko-KR"),
        Lang("lt", "Lituania", "lt-LT"),
        Lang("lv", "Latvia", "lv-LV"),
        Lang("mk", "Makedonia", "mk-MK"),
        Lang("mr", "Marathi", "mr-IN"),
        Lang("ms", "Melayu", "ms-MY"),
        Lang("mt", "Malta", "mt-MT"),
        Lang("no", "Norwegia", "nb-NO"),
        Lang("fa", "Persia", "fa-IR"),
        Lang("pl", "Polandia", "pl-PL"),
        Lang("pt", "Portugis", "pt-BR"),
        Lang("ro", "Rumania", "ro-RO"),
        Lang("ru", "Rusia", "ru-RU"),
        Lang("sk", "Slovakia", "sk-SK"),
        Lang("sl", "Slovenia", "sl-SI"),
        Lang("es", "Spanyol", "es-ES"),
        Lang("sv", "Swedia", "sv-SE"),
        Lang("sw", "Swahili", "sw-KE"),
        Lang("tl", "Filipino (Tagalog)", "fil-PH"),
        Lang("ta", "Tamil", "ta-IN"),
        Lang("te", "Telugu", "te-IN"),
        Lang("th", "Thai", "th-TH"),
        Lang("tr", "Turki", "tr-TR"),
        Lang("uk", "Ukraina", "uk-UA"),
        Lang("ur", "Urdu", "ur-PK"),
        Lang("vi", "Vietnam", "vi-VN"),
        Lang("cy", "Wales", "cy-GB"),
    ).sortedBy { it.name }

    private val byCode: Map<String, Lang> = all.associateBy { it.code }

    fun find(code: String?): Lang? = code?.let { byCode[it] }
    fun nameOf(code: String?): String = if (code == AUTO) "Deteksi otomatis" else find(code)?.name ?: (code ?: "-")

    /** Menormalkan kode hasil deteksi bahasa (mis. "zh-Latn", "fil", "nb") ke kode yang kita dukung. */
    fun normalize(tag: String): String? {
        val base = tag.substringBefore('-').lowercase()
        val mapped = when (base) {
            "fil" -> "tl"
            "nb", "nn" -> "no"
            "iw" -> "he"
            else -> base
        }
        return if (byCode.containsKey(mapped)) mapped else null
    }
}
