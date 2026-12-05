package jp.local.vsmobileswitcher.model

import kotlinx.serialization.Serializable

@Serializable
enum class CardWeeklyRisk {
    UNRECORDED,
    SAFE_LOW,
    CAUTION,
    LOCK_UNTIL_MONDAY,
}

@Serializable
data class WeeklyRecord(
    val weekKey: String,
    val wins: Int = 0,
    val losses: Int = 0,
    val updatedAtEpochMs: Long = 0L,
) {
    val matches: Int get() = (wins + losses).coerceAtLeast(0)
}

@Serializable
data class AccountProfile(
    val id: String,
    val name: String,
    val email: String,
    val cardNumber: String = "",
    val note: String = "",
    val colorIndex: Int = 0,
    val customStartUrl: String? = null,
    val archived: Boolean = false,
    val pinned: Boolean = false,
    val lastOpenedEpochMs: Long = 0L,
    val weeklyRecord: WeeklyRecord? = null,
)

fun formatCardNumberForDisplay(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val compact = trimmed.replace(Regex("""[\s\-]"""), "")
    return if (compact.length >= 8 && compact.all { it.isDigit() }) {
        compact.chunked(4).joinToString(" ")
    } else {
        trimmed
    }
}

fun normalizeCardNumberForSearch(raw: String): String =
    raw.replace(Regex("""[\s\-]"""), "").lowercase()

@Serializable
data class AppSettings(
    val defaultHomeUrl: String = DEFAULT_VS_MOBILE_URL,
    val resetHourJst: Int = 7,
    val promotionMatchThreshold: Int = 20,
    val promotionWinRatePercent: Int = 70,
    val activeProfileId: String? = null,
    val autoApplyWeeklyStats: Boolean = false,
    val autoFillLogin: Boolean = true,
    val autoSubmitLogin: Boolean = false,
)

@Serializable
data class AppStateSnapshot(
    val version: Int = 1,
    val settings: AppSettings = AppSettings(),
    val profiles: List<AccountProfile> = emptyList(),
)

data class WeeklyEvaluation(
    val weekKey: String,
    val wins: Int,
    val losses: Int,
    val matches: Int,
    val winRatePercent: Double?,
    val risk: CardWeeklyRisk,
    val shortBadge: String,
    val headline: String,
    val detail: String,
)

const val DEFAULT_VS_MOBILE_URL = "https://vsmobile.jp/"
