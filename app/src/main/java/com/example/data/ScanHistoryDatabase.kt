package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "scan_history")
data class ScanRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMs: Long,
    val verdict: String,
    val headline: String,
    val summary: String,
    val scamType: String,
    val redFlagsJson: String,
    val nextStepsJson: String,
    val linksJson: String,
    val extractedText: String,
    val redactedText: String,
    val piiMaskedCount: Int,
    val sourceLabel: String,
    val fallbackNotice: String?,
    val aiErrorDetail: String?,
    val screenshotCachePath: String?,
    val isReported: Boolean,
    val regionCode: String
)

@Entity(tableName = "flagged_reports")
data class FlaggedReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val scanId: Long,
    val timestampMs: Long,
    val reason: String,
    val verdict: String,
    val sourceLabel: String,
    val note: String
)

@Dao
interface ScanHistoryDao {
    @Query("SELECT * FROM scan_history ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<ScanRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScan(entity: ScanRecordEntity): Long

    @Query("UPDATE scan_history SET isReported = 1 WHERE id = :id")
    suspend fun markReported(id: Long)

    @Query("DELETE FROM scan_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scan_history")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlagReport(report: FlaggedReportEntity)
}

@Database(
    entities = [ScanRecordEntity::class, FlaggedReportEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ScanHistoryDatabase : RoomDatabase() {
    abstract fun dao(): ScanHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: ScanHistoryDatabase? = null

        fun getInstance(context: Context): ScanHistoryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ScanHistoryDatabase::class.java,
                    "scamcheck_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class ScanHistoryRepository(private val dao: ScanHistoryDao) {
    val history: Flow<List<ScanRecordEntity>> = dao.observeAll()

    suspend fun saveReport(report: ScanReport): Long {
        return dao.insertScan(report.toEntity())
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()

    suspend fun flagResult(report: ScanReport, reason: String, note: String) {
        if (report.id > 0L) {
            dao.markReported(report.id)
        }
        dao.insertFlagReport(
            FlaggedReportEntity(
                scanId = report.id,
                timestampMs = System.currentTimeMillis(),
                reason = reason,
                verdict = report.verdict.storageValue,
                sourceLabel = report.source.label,
                note = note.trim()
            )
        )
    }

    fun entityToModel(entity: ScanRecordEntity): ScanReport {
        val redFlags = jsonToStringList(entity.redFlagsJson)
        val nextSteps = jsonToStringList(entity.nextStepsJson)
        val links = jsonToLinks(entity.linksJson)
        val source = AnalysisSource.entries.firstOrNull { it.label == entity.sourceLabel }
            ?: AnalysisSource.OFFLINE_RULES
        return ScanReport(
            id = entity.id,
            timestampMs = entity.timestampMs,
            verdict = VerdictLevel.fromStorage(entity.verdict),
            headline = entity.headline,
            summary = entity.summary,
            scamType = entity.scamType,
            redFlags = redFlags,
            nextSteps = nextSteps,
            links = links,
            extractedText = entity.extractedText,
            redactedText = entity.redactedText,
            piiMaskedCount = entity.piiMaskedCount,
            source = source,
            fallbackNotice = entity.fallbackNotice,
            aiErrorDetail = entity.aiErrorDetail,
            screenshotCachePath = entity.screenshotCachePath,
            isReported = entity.isReported,
            regionCode = entity.regionCode
        )
    }

    private fun ScanReport.toEntity(): ScanRecordEntity = ScanRecordEntity(
        id = id,
        timestampMs = timestampMs,
        verdict = verdict.storageValue,
        headline = headline,
        summary = summary,
        scamType = scamType,
        redFlagsJson = stringListToJson(redFlags),
        nextStepsJson = stringListToJson(nextSteps),
        linksJson = linksToJson(links),
        extractedText = extractedText,
        redactedText = redactedText,
        piiMaskedCount = piiMaskedCount,
        sourceLabel = source.label,
        fallbackNotice = fallbackNotice,
        aiErrorDetail = aiErrorDetail,
        screenshotCachePath = screenshotCachePath,
        isReported = isReported,
        regionCode = regionCode
    )

    private fun stringListToJson(items: List<String>): String =
        JSONArray().apply { items.forEach { put(it) } }.toString()

    private fun jsonToStringList(raw: String): List<String> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
    }.getOrDefault(emptyList())

    private fun linksToJson(links: List<LinkFinding>): String =
        JSONArray().apply {
            links.forEach { link ->
                put(
                    JSONObject().apply {
                        put("value", link.value)
                        put("isQrCode", link.isQrCode)
                        put("riskLevel", link.riskLevel.storageValue)
                        put("reason", link.reason)
                        link.resolvedUrl?.let { put("resolvedUrl", it) }
                        link.resolvedRiskLevel?.let { put("resolvedRiskLevel", it.storageValue) }
                        link.resolvedReason?.let { put("resolvedReason", it) }
                    }
                )
            }
        }.toString()

    private fun jsonToLinks(raw: String): List<LinkFinding> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val resolvedUrl = obj.optString("resolvedUrl").takeIf { it.isNotBlank() }
            val resolvedRiskStr = obj.optString("resolvedRiskLevel").takeIf { it.isNotBlank() }
            val resolvedReason = obj.optString("resolvedReason").takeIf { it.isNotBlank() }
            LinkFinding(
                value = obj.optString("value"),
                isQrCode = obj.optBoolean("isQrCode", false),
                riskLevel = VerdictLevel.fromStorage(obj.optString("riskLevel")),
                reason = obj.optString("reason"),
                resolvedUrl = resolvedUrl,
                resolvedRiskLevel = resolvedRiskStr?.let { VerdictLevel.fromStorage(it) },
                resolvedReason = resolvedReason
            )
        }
    }.getOrDefault(emptyList())
}
