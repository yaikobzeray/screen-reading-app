package com.example.hour_alert

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.*
import android.content.*
import android.graphics.*
import android.os.*
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.accessibility.*
import androidx.core.app.NotificationCompat
import java.util.*

class WoltAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile @JvmStatic var isServiceConnected = false
        const val CONTROL_NOTIFICATION_ID = 1002
        const val SUCCESS_NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "wolt_hunter_v2"
        private const val TAG = "WoltHunter"

        @JvmStatic
        fun isAccessibilityEnabled(context: Context): Boolean {
            val component = ComponentName(context, WoltAccessibilityService::class.java).flattenToString()
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return enabled.contains(component)
        }
    }

    private enum class HunterState { IDLE, MONITORING, HUNTING }
    private val handler = Handler(Looper.getMainLooper())
    private var state = HunterState.IDLE
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    
    // Statistics tracking
    private var scansPerformed = 0
    private var shiftsDetected = 0
    private var bookingAttempts = 0
    private var lastScrollPosition = 0
    private var scrollAttempts = 0
    private val MAX_SCROLL_ATTEMPTS = 5

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceConnected = true
        Log.i(TAG, "✅ Service Connected - Hunter Ready")
        createNotificationChannel()
        initTTS()
        showControlNotification()
    }

    override fun onInterrupt() { 
        Log.w(TAG, "⚠️ Service Interrupted")
        stopAll() 
    }
    
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.getStringExtra("COMMAND")) {
            "START" -> startMonitoring()
            "STOP" -> stopAll()
            "TEST" -> testAlert()
        }
        return START_STICKY
    }

    private fun startMonitoring() {
        if (state != HunterState.IDLE) {
            Log.w(TAG, "⚠️ Already monitoring, ignoring START command")
            return
        }
        transitionState(HunterState.MONITORING)
        Log.i(TAG, "🚀 Hunter Mode ACTIVATED - Monitoring Salzburg shifts")
        scansPerformed = 0
        shiftsDetected = 0
        bookingAttempts = 0
        mainLoop()
    }

    private fun stopAll() {
        transitionState(HunterState.IDLE)
        handler.removeCallbacksAndMessages(null)
        Log.i(TAG, "🛑 Hunter Mode STOPPED - Stats: Scans=$scansPerformed, Detected=$shiftsDetected, Attempts=$bookingAttempts")
    }
    
    private fun testAlert() {
        Log.i(TAG, "🧪 Testing alert system")
        alertBooked("11:00")
    }

    private fun transitionState(newState: HunterState) {
        if (state != newState) {
            Log.i(TAG, "🔄 State Transition: $state → $newState")
            state = newState
            showControlNotification()
        }
    }

    private fun mainLoop() {
        if (state == HunterState.IDLE) return
        
        val loopDelay = when (state) {
            HunterState.MONITORING -> 8000L  // 8 seconds for passive monitoring
            HunterState.HUNTING -> 50L       // 50ms for active hunting (ULTRA-FAST)
            else -> 1000L
        }
        
        handler.postDelayed({
            val root = rootInActiveWindow
            if (root == null) {
                Log.w(TAG, "⚠️ No root window - Wolt app may not be active")
                mainLoop()
                return@postDelayed
            }
            
            // 🔹 1. Priority: Check for error popup immediately
            if (handleErrorPopup(root)) { 
                mainLoop() 
                return@postDelayed 
            }

            // 🔹 2. Run current automation state
            when (state) {
                HunterState.MONITORING -> {
                    scansPerformed++
                    checkAvailability(root)
                }
                HunterState.HUNTING -> huntForCircle(root)
                HunterState.IDLE -> {}
            }
            mainLoop()
        }, loopDelay)
    }

    /* ================= 🔹 ERROR POPUP HANDLING ================= */

    private fun handleErrorPopup(root: AccessibilityNodeInfo): Boolean {
        // Enhanced error detection with multiple patterns
        val errorPatterns = listOf(
            "this shift couldn't be booked",
            "shift is no longer available",
            "already been booked",
            "something went wrong"
        )
        
        for (pattern in errorPatterns) {
            val errorNode = root.findFirstTextContains(pattern)
            if (errorNode != null) {
                Log.w(TAG, "❌ Error Detected: '$pattern'")
                
                // Try multiple button texts
                val dismissButtons = listOf("OK", "Close", "Dismiss", "Got it")
                for (buttonText in dismissButtons) {
                    val button = root.findExactText(buttonText)
                    if (button != null) {
                        Log.i(TAG, "🔧 Auto-dismissing error popup")
                        clickNode(button)
                        transitionState(HunterState.MONITORING)
                        scrollAttempts = 0  // Reset scroll counter
                        return true
                    }
                }
                
                // If no button found, try back gesture
                performGlobalAction(GLOBAL_ACTION_BACK)
                transitionState(HunterState.MONITORING)
                return true
            }
        }
        return false
    }

    /* ================= 🎯 CORE HUNTING LOGIC ================= */

    private fun checkAvailability(root: AccessibilityNodeInfo) {
        val cityNode = root.findFirstTextContains("SALZBURG")
        if (cityNode == null) {
            Log.d(TAG, "📍 Salzburg tab not found - may need to navigate")
            return
        }
        
        val availableCount = cityNode.extractNumber()
        if (availableCount > 0) {
            shiftsDetected++
            Log.i(TAG, "🎯 SHIFT DETECTED! Count: $availableCount - Entering HUNTING mode")
            transitionState(HunterState.HUNTING)
            scrollAttempts = 0  // Reset scroll counter
        } else {
            Log.d(TAG, "👀 No shifts available - Refreshing (Scan #$scansPerformed)")
            pullToRefresh()
        }
    }

    private fun huntForCircle(root: AccessibilityNodeInfo) {
        val daysWithDots = findDaysWithBlackCircle(root)
        
        if (daysWithDots.isNotEmpty()) {
            Log.i(TAG, "⚫ Found ${daysWithDots.size} day(s) with availability indicator")
            clickNode(daysWithDots[0])
            
            // Optimized 150ms delay for UI rendering (ultra-fast)
            handler.postDelayed({ 
                Log.d(TAG, "🔍 UI rendered - Scanning for Book button")
                huntForBookButton() 
            }, 150)
        } else {
            Log.w(TAG, "⚠️ No availability circles found - Returning to MONITORING")
            transitionState(HunterState.MONITORING)
        }
    }

    private fun huntForBookButton() {
        val root = rootInActiveWindow ?: return
        
        // 🔹 STRATEGY 1: Scan visible screen FIRST (fastest path)
        val bookNode = root.findExactText("Book")
        
        if (bookNode != null) {
            bookingAttempts++
            Log.i(TAG, "✅ BOOK BUTTON VISIBLE! Attempting instant claim (Attempt #$bookingAttempts)")
            
            // 🚀 AGGRESSIVE MODE: Double-tap for maximum speed
            clickNode(bookNode)
            handler.postDelayed({ 
                // Second tap to ensure claim (in case first didn't register)
                val secondCheck = rootInActiveWindow?.findExactText("Book")
                if (secondCheck != null) {
                    clickNode(secondCheck)
                    Log.d(TAG, "⚡ Double-tap executed for maximum speed")
                }
            }, 50)
            
            // Verify success or error after 150ms (ultra-fast)
            handler.postDelayed({
                val checkRoot = rootInActiveWindow ?: return@postDelayed
                if (!handleErrorPopup(checkRoot)) {
                    // Success! Extract time if possible
                    val timeNode = checkRoot.findFirstTextMatching(Regex("\\d{1,2}:\\d{2}"))
                    val timeStr = timeNode?.text?.toString() ?: "shift"
                    alertBooked(timeStr)
                    transitionState(HunterState.MONITORING)
                    scrollAttempts = 0
                } else {
                    Log.w(TAG, "⚠️ Booking failed - Error popup appeared")
                }
            }, 150)
        } else {
            // 🔹 STRATEGY 2: Scroll down to find hidden slots
            if (scrollAttempts < MAX_SCROLL_ATTEMPTS) {
                scrollAttempts++
                Log.d(TAG, "📜 Book not visible - Scrolling down (Attempt $scrollAttempts/$MAX_SCROLL_ATTEMPTS)")
                scrollDown()
                
                // Continue hunting after scroll (ultra-fast)
                handler.postDelayed({ huntForBookButton() }, 100)
            } else {
                Log.w(TAG, "⚠️ Max scroll attempts reached - No bookable slots found")
                transitionState(HunterState.MONITORING)
                scrollAttempts = 0
            }
        }
    }

    /* ================= ⚡ ZERO-DELAY GESTURES (1ms taps) ================= */

    private fun tap(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 1))  // 1ms = hardware minimum
            .build()
        dispatchGesture(gesture, null, null)
        Log.d(TAG, "👆 Tap executed at ($x, $y) - 1ms duration")
    }

    private fun scrollDown() = swipe(540f, 1500f, 540f, 800f, 80)  // Ultra-fast scroll
    private fun pullToRefresh() = swipe(540f, 800f, 540f, 1700f, 120)  // Fast refresh

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long) {
        val path = Path().apply { 
            moveTo(x1, y1)
            lineTo(x2, y2) 
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, duration))
            .build()
        dispatchGesture(gesture, null, null)
    }

    /* ================= 🔍 ENHANCED NODE SEARCH HELPERS ================= */

    private fun findDaysWithBlackCircle(node: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        if (node == null) return result
        
        fun dfs(n: AccessibilityNodeInfo) {
            var hasNumber = false
            var hasCircle = false
            
            // Enhanced detection: look for date number + indicator dot
            for (i in 0 until n.childCount) {
                val child = n.getChild(i) ?: continue
                
                // Check for date number (1-31)
                val text = child.text?.toString()
                if (text != null && text.all { it.isDigit() } && text.toIntOrNull() in 1..31) {
                    hasNumber = true
                }
                
                // Check for availability indicator (View with no text = dot)
                if (child.text == null && 
                    child.contentDescription == null &&
                    child.className?.contains("View") == true) {
                    hasCircle = true
                }
            }
            
            // DFS: A day with both number and circle is a valid target
            if (hasNumber && hasCircle) {
                result.add(n)
                Log.d(TAG, "⚫ Found availability indicator on day element")
            }
            
            // Recurse to children
            for (i in 0 until n.childCount) {
                n.getChild(i)?.let { dfs(it) }
            }
        }
        
        dfs(node)
        return result
    }

    private fun clickNode(node: AccessibilityNodeInfo) {
        if (node.isClickable) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } else {
            // Fallback: Calculate center and tap
            val rect = Rect()
            node.getBoundsInScreen(rect)
            tap(rect.centerX().toFloat(), rect.centerY().toFloat())
        }
    }

    private fun AccessibilityNodeInfo.findExactText(text: String): AccessibilityNodeInfo? {
        if (this.text?.toString()?.equals(text, ignoreCase = true) == true) return this
        for (i in 0 until childCount) {
            getChild(i)?.findExactText(text)?.let { return it }
        }
        return null
    }

    private fun AccessibilityNodeInfo.findFirstTextContains(text: String): AccessibilityNodeInfo? {
        if (this.text?.contains(text, ignoreCase = true) == true) return this
        for (i in 0 until childCount) {
            getChild(i)?.findFirstTextContains(text)?.let { return it }
        }
        return null
    }
    
    private fun AccessibilityNodeInfo.findFirstTextMatching(regex: Regex): AccessibilityNodeInfo? {
        if (this.text?.toString()?.let { regex.containsMatchIn(it) } == true) return this
        for (i in 0 until childCount) {
            getChild(i)?.findFirstTextMatching(regex)?.let { return it }
        }
        return null
    }

    private fun AccessibilityNodeInfo.extractNumber(): Int {
        val text = this.text?.toString() ?: return 0
        // Extract number from patterns like "SALZBURG (3)" or "SALZBURG 3"
        val regex = Regex("\\((\\d+)\\)|\\s(\\d+)")
        val match = regex.find(text)
        return match?.groupValues?.get(1)?.toIntOrNull() 
            ?: match?.groupValues?.get(2)?.toIntOrNull() 
            ?: 0
    }

    /* ================= 🔔 ALERTS & NOTIFICATIONS ================= */

    private fun alertBooked(timeSlot: String) {
        val message = "Shift booked for $timeSlot"
        Log.i(TAG, "🎉 SUCCESS: $message")
        
        if (ttsReady) {
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "BOOKED")
        }
        
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(SUCCESS_NOTIFICATION_ID, NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle("✅ Shift Booked!")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build())
    }

    private fun initTTS() { 
        tts = TextToSpeech(this) { status ->
            if (status != TextToSpeech.ERROR) { 
                tts?.language = Locale.US
                ttsReady = true
                Log.i(TAG, "🔊 TTS initialized successfully")
            } else {
                Log.e(TAG, "❌ TTS initialization failed")
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID, 
                "Wolt Hunter Service", 
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Controls and alerts for shift hunting automation"
                enableVibration(true)
                enableLights(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun showControlNotification() {
        val statusText = when (state) {
            HunterState.IDLE -> "STOPPED"
            HunterState.MONITORING -> "MONITORING (Scan #$scansPerformed)"
            HunterState.HUNTING -> "HUNTING 🎯"
        }
        
        val startPending = PendingIntent.getService(
            this, 1, 
            Intent(this, WoltAccessibilityService::class.java).apply { 
                putExtra("COMMAND", "START") 
            }, 
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val stopPending = PendingIntent.getService(
            this, 2, 
            Intent(this, WoltAccessibilityService::class.java).apply { 
                putExtra("COMMAND", "STOP") 
            }, 
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Wolt Hunter: $statusText")
            .setContentText("Detected: $shiftsDetected | Attempts: $bookingAttempts")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_play, "START", startPending)
            .addAction(android.R.drawable.ic_media_pause, "STOP", stopPending)
            .build()

        startForeground(CONTROL_NOTIFICATION_ID, notification)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        tts?.shutdown()
        isServiceConnected = false
        Log.i(TAG, "🔌 Service Destroyed")
    }
}