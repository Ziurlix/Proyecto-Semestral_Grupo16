package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.AuthRepository
import kotlinx.coroutines.launch

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository = AuthRepository(application.applicationContext)

    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var confirmPassword by mutableStateOf("")
    var rememberMe by mutableStateOf(false)
    var rememberedRole by mutableStateOf("")
    var rolActivo by mutableStateOf("Vendedor")

    var isRegisteringMode by mutableStateOf(false)
    var isBlocked by mutableStateOf(false)
    var failedAttempts by mutableStateOf(0)

    var msgError by mutableStateOf<String?>(null)
    var errorMessage by mutableStateOf<String?>(null)
    var successMessage by mutableStateOf<String?>(null)
    var loginSuccess by mutableStateOf(false)

    var googleAccounts by mutableStateOf<List<String>>(emptyList())
    var showGoogleFallbackPrompt by mutableStateOf(false)

    var showForgotPasswordDialog by mutableStateOf(false)
    var forgotPasswordEmail by mutableStateOf("")
    var forgotNewPassword by mutableStateOf("")
    var forgotConfirmPassword by mutableStateOf("")
    var forgotMessage by mutableStateOf<String?>(null)
    var forgotSuccess by mutableStateOf(false)

    var profileDisplayName by mutableStateOf("")
    var profileAvatarUri by mutableStateOf("")
        private set
    var profileMessage by mutableStateOf<String?>(null)
    var profileSuccess by mutableStateOf(false)

    var usuariosSincronizados by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set

    init {
        val saved = authRepository.obtenerSesionRecordada()
        if (saved != null) {
            email = saved.first
            rolActivo = saved.second
            rememberedRole = saved.second
            rememberMe = true
            loginSuccess = true
            profileDisplayName = authRepository.obtenerDisplayName(saved.first)
            profileAvatarUri = authRepository.obtenerAvatarUri(saved.first)
        }
        refrescarUsuariosDesdeServidor()
    }

    fun refrescarUsuariosDesdeServidor() {
        viewModelScope.launch {
            usuariosSincronizados = authRepository.sincronizarUsuariosDesdeApi()
        }
    }

    fun onEmailChange(newValue: String) {
        email = newValue
        msgError = null
        errorMessage = null
    }

    fun onPasswordChange(newValue: String) {
        password = newValue
        msgError = null
        errorMessage = null
    }

    fun onConfirmPasswordChange(newValue: String) {
        confirmPassword = newValue
        msgError = null
        errorMessage = null
    }

    fun onRememberMeChange(checked: Boolean) {
        rememberMe = checked
        if (!checked) {
            authRepository.limpiarSesionRecordada()
            rememberedRole = ""
        }
    }

    fun toggleRegisteringMode() {
        isRegisteringMode = !isRegisteringMode
        password = ""
        confirmPassword = ""
        msgError = null
        errorMessage = null
        successMessage = null
    }

    fun isLoginEnabled(): Boolean {
        if (isBlocked) return false
        if (email.isBlank() || password.isBlank()) return false
        if (isRegisteringMode && confirmPassword.isBlank()) return false
        return true
    }

    fun iniciarSesion() {
        if (isBlocked) return
        msgError = null
        errorMessage = null
        successMessage = null

        viewModelScope.launch {
            val remoteResult = authRepository.autenticarRemoto(email, password)
            val (ok, role) = if (remoteResult.first) remoteResult else authRepository.autenticar(email, password)

            if (ok && role != null) {
                failedAttempts = 0
                rolActivo = role
                profileDisplayName = authRepository.obtenerDisplayName(email)
                profileAvatarUri = authRepository.obtenerAvatarUri(email)
                if (rememberMe) {
                    rememberedRole = role
                    authRepository.guardarSesionRecordada(email, role)
                } else {
                    authRepository.limpiarSesionRecordada()
                }
                refrescarUsuariosDesdeServidor()
                loginSuccess = true
            } else {
                failedAttempts += 1
                val msg = if (failedAttempts >= 3) {
                    isBlocked = true
                    "Demasiados intentos fallidos. Acceso bloqueado temporalmente."
                } else {
                    "Correo o contraseña incorrectos (intento $failedAttempts de 3)."
                }
                msgError = msg
                errorMessage = msg
            }
        }
    }

    fun registrarUsuario(defaultRole: String = "Vendedor") {
        if (isBlocked) return
        msgError = null
        errorMessage = null
        successMessage = null

        val trimmedEmail = email.trim()
        val trimmedPassword = password.trim()
        val trimmedConfirm = confirmPassword.trim()

        if (trimmedEmail.isBlank() || trimmedPassword.isBlank()) {
            val msg = "Completa correo y contraseña."
            msgError = msg
            errorMessage = msg
            return
        }

        if (isRegisteringMode && trimmedPassword != trimmedConfirm) {
            val msg = "Las contraseñas no coinciden."
            msgError = msg
            errorMessage = msg
            return
        }

        val success = authRepository.registrarUsuario(trimmedEmail, trimmedPassword, defaultRole)
        if (success) {
            successMessage = "Cuenta creada correctamente. Ya puedes iniciar sesión."
            password = ""
            confirmPassword = ""
            isRegisteringMode = false
            viewModelScope.launch {
                val remoteSaved = authRepository.registrarUsuarioRemoto(
                    email = trimmedEmail,
                    password = trimmedPassword,
                    role = defaultRole
                )
                usuariosSincronizados = authRepository.sincronizarUsuariosDesdeApi()
                if (!remoteSaved) {
                    val warnMsg = "Cuenta creada localmente, pero no se pudo guardar en servidor."
                    msgError = warnMsg
                    errorMessage = warnMsg
                }
            }
        } else {
            val msg = "Ese correo ya está registrado o no es válido."
            msgError = msg
            errorMessage = msg
        }
    }

    fun iniciarSesionConGoogle(@Suppress("UNUSED_PARAMETER") context: Context) {
        showGoogleFallbackPrompt = true
    }

    fun dismissGoogleFallbackPrompt() {
        showGoogleFallbackPrompt = false
    }

    fun onGoogleAuthSuccess(
        googleEmail: String,
        displayName: String = "",
        defaultRole: String = "Vendedor"
    ) {
        val trimmed = googleEmail.trim()
        if (trimmed.isBlank()) return

        if (!googleAccounts.any { it.equals(trimmed, ignoreCase = true) }) {
            googleAccounts = googleAccounts + trimmed
        }

        val resolvedRole = authRepository.registrarOSignInGoogle(trimmed, displayName, defaultRole)
        email = trimmed
        rolActivo = resolvedRole
        profileDisplayName = displayName.ifBlank { authRepository.obtenerDisplayName(trimmed) }
        profileAvatarUri = authRepository.obtenerAvatarUri(trimmed)
        if (rememberMe) {
            rememberedRole = resolvedRole
            authRepository.guardarSesionRecordada(trimmed, resolvedRole)
        }

        viewModelScope.launch {
            val remoteSaved = authRepository.registrarUsuarioRemoto(
                email = trimmed,
                password = "",
                role = resolvedRole,
                displayName = displayName,
                isGoogle = true
            )
            usuariosSincronizados = authRepository.sincronizarUsuariosDesdeApi()
            if (!remoteSaved) {
                val warnMsg = "Inicio de sesión local con Google, pero sin registro remoto."
                msgError = warnMsg
                errorMessage = warnMsg
            }
        }

        loginSuccess = true
    }

    fun openForgotPasswordDialog() {
        forgotPasswordEmail = email
        forgotNewPassword = ""
        forgotConfirmPassword = ""
        forgotMessage = null
        forgotSuccess = false
        showForgotPasswordDialog = true
    }

    fun dismissForgotPasswordDialog() {
        showForgotPasswordDialog = false
        forgotMessage = null
        forgotSuccess = false
    }

    fun restablecerContrasena() {
        val targetEmail = forgotPasswordEmail.trim()
        val newPass = forgotNewPassword.trim()
        val confirmPass = forgotConfirmPassword.trim()

        if (targetEmail.isBlank() || newPass.isBlank() || confirmPass.isBlank()) {
            forgotMessage = "Completa todos los campos."
            forgotSuccess = false
            return
        }
        if (newPass != confirmPass) {
            forgotMessage = "Las contraseñas no coinciden."
            forgotSuccess = false
            return
        }

        viewModelScope.launch {
            val localUpdated = authRepository.actualizarContrasenaLocal(targetEmail, newPass)
            if (!localUpdated) {
                forgotMessage = "No se pudo actualizar la contraseña local."
                forgotSuccess = false
                return@launch
            }

            val remoteUpdated = authRepository.actualizarContrasenaRemota(targetEmail, newPass)
            if (remoteUpdated) {
                usuariosSincronizados = authRepository.sincronizarUsuariosDesdeApi()
                forgotMessage = "Contraseña actualizada en el servidor y en el dispositivo."
                forgotSuccess = true
            } else {
                forgotMessage = "Se guardó local, pero el servidor rechazó el cambio (revisa el endpoint o conexión)."
                forgotSuccess = false
            }
        }
    }

    fun cargarPerfilActual() {
        profileDisplayName = authRepository.obtenerDisplayName(email)
        profileAvatarUri = authRepository.obtenerAvatarUri(email)
        profileMessage = null
    }

    fun guardarPerfil(newEmail: String, displayName: String, avatarUri: String? = null) {
        val oldEmail = email.trim()
        val cleanNewEmail = newEmail.trim()
        val cleanDisplayName = displayName.trim()

        if (oldEmail.isBlank()) {
            profileMessage = "No hay sesión activa para actualizar perfil."
            profileSuccess = false
            return
        }
        if (cleanNewEmail.isBlank() || !cleanNewEmail.contains("@")) {
            profileMessage = "Ingresa un correo válido."
            profileSuccess = false
            return
        }
        if (cleanDisplayName.isBlank()) {
            profileMessage = "El nombre para mostrar no puede estar vacío."
            profileSuccess = false
            return
        }

        viewModelScope.launch {
            val localUpdated = authRepository.actualizarPerfilLocal(
                currentEmail = oldEmail,
                newEmail = cleanNewEmail,
                displayName = cleanDisplayName,
                avatarUri = avatarUri
            )
            if (!localUpdated) {
                profileMessage = "No se pudo actualizar el perfil local."
                profileSuccess = false
                return@launch
            }

            email = cleanNewEmail
            profileDisplayName = cleanDisplayName
            if (avatarUri != null) profileAvatarUri = avatarUri

            val remoteUpdated = authRepository.actualizarPerfilRemoto(
                currentEmail = oldEmail,
                newEmail = cleanNewEmail,
                displayName = cleanDisplayName,
                avatarUrl = avatarUri
            )
            if (remoteUpdated) {
                usuariosSincronizados = authRepository.sincronizarUsuariosDesdeApi()
                profileMessage = "Perfil actualizado correctamente."
                profileSuccess = true
            } else {
                profileMessage = "Perfil actualizado localmente, pero no en servidor."
                profileSuccess = true
            }
        }
    }

    fun obtenerUsuariosConRoles(): List<Pair<String, String>> =
        usuariosSincronizados.ifEmpty { authRepository.obtenerUsuariosConRoles() }

    fun asignarRolUsuario(targetEmail: String, newRole: String): Boolean {
        val updated = authRepository.asignarRolUsuario(targetEmail, newRole)
        if (updated && email.trim().equals(targetEmail.trim(), ignoreCase = true)) {
            rolActivo = newRole
            if (rememberMe) {
                rememberedRole = newRole
                authRepository.guardarSesionRecordada(email, newRole)
            }
        }
        if (updated) {
            viewModelScope.launch {
                authRepository.asignarRolUsuarioRemoto(targetEmail, newRole)
                usuariosSincronizados = authRepository.sincronizarUsuariosDesdeApi()
            }
        }
        return updated
    }

    fun resetLoginState(clearRemembered: Boolean = false) {
        if (clearRemembered) {
            authRepository.limpiarSesionRecordada()
            rememberMe = false
            rememberedRole = ""
            email = ""
        }
        password = ""
        confirmPassword = ""
        msgError = null
        errorMessage = null
        successMessage = null
        profileMessage = null
        profileSuccess = false
        loginSuccess = false
    }
}