package org.webvex.app.security

import android.util.Log
import org.webvex.app.BuildConfig

/**
 * Diagnostic logger that blocks verbose/debug output in release builds
 * and redacts secret token patterns from all messages.
 */
object RedactingLogger {
    private const val TAG = "Webvex"

    fun d(component: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "[$component] ${InputValidator.sanitizeErrorMessage(message)}")
        }
    }

    fun w(component: String, message: String) {
        Log.w(TAG, "[$component] ${InputValidator.sanitizeErrorMessage(message)}")
    }

    fun e(component: String, message: String, errorType: String? = null) {
        val suffix = errorType?.let { " ($it)" } ?: ""
        Log.e(TAG, "[$component] ${InputValidator.sanitizeErrorMessage(message)}$suffix")
    }
}
