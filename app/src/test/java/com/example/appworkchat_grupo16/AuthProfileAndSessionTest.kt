package com.example.appworkchat_grupo16

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthProfileAndSessionTest {

    private fun resolveDisplayName(email: String, rawDisplayName: String): String {
        val clean = rawDisplayName.trim()
        return if (clean.isNotBlank()) clean else email.trim().substringBefore("@")
    }

    private fun canUpdateProfile(email: String, displayName: String): Boolean {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        return cleanEmail.isNotBlank() && cleanEmail.contains("@") && cleanName.isNotBlank()
    }

    @Test
    fun resolveDisplayName_trimsOrFallsBackToEmailPrefix() {
        assertEquals("UsuarioDeTesteo", resolveDisplayName("user@test.com", "  UsuarioDeTesteo  "))
        assertEquals("user", resolveDisplayName("user@test.com", "   "))
    }

    @Test
    fun canUpdateProfile_validatesEmailAndName() {
        assertFalse(canUpdateProfile("user@test.com", ""))
        assertFalse(canUpdateProfile("correo-malo", "Demo"))
        assertTrue(canUpdateProfile("user@test.com", "Demo"))
    }
}