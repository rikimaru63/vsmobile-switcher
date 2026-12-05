package jp.local.vsmobileswitcher.model

data class ParsedProfileEntry(
    val name: String,
    val email: String,
    val cardNumber: String = "",
    val note: String = "",
)

object BatchProfileParser {
    private val emailRegex = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val cardNumberLikeRegex = Regex("""^[0-9][0-9\s\-]{3,24}$""")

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
        val rest = otherParts.drop(1)
        val (cardNumber, note) = when {
            rest.size >= 2 -> rest[0] to rest.drop(1).joinToString(" ")
            rest.size == 1 && looksLikeCardNumber(rest[0]) -> rest[0] to ""
            rest.size == 1 -> "" to rest[0]
            else -> "" to ""
        }
        return ParsedProfileEntry(name = name, email = email, cardNumber = cardNumber, note = note)
    }

    private fun parseFreeform(line: String, counter: Int): ParsedProfileEntry? {
        val match = emailRegex.find(line) ?: return null
        val email = match.value
        val before = line.substring(0, match.range.first).trim().trimEnd(':', '：', '-', '—', '/')
        val after = line.substring(match.range.last + 1).trim().trimStart(':', '：', '-', '—', '/')
        val name = before.ifBlank { defaultNameFromEmail(email, counter) }
        val (cardNumber, note) = if (looksLikeCardNumber(after)) {
            after to ""
        } else {
            "" to after
        }
        return ParsedProfileEntry(name = name, email = email, cardNumber = cardNumber, note = note)
    }

    private fun looksLikeCardNumber(value: String): Boolean {
        val trimmed = value.trim()
        if (!cardNumberLikeRegex.matches(trimmed)) return false
        val digits = trimmed.count { it.isDigit() }
        return digits in 4..20
    }

    private fun defaultNameFromEmail(email: String, counter: Int): String {
        val local = email.substringBefore('@').take(16)
        return local.ifBlank { "垢#${counter.toString().padStart(2, '0')}" }
    }
}
