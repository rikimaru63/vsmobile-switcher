package jp.local.vsmobileswitcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import jp.local.vsmobileswitcher.model.CardWeeklyRisk

object AppColors {
    val Background = Color(0xFF11141A)
    val Surface = Color(0xFF1A1F29)
    val SurfaceVariant = Color(0xFF242B38)
    val Primary = Color(0xFF53D8FB)
    val OnPrimary = Color(0xFF0A1922)
    val Accent = Color(0xFFE94560)
    val TextPrimary = Color(0xFFF2F5F9)
    val TextSecondary = Color(0xFF9BA7BA)
    val Divider = Color(0xFF2C3545)

    val RiskSafeBg = Color(0xFF123325)
    val RiskSafeFg = Color(0xFF4ADE80)
    val RiskCautionBg = Color(0xFF3A2B10)
    val RiskCautionFg = Color(0xFFFBBF24)
    val RiskLockBg = Color(0xFF3E141C)
    val RiskLockFg = Color(0xFFFF6B81)
    val RiskNoneBg = Color(0xFF252C39)
    val RiskNoneFg = Color(0xFF9BA7BA)

    val ProfilePalette = listOf(
        Color(0xFF53D8FB),
        Color(0xFFE94560),
        Color(0xFF4ADE80),
        Color(0xFFFBBF24),
        Color(0xFFA78BFA),
        Color(0xFFFB923C),
        Color(0xFFF472B6),
        Color(0xFF38BDF8),
    )

    fun profileColor(index: Int): Color =
        ProfilePalette[Math.floorMod(index, ProfilePalette.size)]

    fun riskBackground(risk: CardWeeklyRisk): Color = when (risk) {
        CardWeeklyRisk.UNRECORDED -> RiskNoneBg
        CardWeeklyRisk.SAFE_LOW -> RiskSafeBg
        CardWeeklyRisk.CAUTION -> RiskCautionBg
        CardWeeklyRisk.LOCK_UNTIL_MONDAY -> RiskLockBg
    }

    fun riskForeground(risk: CardWeeklyRisk): Color = when (risk) {
        CardWeeklyRisk.UNRECORDED -> RiskNoneFg
        CardWeeklyRisk.SAFE_LOW -> RiskSafeFg
        CardWeeklyRisk.CAUTION -> RiskCautionFg
        CardWeeklyRisk.LOCK_UNTIL_MONDAY -> RiskLockFg
    }
}

private val AppDarkColorScheme = darkColorScheme(
    primary = AppColors.Primary,
    onPrimary = AppColors.OnPrimary,
    secondary = AppColors.Accent,
    background = AppColors.Background,
    surface = AppColors.Surface,
    surfaceVariant = AppColors.SurfaceVariant,
    onBackground = AppColors.TextPrimary,
    onSurface = AppColors.TextPrimary,
    onSurfaceVariant = AppColors.TextSecondary,
    outline = AppColors.Divider,
)

@Composable
fun VSMobileSwitcherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppDarkColorScheme,
        content = content,
    )
}
