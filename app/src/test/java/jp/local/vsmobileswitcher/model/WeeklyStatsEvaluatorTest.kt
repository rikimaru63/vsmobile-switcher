package jp.local.vsmobileswitcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WeeklyStatsEvaluatorTest {
    private val jst = ZoneId.of("Asia/Tokyo")

    @Test
    fun mondayResetBeforeAndAfter7AM() {
        val beforeReset = ZonedDateTime.of(2026, 12, 7, 6, 59, 0, 0, jst)
        val atReset = ZonedDateTime.of(2026, 12, 7, 7, 0, 0, 0, jst)

        assertEquals("2026-11-30", WeeklyStatsEvaluator.currentWeekKey(beforeReset, resetHourJst = 7))
        assertEquals("2026-12-07", WeeklyStatsEvaluator.currentWeekKey(atReset, resetHourJst = 7))
    }

    @Test
    fun mondayResetAtMidnightOption() {
        val sundayLate = ZonedDateTime.of(2026, 12, 6, 23, 59, 0, 0, jst)
        val mondayMidnight = ZonedDateTime.of(2026, 12, 7, 0, 0, 0, 0, jst)

        assertEquals("2026-11-30", WeeklyStatsEvaluator.currentWeekKey(sundayLate, resetHourJst = 0))
        assertEquals("2026-12-07", WeeklyStatsEvaluator.currentWeekKey(mondayMidnight, resetHourJst = 0))
    }

    @Test
    fun match19Over70LocksUntilMonday() {
        val eval = WeeklyStatsEvaluator.evaluate(weekKey = "2026-11-30", wins = 14, losses = 5)
        assertEquals(CardWeeklyRisk.LOCK_UNTIL_MONDAY, eval.risk)
    }

    @Test
    fun match19At13WinsIsCaution() {
        val eval = WeeklyStatsEvaluator.evaluate(weekKey = "2026-11-30", wins = 13, losses = 6)
        assertEquals(CardWeeklyRisk.CAUTION, eval.risk)
    }

    @Test
    fun match19At12WinsIsSafe() {
        val eval = WeeklyStatsEvaluator.evaluate(weekKey = "2026-11-30", wins = 12, losses = 7)
        assertEquals(CardWeeklyRisk.SAFE_LOW, eval.risk)
    }

    @Test
    fun match20OrMoreAt70LocksUntilMonday() {
        val exact70 = WeeklyStatsEvaluator.evaluate(weekKey = "2026-11-30", wins = 14, losses = 6)
        val over20 = WeeklyStatsEvaluator.evaluate(weekKey = "2026-11-30", wins = 18, losses = 7)
        assertEquals(CardWeeklyRisk.LOCK_UNTIL_MONDAY, exact70.risk)
        assertEquals(CardWeeklyRisk.LOCK_UNTIL_MONDAY, over20.risk)
    }

    @Test
    fun match20Below70IsSafeOrCautionByStreakNeeded() {
        val safe = WeeklyStatsEvaluator.evaluate(weekKey = "2026-11-30", wins = 13, losses = 7)
        val caution = WeeklyStatsEvaluator.evaluate(weekKey = "2026-11-30", wins = 16, losses = 7)
        assertEquals(CardWeeklyRisk.SAFE_LOW, safe.risk)
        assertEquals(CardWeeklyRisk.CAUTION, caution.risk)
    }

    @Test
    fun estimateWinsFromMatchesAndRate() {
        assertEquals(14 to 5, WeeklyStatsEvaluator.estimateWinsLosses(19, 73.7))
        assertEquals(14 to 6, WeeklyStatsEvaluator.estimateWinsLosses(20, 70.0))
        assertEquals(13 to 7, WeeklyStatsEvaluator.estimateWinsLosses(20, 65.0))
    }

    @Test
    fun batchParserHandlesCardNumbersAndDeduplicates() {
        val input = """
            # comment line
            メイン垢, main@example.com, 7020123456789012, メモ1
            サブ1, sub01@example.com, 9012
            sub02@example.com
            サブ3: sub03@example.com 1234-5678-9012-3456
            重複, main@example.com
        """.trimIndent()

        val parsed = BatchProfileParser.parse(input)
        assertEquals(4, parsed.size)
        assertEquals("メイン垢", parsed[0].name)
        assertEquals("main@example.com", parsed[0].email)
        assertEquals("7020123456789012", parsed[0].cardNumber)
        assertEquals("メモ1", parsed[0].note)
        assertEquals("9012", parsed[1].cardNumber)
        assertEquals("", parsed[1].note)
        assertEquals("sub02@example.com", parsed[2].email)
        assertEquals("1234-5678-9012-3456", parsed[3].cardNumber)
    }

    @Test
    fun cardNumberFormatterChunksDigits() {
        assertEquals("7020 1234 5678 9012", formatCardNumberForDisplay("7020123456789012"))
        assertEquals("7020 1234 5678 9012 3456", formatCardNumberForDisplay("7020-1234-5678-9012-3456"))
        assertEquals("9012", formatCardNumberForDisplay("9012"))
    }

    @Test
    fun pageParserPrioritizesWeeklyStatsOverTotalAndDetectsCardNumber() {
        val samplePage = """
            マイページ
            アクセスコード: 7020 1234 5678 9012 3456
            通算戦績
            対戦数 412戦 勝率 61.4%
            クラスマッチG ソロ 週間戦績
            週間対戦数 19戦
            週間勝率 73.7%
        """.trimIndent()

        val result = VsMobilePageParser.parsePageText(samplePage)
        assertEquals("7020 1234 5678 9012 3456", result.detectedCardNumber)
        assertNotNull(result.bestStats)
        val best = result.bestStats!!
        assertTrue(best.isWeeklyLikely)
        assertEquals(19, best.matches)
        assertEquals(14, best.wins)
        assertEquals(5, best.losses)
    }

    @Test
    fun autoFillScriptEscapesQuotesAndParsesOutcome() {
        val script = jp.local.vsmobileswitcher.webview.BnidAutoFillScript.buildScript(
            email = "test+1@example.com",
            password = """p@ss"word'\n123""",
            autoSubmit = true,
        )
        assertTrue(script.contains("test+1@example.com"))
        assertTrue(script.contains("allowSubmit = true"))

        val rawJs = "\"{\\\"filledEmail\\\":true,\\\"filledPassword\\\":true,\\\"clickedSubmit\\\":false,\\\"blockedReason\\\":\\\"CAPTCHA\\\"}\""
        val parsed = jp.local.vsmobileswitcher.webview.BnidAutoFillScript.parseJsOutcome(rawJs)
        assertTrue(parsed.filledEmail)
        assertTrue(parsed.filledPassword)
        assertEquals(false, parsed.clickedSubmit)
        assertEquals("CAPTCHA", parsed.blockedReason)
    }
}
