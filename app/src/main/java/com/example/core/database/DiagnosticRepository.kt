package com.example.core.database

import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class DiagnosticRepository(private val db: MtManDatabase) {
    val sessions: Flow<List<GamingSessionEntity>> = db.gamingSessionDao().getAllSessions()
    val recentPerformance: Flow<List<PerformanceRecordEntity>> = db.performanceRecordDao().getRecentRecords(120)
    val recentNetwork: Flow<List<NetworkRecordEntity>> = db.networkRecordDao().getRecentRecords(120)
    val networkInterruptions: Flow<List<NetworkRecordEntity>> = db.networkRecordDao().getInterruptions()
    val sensorDiagnostics: Flow<List<SensorDiagnosticEntity>> = db.sensorDiagnosticDao().getAllDiagnostics()
    val userProfiles: Flow<List<UserProfileEntity>> = db.userProfileDao().getAllProfiles()
    val optimizationHistory: Flow<List<OptimizationHistoryEntity>> = db.optimizationHistoryDao().getAllHistory()
    val auditLogs: Flow<List<AuditLogEntity>> = db.auditLogDao().getRecentLogs()
    val deviceSnapshots: Flow<List<DeviceSnapshotEntity>> = db.deviceSnapshotDao().getAllSnapshots()

    suspend fun saveDeviceSnapshot(snapshot: DeviceSnapshotEntity): Long =
        db.deviceSnapshotDao().insertSnapshot(snapshot)

    suspend fun createSession(session: GamingSessionEntity): Long =
        db.gamingSessionDao().insertSession(session)

    suspend fun updateSession(session: GamingSessionEntity) =
        db.gamingSessionDao().updateSession(session)

    suspend fun deleteSession(id: Long) =
        db.gamingSessionDao().deleteSessionById(id)

    suspend fun recordPerformance(record: PerformanceRecordEntity): Long =
        db.performanceRecordDao().insertRecord(record)

    suspend fun recordNetwork(record: NetworkRecordEntity): Long =
        db.networkRecordDao().insertRecord(record)

    suspend fun clearNetworkHistory() = db.networkRecordDao().clearAll()

    suspend fun recordSensorDiagnostic(entry: SensorDiagnosticEntity): Long =
        db.sensorDiagnosticDao().insertDiagnostic(entry)

    suspend fun saveProfile(profile: UserProfileEntity): Long =
        db.userProfileDao().upsertProfile(profile)

    suspend fun deleteProfile(id: Long) =
        db.userProfileDao().deleteProfileById(id)

    suspend fun recordOptimization(entry: OptimizationHistoryEntity): Long =
        db.optimizationHistoryDao().insertHistory(entry)

    suspend fun logAudit(category: String, action: String, result: String, details: String = "") {
        db.auditLogDao().insertLog(
            AuditLogEntity(
                category = category.take(40),
                action = action.take(80),
                result = result.take(32),
                details = details.take(400)
            )
        )
    }

    suspend fun clearAuditLogs() = db.auditLogDao().clearAll()

    suspend fun pruneOldPerformanceRecords(maxAgeDays: Int = 7) {
        val cutoff = System.currentTimeMillis() - (maxAgeDays * 86_400_000L)
        db.performanceRecordDao().pruneOlderThan(cutoff)
    }

    fun exportSessionsJson(sessions: List<GamingSessionEntity>): String {
        val array = JSONArray()
        sessions.forEach { s ->
            val obj = JSONObject().apply {
                put("id", s.id)
                put("gameName", s.gameName)
                put("packageName", s.packageName)
                put("startedAtMs", s.startedAtMs)
                put("endedAtMs", s.endedAtMs)
                put("durationMs", s.durationMs)
                put("avgLatencyMs", s.avgLatencyMs ?: JSONObject.NULL)
                put("maxLatencyMs", s.maxLatencyMs ?: JSONObject.NULL)
                put("minLatencyMs", s.minLatencyMs ?: JSONObject.NULL)
                put("avgJitterMs", s.avgJitterMs ?: JSONObject.NULL)
                put("packetLossPercent", s.packetLossPercent ?: JSONObject.NULL)
                put("avgTempCelsius", s.avgTempCelsius?.toDouble() ?: JSONObject.NULL)
                put("maxTempCelsius", s.maxTempCelsius?.toDouble() ?: JSONObject.NULL)
                put("avgAvailableRamBytes", s.avgAvailableRamBytes)
                put("minAvailableRamBytes", s.minAvailableRamBytes)
                put("refreshRateHz", s.refreshRateHz.toDouble())
                put("hasGyroscope", s.hasGyroscope)
                put("endpointLabel", s.endpointLabel)
                put("limitationsNote", s.limitationsNote)
                put("status", s.status)
            }
            array.put(obj)
        }
        return array.toString(2)
    }

    fun exportSessionsCsv(sessions: List<GamingSessionEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("id,gameName,packageName,startedAtMs,durationMs,avgLatencyMs,maxLatencyMs,minLatencyMs,avgJitterMs,packetLossPercent,avgTempCelsius,maxTempCelsius,avgAvailableRamMB,refreshRateHz,hasGyroscope,endpoint,status")
        sessions.forEach { s ->
            val safeGame = csvEscape(s.gameName)
            val safePkg = csvEscape(s.packageName)
            val safeEndpoint = csvEscape(s.endpointLabel)
            sb.appendLine(
                "${s.id},$safeGame,$safePkg,${s.startedAtMs},${s.durationMs}," +
                    "${s.avgLatencyMs ?: ""},${s.maxLatencyMs ?: ""},${s.minLatencyMs ?: ""}," +
                    "${s.avgJitterMs ?: ""},${s.packetLossPercent ?: ""}," +
                    "${s.avgTempCelsius ?: ""},${s.maxTempCelsius ?: ""}," +
                    "${s.avgAvailableRamBytes / (1024L * 1024L)},${s.refreshRateHz}," +
                    "${s.hasGyroscope},$safeEndpoint,${s.status}"
            )
        }
        return sb.toString()
    }

    fun exportNetworkCsv(records: List<NetworkRecordEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("id,timestampMs,endpointHost,connectionType,latencyMs,jitterMs,packetLossPercent,dnsLookupMs,downloadMbps,uploadMbps,success,errorReason")
        records.forEach { r ->
            sb.appendLine(
                "${r.id},${r.timestampMs},${csvEscape(r.endpointHost)},${csvEscape(r.connectionType)}," +
                    "${r.latencyMs ?: ""},${r.jitterMs ?: ""},${r.packetLossPercent ?: ""}," +
                    "${r.dnsLookupMs ?: ""},${r.downloadMbps ?: ""},${r.uploadMbps ?: ""}," +
                    "${r.success},${csvEscape(r.errorReason ?: "")}"
            )
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        // Neutralize spreadsheet formula injection
        val sanitized = if (value.startsWith('=') || value.startsWith('+') || value.startsWith('-') || value.startsWith('@')) {
            "'$value"
        } else {
            value
        }
        return if (needsQuotes) "\"${sanitized.replace("\"", "\"\"")}\"" else sanitized
    }
}
