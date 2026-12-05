package jp.local.vsmobileswitcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.local.vsmobileswitcher.model.AccountProfile
import jp.local.vsmobileswitcher.model.CardWeeklyRisk
import jp.local.vsmobileswitcher.model.WeeklyEvaluation
import jp.local.vsmobileswitcher.model.WeeklyStatsEvaluator
import jp.local.vsmobileswitcher.model.formatCardNumberForDisplay
import jp.local.vsmobileswitcher.model.normalizeCardNumberForSearch
import java.time.Instant
import java.time.format.DateTimeFormatter

private enum class ProfileFilter(val label: String) {
    ACTIVE_ALL("稼働中"),
    SAFE("使用OK"),
    CAUTION("要注意"),
    LOCKED("月曜封印"),
    UNRECORDED("未記録"),
    ARCHIVED("アーカイブ"),
}

private enum class ProfileSort(val label: String) {
    DEFAULT("登録順"),
    SAFE_FIRST("安全優先"),
    RISK_FIRST("封印優先"),
    LEAST_RECENT("未確認優先"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSwitcherSheet(
    controller: AppController,
    onDismiss: () -> Unit,
    onSelectProfile: (AccountProfile) -> Unit,
    onOpenCardView: (AccountProfile) -> Unit,
    onOpenStats: (AccountProfile) -> Unit,
    onEditProfile: (AccountProfile) -> Unit,
    onCopyEmail: (AccountProfile) -> Unit,
    onAddSingle: () -> Unit,
    onBatchImport: () -> Unit,
    onOpenSettings: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ProfileFilter.ACTIVE_ALL) }
    var selectedSort by remember { mutableStateOf(ProfileSort.DEFAULT) }

    val settings = controller.settings
    val allProfiles = controller.profiles
    val evaluatedMap = remember(allProfiles, settings) {
        allProfiles.associate { it.id to controller.evaluationFor(it) }
    }

    val activeOnly = allProfiles.filter { !it.archived }
    val safeCount = activeOnly.count { evaluatedMap[it.id]?.risk == CardWeeklyRisk.SAFE_LOW }
    val cautionCount = activeOnly.count { evaluatedMap[it.id]?.risk == CardWeeklyRisk.CAUTION }
    val lockedCount = activeOnly.count { evaluatedMap[it.id]?.risk == CardWeeklyRisk.LOCK_UNTIL_MONDAY }
    val archivedCount = allProfiles.count { it.archived }
    val resetCountdown = WeeklyStatsEvaluator.formatCountdownToReset(resetHourJst = settings.resetHourJst)

