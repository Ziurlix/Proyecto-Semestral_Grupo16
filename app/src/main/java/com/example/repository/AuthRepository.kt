package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.remote.RetrofitClient
import com.example.data.remote.RoleUpdateRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Response

private data class CodeAccount(
    val email: String,
    val password: String,
    val defaultRole: String
)

class AuthRepository(context: Context) {

    private val preferences: SharedPreferences =
        context.getSharedPreferences("ventas_distribucion_store", Context.MODE_PRIVATE)

    private val codeAccounts = listOf(
        CodeAccount("admin@guardian.test", "111111", "Administrador"),
        CodeAccount("admin@gmail.test", "111111", "Administrador"),
        CodeAccount("supervisor@gmail.test", "111111", "Supervisor"),
        CodeAccount("vendedor@gmail.test", "111111", "Vendedor"),
        CodeAccount("operador@gmail.test", "111111", "Repartidor")
    )

    private fun getRegisteredUsersJson(): JSONArray {
        val raw = preferences.getString("dynamic_users", "[]") ?: "[]"
        return runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
    }

    private fun saveRegisteredUsersJson(users: JSONArray) {
        preferences.edit().putString("dynamic_users", users.toString()).apply()
    }

    fun autenticar(email: String, password: String): Pair<Boolean, String?> {
        val trimmedEmail = email.trim()
        val trimmedPassword = password.trim()
        if (trimmedEmail.isBlank() || trimmedPassword.isBlank()) return false to null

        codeAccounts.find { it.email.equals(trimmedEmail, ignoreCase = true) }?.let { acc ->
            if (acc.password == trimmedPassword) {
                val role = preferences.getString("user_role_${acc.email}", acc.defaultRole) ?: acc.defaultRole
                return true to role
            }
        }

        val users = getRegisteredUsersJson()
        for (i in 0 until users.length()) {
            val user = users.getJSONObject(i)
            val uEmail = user.optString("email").trim()
            val uPass = user.optString("password")
            if (uEmail.equals(trimmedEmail, ignoreCase = true) && uPass == trimmedPassword) {
                val savedRole = preferences.getString("user_role_$uEmail", null)
                val role = savedRole ?: user.optString("role", "Vendedor").ifBlank { "Vendedor" }
                return true to role
            }
        }

        return false to null
    }

    fun registrarUsuario(
        email: String,
        password: String,
        defaultRole: String = "Vendedor"
    ): Boolean {
        val trimmedEmail = email.trim()
        val trimmedPassword = password.trim()
        if (trimmedEmail.isBlank() || trimmedPassword.isBlank()) return false

        if (codeAccounts.any { it.email.equals(trimmedEmail, ignoreCase = true) }) {
            return false
        }

        val users = getRegisteredUsersJson()
        for (i in 0 until users.length()) {
            if (users.getJSONObject(i).optString("email").equals(trimmedEmail, ignoreCase = true)) {
                return false
            }
        }

        val newUser = JSONObject().apply {
            put("email", trimmedEmail)
            put("password", trimmedPassword)
            put("role", defaultRole)
            put("display_name", trimmedEmail.substringBefore("@"))
            put("is_google", false)
        }
        users.put(newUser)
        saveRegisteredUsersJson(users)
        preferences.edit().putString("user_role_$trimmedEmail", defaultRole).apply()
        return true
    }

    fun registrarOSignInGoogle(email: String, displayName: String, defaultRole: String = "Vendedor"): String {
        val trimmedEmail = email.trim()
        val existingRole = preferences.getString("user_role_$trimmedEmail", null)
        val users = getRegisteredUsersJson()
        var found = false

        for (i in 0 until users.length()) {
            val user = users.getJSONObject(i)
            if (user.optString("email").equals(trimmedEmail, ignoreCase = true)) {
                user.put("is_google", true)
                if (displayName.isNotBlank()) user.put("display_name", displayName)
                users.put(i, user)
                saveRegisteredUsersJson(users)
                found = true
                return existingRole ?: user.optString("role", defaultRole).ifBlank { defaultRole }
            }
        }

        if (!found) {
            val newUser = JSONObject().apply {
                put("email", trimmedEmail)
                put("password", "")
                put("role", defaultRole)
                put("display_name", displayName.ifBlank { trimmedEmail.substringBefore("@") })
                put("is_google", true)
            }
            users.put(newUser)
            saveRegisteredUsersJson(users)
            preferences.edit().putString("user_role_$trimmedEmail", defaultRole).apply()
        }
        return existingRole ?: defaultRole
    }

