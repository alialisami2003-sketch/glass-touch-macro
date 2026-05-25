package com.example

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.SavedStateRegistryController
import com.example.database.AppDatabase
import com.example.database.AppSettings
import com.example.database.MacroPoint
import com.example.database.MacroRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

import android.content.SharedPreferences

class MacroAccessibilityService : AccessibilityService() {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + job)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var repository: MacroRepository

    // Map to keep track of added views and their LayoutParams
    private val activeOverlays = mutableMapOf<String, Pair<View, WindowManager.LayoutParams>>()

    // Temporary list to hold newly created LifecycleOwners to destroy later
    private val activeLifecycles = mutableListOf<OverlayLifecycleOwner>()

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "key_language") {
            val lang = LocaleHelper.getSavedLanguage(this)
            LocaleHelper.applyLocale(this, lang)
            // Refresh overlays completely with new localized labels
            scope.launch {
                val settings = repository.getSettings()
                val points = repository.getAllPoints()
                updateFloatingUI(settings, points)
                showNotification(settings)
            }
        }
    }

    companion object {
        var instance: MacroAccessibilityService? = null
            private set
    }

    override fun attachBaseContext(newBase: Context) {
        val lang = LocaleHelper.getSavedLanguage(newBase)
        val context = LocaleHelper.applyLocale(newBase, lang)
        super.attachBaseContext(context)
    }

    override fun onCreate() {
        val lang = LocaleHelper.getSavedLanguage(this)
        LocaleHelper.applyLocale(this, lang)
        super.onCreate()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val db = AppDatabase.getDatabase(this)
        repository = MacroRepository(db.dao())
        
        val prefs = getSharedPreferences("glass_touch_prefs", Context.MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
    }

    override fun onDestroy() {
        val prefs = getSharedPreferences("glass_touch_prefs", Context.MODE_PRIVATE)
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        super.onDestroy()
        instance = null
        removeOverlays()
        job.cancel()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this

        // Observe configurations from the repository reactively
        scope.launch {
            repository.settingsFlow.collectLatest { settings ->
                showNotification(settings)

                // Get current points
                repository.allPointsFlow.collectLatest { points ->
                    updateFloatingUI(settings, points)
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {
        // Essential override for accessibility services, no events required for simple overlay clicking
    }

    override fun onInterrupt() {
        // Mandatory callback
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            when (intent.action) {
                "ACTION_TOGGLE_UI" -> {
                    scope.launch {
                        val current = repository.getSettings()
                        repository.saveSettings(current.copy(isUiVisible = !current.isUiVisible))
                    }
                }
                "ACTION_STOP_SERVICE" -> {
                    scope.launch {
                        val current = repository.getSettings()
                        repository.saveSettings(current.copy(isServiceEnabled = false))
                    }
                }
            }
        }
        return START_STICKY
    }

    /**
     * Rebuilds overlay floaters based on settings & current points
     */
    private fun updateFloatingUI(settings: AppSettings, points: List<MacroPoint>) {
        val lang = LocaleHelper.getSavedLanguage(this)
        LocaleHelper.applyLocale(this, lang)
        removeOverlays()

        if (!settings.isServiceEnabled || !settings.isUiVisible) {
            // Service is completely disabled or hidden in invisible mode
            // Showing only a subtle gear controller in invisible mode if requested, or nothing
            // We show NOTHING to strictly mimic the requested invisible mode: allowing natural phone interaction.
            return
        }

        val scale = settings.buttonScale
        val opacity = settings.buttonOpacity

        // 1. Optional Delayed Click Button Overlay
        if (settings.isDelayedButtonVisible) {
            val delayedPoint = points.find { it.type == "DELAYED" } ?: MacroPoint(xRatio = 0.25f, yRatio = 0.4f, type = "DELAYED")
            createOverlay(
                tag = "DELAYED",
                point = delayedPoint,
                scale = scale,
                opacity = opacity,
                labelText = getString(R.string.delayed_point_label),
                isPaused = settings.isDelayedClickPaused,
                onPauseToggle = {
                    scope.launch {
                        val current = repository.getSettings()
                        repository.saveSettings(current.copy(isDelayedClickPaused = !current.isDelayedClickPaused))
                    }
                },
                onClick = { currentPoint, lastX, lastY ->
                    if (!settings.isDelayedClickPaused) {
                        // Make overlays non-touchable instantly and trigger countdown
                        setOverlaysTouchable(false)
                        handler.postDelayed({
                            clickAt(lastX, lastY) {
                                setOverlaysTouchable(true)
                            }
                        }, settings.delayedClickMs.toLong())
                    }
                }
            )
        }

        // 2. Macro Master / Slaves System
        if (settings.isMacroActive) {
            // Master Trigger Button
            val masterPoint = points.find { it.type == "MASTER" } ?: MacroPoint(xRatio = 0.5f, yRatio = 0.5f, type = "MASTER")
            val slaves = points.filter { it.type == "SLAVE" }

            createOverlay(
                tag = "MASTER",
                point = masterPoint,
                scale = scale + 6, // Slightly larger
                opacity = opacity,
                labelText = getString(R.string.master_point_label),
                accentColor = Color(0xFFE91E63), // Pink accent
                isPaused = settings.isMacroPaused,
                onPauseToggle = {
                    scope.launch {
                        val current = repository.getSettings()
                        repository.saveSettings(current.copy(isMacroPaused = !current.isMacroPaused))
                    }
                },
                onClick = { _, _, _ ->
                    if (!settings.isMacroPaused) {
                        triggerMacroSequential(slaves)
                    }
                }
            )

            // Dynamic Slave Buttons
            slaves.forEachIndexed { index, slave ->
                createOverlay(
                    tag = "SLAVE_${slave.id}",
                    point = slave,
                    scale = scale - 12, // Slightly smaller
                    opacity = opacity,
                    labelText = "${index + 1}",
                    accentColor = Color(0xFF00BCD4) // Cyan accent
                )
            }
        }

        // 3. Remote Proxy / Thumb Shortcut
        if (settings.isProxyActive) {
            val triggerPoint = points.find { it.type == "PROXY_TRIGGER" } ?: MacroPoint(xRatio = 0.5f, yRatio = 0.8f, type = "PROXY_TRIGGER")
            val targetPoint = points.find { it.type == "PROXY_TARGET" } ?: MacroPoint(xRatio = 0.5f, yRatio = 0.2f, type = "PROXY_TARGET")

            // Trigger Button (near thumb)
            createOverlay(
                tag = "PROXY_TRIGGER",
                point = triggerPoint,
                scale = scale,
                opacity = opacity,
                labelText = getString(R.string.trigger_point_label),
                accentColor = Color(0xFF4CAF50), // Green accent
                onClick = { _, _, _ ->
                    setOverlaysTouchable(false)
                    val metrics = resources.displayMetrics
                    val clickX = targetPoint.xRatio * metrics.widthPixels
                    val clickY = targetPoint.yRatio * metrics.heightPixels
                    clickAt(clickX, clickY) {
                        setOverlaysTouchable(true)
                    }
                }
            )

            // Target Point Indicator
            createOverlay(
                tag = "PROXY_TARGET",
                point = targetPoint,
                scale = scale - 6,
                opacity = opacity,
                labelText = getString(R.string.target_point_label),
                accentColor = Color(0xFFFF9800) // Orange accent
            )
        }

        // 4. Quick Sidebar / Overlay Control Menu (Floating Control Center)
        createControlMenu(opacity)
    }

    /**
     * Executes sequential clicks on all slave points
     */
    private fun triggerMacroSequential(slaves: List<MacroPoint>) {
        if (slaves.isEmpty()) return
        setOverlaysTouchable(false)

        val metrics = resources.displayMetrics
        var delaySum = 50L // Slight initial delay

        slaves.forEach { slave ->
            handler.postDelayed({
                val finalX = slave.xRatio * metrics.widthPixels
                val finalY = slave.yRatio * metrics.heightPixels
                clickAt(finalX, finalY)
            }, delaySum)
            delaySum += 150L // 150ms interval between sequential taps for maximum accuracy
        }

        handler.postDelayed({
            setOverlaysTouchable(true)
        }, delaySum + 10L)
    }

    /**
     * Standard click injector using Android Accessibility API
     */
    fun clickAt(x: Float, y: Float, onComplete: (() -> Unit)? = null) {
        val path = Path().apply {
            moveTo(x, y)
        }
        val builder = GestureDescription.Builder()
        // 40ms tap duration is optimal
        val stroke = GestureDescription.StrokeDescription(path, 0, 40)
        builder.addStroke(stroke)
        dispatchGesture(builder.build(), object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                super.onCompleted(gestureDescription)
                onComplete?.invoke()
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                super.onCancelled(gestureDescription)
                onComplete?.invoke()
            }
        }, null)
    }

    /**
     * Sets overlays to touch-through or clickable
     */
    private fun setOverlaysTouchable(touchable: Boolean) {
        activeOverlays.forEach { (_, pair) ->
            val (view, params) = pair
            if (touchable) {
                params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            } else {
                params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            }
            try {
                windowManager.updateViewLayout(view, params)
            } catch (e: Exception) {
                // Ignore if detached already
            }
        }
    }

    /**
     * Removes active overlays securely and stops their Compose lifecycles
     */
    private fun removeOverlays() {
        activeOverlays.forEach { (_, pair) ->
            try {
                windowManager.removeView(pair.first)
            } catch (e: Exception) {
                // Ignore errors
            }
        }
        activeOverlays.clear()

        activeLifecycles.forEach { it.onDestroy() }
        activeLifecycles.clear()
    }

    /**
     * Generates a floating glassmorphic controller
     */
    private fun createOverlay(
        tag: String,
        point: MacroPoint,
        scale: Int,
        opacity: Float,
        labelText: String,
        accentColor: Color = Color.White,
        isPaused: Boolean = false,
        onPauseToggle: (() -> Unit)? = null,
        onClick: ((point: MacroPoint, midX: Float, midY: Float) -> Unit)? = null
    ) {
        val metrics = resources.displayMetrics
        val buttonSizePx = (scale * metrics.density).toInt()

        val params = WindowManager.LayoutParams(
            buttonSizePx,
            buttonSizePx,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.TOP or Gravity.START
        params.x = (point.xRatio * metrics.widthPixels).toInt().coerceIn(0, metrics.widthPixels - buttonSizePx)
        params.y = (point.yRatio * metrics.heightPixels).toInt().coerceIn(0, metrics.heightPixels - buttonSizePx)

        val composeContext = this
        val composeView = ComposeView(this).apply {
            setContent {
                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Main circle button
                    Box(
                        modifier = Modifier
                            .fillMaxSize(if (onPauseToggle != null) 0.82f else 1.0f)
                            .align(if (onPauseToggle != null) Alignment.BottomStart else Alignment.Center)
                            .clip(CircleShape)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = if (isPaused) {
                                        listOf(
                                            Color.DarkGray.copy(alpha = 0.25f * opacity),
                                            Color.Black.copy(alpha = 0.15f * opacity)
                                        )
                                    } else {
                                        listOf(
                                            Color.White.copy(alpha = 0.15f * opacity),
                                            accentColor.copy(alpha = 0.05f * opacity)
                                        )
                                    }
                                )
                            )
                            .border(
                                width = 2.dp,
                                brush = Brush.linearGradient(
                                    colors = if (isPaused) {
                                        listOf(
                                            Color.Gray.copy(alpha = 0.4f * opacity),
                                            Color.Black.copy(alpha = 0.2f * opacity)
                                        )
                                    } else {
                                        listOf(
                                            accentColor.copy(alpha = 0.8f * opacity),
                                            Color.Black.copy(alpha = 0.15f * opacity)
                                        )
                                    }
                                ),
                                shape = CircleShape
                            )
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isPaused) "$labelText\n(⏸️)" else labelText,
                            color = if (isPaused) Color.White.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.9f),
                            fontSize = (scale * 0.15f).coerceIn(8f, 13f).sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.6f),
                                    blurRadius = 3f
                                )
                            )
                        )
                    }

                    // Top-right power/pause badge
                    if (onPauseToggle != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize(0.40f)
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(if (isPaused) Color(0xFFEF4444) else Color(0xFF10B981))
                                .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isPaused) "▶️" else "⏸️",
                                color = Color.White,
                                fontSize = (scale * 0.11f).coerceIn(7f, 11f).sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        // Attach Lifecycles
        val lifecycleOwner = OverlayLifecycleOwner().apply { onCreate(); onResume() }
        activeLifecycles.add(lifecycleOwner)

        composeView.setViewTreeLifecycleOwner(lifecycleOwner)
        composeView.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        composeView.setViewTreeViewModelStoreOwner(object : androidx.lifecycle.ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        })

        // Drag/Move Listener
        var isMoved = false
        var initialX = 0
        var initialY = 0
        var startRawX = 0f
        var startRawY = 0f

        composeView.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    startRawX = event.rawX
                    startRawY = event.rawY
                    isMoved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - startRawX).toInt()
                    val dy = (event.rawY - startRawY).toInt()
                    if (Math.abs(dx) > 8 || Math.abs(dy) > 8) {
                        isMoved = true
                    }
                    if (isMoved) {
                        params.x = (initialX + dx).coerceIn(0, metrics.widthPixels - buttonSizePx)
                        params.y = (initialY + dy).coerceIn(0, metrics.heightPixels - buttonSizePx)
                        windowManager.updateViewLayout(view, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isMoved) {
                        val touchX = event.x
                        val touchY = event.y

                        // Check if within top-right pause badge (approx 50% of width/height from top/right)
                        val isPauseClick = onPauseToggle != null &&
                                           touchX >= (buttonSizePx * 0.50f) &&
                                           touchY <= (buttonSizePx * 0.50f)

                        if (isPauseClick) {
                            onPauseToggle?.invoke()
                        } else {
                            // Regular Click Action
                            val centerClickX = params.x + buttonSizePx / 2f
                            val centerClickY = params.y + buttonSizePx / 2f
                            onClick?.invoke(point, centerClickX, centerClickY)
                        }
                    } else {
                        // Layout ratios update
                        val horizontalRatio = params.x.toFloat() / metrics.widthPixels
                        val verticalRatio = params.y.toFloat() / metrics.heightPixels

                        scope.launch {
                            if (point.id == 0) {
                                // Insert
                                repository.insertPoint(point.copy(xRatio = horizontalRatio, yRatio = verticalRatio))
                            } else {
                                // Update
                                repository.updatePoint(point.copy(xRatio = horizontalRatio, yRatio = verticalRatio))
                            }
                        }
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(composeView, params)
            activeOverlays[tag] = Pair(composeView, params)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Side-docked Quick panel helper (Menu Controller)
     */
    private fun createControlMenu(opacity: Float) {
        val metrics = resources.displayMetrics
        val menuWidth = (46 * metrics.density).toInt()
        val menuHeight = (46 * metrics.density).toInt()

        val params = WindowManager.LayoutParams(
            menuWidth,
            menuHeight,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.TOP or Gravity.END
        params.x = 10
        params.y = (metrics.heightPixels * 0.45f).toInt()

        val composeView = ComposeView(this).apply {
            setContent {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(23.dp))
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.5f * opacity),
                                    Color.DarkGray.copy(alpha = 0.35f * opacity)
                                )
                            )
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.4f * opacity), RoundedCornerShape(23.dp))
                        .clickable {
                            // Easily launch main settings
                            val intent = Intent(this@MacroAccessibilityService, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                            this@MacroAccessibilityService.startActivity(intent)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⚙️",
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        val lifecycleOwner = OverlayLifecycleOwner().apply { onCreate(); onResume() }
        activeLifecycles.add(lifecycleOwner)

        composeView.setViewTreeLifecycleOwner(lifecycleOwner)
        composeView.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        composeView.setViewTreeViewModelStoreOwner(object : androidx.lifecycle.ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        })

        // Standard touch dragger
        var initialY = 0
        var startRawY = 0f
        var isMoved = false

        composeView.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    startRawY = event.rawY
                    isMoved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (event.rawY - startRawY).toInt()
                    if (Math.abs(dy) > 8) {
                        isMoved = true
                    }
                    if (isMoved) {
                        params.y = (initialY + dy).coerceIn(100, metrics.heightPixels - 250)
                        windowManager.updateViewLayout(view, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isMoved) {
                        val intent = Intent(this@MacroAccessibilityService, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(intent)
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(composeView, params)
            activeOverlays["CONTROL_GEAR"] = Pair(composeView, params)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Builds and updates notification to start service foreground
     */
    private fun showNotification(settings: AppSettings) {
        val lang = LocaleHelper.getSavedLanguage(this)
        LocaleHelper.applyLocale(this, lang)
        createNotificationChannel()

        val toggleIntent = Intent(this, MacroAccessibilityService::class.java).apply {
            action = "ACTION_TOGGLE_UI"
        }
        val togglePendingIntent = PendingIntent.getService(
            this, 1, toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, MacroAccessibilityService::class.java).apply {
            action = "ACTION_STOP_SERVICE"
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 2, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = getString(R.string.app_name)
        val content = if (settings.isUiVisible) {
            getString(R.string.service_running)
        } else {
            getString(R.string.invisible_mode)
        }

        val toggleLabel = if (settings.isUiVisible) {
            getString(R.string.hide_floating)
        } else {
            getString(R.string.show_floating)
        }

        val stopLabel = getString(R.string.service_stopped)

        val notification = NotificationCompat.Builder(this, "glasstouch_service_channel")
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_menu_preferences) // high accessibility icon shape
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .addAction(android.R.drawable.ic_menu_view, toggleLabel, togglePendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, stopLabel, stopPendingIntent)
            .build()

        try {
            startForeground(1001, notification)
        } catch (e: Exception) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.notify(1001, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "glasstouch_service_channel",
                "GlassTouch Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }
}

/**
 * Custom light lifecycle owner to manage ComposeView Trees inside background threads/services safely
 */
class OverlayLifecycleOwner : androidx.lifecycle.LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle = lifecycleRegistry
    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    fun onCreate() {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    fun onResume() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}
