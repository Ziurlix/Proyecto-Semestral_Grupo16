package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.StatusGreen
import com.example.viewmodel.LoginViewModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(viewModel: LoginViewModel, onLoginSuccess: () -> Unit) {
    val context = LocalContext.current

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            val account = task.getResult(ApiException::class.java)
            if ((account != null) && !account.email.isNullOrBlank()) {
                viewModel.onGoogleAuthSuccess(
                    googleEmail = account.email!!,
                    displayName = account.displayName ?: ""
                )
            } else {
                viewModel.iniciarSesionConGoogle(context)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            viewModel.iniciarSesionConGoogle(context)
        }
    }

    val onGoogleClick: () -> Unit = {
        try {
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestProfile()
                .build()
            val googleSignInClient = GoogleSignIn.getClient(context, gso)
            googleSignInClient.signOut().addOnCompleteListener {
                googleSignInLauncher.launch(googleSignInClient.signInIntent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            viewModel.iniciarSesionConGoogle(context)
        }
    }

    LaunchedEffect(viewModel.loginSuccess) {
        if (viewModel.loginSuccess) onLoginSuccess()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StatusGreen.copy(alpha = 0.15f),
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusGreen)
                    Text("Acceso Seguro", style = MaterialTheme.typography.labelMedium, color = StatusGreen, fontWeight = FontWeight.Bold)
                    Box(modifier = Modifier.size(6.dp).background(StatusGreen, CircleShape))
                }
            }

            Text(
                if (viewModel.isRegisteringMode) "Crear cuenta" else "Bienvenido de vuelta",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (viewModel.isRegisteringMode) "Ingresa tus datos para registrarte en el sistema" else "Ingresa a tu turno de monitoreo",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (viewModel.rememberMe && viewModel.email.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (viewModel.rememberedRole.isNotBlank()) {
                            "Sesión recordada: ${viewModel.email} (${viewModel.rememberedRole})"
                        } else {
                            "Cuenta recordada: ${viewModel.email}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !viewModel.isRegisteringMode,
                    onClick = { if (viewModel.isRegisteringMode) viewModel.toggleRegisteringMode() },
                    label = { Text("Iniciar Sesión", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = viewModel.isRegisteringMode,
                    onClick = { if (!viewModel.isRegisteringMode) viewModel.toggleRegisteringMode() },
                    label = { Text("Registrarse", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = viewModel.email,
                onValueChange = viewModel::onEmailChange,
                label = { Text("CORREO ELECTRÓNICO") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                singleLine = true,
                enabled = !viewModel.isBlocked,
                isError = viewModel.msgError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            var passwordVisible by remember { mutableStateOf(false) }
            OutlinedTextField(
                value = viewModel.password,
                onValueChange = viewModel::onPasswordChange,
                label = { Text("CONTRASEÑA") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        val icon = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                        Icon(icon, contentDescription = if (passwordVisible) "Ocultar contraseña" else "Ver contraseña")
                    }
                },
                singleLine = true,
                enabled = !viewModel.isBlocked,
                isError = viewModel.msgError != null,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (viewModel.isRegisteringMode) {
                var confirmPasswordVisible by remember { mutableStateOf(false) }
                OutlinedTextField(
                    value = viewModel.confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    label = { Text("CONFIRMAR CONTRASEÑA") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                            val icon = if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                            Icon(icon, contentDescription = if (confirmPasswordVisible) "Ocultar contraseña" else "Ver contraseña")
                        }
                    },
                    singleLine = true,
                    enabled = !viewModel.isBlocked,
                    isError = viewModel.msgError != null,
                    visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = viewModel.rememberMe,
                        onCheckedChange = { viewModel.onRememberMeChange(it) }
                    )
                    Text("Recordarme", style = MaterialTheme.typography.bodyMedium)
                }

                TextButton(onClick = { viewModel.openForgotPasswordDialog() }) {
                    Text("¿Olvidaste tu contraseña?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            viewModel.msgError?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            viewModel.successMessage?.let {
                Text(
                    text = it,
                    color = StatusGreen,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            Button(
                onClick = {
                    if (viewModel.isRegisteringMode) {
                        viewModel.registrarUsuario()
                    } else {
                        viewModel.iniciarSesion()
                    }
                },
                enabled = viewModel.isLoginEnabled(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (viewModel.isRegisteringMode) "Registrar usuario" else "Ingresar al sistema",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }

            Text(
                "Tus permisos se cargarán automáticamente según tu perfil",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.surfaceVariant)
                Text(
                    "  O CONTINUAR CON  ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.surfaceVariant)
            }

            OutlinedButton(
                onClick = onGoogleClick,
                enabled = !viewModel.isBlocked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "Google Logo",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Google",
                    fontWeight = FontWeight.Bold
                )
            }

            if (viewModel.googleAccounts.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Cuenta Google guardada:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        viewModel.googleAccounts.forEach { googleEmail ->
                            SuggestionChip(
                                onClick = { viewModel.onGoogleAuthSuccess(googleEmail) },
                                label = { Text("Continuar como $googleEmail") },
                                icon = { Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            TextButton(
                onClick = viewModel::toggleRegisteringMode,
                enabled = !viewModel.isBlocked
            ) {
                Text(
                    if (viewModel.isRegisteringMode) "¿Ya tienes una cuenta? Inicia sesión aquí"
                    else "¿No tienes cuenta? Crear cuenta"
                )
            }
        }
    }

    if (viewModel.showGoogleFallbackPrompt) {
        GoogleServicesDialog(
            googleAccounts = viewModel.googleAccounts,
            onDismiss = { viewModel.dismissGoogleFallbackPrompt() },
            onAccountSelected = { googleEmail, name ->
                viewModel.dismissGoogleFallbackPrompt()
                viewModel.onGoogleAuthSuccess(googleEmail, name)
            }
        )
    }

    if (viewModel.showForgotPasswordDialog) {
        ForgotPasswordDialog(viewModel = viewModel)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleServicesDialog(
    googleAccounts: List<String>,
    onDismiss: () -> Unit,
    onAccountSelected: (String, String) -> Unit
) {
    var inputEmail by remember { mutableStateOf("") }
    var inputName by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Servicios de Google Identity")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Selecciona una cuenta de Google guardada o ingresa tu cuenta de Google:",
                    style = MaterialTheme.typography.bodyMedium
                )

                if (googleAccounts.isNotEmpty()) {
                    Text("Cuentas de Google en este dispositivo:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    googleAccounts.forEach { email ->
                        OutlinedButton(
                            onClick = { onAccountSelected(email, "") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(email)
                        }
                    }
                    HorizontalDivider()
                }

                OutlinedTextField(
                    value = inputEmail,
                    onValueChange = { inputEmail = it; errorText = null },
                    label = { Text("Correo de Google (ej: usuario@gmail.com)") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = inputName,
                    onValueChange = { inputName = it },
                    label = { Text("Nombre del usuario (opcional)") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth()
                )

                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = inputEmail.trim()
                    if (trimmed.isBlank() || !trimmed.contains("@")) {
                        errorText = "Ingresa un correo de Google válido."
                    } else {
                        onAccountSelected(trimmed, inputName.trim())
                    }
                }
            ) {
                Text("Continuar con Google")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun ForgotPasswordDialog(viewModel: LoginViewModel) {
    AlertDialog(
        onDismissRequest = { viewModel.dismissForgotPasswordDialog() },
        title = { Text("Restablecer Contraseña", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Ingresa tu correo electrónico registrado y la nueva contraseña para asignarla a tu cuenta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = viewModel.forgotPasswordEmail,
                    onValueChange = { viewModel.forgotPasswordEmail = it },
                    label = { Text("Correo electrónico") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = viewModel.forgotNewPassword,
                    onValueChange = { viewModel.forgotNewPassword = it },
                    label = { Text("Nueva Contraseña") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = viewModel.forgotConfirmPassword,
                    onValueChange = { viewModel.forgotConfirmPassword = it },
                    label = { Text("Confirmar Nueva Contraseña") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                viewModel.forgotMessage?.let { msg ->
                    Text(
                        text = msg,
                        color = if (viewModel.forgotSuccess) StatusGreen else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (viewModel.forgotSuccess) {
                Button(onClick = { viewModel.dismissForgotPasswordDialog() }) {
                    Text("Aceptar")
                }
            } else {
                Button(onClick = { viewModel.restablecerContrasena() }) {
                    Text("Restablecer")
                }
            }
        },
        dismissButton = {
            if (!viewModel.forgotSuccess) {
                TextButton(onClick = { viewModel.dismissForgotPasswordDialog() }) {
                    Text("Cancelar")
                }
            }
        }
    )
}