package com.diamantes_lab.dyna_notch

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class DynaNotchAccessibilityService : AccessibilityService() {

    companion object {
        const val ACTION_ACCESSIBILITY_EVENT =
            "com.diamantes_lab.dyna_notch.ACCESSIBILITY_EVENT"

        const val EXTRA_PACKAGE_NAME = "accessibility_package_name"
        const val EXTRA_CLASS_NAME = "accessibility_class_name"
        const val EXTRA_EVENT_TYPE = "accessibility_event_type"
        const val EXTRA_EVENT_TIME = "accessibility_event_time"

        const val ACTION_SERVICE_STATE_CHANGED =
            "com.diamantes_lab.dyna_notch.ACCESSIBILITY_SERVICE_STATE_CHANGED"
        const val EXTRA_SERVICE_CONNECTED = "accessibility_service_connected"

        private const val TAG = "DynaNotchAccessibility"
        private const val PREFS_NAME = "dyna_notch_accessibility"

        @Volatile
        private var activeService: DynaNotchAccessibilityService? = null

        fun isConnected(): Boolean = activeService != null

        fun addIslandOverlay(
            view: View,
            params: WindowManager.LayoutParams
        ): Boolean {
            val service = activeService ?: return false
            return service.attachIslandOverlay(view, params)
        }

        fun updateIslandOverlay(
            view: View,
            params: WindowManager.LayoutParams
        ): Boolean {
            val service = activeService ?: return false
            return service.updateIslandOverlayInternal(view, params)
        }

        fun removeIslandOverlay(view: View): Boolean {
            val service = activeService ?: return false
            return service.removeIslandOverlayInternal(view)
        }

        // Extra overlay windows (multitasking bubble / card stack beside the island).
        fun addExtraOverlay(view: View, params: WindowManager.LayoutParams): Boolean {
            val service = activeService ?: return false
            return service.attachExtraOverlay(view, params)
        }

        fun updateExtraOverlay(view: View, params: WindowManager.LayoutParams): Boolean {
            val service = activeService ?: return false
            return service.updateExtraOverlayInternal(view, params)
        }

        fun removeExtraOverlay(view: View): Boolean {
            val service = activeService ?: return false
            return service.removeExtraOverlayInternal(view)
        }
    }

    private lateinit var overlayWindowManager: WindowManager
    private var attachedIslandView: View? = null
    private val extraOverlayViews = mutableSetOf<View>()

    override fun onServiceConnected() {
        super.onServiceConnected()

        overlayWindowManager =
            getSystemService(Context.WINDOW_SERVICE) as WindowManager

        activeService = this

        serviceInfo = serviceInfo.apply {
            eventTypes =
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                        AccessibilityEvent.TYPE_WINDOWS_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100L
            // No screen-content retrieval is requested.
            flags = 0
        }

        publishServiceState(true)
        Log.i(TAG, "Accessibility service connected; overlay host ready")
    }

    private fun attachIslandOverlay(
        view: View,
        params: WindowManager.LayoutParams
    ): Boolean {
        if (activeService !== this) return false

        if (attachedIslandView === view) {
            return updateIslandOverlayInternal(view, params)
        }

        attachedIslandView?.let { oldView ->
            try {
                overlayWindowManager.removeView(oldView)
            } catch (_: Exception) {
            }
            attachedIslandView = null
        }

        return try {
            params.type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            overlayWindowManager.addView(view, params)
            attachedIslandView = view
            Log.i(TAG, "Dyna-Notch accessibility overlay attached")
            true
        } catch (exception: Exception) {
            Log.e(TAG, "Unable to attach accessibility overlay", exception)
            false
        }
    }

    private fun updateIslandOverlayInternal(
        view: View,
        params: WindowManager.LayoutParams
    ): Boolean {
        if (activeService !== this || attachedIslandView !== view) {
            return false
        }

        return try {
            params.type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            overlayWindowManager.updateViewLayout(view, params)
            true
        } catch (exception: Exception) {
            Log.w(TAG, "Unable to update accessibility overlay", exception)
            false
        }
    }

    private fun attachExtraOverlay(
        view: View,
        params: WindowManager.LayoutParams
    ): Boolean {
        if (activeService !== this) return false
        if (extraOverlayViews.contains(view)) return updateExtraOverlayInternal(view, params)

        return try {
            params.type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            overlayWindowManager.addView(view, params)
            extraOverlayViews.add(view)
            true
        } catch (exception: Exception) {
            Log.e(TAG, "Unable to attach extra overlay", exception)
            false
        }
    }

    private fun updateExtraOverlayInternal(
        view: View,
        params: WindowManager.LayoutParams
    ): Boolean {
        if (activeService !== this || !extraOverlayViews.contains(view)) return false

        return try {
            params.type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            overlayWindowManager.updateViewLayout(view, params)
            true
        } catch (exception: Exception) {
            Log.w(TAG, "Unable to update extra overlay", exception)
            false
        }
    }

    private fun removeExtraOverlayInternal(view: View): Boolean {
        if (activeService !== this || !extraOverlayViews.remove(view)) return false

        return try {
            overlayWindowManager.removeView(view)
            true
        } catch (exception: Exception) {
            Log.w(TAG, "Unable to remove extra overlay", exception)
            false
        }
    }

    private fun removeIslandOverlayInternal(view: View): Boolean {
        if (activeService !== this || attachedIslandView !== view) {
            return false
        }

        return try {
            overlayWindowManager.removeView(view)
            attachedIslandView = null
            true
        } catch (exception: Exception) {
            Log.w(TAG, "Unable to remove accessibility overlay", exception)
            attachedIslandView = null
            false
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> publishWindowEvent(event)
        }
    }

    private fun publishWindowEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString().orEmpty()
        val eventTime = System.currentTimeMillis()

        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putString("last_package_name", packageName)
            .putString("last_class_name", className)
            .putInt("last_event_type", event.eventType)
            .putLong("last_event_time", eventTime)
            .apply()

        val intent = Intent(ACTION_ACCESSIBILITY_EVENT).apply {
            setPackage(applicationContext.packageName)
            putExtra(EXTRA_PACKAGE_NAME, packageName)
            putExtra(EXTRA_CLASS_NAME, className)
            putExtra(EXTRA_EVENT_TYPE, event.eventType)
            putExtra(EXTRA_EVENT_TIME, eventTime)
        }

        sendBroadcast(intent)
        Log.d(TAG, "Window event: package=$packageName, class=$className")
    }

    private fun publishServiceState(connected: Boolean) {
        sendBroadcast(
            Intent(ACTION_SERVICE_STATE_CHANGED).apply {
                setPackage(packageName)
                putExtra(EXTRA_SERVICE_CONNECTED, connected)
            }
        )
    }

    override fun onInterrupt() {
        Log.w(TAG, "Accessibility service interrupted")
    }

    override fun onDestroy() {
        extraOverlayViews.toList().forEach { view ->
            try {
                overlayWindowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        extraOverlayViews.clear()

        attachedIslandView?.let { view ->
            try {
                overlayWindowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        attachedIslandView = null

        if (activeService === this) {
            activeService = null
        }

        publishServiceState(false)
        Log.i(TAG, "Accessibility service disconnected")
        super.onDestroy()
    }
}
