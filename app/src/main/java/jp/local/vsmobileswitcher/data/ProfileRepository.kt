package jp.local.vsmobileswitcher.data

import android.content.Context
import jp.local.vsmobileswitcher.model.AppStateSnapshot
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class ProfileRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataFile = File(appContext.filesDir, "vsm_profiles_v1.json")
    private val tempFile = File(appContext.filesDir, "vsm_profiles_v1.json.tmp")

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): AppStateSnapshot {
        if (!dataFile.exists()) return AppStateSnapshot()
        return runCatching {
            val content = dataFile.readText(Charsets.UTF_8)
            json.decodeFromString<AppStateSnapshot>(content)
        }.getOrElse {
            AppStateSnapshot()
        }
    }

    fun save(snapshot: AppStateSnapshot) {
        val encoded = json.encodeToString(snapshot)
        tempFile.writeText(encoded, Charsets.UTF_8)
        if (dataFile.exists()) {
            dataFile.delete()
        }
        if (!tempFile.renameTo(dataFile)) {
            dataFile.writeText(encoded, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    fun exportToJson(snapshot: AppStateSnapshot): String = json.encodeToString(snapshot)

    fun importFromJson(rawJson: String, current: AppStateSnapshot): Result<ImportResult> {
        return runCatching {
            val incoming = json.decodeFromString<AppStateSnapshot>(rawJson)
            val existingEmails = current.profiles.map { it.email.trim().lowercase() }.toMutableSet()
            val existingIds = current.profiles.map { it.id }.toMutableSet()

            val merged = current.profiles.toMutableList()
            var addedCount = 0
            var skippedCount = 0

            incoming.profiles.forEach { imported ->
                val normalizedEmail = imported.email.trim().lowercase()
                if (normalizedEmail.isNotEmpty() && existingEmails.contains(normalizedEmail)) {
                    skippedCount++
                } else {
                    val safeId = if (imported.id.isNotBlank() && !existingIds.contains(imported.id)) {
                        imported.id
                    } else {
                        generateProfileId()
                    }
                    existingIds.add(safeId)
                    if (normalizedEmail.isNotEmpty()) existingEmails.add(normalizedEmail)
                    merged.add(imported.copy(id = safeId))
                    addedCount++
                }
            }

            val updatedSettings = current.settings.copy(
                defaultHomeUrl = incoming.settings.defaultHomeUrl.ifBlank { current.settings.defaultHomeUrl },
                resetHourJst = incoming.settings.resetHourJst.coerceIn(0, 23),
                promotionMatchThreshold = incoming.settings.promotionMatchThreshold.coerceAtLeast(1),
                promotionWinRatePercent = incoming.settings.promotionWinRatePercent.coerceIn(1, 99),
                activeProfileId = current.settings.activeProfileId ?: merged.firstOrNull { !it.archived }?.id,
            )

            ImportResult(
                snapshot = current.copy(settings = updatedSettings, profiles = merged),
                addedCount = addedCount,
                skippedCount = skippedCount,
            )
        }
    }

    companion object {
        fun generateProfileId(): String = "vsm_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    }
}

data class ImportResult(
    val snapshot: AppStateSnapshot,
    val addedCount: Int,
    val skippedCount: Int,
)