    fun obtenerUsuariosConRoles(): List<Pair<String, String>> {
        val result = linkedMapOf<String, Pair<String, String>>()

        codeAccounts.forEach { acc ->
            val key = acc.email.lowercase()
            val currentRole = preferences.getString("user_role_${acc.email}", acc.defaultRole) ?: acc.defaultRole
            result[key] = acc.email to currentRole
        }

        val users = getRegisteredUsersJson()
        for (i in 0 until users.length()) {
            val user = users.getJSONObject(i)
            val emailStr = user.optString("email").trim()
            if (emailStr.isNotBlank()) {
                val savedRole = preferences.getString("user_role_$emailStr", null)
                val roleStr = savedRole ?: user.optString("role", "Vendedor").ifBlank { "Vendedor" }
                result[emailStr.lowercase()] = emailStr to roleStr
            }
        }

        return result.values.toList()
    }

    fun asignarRolUsuario(targetEmail: String, newRole: String): Boolean {
        val trimmed = targetEmail.trim()
        if (trimmed.isBlank() || newRole.isBlank()) return false

        preferences.edit().putString("user_role_$trimmed", newRole).apply()

        val users = getRegisteredUsersJson()
        for (i in 0 until users.length()) {
            val user = users.getJSONObject(i)
            if (user.optString("email").equals(trimmed, ignoreCase = true)) {
                user.put("role", newRole)
                users.put(i, user)
                saveRegisteredUsersJson(users)
                break
            }
        }

        val rememberedEmail = preferences.getString("remembered_email", "") ?: ""
        if (rememberedEmail.equals(trimmed, ignoreCase = true)) {
            preferences.edit().putString("remembered_role", newRole).apply()
        }

        return true
    }

    fun guardarSesionRecordada(email: String, role: String) {
        preferences.edit()
            .putString("remembered_email", email.trim())
            .putString("remembered_role", role)
            .putBoolean("remember_me", true)
            .apply()
    }

    fun obtenerSesionRecordada(): Pair<String, String>? {
        val remember = preferences.getBoolean("remember_me", false)
        if (!remember) return null
        val savedEmail = preferences.getString("remembered_email", null)?.trim()
        val savedRole = preferences.getString("remembered_role", null)
        return if (!savedEmail.isNullOrBlank() && !savedRole.isNullOrBlank()) {
            savedEmail to savedRole
        } else null
    }

    fun limpiarSesionRecordada() {
        preferences.edit()
            .remove("remembered_email")
            .remove("remembered_role")
            .putBoolean("remember_me", false)
            .apply()
    }

    fun obtenerDisplayName(email: String): String {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank()) return ""

        val users = getRegisteredUsersJson()
        for (i in 0 until users.length()) {
            val user = users.getJSONObject(i)
            if (user.optString("email").equals(trimmedEmail, ignoreCase = true)) {
                return user.optString("display_name", trimmedEmail.substringBefore("@"))
                    .ifBlank { trimmedEmail.substringBefore("@") }
            }
        }
        return trimmedEmail.substringBefore("@")
    }

    fun actualizarContrasenaLocal(email: String, newPassword: String): Boolean {
        val trimmedEmail = email.trim()
        val trimmedPassword = newPassword.trim()
        if (trimmedEmail.isBlank() || trimmedPassword.isBlank()) return false

        var updated = false
        val users = getRegisteredUsersJson()
        for (i in 0 until users.length()) {
            val user = users.getJSONObject(i)
            if (user.optString("email").equals(trimmedEmail, ignoreCase = true)) {
                user.put("password", trimmedPassword)
                users.put(i, user)
                updated = true
                break
            }
        }

        if (!updated) {
            users.put(
                JSONObject().apply {
                    put("email", trimmedEmail)
                    put("password", trimmedPassword)
                    put("role", preferences.getString("user_role_$trimmedEmail", "Vendedor") ?: "Vendedor")
                    put("display_name", trimmedEmail.substringBefore("@"))
                    put("is_google", false)
                }
            )
            updated = true
        }

        if (updated) saveRegisteredUsersJson(users)
        return updated
    }

    fun actualizarPerfilLocal(email: String, displayName: String): Boolean {
        val trimmedEmail = email.trim()
        val trimmedDisplayName = displayName.trim()
        if (trimmedEmail.isBlank() || trimmedDisplayName.isBlank()) return false

        var updated = false
        val users = getRegisteredUsersJson()
        for (i in 0 until users.length()) {
            val user = users.getJSONObject(i)
            if (user.optString("email").equals(trimmedEmail, ignoreCase = true)) {
                user.put("display_name", trimmedDisplayName)
                users.put(i, user)
                updated = true
                break
            }
        }

        if (!updated) {
            users.put(
                JSONObject().apply {
                    put("email", trimmedEmail)
                    put("password", "")
                    put("role", preferences.getString("user_role_$trimmedEmail", "Vendedor") ?: "Vendedor")
                    put("display_name", trimmedDisplayName)
                    put("is_google", false)
                }
            )
            updated = true
        }

        if (updated) saveRegisteredUsersJson(users)
        return updated
    }

    private suspend fun runRemoteFallback(vararg calls: suspend () -> Response<ResponseBody>): Boolean {
        for (call in calls) {
            val response = runCatching { call() }.getOrNull()
            if (response != null && response.isSuccessful) {
                return true
            }
        }
        return false
    }

