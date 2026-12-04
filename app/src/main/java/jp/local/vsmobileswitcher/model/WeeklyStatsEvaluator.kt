package jp.local.vsmobileswitcher.model

import java.time.DayOfWeek
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

object WeeklyStatsEvaluator {
    val JST_ZONE: ZoneId = ZoneId.of("Asia/Tokyo")

    fun currentWeekStart(
        now: ZonedDateTime = ZonedDateTime.now(JST_ZONE),
        resetHourJst: Int = 7,
    ): ZonedDateTime {
        val safeHour = resetHourJst.coerceIn(0, 23)
        val jstNow = now.withZoneSameInstant(JST_ZONE)
        val thisMondayReset = jstNow
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .withHour(safeHour)
            .withMinute(0)
            .withSecond(0)
            .withNano(0)
        return if (jstNow.isBefore(thisMondayReset)) {
            thisMondayReset.minusWeeks(1)
        } else {
            thisMondayReset
        }
    }

    fun currentWeekKey(
        now: ZonedDateTime = ZonedDateTime.now(JST_ZONE),
        resetHourJst: Int = 7,
    ): String = currentWeekStart(now, resetHourJst).toLocalDate().toString()

    fun nextResetDateTime(
        now: ZonedDateTime = ZonedDateTime.now(JST_ZONE),
        resetHourJst: Int = 7,
    ): ZonedDateTime = currentWeekStart(now, resetHourJst).plusWeeks(1)

    fun formatCountdownToReset(
        now: ZonedDateTime = ZonedDateTime.now(JST_ZONE),
        resetHourJst: Int = 7,
    ): String {
        val jstNow = now.withZoneSameInstant(JST_ZONE)
        val next = nextResetDateTime(jstNow, resetHourJst)
        val duration = Duration.between(jstNow, next)
        val totalMinutes = duration.toMinutes().coerceAtLeast(0)
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val minutes = totalMinutes % 60
        return when {
            days > 0 -> "あと${days}日${hours}時間"
            hours > 0 -> "あと${hours}時間${minutes}分"
            else -> "あと${minutes}分"
        }
    }

    fun effectiveWeeklyRecord(
        profile: AccountProfile,
        weekKey: String,
    ): WeeklyRecord {
        val existing = profile.weeklyRecord
        return if (existing != null && existing.weekKey == weekKey) {
            existing
        } else {
            WeeklyRecord(weekKey = weekKey, wins = 0, losses = 0)
        }
    }

    fun evaluateProfile(
        profile: AccountProfile,
        settings: AppSettings,
        now: ZonedDateTime = ZonedDateTime.now(JST_ZONE),
    ): WeeklyEvaluation {
        val weekKey = currentWeekKey(now, settings.resetHourJst)
        val record = effectiveWeeklyRecord(profile, weekKey)
        return evaluate(
            weekKey = weekKey,
            wins = record.wins,
            losses = record.losses,
            targetMatches = settings.promotionMatchThreshold,
            thresholdPercent = settings.promotionWinRatePercent,
        )
    }

