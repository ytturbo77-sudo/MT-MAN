package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.DiagnosticRepository
import com.example.core.database.GamingSessionEntity
import com.example.core.database.MtManDatabase
import com.example.core.database.UserProfileEntity
import com.example.core.performance.PerformanceEngine
import com.example.core.sensors.SensorEngine
import com.example.core.shizuku.ShizukuConnectionState
import com.example.core.shizuku.ShizukuManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MtManRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: MtManDatabase
    private lateinit var repo: DiagnosticRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MtManDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = DiagnosticRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app name matches MT MAN in English and Arabic locales`() {
        assertEquals("MT MAN", context.getString(R.string.app_name))
        val arConfig = Configuration(context.resources.configuration)
        arConfig.setLocale(Locale.forLanguageTag("ar"))
        val arCtx = context.createConfigurationContext(arConfig)
        assertEquals("MT MAN", arCtx.getString(R.string.app_name))
        assertEquals("الرئيسية", arCtx.getString(R.string.nav_dashboard))
    }

    @Test
    fun `room database persists gaming session and exports safe CSV and JSON`() = runTest {
        val sessionId = repo.createSession(
            GamingSessionEntity(
                gameName = "=FormulaTest",
                packageName = "com.test.game",
                startedAtMs = 1000L,
                endedAtMs = 61000L,
                durationMs = 60000L,
                avgLatencyMs = 34.5,
                maxLatencyMs = 58.0,
                packetLossPercent = 0.0,
                refreshRateHz = 120f,
                hasGyroscope = true,
                endpointLabel = "Cloudflare"
            )
        )
        assertTrue(sessionId > 0L)

        val stored = repo.sessions.first()
        assertEquals(1, stored.size)

        val csv = repo.exportSessionsCsv(stored)
        // Verifies formula-injection neutralization prefixing '=' with "'"
        assertTrue(csv.contains("'=FormulaTest"))

        val json = repo.exportSessionsJson(stored)
        assertTrue(json.contains("com.test.game"))
    }

    @Test
    fun `room database persists and deletes sensitivity profiles`() = runTest {
        val id = repo.saveProfile(
            UserProfileEntity(
                profileName = "Sniping",
                gameTitle = "Shooter",
                cameraSensitivity = 95f,
                gyroSensitivity = 210f
            )
        )
        assertEquals(1, repo.userProfiles.first().size)
        repo.deleteProfile(id)
        assertEquals(0, repo.userProfiles.first().size)
    }

    @Test
    fun `performance engine never fabricates third party game FPS`() {
        val engine = PerformanceEngine(context)
        val snap = engine.captureSnapshot(measuredAppFps = 60f)
        assertTrue(snap.cpuCores >= 1)
        assertEquals(null, snap.thirdPartyGameFps)
        assertNotNull(engine.getDeviceHardwareInfo().manufacturer)
    }

    @Test
    fun `sensor engine exposes all six tracked gaming sensor definitions`() {
        val engine = SensorEngine(context)
        val list = engine.inspectAllSensors()
        assertEquals(6, list.size)
    }

    @Test
    fun `shizuku manager handles missing service safely and blocks allowlist checks`() {
        val events = mutableListOf<String>()
        val manager = ShizukuManager(context) { action, result, _ ->
            events.add("$action:$result")
        }
        manager.refreshState()
        assertEquals(ShizukuConnectionState.DISCONNECTED, manager.state.value.connectionState)
        val (allowed, msg) = manager.verifyAllowlistedOperation("read_binder_info")
        assertFalse(allowed)
        assertTrue(msg.contains("Blocked"))
        assertTrue(events.isNotEmpty())
    }
}
