package jp.local.vsmobileswitcher.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import jp.local.vsmobileswitcher.model.AccountProfile
import jp.local.vsmobileswitcher.model.CardWeeklyRisk
import jp.local.vsmobileswitcher.model.DetectedPageStats
import jp.local.vsmobileswitcher.model.WeeklyEvaluation
import jp.local.vsmobileswitcher.model.WeeklyStatsEvaluator
import jp.local.vsmobileswitcher.model.formatCardNumberForDisplay
import kotlinx.coroutines.launch

@Composable
fun MainScreen(controller: AppController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val webState = controller.webViewController.uiState
    val currentProfile = controller.activeProfile
    val currentEvaluation = currentProfile?.let { controller.evaluationFor(it) }

    var showSwitcherSheet by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<AccountProfile?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showBatchImportDialog by remember { mutableStateOf(false) }
    var statsTargetProfile by remember { mutableStateOf<AccountProfile?>(null) }
    var cardViewProfile by remember { mutableStateOf<AccountProfile?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showBrowserMenu by remember { mutableStateOf(false) }
    var dismissedScanSignature by remember { mutableStateOf<String?>(null) }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun copyToClipboard(label: String, text: String, feedback: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        showMessage(feedback)
    }

    LaunchedEffect(controller.lastAutoAppliedNotice) {
        val notice = controller.lastAutoAppliedNotice
        if (notice != null) {
            showMessage(notice)
            controller.consumeAutoAppliedNotice()
        }
    }

    BackHandler(enabled = webState.canGoBack) {
        controller.webViewController.goBack()
    }

    Scaffold(
        containerColor = AppColors.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.Surface)
                    .statusBarsPadding(),
            ) {
                TopSwitcherBar(
                    profile = currentProfile,
                    evaluation = currentEvaluation,
                    activeCount = controller.activeProfiles.size,
                    onPrev = { controller.switchRelative(-1) },
                    onNext = { controller.switchRelative(+1) },
                    onOpenSwitcher = { showSwitcherSheet = true },
                    onOpenCardView = {
                        if (currentProfile != null) {
                            cardViewProfile = currentProfile
                        }
                    },
                    onOpenStats = {
                        if (currentProfile != null) {
                            statsTargetProfile = currentProfile
                        }
                    },
                )

                if (!controller.webViewController.isMultiProfileSupported) {
                    UnsupportedWebViewBanner()
                }

                if (currentProfile != null && webState.isOnBnidLoginPage && (currentProfile.email.isNotBlank() || controller.credentialStore.resolveEffectivePassword(currentProfile.id).isNotEmpty())) {
                    val hasEffectivePass = controller.credentialStore.resolveEffectivePassword(currentProfile.id).isNotEmpty()
                    BnidLoginHelperBanner(
                        profile = currentProfile,
                        hasPassword = hasEffectivePass,
                        onAutoLogin = {
                            controller.triggerManualBnidAutoFill(autoSubmit = hasEffectivePass)
                        },
                        onCopyEmail = {
                            copyToClipboard(
                                "BNID Email",
                                currentProfile.email,
                                "メアドをコピー: ${currentProfile.email}",
                            )
                        },
                    )
                }

                // Auto-detected card number banner (when profile doesn't have one saved yet)
                val detectedCard = webState.pageScanResult.detectedCardNumber
                if (currentProfile != null && webState.isOnVsMobilePage && !detectedCard.isNullOrBlank() && currentProfile.cardNumber.isBlank()) {
                    DetectedCardBanner(
                        cardNumber = detectedCard,
                        onSaveCard = {
                            controller.updateCardNumber(currentProfile.id, detectedCard)
                            showMessage("カード番号を登録しました: $detectedCard")
                        },
                    )
                }

                // Auto-detected weekly stats banner on VS.モバイル pages
                val bestDetected = webState.pageScanResult.bestStats
                val scanSig = if (currentProfile != null && bestDetected != null) {
                    "${currentProfile.id}:${webState.currentUrl}:${bestDetected.wins}:${bestDetected.losses}"
                } else {
                    null
                }
                val alreadyMatchesSaved = currentEvaluation != null && bestDetected != null &&
                    currentEvaluation.wins == bestDetected.wins &&
                    currentEvaluation.losses == bestDetected.losses

                if (currentProfile != null &&
                    webState.isOnVsMobilePage &&
                    bestDetected != null &&
                    !alreadyMatchesSaved &&
                    scanSig != dismissedScanSignature
                ) {
                    DetectedStatsBanner(
                        candidate = bestDetected,
                        totalCandidates = webState.pageScanResult.statsCandidates.size,
                        onApply = {
                            controller.updateWeeklyRecord(currentProfile.id, bestDetected.wins, bestDetected.losses)
                            dismissedScanSignature = scanSig
                            showMessage("反映しました: ${bestDetected.matches}戦 ${bestDetected.wins}勝${bestDetected.losses}敗")
                        },
                        onShowAllCandidates = {
                            statsTargetProfile = currentProfile
                        },
                        onDismiss = {
                            dismissedScanSignature = scanSig
                        },
                    )
                }

                if (webState.isLoading) {
                    LinearProgressIndicator(
                        progress = { (webState.progress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = AppColors.Primary,
                        trackColor = AppColors.SurfaceVariant,
                    )
                } else {
                    HorizontalDivider(color = AppColors.Divider, thickness = 1.dp)
                }
            }
        },
        bottomBar = {
            if (currentProfile != null) {
                BrowserBottomBar(
                    canGoBack = webState.canGoBack,
                    canGoForward = webState.canGoForward,
                    showMenu = showBrowserMenu,
                    onToggleMenu = { showBrowserMenu = it },
                    onBack = { controller.webViewController.goBack() },
                    onForward = { controller.webViewController.goForward() },
                    onReload = { controller.webViewController.reload() },
                    onHome = {
                        controller.webViewController.loadUrl(controller.startUrlFor(currentProfile))
                    },
                    onScanPage = {
                        showBrowserMenu = false
                        dismissedScanSignature = null
                        controller.webViewController.scanCurrentPage { result ->
                            if (result.statsCandidates.isNotEmpty()) {
                                statsTargetProfile = currentProfile
                            } else if (result.detectedCardNumber != null) {
                                showMessage("カード番号を検出: ${result.detectedCardNumber}")
                            } else {
                                showMessage("この画面から戦績・カード番号は見つかりませんでした")
                            }
                        }
                    },
                    onSetCurrentAsHome = {
                        showBrowserMenu = false
                        val saved = controller.setCurrentUrlAsDefaultHome()
                        if (saved != null) {
                            showMessage("共通ホームURLを更新しました")
                        }
                    },
                    onOpenExternal = {
                        showBrowserMenu = false
                        val url = webState.currentUrl.ifBlank { controller.startUrlFor(currentProfile) }
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                    onClearCookies = {
                        showBrowserMenu = false
                        controller.clearActiveProfileCookies()
                        showMessage("「${currentProfile.name}」のCookieを消去しました")
                    },
                    onOpenSettings = {
                        showBrowserMenu = false
                        showSettingsDialog = true
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(AppColors.Background),
        ) {
            if (currentProfile == null) {
                EmptyProfilesView(
                    onAddSingle = { showCreateDialog = true },
                    onBatchImport = { showBatchImportDialog = true },
                    onOpenSettings = { showSettingsDialog = true },
                )
            } else {
                WebViewHostBox(controller = controller)
            }
        }
    }

    if (showSwitcherSheet) {
        ProfileSwitcherSheet(
            controller = controller,
            onDismiss = { showSwitcherSheet = false },
            onSelectProfile = { profile ->
                showSwitcherSheet = false
                controller.selectProfile(profile.id)
            },
            onOpenCardView = { profile ->
                cardViewProfile = profile
            },
            onOpenStats = { profile ->
                statsTargetProfile = profile
            },
            onEditProfile = { profile ->
                editingProfile = profile
            },
            onCopyEmail = { profile ->
                if (profile.email.isNotBlank()) {
                    copyToClipboard("BNID Email", profile.email, "メアドをコピー: ${profile.email}")
                }
            },
            onAddSingle = {
                showCreateDialog = true
            },
            onBatchImport = {
                showBatchImportDialog = true
            },
            onOpenSettings = {
                showSwitcherSheet = false
                showSettingsDialog = true
            },
            onFeedback = { showMessage(it) },
        )
    }

    cardViewProfile?.let { target ->
        val freshTarget = controller.profiles.firstOrNull { it.id == target.id } ?: target
        CardQuickViewDialog(
            profile = freshTarget,
            evaluation = controller.evaluationFor(freshTarget),
            onDismiss = { cardViewProfile = null },
            onCopyCardNumber = { num ->
                copyToClipboard("Card Number", num, "カード番号をコピー: $num")
            },
            onCopyEmail = { email ->
                copyToClipboard("BNID Email", email, "メアドをコピー: $email")
            },
            onEditProfile = {
                cardViewProfile = null
                editingProfile = freshTarget
            },
            onOpenStats = {
                cardViewProfile = null
                statsTargetProfile = freshTarget
            },
        )
    }

    if (showCreateDialog) {
        ProfileEditDialog(
            initial = null,
            initialPassword = "",
            hasCommonPassword = controller.credentialStore.hasCommonPassword(),
            nextColorIndex = controller.profiles.size,
            onDismiss = { showCreateDialog = false },
            onSave = { name, email, cardNumber, password, note, colorIndex, customUrl, pinned, _ ->
                val created = controller.addProfile(
                    name = name,
                    email = email,
                    cardNumber = cardNumber,
                    note = note,
                    colorIndex = colorIndex,
                    customStartUrl = customUrl,
                    pinned = pinned,
                )
                if (password.isNotEmpty()) {
                    controller.credentialStore.setProfilePassword(created.id, password)
                }
                showCreateDialog = false
                showMessage("「$name」を追加しました")
            },
        )
    }

    editingProfile?.let { target ->
        ProfileEditDialog(
            initial = target,
            initialPassword = controller.credentialStore.getProfilePassword(target.id),
            hasCommonPassword = controller.credentialStore.hasCommonPassword(),
            nextColorIndex = target.colorIndex,
            onDismiss = { editingProfile = null },
            onSave = { name, email, cardNumber, password, note, colorIndex, customUrl, pinned, archived ->
                controller.updateProfile(
                    target.copy(
                        name = name,
                        email = email,
                        cardNumber = cardNumber,
                        note = note,
                        colorIndex = colorIndex,
                        customStartUrl = customUrl,
                        pinned = pinned,
                        archived = archived,
                    ),
                )
                controller.credentialStore.setProfilePassword(target.id, password)
                editingProfile = null
                showMessage("プロファイルを更新しました")
            },
            onClearCookies = {
                controller.clearProfileCookies(target.id)
                showMessage("「${target.name}」のCookieを消去しました")
            },
            onDelete = {
                val deletedName = target.name
                editingProfile = null
                controller.deleteProfile(target.id)
                showMessage("「$deletedName」を削除しました")
            },
        )
    }

    if (showBatchImportDialog) {
        BatchImportDialog(
            existingEmails = controller.profiles.map { it.email.trim().lowercase() }.toSet(),
            startIndex = controller.profiles.size + 1,
            onDismiss = { showBatchImportDialog = false },
            onImport = { rawText ->
                val (added, skipped) = controller.batchImportProfiles(rawText)
                showBatchImportDialog = false
                showMessage("${added}件追加しました" + if (skipped > 0) "（重複スキップ: ${skipped}件）" else "")
            },
        )
    }

    statsTargetProfile?.let { target ->
        val freshTarget = controller.profiles.firstOrNull { it.id == target.id } ?: target
        val isActive = controller.activeProfile?.id == freshTarget.id
        WeeklyStatsDialog(
            profile = freshTarget,
            settings = controller.settings,
            detectedCandidates = if (isActive) webState.pageScanResult.statsCandidates else emptyList(),
            canScanCurrentPage = isActive && webState.currentUrl.isNotBlank(),
            onRescanPage = {
                controller.webViewController.scanCurrentPage { result ->
                    if (result.statsCandidates.isEmpty()) {
                        showMessage("画面から戦績テキストを検出できませんでした")
                    }
                }
            },
            onDismiss = { statsTargetProfile = null },
            onSave = { wins, losses ->
                controller.updateWeeklyRecord(freshTarget.id, wins, losses)
                statsTargetProfile = null
                showMessage("「${freshTarget.name}」の今週戦績を更新しました")
            },
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            controller = controller,
            currentBrowserUrl = webState.currentUrl,
            onDismiss = { showSettingsDialog = false },
            onCopyBackup = { jsonText ->
                copyToClipboard("VS Switcher Backup", jsonText, "バックアップJSONをコピーしました")
            },
            onFeedback = { showMessage(it) },
        )
    }
}

@Composable
private fun WebViewHostBox(controller: AppController) {
    val activeId = controller.activeProfile?.id
    var containerRef by remember { mutableStateOf<FrameLayout?>(null) }

    LaunchedEffect(activeId, containerRef) {
        if (containerRef != null && activeId != null) {
            controller.ensureActiveProfileLoaded()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            containerRef?.let { controller.webViewController.detachContainer(it) }
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            FrameLayout(ctx).also { frame ->
                containerRef = frame
                controller.webViewController.attachContainer(frame)
            }
        },
        update = { frame ->
            if (containerRef !== frame) {
                containerRef = frame
                controller.webViewController.attachContainer(frame)
            }
        },
    )
}

@Composable
private fun TopSwitcherBar(
    profile: AccountProfile?,
    evaluation: WeeklyEvaluation?,
    activeCount: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenSwitcher: () -> Unit,
    onOpenCardView: () -> Unit,
    onOpenStats: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onPrev,
            enabled = activeCount > 1,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = Icons.Default.ChevronLeft,
                contentDescription = "前のアカウント",
                tint = if (activeCount > 1) AppColors.TextPrimary else AppColors.Divider,
            )
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenSwitcher),
            color = AppColors.SurfaceVariant,
            shape = RoundedCornerShape(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (profile == null) {
                    Text(
                        text = "プロファイルを選択 / 追加",
                        color = AppColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(AppColors.profileColor(profile.colorIndex)),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = profile.name,
                                color = AppColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (evaluation != null && evaluation.risk != CardWeeklyRisk.UNRECORDED) {
                                Spacer(Modifier.width(6.dp))
                                RiskMiniBadge(evaluation = evaluation)
                            }
                        }
                        val formattedCard = formatCardNumberForDisplay(profile.cardNumber)
                        if (formattedCard.isNotEmpty()) {
                            Text(
                                text = formattedCard,
                                color = AppColors.Primary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else if (profile.email.isNotBlank()) {
                            Text(
                                text = profile.email,
                                color = AppColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "一覧を開く",
                    tint = AppColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        IconButton(
            onClick = onNext,
            enabled = activeCount > 1,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "次のアカウント",
                tint = if (activeCount > 1) AppColors.TextPrimary else AppColors.Divider,
            )
        }

        if (profile != null) {
            IconButton(
                onClick = onOpenCardView,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.CreditCard,
                    contentDescription = "カード番号を大きく表示",
                    tint = if (profile.cardNumber.isNotBlank()) AppColors.Primary else AppColors.TextSecondary,
                )
            }
            IconButton(
                onClick = onOpenStats,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Assessment,
                    contentDescription = "今週の戦績メモ",
                    tint = evaluation?.let { AppColors.riskForeground(it.risk) } ?: AppColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
fun RiskMiniBadge(evaluation: WeeklyEvaluation) {
    Surface(
        color = AppColors.riskBackground(evaluation.risk),
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = evaluation.shortBadge,
            color = AppColors.riskForeground(evaluation.risk),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun BnidLoginHelperBanner(
    profile: AccountProfile,
    hasPassword: Boolean,
    onAutoLogin: () -> Unit,
    onCopyEmail: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF172A3A))
            .padding(start = 12.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ログイン対象: ${profile.name}",
                color = AppColors.Primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = profile.email.ifBlank { "(メアド未登録)" },
                color = AppColors.TextPrimary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(
            onClick = onAutoLogin,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Login,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (hasPassword) "自動ログイン" else "メアド入力",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        if (profile.email.isNotBlank()) {
            IconButton(onClick = onCopyEmail, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "メアドコピー",
                    tint = AppColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun DetectedCardBanner(
    cardNumber: String,
    onSaveCard: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF152936))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.CreditCard,
            contentDescription = null,
            tint = AppColors.Primary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "カード番号を検出",
                color = AppColors.Primary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = cardNumber,
                color = AppColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(
            onClick = onSaveCard,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text("登録", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppColors.Primary)
        }
    }
}

@Composable
private fun DetectedStatsBanner(
    candidate: DetectedPageStats,
    totalCandidates: Int,
    onApply: () -> Unit,
    onShowAllCandidates: () -> Unit,
    onDismiss: () -> Unit,
) {
    val rateStr = WeeklyStatsEvaluator.formatRate(candidate.winRatePercent)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1A2A24))
            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "画面から検出 (${candidate.label})",
                color = AppColors.RiskSafeFg,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${candidate.matches}戦 $rateStr (${candidate.wins}勝${candidate.losses}敗)",
                color = AppColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (totalCandidates > 1) {
            TextButton(
                onClick = onShowAllCandidates,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text("他${totalCandidates - 1}件", fontSize = 11.sp, color = AppColors.TextSecondary)
            }
        }
        TextButton(
            onClick = onApply,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text("反映", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppColors.RiskSafeFg)
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "閉じる",
                tint = AppColors.TextSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun UnsupportedWebViewBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppColors.RiskLockBg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = AppColors.RiskLockFg,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Android System WebViewが古いためCookie分離が無効です。PlayストアでWebViewを更新してください。",
            color = AppColors.RiskLockFg,
            fontSize = 11.sp,
            lineHeight = 15.sp,
        )
    }
}

@Composable
private fun BrowserBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    showMenu: Boolean,
    onToggleMenu: (Boolean) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onHome: () -> Unit,
    onScanPage: () -> Unit,
    onSetCurrentAsHome: () -> Unit,
    onOpenExternal: () -> Unit,
    onClearCookies: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(
        color = AppColors.Surface,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        Column {
            HorizontalDivider(color = AppColors.Divider, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, enabled = canGoBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "戻る",
                        tint = if (canGoBack) AppColors.TextPrimary else AppColors.Divider,
                    )
                }
                IconButton(onClick = onForward, enabled = canGoForward) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "進む",
                        tint = if (canGoForward) AppColors.TextPrimary else AppColors.Divider,
                    )
                }
                IconButton(onClick = onReload) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "再読み込み",
                        tint = AppColors.TextPrimary,
                    )
                }
                IconButton(onClick = onHome) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = "ホーム(戦績ページ)",
                        tint = AppColors.Primary,
                    )
                }
                Box {
                    IconButton(onClick = { onToggleMenu(true) }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "メニュー",
                            tint = AppColors.TextPrimary,
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { onToggleMenu(false) },
                    ) {
                        DropdownMenuItem(
                            text = { Text("今の画面から戦績を読み取る") },
                            leadingIcon = { Icon(Icons.Default.FindInPage, contentDescription = null) },
                            onClick = onScanPage,
                        )
                        DropdownMenuItem(
                            text = { Text("このページを共通ホームに設定") },
                            leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                            onClick = onSetCurrentAsHome,
                        )
                        DropdownMenuItem(
                            text = { Text("外部ブラウザで開く") },
                            leadingIcon = { Icon(Icons.Default.OpenInBrowser, contentDescription = null) },
                            onClick = onOpenExternal,
                        )
                        DropdownMenuItem(
                            text = { Text("この垢のCookieを消去（ログアウト）") },
                            leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
                            onClick = onClearCookies,
                        )
                        DropdownMenuItem(
                            text = { Text("設定・バックアップ") },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            onClick = onOpenSettings,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyProfilesView(
    onAddSingle: () -> Unit,
    onBatchImport: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "VS Switcher",
            color = AppColors.Primary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "バンダイナムコIDごとにCookieを分離して\nVS.モバイルを1タップで切り替えられます。",
            color = AppColors.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onBatchImport,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary),
        ) {
            Icon(Icons.Default.GroupAdd, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("複数アカウントを一括登録（おすすめ）", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onAddSingle,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("1件ずつ追加")
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onOpenSettings) {
            Text("バックアップJSONから復元 / 設定")
        }
    }
}