// ---------- SINCRONIZACIÓN CON NEONDB (API ARGENTOS) ----------

    suspend fun sincronizarUsuariosDesdeApi(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        try {
            val existingUsers = getRegisteredUsersJson()
            val localPasswords = mutableMapOf<String, String>()
            for (i in 0 until existingUsers.length()) {
                val u = existingUsers.getJSONObject(i)
                val e = u.optString("email").trim().lowercase()
                val p = u.optString("password")
                if (e.isNotBlank() && p.isNotBlank()) {
                    localPasswords[e] = p
                }
            }

            val remoteUsers = RetrofitClient.api.getUsers()
            val jsonArray = JSONArray()
            remoteUsers.forEach { ru ->
                val preservedPassword = localPasswords[ru.email.trim().lowercase()] ?: ""
                val obj = JSONObject().apply {
                    put("email", ru.email)
                    put("password", preservedPassword)
                    put("role", ru.role)
                    put("display_name", ru.display_name)
                    put("is_google", ru.is_google)
                }
                jsonArray.put(obj)
                preferences.edit().putString("user_role_${ru.email}", ru.role).apply()
            }
            saveRegisteredUsersJson(jsonArray)
            remoteUsers.map { it.email to it.role }
        } catch (_: Exception) {
            obtenerUsuariosConRoles()
        }
    }
    suspend fun autenticarRemoto(email: String, password: String): Pair<Boolean, String?> = withContext(Dispatchers.IO) {
        val trimmedEmail = email.trim()
        val trimmedPassword = password.trim()
        if (trimmedEmail.isBlank() || trimmedPassword.isBlank()) return@withContext false to null

        try {
            val user = RetrofitClient.api.login(
                com.example.data.remote.LoginRequest(
                    email = trimmedEmail,
                    password = trimmedPassword
                )
            )
            val users = getRegisteredUsersJson()
            var foundLocal = false
            for (i in 0 until users.length()) {
                val u = users.getJSONObject(i)
                if (u.optString("email").equals(user.email, ignoreCase = true)) {
                    u.put("password", trimmedPassword)
                    u.put("role", user.role)
                    users.put(i, u)
                    foundLocal = true
                    break
                }
            }
            if (!foundLocal) {
                users.put(
                    JSONObject().apply {
                        put("email", user.email)
                        put("password", trimmedPassword)
                        put("role", user.role)
                        put("display_name", user.display_name)
                        put("is_google", user.is_google)
                    }
                )
            }
            saveRegisteredUsersJson(users)
            preferences.edit().putString("user_role_${user.email}", user.role).apply()
            true to user.role
        } catch (_: Exception) {
            false to null
        }
    }

    suspend fun registrarUsuarioRemoto(
        email: String,
        password: String,
        role: String = "Vendedor",
        displayName: String = "",
        isGoogle: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        val cleanDisplayName = displayName.ifBlank { cleanEmail.substringBefore("@") }
        val fullBody = mapOf<String, Any>(
            "email" to cleanEmail,
            "password" to password,
            "role" to role,
            "display_name" to cleanDisplayName,
            "is_google" to isGoogle
        )
        val minimalBody = mapOf<String, Any>(
            "email" to cleanEmail,
            "password" to password
        )

        try {
            runCatching { RetrofitClient.api.registerUser(fullBody) }
                .recoverCatching { RetrofitClient.api.registerUserAuth(fullBody) }
                .recoverCatching { RetrofitClient.api.registerUserAuth(minimalBody) }
                .isSuccess
        } catch (_: Exception) {
            false
        }
    }

    suspend fun asignarRolUsuarioRemoto(targetEmail: String, newRole: String): Boolean = withContext(Dispatchers.IO) {
        val localOk = asignarRolUsuario(targetEmail, newRole)
        try {
            RetrofitClient.api.updateUserRole(RoleUpdateRequest(email = targetEmail.trim(), role = newRole))
            true
        } catch (_: Exception) {
            localOk
        }
    }

    suspend fun actualizarContrasenaRemota(email: String, newPassword: String): Boolean = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        val cleanPassword = newPassword.trim()
        if (cleanEmail.isBlank() || cleanPassword.isBlank()) return@withContext false

        val resetResponse = runCatching {
            RetrofitClient.api.resetPassword(
                com.example.data.remote.ResetPasswordRequest(
                    email = cleanEmail,
                    new_password = cleanPassword
                )
            )
        }.getOrNull()
        if (resetResponse != null && resetResponse.isSuccessful) {
            return@withContext true
        }

        val bodyNewPassword = mapOf("email" to cleanEmail, "new_password" to cleanPassword)
        val bodyPassword = mapOf("email" to cleanEmail, "password" to cleanPassword)

        runRemoteFallback(
            { RetrofitClient.api.updateUserPasswordPatchUsers(bodyNewPassword) },
            { RetrofitClient.api.updateUserPasswordPatchUsers(bodyPassword) },
            { RetrofitClient.api.updateUserPasswordPutUsers(bodyNewPassword) },
            { RetrofitClient.api.updateUserPasswordPutUsers(bodyPassword) },
            { RetrofitClient.api.updateUserPasswordPatchAuth(bodyNewPassword) },
            { RetrofitClient.api.updateUserPasswordPatchAuth(bodyPassword) },
            { RetrofitClient.api.updateUserPasswordPutAuth(bodyNewPassword) },
            { RetrofitClient.api.updateUserPasswordPutAuth(bodyPassword) }
        )
    }

    fun obtenerAvatarUri(email: String): String {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank()) return ""
        val users = getRegisteredUsersJson()
        for (i in 0 until users.length()) {
            val user = users.getJSONObject(i)
            if (user.optString("email").equals(trimmedEmail, ignoreCase = true)) {
                return user.optString("avatar_uri", "")
            }
        }
        return ""
    }

    fun actualizarPerfilLocal(
        currentEmail: String,
        newEmail: String,
        displayName: String,
        avatarUri: String? = null
    ): Boolean {
        val oldEmail = currentEmail.trim()
        val updatedEmail = newEmail.trim()
        val cleanDisplayName = displayName.trim()
        if (oldEmail.isBlank() || updatedEmail.isBlank() || cleanDisplayName.isBlank()) return false

        var updated = false
        val users = getRegisteredUsersJson()
        for (i in 0 until users.length()) {
            val user = users.getJSONObject(i)
            if (user.optString("email").equals(oldEmail, ignoreCase = true)) {
                val prevRole = preferences.getString("user_role_$oldEmail", null)
                    ?: user.optString("role", "Vendedor").ifBlank { "Vendedor" }

                user.put("email", updatedEmail)
                user.put("display_name", cleanDisplayName)
                if (avatarUri != null) {
                    user.put("avatar_uri", avatarUri)
                }
                users.put(i, user)
                updated = true

                preferences.edit().putString("user_role_$updatedEmail", prevRole).apply()
                if (!oldEmail.equals(updatedEmail, ignoreCase = true)) {
                    preferences.edit().remove("user_role_$oldEmail").apply()
                }
                break
            }
        }

        if (!updated) {
            val role = preferences.getString("user_role_$oldEmail", "Vendedor") ?: "Vendedor"
            users.put(
                JSONObject().apply {
                    put("email", updatedEmail)
                    put("password", "")
                    put("role", role)
                    put("display_name", cleanDisplayName)
                    put("avatar_uri", avatarUri ?: "")
                    put("is_google", false)
                }
            )
            preferences.edit().putString("user_role_$updatedEmail", role).apply()
            updated = true
        }

        if (updated) {
            saveRegisteredUsersJson(users)
            val rememberedEmail = preferences.getString("remembered_email", "") ?: ""
            if (rememberedEmail.equals(oldEmail, ignoreCase = true)) {
                val rememberedRole = preferences.getString("remembered_role", null)
                    ?: preferences.getString("user_role_$updatedEmail", "Vendedor")
                    ?: "Vendedor"
                guardarSesionRecordada(updatedEmail, rememberedRole)
            }
        }
        return updated
    }

    suspend fun actualizarPerfilRemoto(
        currentEmail: String,
        newEmail: String,
        displayName: String,
        avatarUrl: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanCurrent = currentEmail.trim()
        val cleanNew = newEmail.trim()
        val cleanDisplayName = displayName.trim()
        if (cleanCurrent.isBlank() || cleanNew.isBlank() || cleanDisplayName.isBlank()) return@withContext false

        val body = mutableMapOf(
            "current_email" to cleanCurrent,
            "email" to cleanCurrent,
            "new_email" to cleanNew,
            "display_name" to cleanDisplayName
        ).apply {
            if (!avatarUrl.isNullOrBlank()) {
                put("avatar_url", avatarUrl)
            }
        }

        runRemoteFallback(
            { RetrofitClient.api.updateUserProfilePatchUsersProfile(body) },
            { RetrofitClient.api.updateUserProfilePutUsersProfile(body) },
            { RetrofitClient.api.updateUserProfilePatchUsers(body) },
            { RetrofitClient.api.updateUserProfilePutUsers(body) }
        )
    }
}
