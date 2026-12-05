package jp.local.vsmobileswitcher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import jp.local.vsmobileswitcher.data.ImportResult
import jp.local.vsmobileswitcher.data.ProfileRepository
import jp.local.vsmobileswitcher.data.SecureCredentialStore
import jp.local.vsmobileswitcher.model.AccountProfile
import jp.local.vsmobileswitcher.model.AppSettings
import jp.local.vsmobileswitcher.model.AppStateSnapshot
import jp.local.vsmobileswitcher.model.BatchProfileParser
import jp.local.vsmobileswitcher.model.WeeklyEvaluation
import jp.local.vsmobileswitcher.model.WeeklyRecord
import jp.local.vsmobileswitcher.model.WeeklyStatsEvaluator
import jp.local.vsmobileswitcher.webview.AutoFillOutcome
import jp.local.vsmobileswitcher.webview.MultiProfileWebViewController

class AppController(
    private val repository: ProfileRepository,
    val credentialStore: SecureCredentialStore,
    val webViewController: MultiProfileWebViewController,
) {
    var snapshot by mutableStateOf(repository.load())
        private set

    var lastAutoAppliedNotice by mutableStateOf<String?>(null)
        private set

    init {
        webViewController.onPageScanned = { profileId, result ->
            if (settings.autoApplyWeeklyStats) {
                val weeklyOnly = result.statsCandidates.filter { it.isWeeklyLikely && !it.isTotalLikely }
                if (weeklyOnly.size == 1) {
                    val c = weeklyOnly.first()
                    val target = profiles.firstOrNull { it.id == profileId }
                    if (target != null) {
                        val currentEval = evaluationFor(target)
                        if (currentEval.wins != c.wins || currentEval.losses != c.losses) {
                            updateWeeklyRecord(profileId, c.wins, c.losses)
                            lastAutoAppliedNotice = "自動反映: ${target.name} (${c.matches}戦 ${c.wins}勝${c.losses}敗)"
                        }
                    }
                }
            }
        }

        webViewController.onBnidLoginPageReady = { profileId, _ ->
            if (settings.autoFillLogin) {
                val target = profiles.firstOrNull { it.id == profileId }
                if (target != null) {
                    val password = credentialStore.resolveEffectivePassword(target.id)
                    if (target.email.isNotBlank() || password.isNotEmpty()) {
                        val shouldSubmit = settings.autoSubmitLogin && password.isNotEmpty()
                        webViewController.runBnidAutoFill(
                            email = target.email,
                            password = password,
                            autoSubmit = shouldSubmit,
                        ) { outcome ->
                            handleAutoFillFeedback(target.name, outcome)
                        }
                    }
                }
            }
        }
    }

    fun triggerManualBnidAutoFill(autoSubmit: Boolean) {
        val target = activeProfile ?: return
        val password = credentialStore.resolveEffectivePassword(target.id)
        if (target.email.isBlank() && password.isEmpty()) {
            lastAutoAppliedNotice = "メアド・パスワードが未設定です（編集または設定から登録してください）"
            return
        }
        webViewController.runBnidAutoFill(
            email = target.email,
            password = password,
            autoSubmit = autoSubmit && password.isNotEmpty(),
        ) { outcome ->
            handleAutoFillFeedback(target.name, outcome, explicitTrigger = true)
        }
    }

    private fun handleAutoFillFeedback(
        profileName: String,
        outcome: AutoFillOutcome,
        explicitTrigger: Boolean = false,
    ) {
        val notice = when {
            outcome.blockedReason == "CAPTCHA" -> "CAPTCHA検出: 手動で認証してログインを押してください"
            outcome.blockedReason == "2FA" -> "2段階認証コードを手動で入力してください"
            outcome.blockedReason == "ERROR_PRESENT" -> "エラー表示中のため自動送信を停止しました"
            outcome.clickedSubmit -> "「$profileName」で自動ログインを実行しました"
            outcome.filledEmail || outcome.filledPassword -> "「$profileName」のログイン情報を入力しました"
            explicitTrigger -> "入力欄が見つかりませんでした（ログイン画面で押してください）"
            else -> null
        }
        if (notice != null) {
            lastAutoAppliedNotice = notice
        }
    }

    fun consumeAutoAppliedNotice() {
        lastAutoAppliedNotice = null
    }

    fun updateCardNumber(profileId: String, cardNumber: String) {
        val trimmed = cardNumber.trim()
        if (trimmed.isEmpty()) return
        val updatedList = profiles.map {
            if (it.id == profileId) it.copy(cardNumber = trimmed) else it
        }
        updateSnapshot(snapshot.copy(profiles = updatedList))
    }

    val settings: AppSettings get() = snapshot.settings
    val profiles: List<AccountProfile> get() = snapshot.profiles

    val activeProfiles: List<AccountProfile>
        get() = profiles
            .filter { !it.archived }
            .sortedWith(compareByDescending<AccountProfile> { it.pinned })

    val activeProfile: AccountProfile?
        get() {
            val selected = settings.activeProfileId?.let { id ->
                profiles.firstOrNull { it.id == id }
            }
            return selected ?: activeProfiles.firstOrNull() ?: profiles.firstOrNull()
        }

    fun startUrlFor(profile: AccountProfile): String =
        profile.customStartUrl?.takeIf { it.isNotBlank() } ?: settings.defaultHomeUrl

    fun evaluationFor(profile: AccountProfile): WeeklyEvaluation =
        WeeklyStatsEvaluator.evaluateProfile(profile, settings)

    fun selectProfile(profileId: String, forceReload: Boolean = false) {
        val target = profiles.firstOrNull { it.id == profileId } ?: return
        val nowMs = System.currentTimeMillis()
        val updatedProfiles = profiles.map {
            if (it.id == profileId) it.copy(lastOpenedEpochMs = nowMs) else it
        }
        updateSnapshot(
            snapshot.copy(
                settings = settings.copy(activeProfileId = profileId),
                profiles = updatedProfiles,
            ),
        )
        webViewController.switchToProfile(
            profileId = target.id,
            startUrl = startUrlFor(target),
            forceReload = forceReload,
        )
    }

    fun ensureActiveProfileLoaded() {
        val current = activeProfile ?: return
        if (webViewController.uiState.activeProfileId != current.id) {
            selectProfile(current.id)
        }
    }

    fun switchRelative(delta: Int) {
        val list = activeProfiles
        if (list.size <= 1) return
        val currentId = activeProfile?.id
        val currentIdx = list.indexOfFirst { it.id == currentId }.let { if (it < 0) 0 else it }
        val nextIdx = Math.floorMod(currentIdx + delta, list.size)
        selectProfile(list[nextIdx].id)
    }

    fun addProfile(
        name: String,
        email: String,
        cardNumber: String,
        note: String,
        colorIndex: Int,
        customStartUrl: String?,
        pinned: Boolean,
        switchImmediately: Boolean = true,
    ): AccountProfile {
        val newProfile = AccountProfile(
            id = ProfileRepository.generateProfileId(),
            name = name.trim().ifBlank { email.substringBefore('@').ifBlank { "新規アカウント" } },
            email = email.trim(),
            cardNumber = cardNumber.trim(),
            note = note.trim(),
            colorIndex = colorIndex,
            customStartUrl = customStartUrl?.trim()?.takeIf { it.isNotEmpty() },
            pinned = pinned,
        )
        val updated = snapshot.copy(
            profiles = profiles + newProfile,
            settings = if (switchImmediately || settings.activeProfileId == null) {
                settings.copy(activeProfileId = newProfile.id)
            } else {
                settings
            },
        )
        updateSnapshot(updated)
        if (switchImmediately) {
            selectProfile(newProfile.id)
        }
        return newProfile
    }

    fun updateProfile(updatedProfile: AccountProfile) {
        val updatedList = profiles.map { if (it.id == updatedProfile.id) updatedProfile else it }
        updateSnapshot(snapshot.copy(profiles = updatedList))
    }

    fun deleteProfile(profileId: String) {
        val wasActive = activeProfile?.id == profileId
        webViewController.deleteProfileStorage(profileId)
        credentialStore.removeProfilePassword(profileId)
        val remaining = profiles.filterNot { it.id == profileId }
        val nextActive = if (wasActive) {
            remaining.firstOrNull { !it.archived }?.id ?: remaining.firstOrNull()?.id
        } else {
            settings.activeProfileId
        }
        updateSnapshot(
            snapshot.copy(
                profiles = remaining,
                settings = settings.copy(activeProfileId = nextActive),
            ),
        )
        if (nextActive != null && wasActive) {
            selectProfile(nextActive)
        }
    }

    fun toggleArchive(profileId: String) {
        val target = profiles.firstOrNull { it.id == profileId } ?: return
        val updated = target.copy(archived = !target.archived)
        updateProfile(updated)
        if (updated.archived && settings.activeProfileId == profileId) {
            val next = activeProfiles.firstOrNull()
            if (next != null) {
                selectProfile(next.id)
            }
        }
    }

    fun togglePin(profileId: String) {
        val target = profiles.firstOrNull { it.id == profileId } ?: return
        updateProfile(target.copy(pinned = !target.pinned))
    }

    fun updateWeeklyRecord(profileId: String, wins: Int, losses: Int) {
        val weekKey = WeeklyStatsEvaluator.currentWeekKey(resetHourJst = settings.resetHourJst)
        val record = WeeklyRecord(
            weekKey = weekKey,
            wins = wins.coerceAtLeast(0),
            losses = losses.coerceAtLeast(0),
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        val updatedList = profiles.map {
            if (it.id == profileId) it.copy(weeklyRecord = record) else it
        }
        updateSnapshot(snapshot.copy(profiles = updatedList))
    }

    fun batchImportProfiles(rawText: String): Pair<Int, Int> {
        val parsed = BatchProfileParser.parse(rawText, startIndex = profiles.size + 1)
        val existingEmails = profiles.map { it.email.trim().lowercase() }.toMutableSet()
        val toAdd = mutableListOf<AccountProfile>()
        var skipped = 0
        parsed.forEach { entry ->
            val key = entry.email.trim().lowercase()
            if (key.isNotEmpty() && existingEmails.contains(key)) {
                skipped++
            } else {
                existingEmails.add(key)
                toAdd.add(
                    AccountProfile(
                        id = ProfileRepository.generateProfileId(),
                        name = entry.name,
                        email = entry.email,
                        cardNumber = entry.cardNumber,
                        note = entry.note,
                        colorIndex = (profiles.size + toAdd.size) % AppColors.ProfilePalette.size,
                    ),
                )
            }
        }

        if (toAdd.isEmpty()) return 0 to skipped

        val shouldSelectFirst = activeProfile == null
        val firstNew = toAdd.first()
        updateSnapshot(
            snapshot.copy(
                profiles = profiles + toAdd,
                settings = if (shouldSelectFirst) {
                    settings.copy(activeProfileId = firstNew.id)
                } else {
                    settings
                },
            ),
        )
        if (shouldSelectFirst) {
            selectProfile(firstNew.id)
        }
        return toAdd.size to skipped
    }

    fun updateSettings(newSettings: AppSettings) {
        updateSnapshot(snapshot.copy(settings = newSettings))
    }

    fun setCurrentUrlAsDefaultHome(): String? {
        val url = webViewController.uiState.currentUrl.trim()
        if (url.isBlank()) return null
        updateSettings(settings.copy(defaultHomeUrl = url))
        return url
    }

    fun clearActiveProfileCookies() {
        val current = activeProfile ?: return
        webViewController.clearProfileCookies(current.id, reloadUrlIfActive = startUrlFor(current))
    }

    fun clearProfileCookies(profileId: String) {
        val target = profiles.firstOrNull { it.id == profileId } ?: return
        webViewController.clearProfileCookies(target.id, reloadUrlIfActive = startUrlFor(target))
    }

    fun exportBackupJson(): String = repository.exportToJson(snapshot)

    fun importBackupJson(rawJson: String): Result<ImportResult> {
        val result = repository.importFromJson(rawJson, snapshot)
        result.onSuccess { imported ->
            updateSnapshot(imported.snapshot)
            ensureActiveProfileLoaded()
        }
        return result
    }

    private fun updateSnapshot(newSnapshot: AppStateSnapshot) {
        snapshot = newSnapshot
        repository.save(newSnapshot)
    }
}
