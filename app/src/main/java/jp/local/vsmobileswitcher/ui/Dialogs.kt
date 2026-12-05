package jp.local.vsmobileswitcher.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.local.vsmobileswitcher.model.AccountProfile
import jp.local.vsmobileswitcher.model.AppSettings
import jp.local.vsmobileswitcher.model.BatchProfileParser
import jp.local.vsmobileswitcher.model.DetectedPageStats
import jp.local.vsmobileswitcher.model.WeeklyEvaluation
import jp.local.vsmobileswitcher.model.WeeklyStatsEvaluator
import jp.local.vsmobileswitcher.model.formatCardNumberForDisplay
import java.time.LocalDate
import java.util.Locale

@Composable
fun CardQuickViewDialog(
    profile: AccountProfile,
    evaluation: WeeklyEvaluation,
    onDismiss: () -> Unit,
    onCopyCardNumber: (String) -> Unit,
    onCopyEmail: (String) -> Unit,
    onEditProfile: () -> Unit,
    onOpenStats: () -> Unit,
) {
    val formattedCard = formatCardNumberForDisplay(profile.cardNumber)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(AppColors.profileColor(profile.colorIndex)),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = profile.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Big arcade-friendly card number display
                Surface(
                    color = Color(0xFF101D2C),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "バナパス / カード番号",
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        if (formattedCard.isNotEmpty()) {
                            Text(
                                text = formattedCard,
                                color = AppColors.Primary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                lineHeight = 28.sp,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onCopyCardNumber(profile.cardNumber) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            ) {
                                Text("カード番号をコピー", fontSize = 12.sp)
                            }
                        } else {
                            Text(
                                text = "未登録",
                                color = AppColors.TextSecondary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "編集画面、またはVS.モバイルのカード情報画面を開くと自動検出できます",
                                color = AppColors.TextSecondary,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                // Weekly status badge
                Surface(
                    color = AppColors.riskBackground(evaluation.risk),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenStats),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = evaluation.headline,
                            color = AppColors.riskForeground(evaluation.risk),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = evaluation.detail,
                            color = AppColors.riskForeground(evaluation.risk).copy(alpha = 0.9f),
                            fontSize = 11.sp,
                        )
                    }
                }

                // Email & note quick info
                if (profile.email.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("バンダイナムコID", color = AppColors.TextSecondary, fontSize = 10.sp)
                            Text(profile.email, color = AppColors.TextPrimary, fontSize = 12.sp)
                        }
                        TextButton(onClick = { onCopyEmail(profile.email) }) {
                            Text("コピー", fontSize = 12.sp)
                        }
                    }
                }

                if (profile.note.isNotBlank()) {
                    Column {
                        Text("メモ", color = AppColors.TextSecondary, fontSize = 10.sp)
                        Text(profile.note, color = AppColors.TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary),
            ) {
                Text("閉じる", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onEditProfile) {
                Text("番号・情報を編集")
            }
        },
    )
}

