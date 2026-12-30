package com.example.feature.gaminghud

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.MtManApplication
import com.example.R
import com.example.core.common.HudMode
import com.example.core.common.UserPreferences
import com.example.core.common.formatBytesMb
import com.example.core.common.formatDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

class GamingHudService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var collectJob: Job? = null

    private var headerTitle: TextView? = null
    private var metricsContainer: LinearLayout? = null
    private var sparklineView: MiniSparklineView? = null
    private var isMinimized = false
    private var currentPrefs = UserPreferences()

    private val app by lazy { application as MtManApplication }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CYCLE_MODE -> {
                serviceScope.launch {
                    val next = when (currentPrefs.hudMode) {
                        HudMode.MINI -> HudMode.PRO
                        HudMode.PRO -> HudMode.FULL
                        HudMode.FULL -> HudMode.MINI
                    }
                    app.container.preferences.setHudMode(next)
                }
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        app.container.telemetryCoordinator.setHudRunning(true)
        app.container.telemetryCoordinator.startCoreMonitoring()

        if (rootView == null) {
            createOverlayView()
        }
        startCollecting()
        return START_STICKY
    }

    override fun onDestroy() {
        collectJob?.cancel()
        removeOverlayView()
        app.container.telemetryCoordinator.setHudRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startCollecting() {
        collectJob?.cancel()
        val coordinator = app.container.telemetryCoordinator
        collectJob = serviceScope.launch {
            combine(
                app.container.preferences.preferencesFlow,
                coordinator.performance,
                coordinator.networkStats,
                coordinator.activeSession
            ) { prefs, perf, net, session ->
                Triple(prefs, perf, Pair(net, session))
            }.collect { (prefs, perf, netAndSession) ->
                currentPrefs = prefs
                val (net, session) = netAndSession
                updateOverlayStyle(prefs)
                renderTelemetry(prefs, perf, net, session)
            }
        }
    }

    private fun createOverlayView() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = currentPrefs.hudPosX
            y = currentPrefs.hudPosY
        }
        layoutParams = params

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(8)
            setPadding(pad, pad, pad, pad)
            background = createHudBackground(currentPrefs.hudOpacity)
        }

        // Compact header bar with drag handle, mode pill, minimize, close
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = "MT MAN"
            setTextColor(Color.parseColor("#E51937"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(0, 0, dp(8), 0)
        }
        headerTitle = title
        header.addView(title)

        val modeBtn = TextView(this).apply {
            text = "MODE"
            setTextColor(Color.parseColor("#E6EAF0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(6), dp(2), dp(6), dp(2))
            background = createChipBackground()
            setOnClickListener {
                serviceScope.launch {
                    val next = when (currentPrefs.hudMode) {
                        HudMode.MINI -> HudMode.PRO
                        HudMode.PRO -> HudMode.FULL
                        HudMode.FULL -> HudMode.MINI
                    }
                    app.container.preferences.setHudMode(next)
                }
            }
        }
        header.addView(modeBtn)

        val minBtn = TextView(this).apply {
            text = "−"
            setTextColor(Color.parseColor("#C9D1D9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(0), dp(6), dp(0))
            setOnClickListener {
                isMinimized = !isMinimized
                metricsContainer?.visibility = if (isMinimized) View.GONE else View.VISIBLE
                sparklineView?.visibility = if (isMinimized || currentPrefs.hudMode != HudMode.FULL) View.GONE else View.VISIBLE
                text = if (isMinimized) "+" else "−"
            }
        }
        header.addView(minBtn)

        val closeBtn = TextView(this).apply {
            text = "×"
            setTextColor(Color.parseColor("#FF5C72"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(6), dp(0), dp(2), dp(0))
            setOnClickListener { stopSelf() }
        }
        header.addView(closeBtn)

        container.addView(header)

        val metrics = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, 0)
        }
        metricsContainer = metrics
        container.addView(metrics)

        val spark = MiniSparklineView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(170), dp(28)).apply {
                topMargin = dp(4)
            }
            visibility = View.GONE
        }
        sparklineView = spark
        container.addView(spark)

        attachDragListener(container, params)

        rootView = container
        runCatching { windowManager?.addView(container, params) }
    }

    private fun attachDragListener(view: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 4 || abs(dy) > 4) moved = true
                    params.x = (initialX + dx).coerceAtLeast(0)
                    params.y = (initialY + dy).coerceAtLeast(0)
                    runCatching { windowManager?.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        serviceScope.launch {
                            app.container.preferences.setHudPosition(params.x, params.y)
                        }
                    }
                    moved
                }
                else -> false
            }
        }
    }

    private fun updateOverlayStyle(prefs: UserPreferences) {
        val rv = rootView ?: return
        rv.background = createHudBackground(prefs.hudOpacity)
        rv.scaleX = prefs.hudScale
        rv.scaleY = prefs.hudScale
        rv.pivotX = 0f
        rv.pivotY = 0f
        headerTitle?.text = "MT • ${prefs.hudMode.name}"
    }

    private fun renderTelemetry(
        prefs: UserPreferences,
        perf: com.example.core.performance.PerformanceSnapshot,
        net: com.example.core.network.NetworkStatsSnapshot,
        session: com.example.core.monitoring.ActiveSessionState?
    ) {
        val container = metricsContainer ?: return
        if (isMinimized) return
        container.removeAllViews()

        val pingText = net.latestLatencyMs?.let { String.format(java.util.Locale.US, "%.0f ms", it) } ?: "N/A"
        val jitterText = net.jitterMs?.let { String.format(java.util.Locale.US, "%.1f ms", it) } ?: "N/A"
        val lossText = net.packetLossPercent?.let { String.format(java.util.Locale.US, "%.0f%%", it) } ?: "N/A"
        val tempText = perf.batteryTempCelsius?.let { String.format(java.util.Locale.US, "%.1f°C", it) } ?: "N/A"
        val batText = perf.batteryPercent?.let { "$it%" } ?: "N/A"
        val ramText = formatBytesMb(perf.availableRamBytes)
        val hzText = if (perf.currentRefreshRateHz > 0f) "${perf.currentRefreshRateHz.toInt()} Hz" else "N/A"
        val hasGyro = app.container.sensorEngine.hasHardwareGyroscope()

        when (prefs.hudMode) {
            HudMode.MINI -> {
                val parts = mutableListOf<String>()
                if (prefs.hudShowLatency) parts.add("PNG $pingText")
                if (prefs.hudShowTemp) parts.add(tempText)
                if (prefs.hudShowBattery) parts.add("BAT $batText")
                container.addView(makeLine(parts.joinToString("  |  ").ifEmpty { "Hidden" }, "#F0F4F8"))
            }
            HudMode.PRO -> {
                val row1 = mutableListOf<String>()
                if (prefs.hudShowLatency) row1.add("PNG $pingText")
                if (prefs.hudShowJitter) row1.add("JIT $jitterText")
                if (prefs.hudShowPacketLoss) row1.add("LOS $lossText")
                if (row1.isNotEmpty()) container.addView(makeLine(row1.joinToString("  "), "#F0F4F8"))

                val row2 = mutableListOf<String>()
                if (prefs.hudShowTemp) row2.add("TMP $tempText")
                if (prefs.hudShowRam) row2.add("RAM $ramText")
                if (prefs.hudShowRefreshRate) row2.add(hzText)
                if (row2.isNotEmpty()) container.addView(makeLine(row2.joinToString("  "), "#C9D1D9"))
            }
            HudMode.FULL -> {
                if (prefs.hudShowLatency || prefs.hudShowJitter || prefs.hudShowPacketLoss) {
                    container.addView(makeLine("NET  $pingText  |  JIT $jitterText  |  LOS $lossText", "#F0F4F8"))
                }
                if (prefs.hudShowTemp || prefs.hudShowBattery) {
                    container.addView(makeLine("PWR  $tempText  |  BAT $batText ${if (perf.isCharging) "CHG" else ""}", "#FFB74D"))
                }
                if (prefs.hudShowRam || prefs.hudShowRefreshRate) {
                    container.addView(makeLine("SYS  RAM $ramText  |  $hzText  |  ${perf.thermalStatusLabel}", "#C9D1D9"))
                }
                container.addView(makeLine("GAME FPS: N/A (OS Restricted)", "#9AA4B2"))
                if (prefs.hudShowSensors) {
                    container.addView(makeLine("GYRO: ${if (hasGyro) "Hardware OK" else "Missing"}  |  CONN: ${net.connection.typeLabel}", "#7CE38B"))
                }
                if (session != null) {
                    container.addView(makeLine("REC ${session.gameName.take(12)}  ${formatDuration(session.elapsedMs)}", "#E51937"))
                }
            }
        }

        val showSpark = prefs.hudMode == HudMode.FULL && !isMinimized && net.latencyHistory.size >= 2
        sparklineView?.visibility = if (showSpark) View.VISIBLE else View.GONE
        if (showSpark) sparklineView?.updateValues(net.latencyHistory)
    }

    private fun makeLine(textValue: String, hexColor: String): TextView = TextView(this).apply {
        text = textValue
        setTextColor(Color.parseColor(hexColor))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        setPadding(0, dp(1), 0, dp(1))
    }

    private fun removeOverlayView() {
        rootView?.let { rv ->
            runCatching { windowManager?.removeView(rv) }
        }
        rootView = null
    }

    private fun createHudBackground(opacity: Float): GradientDrawable {
        val alphaInt = (opacity.coerceIn(0.35f, 1.0f) * 255).toInt()
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(Color.argb(alphaInt, 12, 13, 17))
            setStroke(dp(1), Color.argb((alphaInt * 0.85f).toInt(), 229, 25, 55))
        }
    }

    private fun createChipBackground(): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(4).toFloat()
            setColor(Color.parseColor("#2A2E38"))
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.hud_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.hud_notification_text)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, GamingHudService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val cycleIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, GamingHudService::class.java).setAction(ACTION_CYCLE_MODE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.hud_notification_title))
            .setContentText(getString(R.string.hud_notification_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, "Cycle Mode", cycleIntent)
            .addAction(0, getString(R.string.action_stop_hud), stopIntent)
            .build()
    }

    private class MiniSparklineView(context: Context) : View(context) {
        private var values: List<Double> = emptyList()
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E51937")
            strokeWidth = 3f
            style = Paint.Style.STROKE
        }
        private val bgPaint = Paint().apply {
            color = Color.parseColor("#181A20")
            style = Paint.Style.FILL
        }

        fun updateValues(newValues: List<Double>) {
            values = newValues.takeLast(30)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
            if (values.size < 2) return
            val min = values.minOrNull() ?: 0.0
            val max = (values.maxOrNull() ?: 1.0).coerceAtLeast(min + 1.0)
            val path = Path()
            val stepX = width.toFloat() / (values.size - 1).coerceAtLeast(1)
            values.forEachIndexed { idx, v ->
                val x = idx * stepX
                val norm = ((v - min) / (max - min)).toFloat()
                val y = height - 4f - (norm * (height - 8f))
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, linePaint)
        }
    }

    companion object {
        const val CHANNEL_ID = "mt_man_hud_channel"
        const val NOTIFICATION_ID = 7001
        const val ACTION_START = "com.example.action.HUD_START"
        const val ACTION_STOP = "com.example.action.HUD_STOP"
        const val ACTION_CYCLE_MODE = "com.example.action.HUD_CYCLE_MODE"

        fun start(context: Context) {
            val intent = Intent(context, GamingHudService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, GamingHudService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
