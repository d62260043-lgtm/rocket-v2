package com.rocket.controller

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.util.Base64
import java.io.ByteArrayOutputStream

class RocketAccessibilityService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())

    companion object {
        var instance: RocketAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun captureToBase64(callback: (String?, Int, Int) -> Unit) {
    captureBitmap { bitmap ->
        if (bitmap == null) { callback(null, 0, 0); return@captureBitmap }
        try {
            val maxSize = 1024f
            val ratio = bitmap.width.coerceAtLeast(bitmap.height) / maxSize
            val newWidth = (bitmap.width / ratio).toInt().coerceAtLeast(1)
            val newHeight = (bitmap.height / ratio).toInt().coerceAtLeast(1)
            val scaledBitmap = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)

            val out = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 50, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            callback(b64, newWidth, newHeight)

            if (scaledBitmap != bitmap) scaledBitmap.recycle()
        } catch (t: Throwable) {
            callback(null, 0, 0)
        } finally {
            bitmap.recycle()
        }
    }
}

    // ФУНКЦИЯ СЖАТИЯ СКРИНШОТА
    fun captureToBase64(callback: (String?) -> Unit) {
        captureBitmap { bitmap ->
            if (bitmap == null) { callback(null); return@captureBitmap }
            try {
                // Сжимаем картинку до 1024px по длинной стороне
                val maxSize = 1024f
                val ratio = bitmap.width.coerceAtLeast(bitmap.height) / maxSize
                val newWidth = (bitmap.width / ratio).toInt()
                val newHeight = (bitmap.height / ratio).toInt()
                val scaledBitmap = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)

                val out = ByteArrayOutputStream()
                // Жмем в JPEG 50% (для скриншота этого достаточно)
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 50, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                callback(b64)
                
                if (scaledBitmap != bitmap) scaledBitmap.recycle()
            } catch (t: Throwable) {
                callback(null)
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun tap(x: Float, y: Float, durationMs: Long, callback: (Boolean) -> Unit) {
        dispatch(Path().apply { moveTo(x, y) }, durationMs, callback)
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long, callback: (Boolean) -> Unit) {
        dispatch(Path().apply { moveTo(x1, y1); lineTo(x2, y2) }, durationMs.coerceIn(50, 10_000), callback)
    }

    private fun dispatch(path: Path, durationMs: Long, callback: (Boolean) -> Unit) {
        main.post {
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
                .build()
            val accepted = dispatchGesture(
                gesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(g: GestureDescription?) { callback(true) }
                    override fun onCancelled(g: GestureDescription?) { callback(false) }
                },
                null
            )
            if (!accepted) callback(false)
        }
    }

    fun inputText(text: String, callback: (Boolean) -> Unit) {
        main.post {
            val root = rootInActiveWindow
            val focused = root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (focused == null) { callback(false); return@post }
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            callback(focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args))
        }
    }

    fun globalAction(action: Int): Boolean = performGlobalAction(action)
}
