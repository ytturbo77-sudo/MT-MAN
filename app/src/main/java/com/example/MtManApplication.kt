package com.example

import android.app.Application
import com.example.core.common.PreferencesRepository
import com.example.core.database.DiagnosticRepository
import com.example.core.database.MtManDatabase
import com.example.core.monitoring.TelemetryCoordinator
import com.example.core.network.NetworkEngine
import com.example.core.performance.PerformanceEngine
import com.example.core.sensors.SensorEngine
import com.example.core.shizuku.ShizukuManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Clean manual dependency injection container (compatible with AGP 9.1.1 / Kotlin 2.4.21
 * without Hilt annotation-processor plugin incompatibilities).
 */
class AppContainer(context: ContextWrapperHelper) {
    val applicationContext = context.appContext
    val database = MtManDatabase.getInstance(applicationContext)
    val repository = DiagnosticRepository(database)
    val preferences = PreferencesRepository(applicationContext)
    val performanceEngine = PerformanceEngine(applicationContext)
    val networkEngine = NetworkEngine(applicationContext)
    val sensorEngine = SensorEngine(applicationContext)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val shizukuManager = ShizukuManager(applicationContext) { action, result, details ->
        appScope.launch {
            runCatching { repository.logAudit("SHIZUKU", action, result, details) }
        }
    }

    val telemetryCoordinator = TelemetryCoordinator(
        context = applicationContext,
        performanceEngine = performanceEngine,
        networkEngine = networkEngine,
        sensorEngine = sensorEngine,
        repository = repository
    )
}

class ContextWrapperHelper(val appContext: android.content.Context)

class MtManApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(ContextWrapperHelper(applicationContext))
        container.shizukuManager.registerListeners()
        container.appScope.launch {
            container.preferences.preferencesFlow.collect { prefs ->
                container.telemetryCoordinator.updatePreferences(prefs)
            }
        }
    }
}
