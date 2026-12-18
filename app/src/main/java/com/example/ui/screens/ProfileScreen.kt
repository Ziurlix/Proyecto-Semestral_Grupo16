package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Delivery
import com.example.data.model.Order
import com.example.data.model.Sale
import com.example.ui.theme.StatusGreen
import java.io.File
import java.io.FileOutputStream

@Composable
fun ProfileContent(
    email: String,
    role: String,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onLogout: () -> Unit,
    orders: List<Order>,
    deliveries: List<Delivery>,
    sales: List<Sale>,
    onDeleteDelivery: (String) -> Unit,
    onDeleteOrder: (String) -> Unit,
    canAssignRoles: Boolean = false,
    usersWithRoles: List<Pair<String, String>> = emptyList(),
    onAssignRole: ((String, String) -> Boolean)? = null,
    currentDisplayName: String = "",
    profileMessage: String? = null,
    profileSuccess: Boolean = false,
    currentAvatarUri: String = "",
    onSaveProfile: ((String, String, String?) -> Unit)? = null
) {
    val context = LocalContext.current
    var showHistoryModal by remember { mutableStateOf<String?>(null) }
    var editableDisplayName by remember(email) { mutableStateOf(currentDisplayName.ifBlank { email.substringBefore("@") }) }
    var editableEmail by remember(email) { mutableStateOf(email) }
    var editableAvatarUri by remember(email, currentAvatarUri) { mutableStateOf(currentAvatarUri) }

    val initialLetter = email.take(1).uppercase().ifBlank { "U" }

    LaunchedEffect(currentDisplayName, email) {
        val fallbackName = email.substringBefore("@")
        if (editableDisplayName != currentDisplayName && currentDisplayName.isNotBlank()) {
            editableDisplayName = currentDisplayName
        } else if (editableDisplayName.isBlank()) {
            editableDisplayName = fallbackName
        }
    }

    LaunchedEffect(currentAvatarUri) {
        if (currentAvatarUri.isNotBlank()) {
            editableAvatarUri = currentAvatarUri
        }
    }

    fun copyBitmapToAvatarFile(bitmap: Bitmap): String {
        val dir = File(context.filesDir, "avatars").apply { mkdirs() }
        val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        return Uri.fromFile(file).toString()
    }

    fun copyUriToAvatarFile(uri: Uri): String? {
        return runCatching {
            val dir = File(context.filesDir, "avatars").apply { mkdirs() }
            val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output -> input.copyTo(output) }
            }
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { picked ->
            copyUriToAvatarFile(picked)?.let { saved -> editableAvatarUri = saved }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        bitmap?.let { editableAvatarUri = copyBitmapToAvatarFile(it) }
    }

    val avatarBitmap = remember(editableAvatarUri) {
        if (editableAvatarUri.isBlank()) null
        else runCatching {
            val uri = Uri.parse(editableAvatarUri)
            if (uri.scheme == "file") BitmapFactory.decodeFile(uri.path)
            else context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header de Perfil
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Perfil de Usuario", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Gestión de sesión activa, permisos de perfil y ajustes del sistema", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Tarjeta Principal de Usuario
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp)
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap.asImageBitmap(),
                                contentDescription = "Foto de perfil",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = initialLetter,
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = currentDisplayName.ifBlank { email.substringBefore("@").replaceFirstChar { it.uppercase() } },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "ROL: ${role.uppercase()}",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Text(email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(8.dp).background(StatusGreen, CircleShape))
                        Text("Sesión Autenticada", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = StatusGreen)
                    }

                    Text("Sistema de Gestión", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Editar Perfil (nombre, correo de respaldo/cuenta y foto)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Editar Perfil", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(56.dp)
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap.asImageBitmap(),
                                contentDescription = "Vista previa foto de perfil",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Text(initialLetter, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }) { Text("Galería") }
                        OutlinedButton(onClick = { cameraLauncher.launch(null) }) { Text("Cámara") }
                    }
                }

                OutlinedTextField(
                    value = editableDisplayName,
                    onValueChange = { editableDisplayName = it },
                    label = { Text("Nombre para mostrar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = editableEmail,
                    onValueChange = { editableEmail = it },
                    label = { Text("Correo de cuenta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Button(
                    onClick = {
                        onSaveProfile?.invoke(
                            editableEmail.trim(),
                            editableDisplayName.trim(),
                            editableAvatarUri.ifBlank { null }
                        )
                    },
                    enabled = onSaveProfile != null &&
                            editableDisplayName.trim().isNotBlank() &&
                            editableEmail.contains("@"),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Guardar perfil")
                }

                if (!profileMessage.isNullOrBlank()) {
                    Text(
                        text = profileMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (profileSuccess) StatusGreen else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Resumen Operativo de la Cuenta
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${orders.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Pedidos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${deliveries.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Entregas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${sales.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Ventas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Asignación de Rol a Usuario (solo Administrador, excluyendo al admin actual)
        if (canAssignRoles && onAssignRole != null) {
            val availableRoles = listOf("Administrador", "Supervisor", "Vendedor", "Repartidor")
            val manageableUsers = remember(usersWithRoles, email) {
                usersWithRoles.filterNot { it.first.equals(email.trim(), ignoreCase = true) }
            }

            var searchQuery by remember { mutableStateOf("") }
            val filteredUsers = remember(manageableUsers, searchQuery) {
                val q = searchQuery.trim()
                if (q.isBlank()) manageableUsers
                else manageableUsers.filter { (uEmail, uRole) ->
                    uEmail.contains(q, ignoreCase = true) || uRole.contains(q, ignoreCase = true)
                }
            }

            var selectedUserEmail by remember {
                mutableStateOf(filteredUsers.firstOrNull()?.first ?: "")
            }
            var selectedRole by remember {
                mutableStateOf(
                    manageableUsers.find { it.first.equals(selectedUserEmail, ignoreCase = true) }?.second
                        ?: availableRoles.first()
                )
            }
            var userMenuExpanded by remember { mutableStateOf(false) }
            var roleFeedback by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(filteredUsers, manageableUsers) {
                val stillExists = filteredUsers.any { it.first.equals(selectedUserEmail, ignoreCase = true) }
                if (!stillExists) {
                    val nextUser = filteredUsers.firstOrNull()?.first ?: ""
                    selectedUserEmail = nextUser
                    selectedRole = manageableUsers.find { it.first.equals(nextUser, ignoreCase = true) }?.second
                        ?: availableRoles.first()
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ManageAccounts, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Asignar Rol a Usuario", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Busca por correo y selecciona otro usuario para cambiar su rol.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            roleFeedback = null
                        },
                        label = { Text("Buscar por correo o rol") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Limpiar búsqueda")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (filteredUsers.isEmpty()) {
                        Text(
                            text = if (manageableUsers.isEmpty()) {
                                "No hay otros usuarios registrados para modificar."
                            } else {
                                "No se encontraron correos que coincidan con \"$searchQuery\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { userMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (selectedUserEmail.isBlank()) "Seleccionar usuario" else "Usuario: $selectedUserEmail",
                                    maxLines = 1
                                )
                            }
                            DropdownMenu(
                                expanded = userMenuExpanded,
                                onDismissRequest = { userMenuExpanded = false }
                            ) {
                                filteredUsers.forEach { (uEmail, uRole) ->
                                    DropdownMenuItem(
                                        text = { Text("$uEmail ($uRole)") },
                                        onClick = {
                                            selectedUserEmail = uEmail
                                            selectedRole = uRole
                                            userMenuExpanded = false
                                            roleFeedback = null
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableRoles.take(2).forEach { r ->
                            FilterChip(
                                selected = selectedRole == r,
                                onClick = { selectedRole = r; roleFeedback = null },
                                label = { Text(r, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableRoles.drop(2).forEach { r ->
                            FilterChip(
                                selected = selectedRole == r,
                                onClick = { selectedRole = r; roleFeedback = null },
                                label = { Text(r, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (selectedUserEmail.isNotBlank() && !selectedUserEmail.equals(email.trim(), ignoreCase = true)) {
                                val ok = onAssignRole(selectedUserEmail, selectedRole)
                                roleFeedback = if (ok) {
                                    "Rol $selectedRole asignado a $selectedUserEmail."
                                } else {
                                    "No se pudo actualizar el rol."
                                }
                            }
                        },
                        enabled = selectedUserEmail.isNotBlank() && filteredUsers.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Guardar rol")
                    }

                    roleFeedback?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Sección de Permisos
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Funcionalidades Habilitadas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                PermissionRow("Creación y gestión de pedidos comercial")
                PermissionRow("Consulta de inventario y catálogo de soluciones")
                PermissionRow("Monitoreo de rutas y estados de entrega")
            }
        }

        // Preferencias y Opciones
        Text("Ajustes del Sistema", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column {
                if (role == "Repartidor") {
                    ProfileMenuItem(Icons.Default.LocalShipping, "Historial de Entregas", { showHistoryModal = "entregas" })
                } else {
                    ProfileMenuItem(Icons.Default.AttachMoney, "Historial de Ventas", { showHistoryModal = "ventas" })
                    ProfileMenuItem(Icons.Default.ShoppingCart, "Historial de Pedidos", { showHistoryModal = "pedidos" })
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.DarkMode, contentDescription = null)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text("Modo Oscuro", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = isDarkMode, onCheckedChange = onToggleDarkMode)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))

                ProfileMenuItem(Icons.AutoMirrored.Filled.Logout, "Cerrar Sesión", onLogout, tint = MaterialTheme.colorScheme.error)
            }
        }

        Spacer(Modifier.height(8.dp))
    }

    if (showHistoryModal != null) {
        HistoryModal(
            type = showHistoryModal!!,
            orders = orders,
            deliveries = deliveries,
            sales = sales,
            onClose = { showHistoryModal = null },
            onDeleteDelivery = onDeleteDelivery,
            onDeleteOrder = onDeleteOrder
        )
    }
}

@Composable
private fun PermissionRow(title: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusGreen.copy(alpha = 0.15f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(modifier = Modifier.size(6.dp).background(StatusGreen, CircleShape))
                    Text("Habilitado", style = MaterialTheme.typography.labelSmall, color = StatusGreen, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ProfileMenuItem(icon: ImageVector, text: String, onClick: () -> Unit, tint: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint)
            Spacer(modifier = Modifier.width(16.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, color = tint)
            Spacer(modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryModal(
    type: String,
    orders: List<Order>,
    deliveries: List<Delivery>,
    sales: List<Sale>,
    onClose: () -> Unit,
    onDeleteDelivery: (String) -> Unit,
    onDeleteOrder: (String) -> Unit
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Historial de ${type.replaceFirstChar { it.uppercase() }}") },
                    navigationIcon = {
                        IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                    }
                )
            }
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (type) {
                    "entregas" -> DeliveriesContent(deliveries, canUpdate = false, onUpdate = {_,_->}, onDelete = onDeleteDelivery, isHistory = true)
                    "ventas" -> SalesHistoryContent(sales)
                    "pedidos" -> OrdersContent(orders, canCreate = false, onCreate = {}, onDelete = onDeleteOrder, isHistory = true)
                }
            }
        }
    }
}