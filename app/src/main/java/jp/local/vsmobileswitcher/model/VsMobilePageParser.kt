package jp.local.vsmobileswitcher.model

data class DetectedPageStats(
    val wins: Int,
    val losses: Int,
    val matches: Int,
    val winRatePercent: Double,
    val label: String,
    val isWeeklyLikely: Boolean,
    val isTotalLikely: Boolean,
)

data class PageScanResult(
    val statsCandidates: List<DetectedPageStats> = emptyList(),
    val detectedCardNumber: String? = null,
) {
    val bestStats: DetectedPageStats? get() = statsCandidates.firstOrNull()
}

object VsMobilePageParser {
    private val weeklyKeywords = listOf("週間", "今週", "エクスプレス", "クラスマッチ", "直近", "WEEK")
    private val totalKeywords = listOf("通算", "累計", "トータル", "総合", "TOTAL")
    private val modeKeywords = listOf("ソロ" to "ソロ", "シャッフル" to "ソロ", "チーム" to "チーム", "固定" to "チーム")

    private val winsLossesRegex = Regex(
        """(?:(\d{1,4})\s*戦[\s/／・(（]*)?(\d{1,4})\s*勝[\s/／・\-]*(\d{1,4})\s*敗""",
    )
    private val labeledMatchesRateRegex = Regex(
        """(?:週間)?(?:対戦|試合|プレイ|出撃)数\s*[:：]?\s*(\d{1,4})\s*(?:戦|回)?[\s\S]{0,60}?(?:週間)?勝率\s*[:：]?\s*(\d{1,3}(?:\.\d{1,2})?)\s*[%％]""",
    )
    private val compactMatchesRateRegex = Regex(
        """(\d{1,4})\s*戦[\s\S]{0,45}?(?:勝率\s*[:：]?\s*)?(\d{1,3}(?:\.\d{1,2})?)\s*[%％]""",
    )
    private val rateThenMatchesRegex = Regex(
        """(?:週間)?勝率\s*[:：]?\s*(\d{1,3}(?:\.\d{1,2})?)\s*[%％][\s\S]{0,50}?(?:(?:週間)?(?:対戦|試合)数\s*[:：]?\s*(\d{1,4})|(\d{1,4})\s*戦)""",
    )
    private val labeledCardRegex = Regex(
        """(?:カード番号|アクセスコード|バナパスポート?|バンダイナムコパスポート|Card\s*(?:No\.?|Number)|Access\s*Code)[^\d]{0,24}((?:\d[\s\-]?){15,19}\d)""",
        RegexOption.IGNORE_CASE,
    )
    private val standalone20DigitCardRegex = Regex(
        """(?<!\d)(\d{4}[\s\-]?\d{4}[\s\-]?\d{4}[\s\-]?\d{4}[\s\-]?\d{4})(?!\d)""",
    )