@Composable
fun WeeklyStatsDialog(
    profile: AccountProfile,
    settings: AppSettings,
    detectedCandidates: List<DetectedPageStats> = emptyList(),
    canScanCurrentPage: Boolean = false,
    onRescanPage: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (wins: Int, losses: Int) -> Unit,
) {
    val weekKey = remember(settings.resetHourJst) {
        WeeklyStatsEvaluator.currentWeekKey(resetHourJst = settings.resetHourJst)
    }
    val initialRecord = remember(profile, weekKey) {
        WeeklyStatsEvaluator.effectiveWeeklyRecord(profile, weekKey)
    }

    var inputMode by remember { mutableIntStateOf(0) } // 0 = 勝/敗, 1 = 試合数/勝率%
    var wins by remember { mutableIntStateOf(initialRecord.wins) }
    var losses by remember { mutableIntStateOf(initialRecord.losses) }

    var matchesText by remember {
        mutableStateOf(if (initialRecord.matches > 0) initialRecord.matches.toString() else "")
    }
    var rateText by remember {
        val rate = if (initialRecord.matches > 0) {
            String.format(Locale.US, "%.1f", initialRecord.wins * 100.0 / initialRecord.matches)
        } else {
            ""
        }
        mutableStateOf(rate)
    }

    val effectivePair = if (inputMode == 0) {
        wins to losses
    } else {
        val m = matchesText.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val r = rateText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
        WeeklyStatsEvaluator.estimateWinsLosses(m, r)
    }

    val preview = WeeklyStatsEvaluator.evaluate(
        weekKey = weekKey,
        wins = effectivePair.first,
        losses = effectivePair.second,
        targetMatches = settings.promotionMatchThreshold,
        thresholdPercent = settings.promotionWinRatePercent,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        title = {
            Column {
                Text(
                    text = "${profile.name} — 今週の戦績",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                )
                Text(
                    text = "集計週: $weekKey〜 (月曜${settings.resetHourJst}:00自動リセット)",
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp,
                )
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // Live risk preview
                Surface(
                    color = AppColors.riskBackground(preview.risk),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = preview.headline,
                            color = AppColors.riskForeground(preview.risk),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = preview.detail,
                            color = AppColors.riskForeground(preview.risk).copy(alpha = 0.9f),
                            fontSize = 12.sp,
                        )
                    }
                }

                // Auto-read from open VS.モバイル page
                if (canScanCurrentPage) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = AppColors.SurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "表示中の画面から自動読取",
                                    color = AppColors.Primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                TextButton(
                                    onClick = onRescanPage,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Text("再スキャン", fontSize = 11.sp)
                                }
                            }
                            if (detectedCandidates.isEmpty()) {
                                Text(
                                    text = "戦績ページを開いた状態で「再スキャン」を押すと試合数・勝率を候補表示します",
                                    color = AppColors.TextSecondary,
                                    fontSize = 11.sp,
                                )
                            } else {
                                detectedCandidates.forEach { candidate ->
                                    val rateLabel = WeeklyStatsEvaluator.formatRate(candidate.winRatePercent)
                                    OutlinedButton(
                                        onClick = {
                                            wins = candidate.wins
                                            losses = candidate.losses
                                            matchesText = candidate.matches.toString()
                                            rateText = String.format(Locale.US, "%.1f", candidate.winRatePercent)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "[${candidate.label}] ${candidate.matches}戦 $rateLabel (${candidate.wins}勝${candidate.losses}敗)",
                                            fontSize = 12.sp,
                                            color = AppColors.TextPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                TabRow(
                    selectedTabIndex = inputMode,
                    containerColor = AppColors.SurfaceVariant,
                ) {
                    Tab(
                        selected = inputMode == 0,
                        onClick = {
                            wins = effectivePair.first
                            losses = effectivePair.second
                            inputMode = 0
                        },
                        text = { Text("勝・敗で入力", fontSize = 12.sp) },
                    )
                    Tab(
                        selected = inputMode == 1,
                        onClick = {
                            val total = wins + losses
                            matchesText = if (total > 0) total.toString() else ""
                            rateText = if (total > 0) String.format(Locale.US, "%.1f", wins * 100.0 / total) else ""
                            inputMode = 1
                        },
                        text = { Text("試合数・勝率%", fontSize = 12.sp) },
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (inputMode == 0) {
                    CounterStepperRow(
                        label = "勝利数",
                        value = wins,
                        onChange = { wins = it.coerceAtLeast(0) },
                    )
                    Spacer(Modifier.height(10.dp))
                    CounterStepperRow(
                        label = "敗北数",
                        value = losses,
                        onChange = { losses = it.coerceAtLeast(0) },
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = matchesText,
                            onValueChange = { matchesText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("試合数") },
                            placeholder = { Text("例: 19") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = {
                                rateText = it.filter { ch -> ch.isDigit() || ch == '.' }
                            },
                            label = { Text("勝率 (%)") },
                            placeholder = { Text("例: 73.7") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "換算プレビュー: ${effectivePair.first}勝 ${effectivePair.second}敗",
                        color = AppColors.Primary,
                        fontSize = 12.sp,
                    )
                }

                Spacer(Modifier.height(10.dp))
                TextButton(
                    onClick = {
                        wins = 0
                        losses = 0
                        matchesText = ""
                        rateText = ""
                    },
                ) {
                    Text("今週の記録を0にリセット", color = AppColors.TextSecondary, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(effectivePair.first, effectivePair.second) },
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary),
            ) {
                Text("保存", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        },
    )
}

@Composable
private fun CounterStepperRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = AppColors.TextPrimary,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            modifier = Modifier.width(52.dp),
        )
        OutlinedButton(
            onClick = { onChange(value - 1) },
            enabled = value > 0,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier.width(50.dp),
        ) {
            Text("-1", maxLines = 1)
        }
        OutlinedTextField(
            value = value.toString(),
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }
                onChange(digits.toIntOrNull() ?: 0)
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.width(64.dp),
        )
        Button(
            onClick = { onChange(value + 1) },
            colors = ButtonDefaults.buttonColors(containerColor = AppColors.SurfaceVariant),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier.width(50.dp),
        ) {
            Text("+1", color = AppColors.TextPrimary, maxLines = 1)
        }
    }
}

@Composable
fun ProfileEditDialog(
    initial: AccountProfile?,
    initialPassword: String,
    hasCommonPassword: Boolean,
    nextColorIndex: Int,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        email: String,
        cardNumber: String,
        password: String,
        note: String,
        colorIndex: Int,
        customStartUrl: String?,
        pinned: Boolean,
        archived: Boolean,
    ) -> Unit,
    onClearCookies: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var email by remember { mutableStateOf(initial?.email.orEmpty()) }
    var cardNumber by remember { mutableStateOf(initial?.cardNumber.orEmpty()) }
    var password by remember { mutableStateOf(initialPassword) }
    var passwordVisible by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var colorIndex by remember { mutableIntStateOf(initial?.colorIndex ?: nextColorIndex) }
    var customStartUrl by remember { mutableStateOf(initial?.customStartUrl.orEmpty()) }
    var pinned by remember { mutableStateOf(initial?.pinned ?: false) }
    var archived by remember { mutableStateOf(initial?.archived ?: false) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        title = {
            Text(
                text = if (initial == null) "プロファイルを追加" else "プロファイルを編集",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("表示名（例: メイン1 / サブ05）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cardNumber,
                    onValueChange = { cardNumber = it },
                    label = { Text("カード番号（バナパス20桁 or 下4桁）") },
                    placeholder = { Text("例: 7020 1234 5678 9012 3456") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("バンダイナムコID メールアドレス") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = {
                        Text(
                            if (hasCommonPassword) {
                                "個別パスワード（空欄なら共通パスを使用）"
                            } else {
                                "ログインパスワード（任意・暗号化保存）"
                            },
                        )
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "表示切替",
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "※端末内Android Keystoreで暗号化保存され、バックアップJSONには含まれません",
                    fontSize = 10.sp,
                    color = AppColors.TextSecondary,
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("メモ（階級・使用機体など）") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("識別カラー", fontSize = 12.sp, color = AppColors.TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppColors.ProfilePalette.forEachIndexed { idx, color ->
                        val selected = Math.floorMod(colorIndex, AppColors.ProfilePalette.size) == idx
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (selected) {
                                        Modifier.border(2.5.dp, Color.White, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { colorIndex = idx },
                        )
                    }
                }

                OutlinedTextField(
                    value = customStartUrl,
                    onValueChange = { customStartUrl = it },
                    label = { Text("個別開始URL（空欄なら共通ホーム）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("一覧の上部にピン留め", fontSize = 13.sp)
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }

                if (initial != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("アーカイブ（昇格済・休止）", fontSize = 13.sp)
                            Text(
                                "通常の稼働一覧から隠します",
                                fontSize = 11.sp,
                                color = AppColors.TextSecondary,
                            )
                        }
                        Switch(checked = archived, onCheckedChange = { archived = it })
                    }

                    HorizontalDivider(color = AppColors.Divider)

                    if (onClearCookies != null) {
                        OutlinedButton(
                            onClick = onClearCookies,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("この垢のCookieを消去（ログアウト）", fontSize = 12.sp)
                        }
                    }

                    if (onDelete != null) {
                        if (!confirmDelete) {
                            TextButton(
                                onClick = { confirmDelete = true },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("このプロファイルを削除", color = AppColors.Accent, fontSize = 12.sp)
                            }
                        } else {
                            Button(
                                onClick = onDelete,
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("本当に削除する（Cookieも消去）", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.trim().ifBlank { email.substringBefore('@').ifBlank { "新規垢" } },
                        email.trim(),
                        cardNumber.trim(),
                        password,
                        note.trim(),
                        colorIndex,
                        customStartUrl.trim().takeIf { it.isNotEmpty() },
                        pinned,
                        archived,
                    )
                },
                enabled = name.isNotBlank() || email.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary),
            ) {
                Text("保存", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        },
    )
}

@Composable
fun BatchImportDialog(
    existingEmails: Set<String>,
    startIndex: Int,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
) {
    var rawText by remember { mutableStateOf("") }
    val parsed = remember(rawText, startIndex) {
        BatchProfileParser.parse(rawText, startIndex = startIndex)
    }
    val newCount = parsed.count { !existingEmails.contains(it.email.lowercase()) }
    val duplicateCount = parsed.size - newCount

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        title = { Text("アカウントを一括登録", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1行に1アカウント貼り付けてください。\n「名前, メアド, カード番号, メモ」やメアドだけでも自動認識します。",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp,
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = {
                        Text(
                            text = "メイン1, main1@example.com, 7020123456789012, メモ\nサブ2, sub2@example.com, 9012\nsub3@example.com",
                            fontSize = 12.sp,
                        )
                    },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "認識結果: 新規追加 ${newCount}件" +
                        if (duplicateCount > 0) " / 重複スキップ ${duplicateCount}件" else "",
                    color = if (newCount > 0) AppColors.RiskSafeFg else AppColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(rawText) },
                enabled = newCount > 0,
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary),
            ) {
                Text("${newCount}件を追加", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        },
    )
}

@Composable
fun SettingsDialog(
    controller: AppController,
    currentBrowserUrl: String,
    onDismiss: () -> Unit,
    onCopyBackup: (String) -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val currentSettings = controller.settings
    var homeUrl by remember { mutableStateOf(currentSettings.defaultHomeUrl) }
    var resetHour by remember { mutableIntStateOf(currentSettings.resetHourJst) }
    var matchThreshold by remember { mutableStateOf(currentSettings.promotionMatchThreshold.toString()) }
    var rateThreshold by remember { mutableStateOf(currentSettings.promotionWinRatePercent.toString()) }
    var autoApplyWeekly by remember { mutableStateOf(currentSettings.autoApplyWeeklyStats) }
    var autoFillLogin by remember { mutableStateOf(currentSettings.autoFillLogin) }
    var autoSubmitLogin by remember { mutableStateOf(currentSettings.autoSubmitLogin) }
    var commonPassword by remember { mutableStateOf(controller.credentialStore.getCommonPassword()) }
    var commonPasswordVisible by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var showImportField by remember { mutableStateOf(false) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val jsonText = controller.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(jsonText.toByteArray(Charsets.UTF_8))
                } ?: error("出力ストリームを開けませんでした")
            }.onSuccess {
                onFeedback("バックアップファイルを保存しました")
            }.onFailure { err ->
                onFeedback("保存に失敗: ${err.message}")
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("ファイルを読み込めませんでした")
            }.onSuccess { rawJson ->
                controller.importBackupJson(rawJson)
                    .onSuccess { res ->
                        onFeedback("復元完了: ${res.addedCount}件追加（既存スキップ${res.skippedCount}件）")
                    }
                    .onFailure { err ->
                        onFeedback("JSONの形式エラー: ${err.message}")
                    }
            }.onFailure { err ->
                onFeedback("読み込みに失敗: ${err.message}")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        title = { Text("設定・バックアップ", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = homeUrl,
                    onValueChange = { homeUrl = it },
                    label = { Text("共通ホームURL（切替時に開くページ）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (currentBrowserUrl.isNotBlank()) {
                    TextButton(onClick = { homeUrl = currentBrowserUrl }) {
                        Text("今開いているページをセット", fontSize = 12.sp)
                    }
                }

                HorizontalDivider(color = AppColors.Divider)

                Text("自動ログイン設定（暗号化保存）", fontSize = 12.sp, color = AppColors.Primary, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = commonPassword,
                    onValueChange = { commonPassword = it },
                    label = { Text("共通パスワード（未設定アカウント用）") },
                    visualTransformation = if (commonPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { commonPasswordVisible = !commonPasswordVisible }) {
                            Icon(
                                imageVector = if (commonPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "表示切替",
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "※Android Keystoreで端末内のみ暗号化保存。複数垢で同じパスワードを使う場合はここだけ登録すればOK（個別設定がある垢は個別を優先）。",
                    fontSize = 10.sp,
                    color = AppColors.TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ログイン画面で自動入力", fontSize = 13.sp)
                        Text(
                            "メアド・パスワードを自動で入力欄へセット",
                            fontSize = 11.sp,
                            color = AppColors.TextSecondary,
                        )
                    }
                    Switch(checked = autoFillLogin, onCheckedChange = { autoFillLogin = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("自動でログインボタンを押す", fontSize = 13.sp)
                        Text(
                            "CAPTCHA・2段階認証・エラー表示時は自動で停止（1回のみ実行）",
                            fontSize = 11.sp,
                            color = AppColors.TextSecondary,
                        )
                    }
                    Switch(
                        checked = autoSubmitLogin,
                        enabled = autoFillLogin,
                        onCheckedChange = { autoSubmitLogin = it },
                    )
                }

                HorizontalDivider(color = AppColors.Divider)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("週間戦績を自動反映", fontSize = 13.sp)
                        Text(
                            "VS.モバイルで明確な週間戦績が1件だけ検出されたときに自動で記録",
                            fontSize = 11.sp,
                            color = AppColors.TextSecondary,
                        )
                    }
                    Switch(checked = autoApplyWeekly, onCheckedChange = { autoApplyWeekly = it })
                }

                Text("月曜リセット時刻 (JST)", fontSize = 12.sp, color = AppColors.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = resetHour == 7,
                        onClick = { resetHour = 7 },
                        label = { Text("月曜 7:00") },
                    )
                    FilterChip(
                        selected = resetHour == 0,
                        onClick = { resetHour = 0 },
                        label = { Text("月曜 0:00") },
                    )
                }

                Text("強制昇格判定ライン", fontSize = 12.sp, color = AppColors.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = matchThreshold,
                        onValueChange = { matchThreshold = it.filter { c -> c.isDigit() } },
                        label = { Text("試合数") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = rateThreshold,
                        onValueChange = { rateThreshold = it.filter { c -> c.isDigit() } },
                        label = { Text("勝率(%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(color = AppColors.Divider)

                Text("ユーザーデータのエクスポート / 復元", fontSize = 12.sp, color = AppColors.TextSecondary)
                Text(
                    text = "※垢名・カード番号・メアド・メモ・戦績・設定をJSONで書き出し/復元できます（Cookie・パスワードは含まれません）。端末やGoogleドライブに保存可能。",
                    fontSize = 11.sp,
                    color = AppColors.TextSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val dateStr = LocalDate.now(WeeklyStatsEvaluator.JST_ZONE).toString()
                            exportFileLauncher.launch("vsmobile-switcher-backup-$dateStr.json")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("ファイル保存", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("ファイル読込", fontSize = 12.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onCopyBackup(controller.exportBackupJson()) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("JSONコピー", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { showImportField = !showImportField },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("貼り付け復元", fontSize = 12.sp)
                    }
                }

                if (showImportField) {
                    OutlinedTextField(
                        value = importJsonText,
                        onValueChange = { importJsonText = it },
                        placeholder = { Text("バックアップJSONを貼り付け") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            controller.importBackupJson(importJsonText)
                                .onSuccess { res ->
                                    showImportField = false
                                    importJsonText = ""
                                    onFeedback("復元完了: ${res.addedCount}件追加（スキップ${res.skippedCount}件）")
                                }
                                .onFailure { err ->
                                    onFeedback("JSONの読み込みに失敗: ${err.message}")
                                }
                        },
                        enabled = importJsonText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("このJSONを読み込む")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updated: AppSettings = currentSettings.copy(
                        defaultHomeUrl = homeUrl.trim().ifBlank { currentSettings.defaultHomeUrl },
                        resetHourJst = resetHour.coerceIn(0, 23),
                        promotionMatchThreshold = matchThreshold.toIntOrNull()?.coerceAtLeast(1) ?: 20,
                        promotionWinRatePercent = rateThreshold.toIntOrNull()?.coerceIn(1, 99) ?: 70,
                        autoApplyWeeklyStats = autoApplyWeekly,
                        autoFillLogin = autoFillLogin,
                        autoSubmitLogin = autoFillLogin && autoSubmitLogin,
                    )
                    controller.credentialStore.setCommonPassword(commonPassword)
                    controller.updateSettings(updated)
                    onDismiss()
                    onFeedback("設定を保存しました")
                },
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary),
            ) {
                Text("保存", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("閉じる")
            }
        },
    )
}
