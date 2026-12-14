package com.fatix.arti.translation

/**
 * Memecah teks panjang menjadi potongan kecil agar mesin terjemah stabil.
 * Baris kosong dan urutan baris dipertahankan. Fungsi murni (bisa di-unit-test).
 */
fun splitForTranslation(text: String, maxLen: Int = 450): List<List<String>> =
    text.split("\n").map { line ->
        if (line.isBlank()) emptyList() else chunkLine(line.trim(), maxLen)
    }

private val sentenceBreak = Regex("(?<=[.!?。！？؟])\\s+")

private fun chunkLine(line: String, maxLen: Int): List<String> {
    if (line.length <= maxLen) return listOf(line)
    val out = mutableListOf<String>()
    val sb = StringBuilder()
    fun flush() { if (sb.isNotEmpty()) { out += sb.toString().trim(); sb.clear() } }
    for (sentence in line.split(sentenceBreak)) {
        var s = sentence
        while (s.length > maxLen) {            // kalimat sangat panjang: potong di spasi terdekat
            val cut = s.lastIndexOf(' ', maxLen).let { if (it <= 0) maxLen else it }
            flush(); out += s.substring(0, cut).trim(); s = s.substring(cut).trim()
        }
        if (sb.length + s.length + 1 > maxLen) flush()
        if (sb.isNotEmpty()) sb.append(' ')
        sb.append(s)
    }
    flush()
    return out.filter { it.isNotBlank() }
}
