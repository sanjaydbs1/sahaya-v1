package com.example.sahaya

import android.content.Intent
import com.example.sahaya.calling.CallExecutor
import org.junit.Assert.assertEquals
import org.junit.Test

class CallExecutorTest {

    @Test
    fun sanitizePhoneNumber_preservesLeadingPlusAndDigits() {
        assertEquals("+919876543210", CallExecutor.sanitizePhoneNumber(" +91 98765-43210 "))
        assertEquals("08012345678", CallExecutor.sanitizePhoneNumber("(080) 1234 5678"))
        assertEquals("112", CallExecutor.sanitizePhoneNumber("112"))
        assertEquals("", CallExecutor.sanitizePhoneNumber("abc ---"))
    }

    @Test
    fun sanitizePhoneNumber_dropsNonLeadingPlus() {
        assertEquals("919876543210", CallExecutor.sanitizePhoneNumber("91+98765+43210"))
    }

    @Test
    fun resolveCallAction_defaultsToActionDial() {
        assertEquals(
            Intent.ACTION_DIAL,
            CallExecutor.resolveCallAction(preferDirectCall = false, hasCallPhonePermission = false)
        )
        assertEquals(
            Intent.ACTION_DIAL,
            CallExecutor.resolveCallAction(preferDirectCall = false, hasCallPhonePermission = true)
        )
        assertEquals(
            Intent.ACTION_DIAL,
            CallExecutor.resolveCallAction(preferDirectCall = true, hasCallPhonePermission = false)
        )
    }

    @Test
    fun resolveCallAction_usesActionCallOnlyWhenEnabledAndGranted() {
        assertEquals(
            Intent.ACTION_CALL,
            CallExecutor.resolveCallAction(preferDirectCall = true, hasCallPhonePermission = true)
        )
    }
}