    fun parsePageText(rawText: String): PageScanResult {
        if (rawText.isBlank()) return PageScanResult()
        val normalized = rawText.replace('\r', '\n')
        val candidates = mutableListOf<DetectedPageStats>()

        // 1. Explicit wins/losses (highest accuracy when present)
        winsLossesRegex.findAll(normalized).forEach { match ->
            val explicitMatches = match.groupValues[1].toIntOrNull()
            val wins = match.groupValues[2].toIntOrNull() ?: return@forEach
            val losses = match.groupValues[3].toIntOrNull() ?: return@forEach
            val matches = wins + losses
            if (matches !in 1..9999) return@forEach
            if (explicitMatches != null && explicitMatches != matches) return@forEach
            val rate = wins * 100.0 / matches.toDouble()
            candidates.add(buildCandidate(normalized, match.range.first, wins, losses, matches, rate))
        }

        // 2. Labeled matches + win rate
        labeledMatchesRateRegex.findAll(normalized).forEach { match ->
            val matches = match.groupValues[1].toIntOrNull() ?: return@forEach
            val rate = match.groupValues[2].toDoubleOrNull() ?: return@forEach
            if (matches !in 1..9999 || rate !in 0.0..100.0) return@forEach
            val (wins, losses) = WeeklyStatsEvaluator.estimateWinsLosses(matches, rate)
            candidates.add(buildCandidate(normalized, match.range.first, wins, losses, matches, rate))
        }

        // 3. Compact "19戦 73.7%"
        compactMatchesRateRegex.findAll(normalized).forEach { match ->
            val matches = match.groupValues[1].toIntOrNull() ?: return@forEach
            val rate = match.groupValues[2].toDoubleOrNull() ?: return@forEach
            if (matches !in 1..9999 || rate !in 0.0..100.0) return@forEach
            val (wins, losses) = WeeklyStatsEvaluator.estimateWinsLosses(matches, rate)
            candidates.add(buildCandidate(normalized, match.range.first, wins, losses, matches, rate))
        }

        // 4. Rate first, then matches
        rateThenMatchesRegex.findAll(normalized).forEach { match ->
            val rate = match.groupValues[1].toDoubleOrNull() ?: return@forEach
            val matches = (match.groupValues[2].ifEmpty { match.groupValues[3] }).toIntOrNull() ?: return@forEach
            if (matches !in 1..9999 || rate !in 0.0..100.0) return@forEach
            val (wins, losses) = WeeklyStatsEvaluator.estimateWinsLosses(matches, rate)
            candidates.add(buildCandidate(normalized, match.range.first, wins, losses, matches, rate))
        }

        val sortedUnique = candidates
            .sortedWith(
                compareByDescending<DetectedPageStats> { it.isWeeklyLikely && !it.isTotalLikely }
                    .thenByDescending { !it.isTotalLikely }
                    .thenByDescending { it.matches in 1..100 }
                    .thenBy { it.matches },
            )
            .distinctBy { Triple(it.wins, it.losses, it.label) }
            .take(6)

        val cardNumber = detectCardNumber(normalized)
        return PageScanResult(
            statsCandidates = sortedUnique,
            detectedCardNumber = cardNumber,
        )
    }

    private fun buildCandidate(
        fullText: String,
        startOffset: Int,
        wins: Int,
        losses: Int,
        matches: Int,
        rate: Double,
    ): DetectedPageStats {
        val contextStart = (startOffset - 70).coerceAtLeast(0)
        val contextEnd = (startOffset + 30).coerceAtMost(fullText.length)
        val context = fullText.substring(contextStart, contextEnd)
        val upper = context.uppercase()

        val isWeekly = weeklyKeywords.any { upper.contains(it.uppercase()) }
        val isTotal = totalKeywords.any { upper.contains(it.uppercase()) } && !isWeekly
        val modeTag = modeKeywords.firstOrNull { context.contains(it.first) }?.second

        val scopeTag = when {
            isWeekly -> "週間"
            isTotal -> "通算"
            else -> "戦績"
        }
        val label = if (modeTag != null) "$modeTag/$scopeTag" else scopeTag

        return DetectedPageStats(
            wins = wins,
            losses = losses,
            matches = matches,
            winRatePercent = rate,
            label = label,
            isWeeklyLikely = isWeekly,
            isTotalLikely = isTotal,
        )
    }

    private fun detectCardNumber(text: String): String? {
        val labeled = labeledCardRegex.find(text)?.groupValues?.getOrNull(1)
        if (labeled != null) {
            val digits = labeled.filter { it.isDigit() }
            if (digits.length == 16 || digits.length == 20) {
                return formatCardNumberForDisplay(digits)
            }
        }
        val standalone = standalone20DigitCardRegex.find(text)?.groupValues?.getOrNull(1)
        if (standalone != null) {
            val digits = standalone.filter { it.isDigit() }
            if (digits.length == 20) {
                return formatCardNumberForDisplay(digits)
            }
        }
        return null
    }
}
