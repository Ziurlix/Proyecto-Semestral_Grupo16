package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.CreateOrderDialog
import com.example.ui.components.DashboardTab
import com.example.ui.screens.*
import com.example.viewmodel.DashboardViewModel
import com.example.viewmodel.LoginViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    email: String,
    role: String,
    viewModel: DashboardViewModel,
    loginViewModel: LoginViewModel,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onCerrarSesion: () -> Unit
) {
    val canCreateOrder = role == "Vendedor" || role == "Administrador"
    val canSeeFinancials = role != "Repartidor" && role != "Operador"

    val tabs = when (role) {
        "Administrador" -> listOf(
            DashboardTab("Resumen", "Dashboard", Icons.Default.PieChart),
            DashboardTab("Pedidos", "Pedidos", Icons.Default.ShoppingCart),
            DashboardTab("Entregas", "Entregas", Icons.Default.LocalShipping),
            DashboardTab("Rutas", "Rutas GPS", Icons.Default.Map),
            DashboardTab("Perfil", "Perfil", Icons.Default.Person)
        )

        "Supervisor" -> listOf(
            DashboardTab("Resumen", "Dashboard", Icons.Default.PieChart),
            DashboardTab("Métricas", "Métricas", Icons.Default.BarChart),
            DashboardTab("Ventas", "Ventas", Icons.Default.AttachMoney),
            DashboardTab("Rutas", "Rutas GPS", Icons.Default.Map),
            DashboardTab("Perfil", "Perfil", Icons.Default.Person)
        )

        "Vendedor" -> listOf(
            DashboardTab("Resumen", "Dashboard", Icons.Default.PieChart),
            DashboardTab("Métricas", "Métricas", Icons.Default.BarChart),
            DashboardTab("Directorio", "Catálogo", Icons.AutoMirrored.Filled.MenuBook),
            DashboardTab("Ventas", "Ventas", Icons.Default.AttachMoney),
            DashboardTab("Perfil", "Perfil", Icons.Default.Person)
        )

        else -> listOf(
            DashboardTab("Resumen", "Dashboard", Icons.Default.PieChart),
            DashboardTab("Entregas", "Entregas", Icons.Default.LocalShipping),
            DashboardTab("Rutas", "Rutas GPS", Icons.Default.Map),
            DashboardTab("Métricas", "Métricas", Icons.Default.BarChart),
            DashboardTab("Perfil", "Perfil", Icons.Default.Person)
        )
    }

    var selectedTab by rememberSaveable(role) { mutableIntStateOf(0) }
    var showOrderDialog by rememberSaveable { mutableStateOf(false) }
    val snackHost = remember { SnackbarHostState() }

    val orders by viewModel.ordersFlow.collectAsState(initial = emptyList())
    val deliveries by viewModel.deliveriesFlow.collectAsState(initial = emptyList())
    val sales by viewModel.salesFlow.collectAsState(initial = emptyList())

    LaunchedEffect(viewModel.message) {
        viewModel.message?.let {
            snackHost.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Argentos — Logística & Ventas",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Sesión activa: $role",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.sincronizar() }, enabled = !viewModel.syncing) {
                        Icon(Icons.Default.Sync, contentDescription = "Sincronizar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.shortLabel) },
                        selected = selectedTab == index,
                        onClick = { selectedTab = index }
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackHost) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (tabs[selectedTab].title) {
                "Resumen" -> SummaryContent(
                    viewModel = viewModel,
                    orders = orders,
                    deliveries = deliveries,
                    sales = sales,
                    canCreateOrder = canCreateOrder,
                    canSeeFinancials = canSeeFinancials,
                    onCreateOrder = { showOrderDialog = true }
                )

                "Métricas" -> MetricsContent(
                    role = role,
                    orders = orders,
                    deliveries = deliveries,
                    sales = sales,
                    currentUserLabel = email
                )
                "Pedidos" -> OrdersContent(
                    orders = orders,
                    canCreate = canCreateOrder,
                    canManageOrder = role == "Administrador" || role == "Supervisor",
                    onCreate = { showOrderDialog = true },
                    onUpdateStatus = { id, status ->
                        viewModel.actualizarEntrega(
                            "ENT-${
                                id.removePrefix("PED-").toIntOrNull()?.plus(1000) ?: id
                            }", status
                        )
                    },
                    onUpdatePriority = viewModel::actualizarPrioridadPedido,
                    onDelete = viewModel::eliminarPedido,
                    isHistory = false
                )

                "Directorio" -> DirectoryContent(viewModel.products, viewModel.clients)
                "Ventas" -> SalesDashboardContent(if (role == "Vendedor") sales.filter { it.seller == "Vendedor Demo" } else sales)
                "Rutas" -> RoutesContent(
                    routes = if (role == "Repartidor" || role == "Operador") viewModel.routes.filter { it.driver == "Operador Demo" } else viewModel.routes,
                    deliveries = deliveries
                )

                "Entregas" -> DeliveriesContent(
                    deliveries = deliveries,
                    canUpdate = role == "Repartidor" || role == "Operador" || role == "Administrador",
                    canAssignDispatch = role == "Administrador" || role == "Supervisor",
                    onUpdate = viewModel::actualizarEntrega,
                    onAssignDispatch = viewModel::asignarDespachoEntrega,
                    onDelete = viewModel::eliminarEntrega
                )

                "Perfil" -> {
                    LaunchedEffect(Unit) {
                        loginViewModel.refrescarUsuariosDesdeServidor()
                        loginViewModel.cargarPerfilActual()
                    }
                    ProfileContent(
                        email = email,
                        role = role,
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = onToggleDarkMode,
                        onLogout = { showLogoutDialog = true },
                        orders = orders,
                        deliveries = deliveries,
                        sales = sales,
                        onDeleteDelivery = viewModel::eliminarEntrega,
                        onDeleteOrder = viewModel::eliminarPedido,
                        canAssignRoles = role == "Administrador",
                        usersWithRoles = loginViewModel.obtenerUsuariosConRoles(),
                        currentDisplayName = loginViewModel.profileDisplayName,
                        currentAvatarUri = loginViewModel.profileAvatarUri,
                        profileMessage = loginViewModel.profileMessage,
                        profileSuccess = loginViewModel.profileSuccess,
                        onSaveProfile = loginViewModel::guardarPerfil,
                        onAssignRole = { targetEmail, newRole ->
                            val ok = loginViewModel.asignarRolUsuario(targetEmail, newRole)
                            if (ok) {
                                viewModel.dismissMessage()
                            }
                            ok
                        }
                    )
                }
            }
        }

        if (showLogoutDialog) {
            AlertDialog(
                onDismissRequest = { showLogoutDialog = false },
                title = { Text("Cerrar Sesión") },
                text = { Text("¿Estás seguro de que deseas salir de tu cuenta?") },
                confirmButton = {
                    Button(onClick = {
                        showLogoutDialog = false
                        onCerrarSesion()
                    }) { Text("Sí, Salir") }
                },
                dismissButton = { TextButton(onClick = { showLogoutDialog = false }) { Text("Cancelar") } }
            )
        }

        if (showOrderDialog) {
            CreateOrderDialog(
                products = viewModel.products,
                clients = viewModel.clients,
                onDismiss = { showOrderDialog = false },
                onCreate = { client, product, quantity, priority ->
                    viewModel.crearPedido(client, product, quantity, priority)
                    showOrderDialog = false
                }
            )
        }
    }
}
