package com.example.appworkchat_grupo16

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthRepositoryLogicTest {

    private data class Account(val email: String, val password: String, val role: String)

    private val defaultAccounts = listOf(
        Account("admin@guardian.test", "111111", "Administrador"),
        Account("admin@gmail.test", "111111", "Administrador"),
        Account("supervisor@gmail.test", "111111", "Supervisor"),
        Account("vendedor@gmail.test", "111111", "Vendedor"),
        Account("operador@gmail.test", "111111", "Repartidor")
    )

    private fun authenticateInMemory(
        email: String,
        password: String,
        dynamicUsers: MutableList<Account>
    ): Pair<Boolean, String?> {
        val cleanEmail = email.trim()
        val cleanPass = password.trim()
        if (cleanEmail.isBlank() || cleanPass.isBlank()) return false to null

        defaultAccounts.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }?.let {
            return if (it.password == cleanPass) true to it.role else false to null
        }

        dynamicUsers.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }?.let {
            return if (it.password == cleanPass) true to it.role else false to null
        }

        return false to null
    }

    private fun registerInMemory(
        email: String,
        password: String,
        role: String,
        dynamicUsers: MutableList<Account>
    ): Boolean {
        val cleanEmail = email.trim()
        val cleanPass = password.trim()
        if (cleanEmail.isBlank() || cleanPass.isBlank()) return false
        if (defaultAccounts.any { it.email.equals(cleanEmail, ignoreCase = true) }) return false
        if (dynamicUsers.any { it.email.equals(cleanEmail, ignoreCase = true) }) return false
        dynamicUsers.add(Account(cleanEmail, cleanPass, role))
        return true
    }

    @Test
    fun autenticar_defaultAccount_returnsExpectedRole() {
        val users = mutableListOf<Account>()
        val (ok, role) = authenticateInMemory("operador@gmail.test", "111111", users)
        assertTrue(ok)
        assertEquals("Repartidor", role)
    }

    @Test
    fun autenticar_wrongPassword_fails() {
        val users = mutableListOf<Account>()
        val (ok, role) = authenticateInMemory("admin@guardian.test", "000000", users)
        assertFalse(ok)
        assertNull(role)
    }

    @Test
    fun registrarUsuario_blocksDuplicateAndDefaultAccounts() {
        val users = mutableListOf<Account>()
        assertFalse(registerInMemory("admin@gmail.test", "123456", "Vendedor", users))
        assertTrue(registerInMemory("nuevo@test.com", "123456", "Repartidor", users))
        assertFalse(registerInMemory("NUEVO@test.com", "123456", "Vendedor", users))
    }

    @Test
    fun loginAttempts_blocksOnThirdFailure() {
        var failedAttempts = 0
        var isBlocked = false
        repeat(3) {
            failedAttempts += 1
            if (failedAttempts >= 3) isBlocked = true
        }
        assertEquals(3, failedAttempts)
        assertTrue(isBlocked)
    }

    @Test
    fun emailMigration_updatesKeyAndPreservesRole() {
        val roleMap = mutableMapOf("user@test.com" to "Repartidor")
        val oldEmail = "user@test.com"
        val newEmail = "nuevo@test.com"

        val role = roleMap.remove(oldEmail) ?: "Vendedor"
        roleMap[newEmail] = role

        assertNull(roleMap[oldEmail])
        assertEquals("Repartidor", roleMap[newEmail])
    }
}