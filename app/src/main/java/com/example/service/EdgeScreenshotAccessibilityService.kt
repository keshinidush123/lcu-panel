package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.RequiresApi
import com.example.util.MediaUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Minimal, privacy-first AccessibilityService (canRetrieveWindowContent=false) used ONLY
 * to capture a silent still image of the screen for Smart Select on Android 11+ (API 30+)
 * so users never see a video-recording / casting permission popup on Copy or Save.
 */
class EdgeScreenshotAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: EdgeScreenshotAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isEnabledInSettings(context: Context): Boolean {
            if (instance != null) return true
            val expected = ComponentName(context, EdgeScreenshotAccessibilityService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabled)
            while (splitter.hasNext()) {
                val component = ComponentName.unflattenFromString(splitter.next())
                if (component != null && component == expected) return true
            }
            return false
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally unused: this service never reads screen text or listens to user events.
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        _isConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        _isConnected.value = false
        super.onDestroy()
    }

    /**
     * Takes a crisp, silent, zero-popup screenshot on Android 11+ (API 30+).
     * Always converts HardwareBuffer -> software ARGB_8888 and validates real pixels.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    fun captureScreen(
        allowRetry: Boolean = true,
        onResult: (Bitmap?) -> Unit,
    ) {
        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        var hwBitmap: Bitmap? = null
                        val software: Bitmap? = try {
                            val hb = screenshot.hardwareBuffer
                            val cs = screenshot.colorSpace
                            try {
                                hwBitmap = Bitmap.wrapHardwareBuffer(hb, cs)
                                hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                            } finally {
                                hb.close()
                            }
                        } catch (_: Throwable) {
                            null
                        } finally {
                            hwBitmap?.recycle()
                        }

                        if (software != null && !MediaUtils.isUnrenderedOrBlack(software)) {
                            val opaque = MediaUtils.ensureOpaqueSoftwareBitmap(software)
                            if (opaque !== software) software.recycle()
                            mainHandler.post { onResult(opaque) }
                        } else {
                            software?.recycle()
                            mainHandler.post { onResult(null) }
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        if (allowRetry && errorCode == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                            mainHandler.postDelayed({
                                captureScreen(allowRetry = false, onResult = onResult)
                            }, 420L)
                        } else {
                            mainHandler.post { onResult(null) }
                        }
                    }
                },
            )
        } catch (_: Throwable) {
            mainHandler.post { onResult(null) }
        }
    }
}
