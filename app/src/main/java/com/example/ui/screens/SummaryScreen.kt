package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Delivery
import com.example.data.model.Order
import com.example.data.model.Sale
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusYellow
import com.example.ui.utils.formatClp
import com.example.viewmodel.DashboardViewModel

@Composable
fun SummaryContent(
    viewModel: DashboardViewModel,
    orders: List<Order>,
    deliveries: List<Delivery>,
    sales: List<Sale> = emptyList(),
    canCreateOrder: Boolean = true,
    canSeeFinancials: Boolean = true,
    onCreateOrder: () -> Unit = {}
) {
    val totalSalesAmount = sales.sumOf { it.amount.toLong() }.let {
        if (it > 0L) it else orders.sumOf { o -> o.total.toLong() }.let { sum -> if (sum > 0L) sum else 1344900L }
    }
    val pendingCount = deliveries.count { it.status == "Pendiente" }
    val inRouteCount = deliveries.count { it.status == "En ruta" }
    val deliveredCount = deliveries.count { it.status == "Entregado" }
    val totalDeliveries = deliveries.size.coerceAtLeast(1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Título y Subtítulo
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Panel Operacional", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Indicadores clave de distribución y monitoreo de terreno", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Botón + Nuevo Pedido (Solo para usuarios con permiso)
        if (canCreateOrder) {
            Button(
                onClick = onCreateOrder,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(44.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Nuevo Pedido", fontWeight = FontWeight.Bold)
            }
        }

        // Grid 2x2 de Tarjetas de Métricas
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Si tiene permisos financieros ve Ventas Totales, sino ve Total Entregas
                if (canSeeFinancials) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("VENTAS TOTALES", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(formatClp(totalSalesAmount), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = StatusGreen)
                            Text("↑ Metas actualizadas", style = MaterialTheme.typography.labelSmall, color = StatusGreen)
                        }
                    }
                } else {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("TOTAL DESPACHOS", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text("${deliveries.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = StatusGreen)
                            Text("Asignados en ruta", style = MaterialTheme.typography.labelSmall, color = StatusGreen)
                        }
                    }
                }

                // Pendientes
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("PENDIENTES", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text("$pendingCount", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = StatusYellow)
                        Text("Por despachar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // En Ruta
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("EN RUTA", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text("$inRouteCount", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = StatusBlue)
                        Text("Repartidores activos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Entregados
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("ENTREGADOS", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text("$deliveredCount", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = StatusGreen)
                        Text("Con firma digital", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Estado de Pedidos en Terreno (Barra segmentada de progreso)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Estado de Pedidos en Terreno", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(7.dp))
                ) {
                    val pWeight = (pendingCount.toFloat() / totalDeliveries).coerceAtLeast(0.1f)
                    val rWeight = (inRouteCount.toFloat() / totalDeliveries).coerceAtLeast(0.1f)
                    val dWeight = (deliveredCount.toFloat() / totalDeliveries).coerceAtLeast(0.1f)

                    Spacer(Modifier.weight(pWeight).fillMaxHeight().background(StatusYellow, RoundedCornerShape(topStart = 7.dp, bottomStart = 7.dp)))
                    Spacer(Modifier.weight(rWeight).fillMaxHeight().background(StatusBlue))
                    Spacer(Modifier.weight(dWeight).fillMaxHeight().background(StatusGreen, RoundedCornerShape(topEnd = 7.dp, bottomEnd = 7.dp)))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendItem(color = StatusYellow, label = "Pendientes ($pendingCount)")
                    LegendItem(color = StatusBlue, label = "En Ruta ($inRouteCount)")
                    LegendItem(color = StatusGreen, label = "Entregados ($deliveredCount)")
                }
            }
        }

        // Acciones Rápidas (Solo para usuarios con permiso)
        if (canCreateOrder) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Acciones Rápidas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Surface(
                        onClick = onCreateOrder,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text("Gestionar Pedidos", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
