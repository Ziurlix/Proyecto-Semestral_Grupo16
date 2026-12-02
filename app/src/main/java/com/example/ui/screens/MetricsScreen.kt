package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Delivery
import com.example.data.model.Order
import com.example.data.model.Sale
import com.example.ui.components.MetricCard
import com.example.ui.utils.formatClp

@Composable
fun MetricsContent(
    role: String,
    orders: List<Order>,
    deliveries: List<Delivery>,
    sales: List<Sale>
) {
    val canSeeFinancials = role != "Repartidor" && role != "Operador"

    // Cálculo de Métricas de Pedidos
    val totalOrders = orders.size
    val completedOrders = orders.count { it.status.equals("Entregado", ignoreCase = true) }
    val pendingOrders = orders.count { !it.status.equals("Entregado", ignoreCase = true) && !it.status.equals("Cancelado", ignoreCase = true) }
    val highPriorityOrders = orders.count { it.priority.equals("Alta", ignoreCase = true) }

    // Cálculo de Métricas de Entregas
    val totalDeliveries = deliveries.size
    val completedDeliveries = deliveries.count { it.status.equals("Entregado", ignoreCase = true) }
    val inRouteDeliveries = deliveries.count { it.status.equals("En ruta", ignoreCase = true) }
    val pendingDeliveries = deliveries.count { it.status.equals("Pendiente", ignoreCase = true) }
    val deliveryRate = if (totalDeliveries > 0) (completedDeliveries.toFloat() / totalDeliveries) else 0f

    // Cálculo de Métricas Financieras
    val totalRevenue = sales.sumOf { it.amount }
    val totalSalesCount = sales.size
    val averageTicket = if (totalSalesCount > 0) totalRevenue / totalSalesCount else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Banner de Encabezado
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Métricas y Rendimiento",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Panel de indicadores clave de gestión logística y operacional.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Perfil: $role",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Métricas Financieras / Comercial (Solo para perfiles con acceso comercial)
        if (canSeeFinancials) {
            Text("Indicadores Comerciales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Ingresos Totales", formatClp(totalRevenue), Modifier.weight(1f))
                MetricCard("Ticket Promedio", formatClp(averageTicket), Modifier.weight(1f))
            }
        }

        // Métricas de Pedidos
        Text("Indicadores de Pedidos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("Total Pedidos", totalOrders.toString(), Modifier.weight(1f))
            MetricCard("Pendientes", pendingOrders.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("Completados", completedOrders.toString(), Modifier.weight(1f))
            MetricCard("Prioridad Alta", highPriorityOrders.toString(), Modifier.weight(1f))
        }

        // Métricas de Entregas y Logística
        Text("Rendimiento de Entregas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("Total Entregas", totalDeliveries.toString(), Modifier.weight(1f))
            MetricCard("En Ruta", inRouteDeliveries.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("Entregadas", completedDeliveries.toString(), Modifier.weight(1f))
            MetricCard("Pendientes", pendingDeliveries.toString(), Modifier.weight(1f))
        }

        // Cumplimiento Logístico
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tasa de Cumplimiento de Entregas", fontWeight = FontWeight.SemiBold)
                    Text("${(deliveryRate * 100).toInt()}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                LinearProgressIndicator(
                    progress = { deliveryRate },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "$completedDeliveries de $totalDeliveries entregas completadas exitosamente",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Resumen Operativo
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Resumen Operativo", fontWeight = FontWeight.SemiBold)
                Text(
                    "Las métricas se actualizan automáticamente según las operaciones registradas en terreno.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}
