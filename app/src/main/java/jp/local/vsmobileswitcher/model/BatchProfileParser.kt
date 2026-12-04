package jp.local.vsmobileswitcher.model

data class ParsedProfileEntry(
    val name: String,
    val email: String,
    val note: String = "",
)

object BatchProfileParser {
    private val emailRegex = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")

    fun parse(rawText: String, startIndex: Int = 1): List<ParsedProfileEntry> {
        val results = mutableListOf<ParsedProfileEntry>()
        val seenEmails = mutableSetOf<String>()
        var autoCounter = startIndex

        rawText.lineSequence().forEach { originalLine ->
            val line = originalLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach

            val delimited = when {
                line.contains('\t') -> line.split('\t')
                line.contains(',') -> line.split(',')
                line.contains('、') -> line.split('、')
                else -> null
            }?.map { it.trim() }

            val entry = if (delimited != null && delimited.size >= 2) {
                parseDelimited(delimited, autoCounter)
            } else {
                parseFreeform(line, autoCounter)
            } ?: return@forEach

            val normalizedEmail = entry.email.lowercase()
            if (seenEmails.add(normalizedEmail)) {
                results.add(entry)
                autoCounter++
            }
        }
        return results
    }

    private fun parseDelimited(parts: List<String>, counter: Int): ParsedProfileEntry? {
        val emailIdx = parts.indexOfFirst { emailRegex.matches(it) }
        if (emailIdx == -1) return null
        val email = parts[emailIdx]
        val otherParts = parts.filterIndexed { index, value -> index != emailIdx && value.isNotEmpty() }
        val name = otherParts.firstOrNull() ?: defaultNameFromEmail(email, counter)
        val note = otherParts.drop(1).joinToString(" ")
        return ParsedProfileEntry(name = name, email = email, note = note)
    }

    private fun parseFreeform(line: String, counter: Int): ParsedProfileEntry? {
        val match = emailRegex.find(line) ?: return null
        val email = match.value
        val before = line.substring(0, match.range.first).trim().trimEnd(':', '：', '-', '—', '/')
        val after = line.substring(match.range.last + 1).trim().trimStart(':', '：', '-', '—', '/')
        val name = before.ifBlank { defaultNameFromEmail(email, counter) }
        return ParsedProfileEntry(name = name, email = email, note = after)
    }

    private fun defaultNameFromEmail(email: String, counter: Int): String {
        val local = email.substringBefore('@').take(16)
        return local.ifBlank { "垢#${counter.toString().padStart(2, '0')}" }
    }
}