    fun evaluate(
        weekKey: String,
        wins: Int,
        losses: Int,
        targetMatches: Int = 20,
        thresholdPercent: Int = 70,
    ): WeeklyEvaluation {
        val safeWins = wins.coerceAtLeast(0)
        val safeLosses = losses.coerceAtLeast(0)
        val safeTarget = targetMatches.coerceAtLeast(1)
        val safeThreshold = thresholdPercent.coerceIn(1, 99)
        val matches = safeWins + safeLosses

        if (matches == 0) {
            return WeeklyEvaluation(
                weekKey = weekKey,
                wins = 0,
                losses = 0,
                matches = 0,
                winRatePercent = null,
                risk = CardWeeklyRisk.UNRECORDED,
                shortBadge = "未記録",
                headline = "今週未記録",
                detail = "月曜リセット後 0戦",
            )
        }

        val winRate = (safeWins.toDouble() * 100.0) / matches.toDouble()
        val rateText = formatRate(winRate)
        val requiredWinsAtTarget = (safeTarget * safeThreshold + 99) / 100
        val safeLossesAtTarget = safeTarget - requiredWinsAtTarget + 1
        val isAtOrAboveThreshold = safeWins * 100 >= matches * safeThreshold

        return when {
            matches >= safeTarget -> {
                if (isAtOrAboveThreshold) {
                    WeeklyEvaluation(
                        weekKey = weekKey,
                        wins = safeWins,
                        losses = safeLosses,
                        matches = matches,
                        winRatePercent = winRate,
                        risk = CardWeeklyRisk.LOCK_UNTIL_MONDAY,
                        shortBadge = "${matches}戦 $rateText 封印",
                        headline = "月曜まで封印（次かざすと昇格）",
                        detail = "${matches}戦 ${safeWins}勝${safeLosses}敗 ($rateText) — かざさず月曜リセット待ち",
                    )
                } else {
                    val gap = matches * safeThreshold - safeWins * 100
                    val step = (100 - safeThreshold).coerceAtLeast(1)
                    val consecutiveWinsToReach = (gap + step - 1) / step
                    val risk = if (consecutiveWinsToReach <= 2) {
                        CardWeeklyRisk.CAUTION
                    } else {
                        CardWeeklyRisk.SAFE_LOW
                    }
                    WeeklyEvaluation(
                        weekKey = weekKey,
                        wins = safeWins,
                        losses = safeLosses,
                        matches = matches,
                        winRatePercent = winRate,
                        risk = risk,
                        shortBadge = "${matches}戦 $rateText",
                        headline = if (risk == CardWeeklyRisk.CAUTION) {
                            "要注意（あと${consecutiveWinsToReach}連勝で${safeThreshold}%超）"
                        } else {
                            "使用OK（${safeThreshold}%未満）"
                        },
                        detail = "${matches}戦 ${safeWins}勝${safeLosses}敗 ($rateText) — あと${consecutiveWinsToReach}連勝で${safeThreshold}%到達",
                    )
                }
            }

            matches == safeTarget - 1 -> {
                val nextWinHitsThreshold = (safeWins + 1) * 100 >= safeTarget * safeThreshold
                when {
                    isAtOrAboveThreshold -> WeeklyEvaluation(
                        weekKey = weekKey,
                        wins = safeWins,
                        losses = safeLosses,
                        matches = matches,
                        winRatePercent = winRate,
                        risk = CardWeeklyRisk.LOCK_UNTIL_MONDAY,
                        shortBadge = "${matches}戦 $rateText 封印",
                        headline = "月曜まで封印（${matches}戦時点で${safeThreshold}%超）",
                        detail = "${matches}戦 ${safeWins}勝${safeLosses}敗 ($rateText) — 次の${safeTarget}戦目で昇格ラインのため月曜待ち",
                    )

                    nextWinHitsThreshold -> WeeklyEvaluation(
                        weekKey = weekKey,
                        wins = safeWins,
                        losses = safeLosses,
                        matches = matches,
                        winRatePercent = winRate,
                        risk = CardWeeklyRisk.CAUTION,
                        shortBadge = "${matches}戦 $rateText 注意",
                        headline = "要注意（次勝つと${safeTarget}戦${safeThreshold}%到達）",
                        detail = "${matches}戦 ${safeWins}勝${safeLosses}敗 ($rateText) — 次勝つと昇格ライン / 負ければ回避",
                    )

                    else -> WeeklyEvaluation(
                        weekKey = weekKey,
                        wins = safeWins,
                        losses = safeLosses,
                        matches = matches,
                        winRatePercent = winRate,
                        risk = CardWeeklyRisk.SAFE_LOW,
                        shortBadge = "${matches}戦 $rateText OK",
                        headline = "使用OK（${safeTarget}戦目は${safeThreshold}%未満確定）",
                        detail = "${matches}戦 ${safeWins}勝${safeLosses}敗 ($rateText) — 次勝っても${safeThreshold}%未満",
                    )
                }
            }

            else -> {
                val remainingToTarget = safeTarget - matches
                val winsToLock = requiredWinsAtTarget - safeWins
                when {
                    safeWins >= requiredWinsAtTarget -> WeeklyEvaluation(
                        weekKey = weekKey,
                        wins = safeWins,
                        losses = safeLosses,
                        matches = matches,
                        winRatePercent = winRate,
                        risk = CardWeeklyRisk.LOCK_UNTIL_MONDAY,
                        shortBadge = "${matches}戦 ${safeWins}勝 封印",
                        headline = "月曜まで封印（${requiredWinsAtTarget}勝到達済）",
                        detail = "${matches}戦 ${safeWins}勝${safeLosses}敗 ($rateText) — ${safeTarget}戦時点で${safeThreshold}%以上確定",
                    )

                    safeLosses >= safeLossesAtTarget -> WeeklyEvaluation(
                        weekKey = weekKey,
                        wins = safeWins,
                        losses = safeLosses,
                        matches = matches,
                        winRatePercent = winRate,
                        risk = CardWeeklyRisk.SAFE_LOW,
                        shortBadge = "${matches}戦 $rateText OK",
                        headline = "使用OK（${safeTarget}戦時点${safeThreshold}%未満確定）",
                        detail = "${matches}戦 ${safeWins}勝${safeLosses}敗 ($rateText) / ${safeTarget}戦まであと${remainingToTarget}戦",
                    )

                    winsToLock <= 2 || (remainingToTarget <= 3 && isAtOrAboveThreshold) -> WeeklyEvaluation(
                        weekKey = weekKey,
                        wins = safeWins,
                        losses = safeLosses,
                        matches = matches,
                        winRatePercent = winRate,
                        risk = CardWeeklyRisk.CAUTION,
                        shortBadge = "${matches}戦 $rateText 注意",
                        headline = "要注意（あと${winsToLock}勝で${requiredWinsAtTarget}勝ライン）",
                        detail = "${matches}戦 ${safeWins}勝${safeLosses}敗 ($rateText) / ${safeTarget}戦まであと${remainingToTarget}戦",
                    )

                    else -> WeeklyEvaluation(
                        weekKey = weekKey,
                        wins = safeWins,
                        losses = safeLosses,
                        matches = matches,
                        winRatePercent = winRate,
                        risk = CardWeeklyRisk.SAFE_LOW,
                        shortBadge = "${matches}戦 $rateText",
                        headline = "使用OK（${safeTarget}戦まであと${remainingToTarget}戦）",
                        detail = "${matches}戦 ${safeWins}勝${safeLosses}敗 ($rateText) / あと${winsToLock}勝でライン",
                    )
                }
            }
        }
    }

    fun estimateWinsLosses(matches: Int, winRatePercent: Double): Pair<Int, Int> {
        val safeMatches = matches.coerceAtLeast(0)
        if (safeMatches == 0) return 0 to 0
        val clampedRate = winRatePercent.coerceIn(0.0, 100.0)
        val estimatedWins = (safeMatches * clampedRate / 100.0).roundToInt().coerceIn(0, safeMatches)
        val estimatedLosses = safeMatches - estimatedWins
        return estimatedWins to estimatedLosses
    }

    fun formatRate(rate: Double): String = String.format(Locale.US, "%.1f%%", rate)
}
