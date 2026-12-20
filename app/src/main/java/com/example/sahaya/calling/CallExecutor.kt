package com.example.sahaya.calling

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat

sealed interface CallResult {
    data class Launched(val action: String, val sanitizedNumber: String) : CallResult
    data object InvalidPhoneNumber : CallResult
    data object NoDialerAvailable : CallResult
}

object CallExecutor {

    /**
     * Strips formatting characters while preserving a leading '+' and digits.
     */
    fun sanitizePhoneNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder(trimmed.length)
        for (ch in trimmed) {
            when {
                ch.isDigit() -> sb.append(ch)
                ch == '+' && sb.isEmpty() -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Defaults to safe [Intent.ACTION_DIAL]. Uses [Intent.ACTION_CALL] only when
     * direct calling is explicitly enabled AND `CALL_PHONE` permission is granted.
     */
    fun resolveCallAction(
        preferDirectCall: Boolean,
        hasCallPhonePermission: Boolean
    ): String {
        return if (preferDirectCall && hasCallPhonePermission) {
            Intent.ACTION_CALL
        } else {
            Intent.ACTION_DIAL
        }
    }

    fun hasCallPhonePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun buildCallIntent(sanitizedNumber: String, action: String): Intent {
        return Intent(action).apply {
            data = Uri.fromParts("tel", sanitizedNumber, null)
        }
    }

    fun executeCall(
        context: Context,
        rawPhoneNumber: String,
        preferDirectCall: Boolean = false
    ): CallResult {
        val sanitized = sanitizePhoneNumber(rawPhoneNumber)
        if (sanitized.isEmpty()) {
            return CallResult.InvalidPhoneNumber
        }

        val action = resolveCallAction(
            preferDirectCall = preferDirectCall,
            hasCallPhonePermission = hasCallPhonePermission(context)
        )

        return try {
            launchIntent(context, buildCallIntent(sanitized, action))
            CallResult.Launched(action = action, sanitizedNumber = sanitized)
        } catch (_: SecurityException) {
            // Permission may have been revoked between check and launch; fall back safely.
            try {
                launchIntent(context, buildCallIntent(sanitized, Intent.ACTION_DIAL))
                CallResult.Launched(action = Intent.ACTION_DIAL, sanitizedNumber = sanitized)
            } catch (_: ActivityNotFoundException) {
                CallResult.NoDialerAvailable
            }
        } catch (_: ActivityNotFoundException) {
            CallResult.NoDialerAvailable
        }
    }

    private fun launchIntent(context: Context, intent: Intent) {
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