    val filteredList = remember(allProfiles, evaluatedMap, searchQuery, selectedFilter, selectedSort) {
        val q = searchQuery.trim().lowercase()
        val normalizedQ = normalizeCardNumberForSearch(searchQuery)
        val base = allProfiles.filter { profile ->
            val eval = evaluatedMap[profile.id]
            val matchesFilter = when (selectedFilter) {
                ProfileFilter.ACTIVE_ALL -> !profile.archived
                ProfileFilter.SAFE -> !profile.archived && eval?.risk == CardWeeklyRisk.SAFE_LOW
                ProfileFilter.CAUTION -> !profile.archived && eval?.risk == CardWeeklyRisk.CAUTION
                ProfileFilter.LOCKED -> !profile.archived && eval?.risk == CardWeeklyRisk.LOCK_UNTIL_MONDAY
                ProfileFilter.UNRECORDED -> !profile.archived && eval?.risk == CardWeeklyRisk.UNRECORDED
                ProfileFilter.ARCHIVED -> profile.archived
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            profile.name.lowercase().contains(q) ||
                profile.email.lowercase().contains(q) ||
                profile.note.lowercase().contains(q) ||
                (normalizedQ.isNotEmpty() && normalizeCardNumberForSearch(profile.cardNumber).contains(normalizedQ))
        }

        val comparator: Comparator<AccountProfile> = when (selectedSort) {
            ProfileSort.DEFAULT -> compareByDescending { it.pinned }
            ProfileSort.SAFE_FIRST -> compareByDescending<AccountProfile> { it.pinned }
                .thenBy { riskOrderSafeFirst(evaluatedMap[it.id]?.risk) }
            ProfileSort.RISK_FIRST -> compareByDescending<AccountProfile> { it.pinned }
                .thenBy { riskOrderDangerFirst(evaluatedMap[it.id]?.risk) }
            ProfileSort.LEAST_RECENT -> compareByDescending<AccountProfile> { it.pinned }
                .thenBy { it.lastOpenedEpochMs }
        }
        base.sortedWith(comparator)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AppColors.Surface,
        contentColor = AppColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .padding(horizontal = 14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "アカウント切替 (${activeOnly.size}垢稼働中)",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.TextPrimary,
                    )
                    Text(
                        text = "月曜${settings.resetHourJst}:00リセットまで $resetCountdown",
                        fontSize = 12.sp,
                        color = AppColors.Primary,
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "設定", tint = AppColors.TextSecondary)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Compact summary bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SummaryCounterChip(
                    label = "使用OK",
                    count = safeCount,
                    bg = AppColors.RiskSafeBg,
                    fg = AppColors.RiskSafeFg,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedFilter = ProfileFilter.SAFE },
                )
                SummaryCounterChip(
                    label = "要注意",
                    count = cautionCount,
                    bg = AppColors.RiskCautionBg,
                    fg = AppColors.RiskCautionFg,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedFilter = ProfileFilter.CAUTION },
                )
                SummaryCounterChip(
                    label = "月曜封印",
                    count = lockedCount,
                    bg = AppColors.RiskLockBg,
                    fg = AppColors.RiskLockFg,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedFilter = ProfileFilter.LOCKED },
                )
            }

            Spacer(Modifier.height(10.dp))

            // Search box
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("名前・カード番号(下4桁OK)・メアドで検索", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "クリア")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
            )

            Spacer(Modifier.height(8.dp))

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProfileFilter.entries.forEach { filter ->
                    val label = if (filter == ProfileFilter.ARCHIVED && archivedCount > 0) {
                        "${filter.label}($archivedCount)"
                    } else {
                        filter.label
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(label, fontSize = 12.sp) },
                    )
                }
            }

            // Sort chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("並び:", fontSize = 11.sp, color = AppColors.TextSecondary)
                ProfileSort.entries.forEach { sort ->
                    FilterChip(
                        selected = selectedSort == sort,
                        onClick = { selectedSort = sort },
                        label = { Text(sort.label, fontSize = 11.sp) },
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = AppColors.Divider)

            // Account list
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (filteredList.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "該当するアカウントがありません",
                                color = AppColors.TextSecondary,
                                fontSize = 13.sp,
                            )
                        }
                    }
                } else {
                    items(filteredList, key = { it.id }) { profile ->
                        val evaluation = evaluatedMap[profile.id] ?: controller.evaluationFor(profile)
                        val isCurrent = controller.activeProfile?.id == profile.id
                        ProfileRowCard(
                            profile = profile,
                            evaluation = evaluation,
                            isCurrent = isCurrent,
                            onSelect = { onSelectProfile(profile) },
                            onOpenCardView = { onOpenCardView(profile) },
                            onOpenStats = { onOpenStats(profile) },
                            onCopyEmail = { onCopyEmail(profile) },
                            onTogglePin = {
                                controller.togglePin(profile.id)
                                onFeedback(if (profile.pinned) "ピン留め解除" else "上部にピン留めしました")
                            },
                            onEdit = { onEditProfile(profile) },
                        )
                    }
                }
            }

            HorizontalDivider(color = AppColors.Divider)

            // Bottom action buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onAddSingle,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("1件追加", fontSize = 13.sp)
                }
                Button(
                    onClick = onBatchImport,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary),
                ) {
                    Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("一括登録", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SummaryCounterChip(
    label: String,
    count: Int,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = bg,
        shape = RoundedCornerShape(8.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = label, color = fg, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(text = "$count", color = fg, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun ProfileRowCard(
    profile: AccountProfile,
    evaluation: WeeklyEvaluation,
    isCurrent: Boolean,
    onSelect: () -> Unit,
    onOpenCardView: () -> Unit,
    onOpenStats: () -> Unit,
    onCopyEmail: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
) {
    val border = if (isCurrent) {
        BorderStroke(1.5.dp, AppColors.Primary)
    } else {
        BorderStroke(1.dp, AppColors.Divider)
    }
    val formattedCard = formatCardNumberForDisplay(profile.cardNumber)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onSelect),
        color = if (isCurrent) Color(0xFF1F2B3A) else AppColors.SurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = border,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(AppColors.profileColor(profile.colorIndex)),
                )
                Spacer(Modifier.width(8.dp))
                if (profile.pinned) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = "ピン留め",
                        tint = AppColors.Primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = profile.name,
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                RiskMiniBadge(evaluation = evaluation)
            }

            if (formattedCard.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(onClick = onOpenCardView),
                    color = Color(0xFF152536),
                    shape = RoundedCornerShape(7.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreditCard,
                            contentDescription = null,
                            tint = AppColors.Primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = formattedCard,
                            color = AppColors.Primary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "拡大",
                            color = AppColors.TextSecondary,
                            fontSize = 10.sp,
                        )
                    }
                }
            }

            if (profile.email.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = profile.email,
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (profile.note.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = profile.note,
                    color = Color(0xFFBAC6D8),
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(6.dp))

            // Weekly risk explanation strip
            Surface(
                color = AppColors.riskBackground(evaluation.risk),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                    Text(
                        text = evaluation.headline,
                        color = AppColors.riskForeground(evaluation.risk),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = evaluation.detail,
                        color = AppColors.riskForeground(evaluation.risk).copy(alpha = 0.85f),
                        fontSize = 11.sp,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatLastOpened(profile.lastOpenedEpochMs),
                    color = AppColors.TextSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onOpenStats,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("戦績", fontSize = 12.sp)
                }
                IconButton(onClick = onCopyEmail, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "メアドコピー",
                        tint = AppColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.PushPin,
                        contentDescription = "ピン切替",
                        tint = if (profile.pinned) AppColors.Primary else AppColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "編集",
                        tint = AppColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

private fun riskOrderSafeFirst(risk: CardWeeklyRisk?): Int = when (risk) {
    CardWeeklyRisk.SAFE_LOW -> 0
    CardWeeklyRisk.UNRECORDED -> 1
    CardWeeklyRisk.CAUTION -> 2
    CardWeeklyRisk.LOCK_UNTIL_MONDAY -> 3
    null -> 4
}

private fun riskOrderDangerFirst(risk: CardWeeklyRisk?): Int = when (risk) {
    CardWeeklyRisk.LOCK_UNTIL_MONDAY -> 0
    CardWeeklyRisk.CAUTION -> 1
    CardWeeklyRisk.SAFE_LOW -> 2
    CardWeeklyRisk.UNRECORDED -> 3
    null -> 4
}

private val lastOpenedFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(WeeklyStatsEvaluator.JST_ZONE)

private fun formatLastOpened(epochMs: Long): String {
    if (epochMs <= 0L) return "最終確認: 未確認"
    return "最終確認: ${lastOpenedFormatter.format(Instant.ofEpochMilli(epochMs))}"
}
