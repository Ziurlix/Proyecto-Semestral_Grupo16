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
import com.example.ui.components.BarChartCard
import com.example.ui.components.ChartSlice
import com.example.ui.components.DonutChartCard
import com.example.ui.components.MetricCard
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusYellow
import com.example.ui.utils.formatClp

@Composable
fun MetricsContent(
    role: String,
    currentUserLabel: String = "",
    orders: List<Order>,
    deliveries: List<Delivery>,
    sales: List<Sale>
) {
    val isDriver = role.equals("Repartidor", ignoreCase = true) ||
            role.equals("Operador", ignoreCase = true)
    val isSeller = role.equals("Vendedor", ignoreCase = true)
    val canSeeFinancials = !isDriver

    // Pedidos por estado
    val activeOrders = orders.filter { !it.isArchived }
    val pendingOrdersCount = activeOrders.count { it.status.equals("Pendiente", ignoreCase = true) }
    val preparingOrdersCount = activeOrders.count { it.status.contains("prepar", ignoreCase = true) }
    val shippingOrdersCount = activeOrders.count {
        it.status.contains("despacho", ignoreCase = true) || it.status.contains("ruta", ignoreCase = true)
    }
    val deliveredOrdersCount = activeOrders.count { it.status.equals("Entregado", ignoreCase = true) }
    val highPriorityOrders = activeOrders.count { it.priority.equals("Alta", ignoreCase = true) }

    // Entregas por estado
    val activeDeliveries = deliveries.filter { !it.isArchived && !it.status.equals("Cancelado", ignoreCase = true) }
    val totalDeliveries = activeDeliveries.size
    val completedDeliveries = activeDeliveries.count { it.status.equals("Entregado", ignoreCase = true) }
    val inRouteDeliveries = activeDeliveries.count { it.status.contains("ruta", ignoreCase = true) }
    val pendingDeliveries = activeDeliveries.count { it.status.equals("Pendiente", ignoreCase = true) }
    val deliveryRate = if (totalDeliveries > 0) (completedDeliveries.toFloat() / totalDeliveries) else 0f

    // Ventas filtradas si es Vendedor (si no hay match por nombre/correo, muestra todas para no dejar vacío)
    val scopedSales = if (isSeller && currentUserLabel.isNotBlank()) {
        val filtered = sales.filter {
            it.seller.contains(currentUserLabel.substringBefore("@"), ignoreCase = true)
        }
        filtered.ifEmpty { sales }
    } else {
        sales
    }

    // Métricas financieras
    val totalRevenue = scopedSales.sumOf { it.amount }
    val totalSalesCount = scopedSales.size
    val averageTicket = if (totalSalesCount > 0) totalRevenue / totalSalesCount else 0

    // Gráfico de Barras Temporal: Ingresos por día ($ CLP)
    val dailyRevenueSlices = scopedSales
        .groupBy { it.date.ifBlank { "Sin fecha" } }
        .entries
        .sortedBy { it.key }
        .takeLast(7)
        .mapIndexed { idx, (day, list) ->
            val palette = listOf(PrimaryBlue, StatusBlue, StatusGreen, StatusYellow)
            ChartSlice(
                label = day.take(6),
                value = list.sumOf { it.amount }.toFloat(),
                color = palette[idx % palette.size]
            )
        }

    // Gráfico de Barras Temporal para Repartidor: Entregas completadas por día
    val scopedDeliveries = if (isDriver && currentUserLabel.isNotBlank()) {
        val filtered = activeDeliveries.filter {
            it.driver.contains(currentUserLabel.substringBefore("@"), ignoreCase = true)
        }
        filtered.ifEmpty { activeDeliveries }
    } else {
        activeDeliveries
    }

    val dailyCompletedDeliveriesSlices = scopedDeliveries
        .filter { it.status.equals("Entregado", ignoreCase = true) }
        .groupBy { it.scheduledTime.ifBlank { "Hoy" } }
        .entries
        .sortedBy { it.key }
        .takeLast(7)
        .mapIndexed { idx, (day, list) ->
            val palette = listOf(StatusGreen, StatusBlue, PrimaryBlue, StatusYellow)
            ChartSlice(
                label = day.take(6),
                value = list.size.toFloat(),
                color = palette[idx % palette.size]
            )
        }

    val orderChartItems = listOf(
        ChartSlice("Pend.", pendingOrdersCount.toFloat(), StatusYellow),
        ChartSlice("Prep.", preparingOrdersCount.toFloat(), PrimaryBlue),
        ChartSlice("Desp.", shippingOrdersCount.toFloat(), StatusBlue),
        ChartSlice("Entreg.", deliveredOrdersCount.toFloat(), StatusGreen)
    )

    val deliveryChartSlices = listOf(
        ChartSlice("Pendientes", pendingDeliveries.toFloat(), StatusYellow),
        ChartSlice("En ruta", inRouteDeliveries.toFloat(), StatusBlue),
        ChartSlice("Entregadas", completedDeliveries.toFloat(), StatusGreen)
    )

    val salesBySellerSlices = scopedSales
        .groupBy { it.seller }
        .entries
        .mapIndexed { idx, entry ->
            val palette = listOf(PrimaryBlue, StatusGreen, StatusBlue, StatusYellow)
            ChartSlice(
                label = entry.key.substringBefore(" "),
                value = entry.value.sumOf { it.amount }.toFloat(),
                color = palette[idx % palette.size]
            )
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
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
                    "Visualización gráfica de estados operativos, entregas y ventas.",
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

        // KPI superiores siempre visibles
        if (canSeeFinancials) {
            Text("Indicadores Comerciales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Ingresos Totales", formatClp(totalRevenue), Modifier.weight(1f))
                MetricCard("Ticket Promedio", formatClp(averageTicket), Modifier.weight(1f))
                MetricCard("Despachos", totalDeliveries.toString(), Modifier.weight(1f))
            }

            if (dailyRevenueSlices.isNotEmpty()) {
                BarChartCard(
                    title = if (isSeller) "Mis Ventas Diarias" else "Ingresos Temporales por Día",
                    subtitle = if (isSeller) {
                        "Curva diaria de ventas alcanzadas ($ CLP)"
                    } else {
                        "Tendencia global de ingresos por fecha ($ CLP)"
                    },
                    items = dailyRevenueSlices,
                    valueFormatter = { formatClp(it.toInt()) }
                )
            }

            if (!isSeller && salesBySellerSlices.isNotEmpty()) {
                BarChartCard(
                    title = "Ventas por Vendedor",
                    subtitle = "Comparativa de montos generados en CLP",
                    items = salesBySellerSlices,
                    valueFormatter = { formatClp(it.toInt()) }
                )
            }
        } else {
            Text("Indicadores de Reparto", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Completadas", completedDeliveries.toString(), Modifier.weight(1f))
                MetricCard("En Ruta", inRouteDeliveries.toString(), Modifier.weight(1f))
                MetricCard("Total Despachos", totalDeliveries.toString(), Modifier.weight(1f))
            }

            BarChartCard(
                title = "Entregas Completadas por Día",
                subtitle = "Rendimiento diario de despachos finalizados",
                items = dailyCompletedDeliveriesSlices,
                valueFormatter = { "${it.toInt()}" }
            )
        }

        Text("Indicadores de Pedidos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("Total Pedidos", activeOrders.size.toString(), Modifier.weight(1f))
            MetricCard("Prioridad Alta", highPriorityOrders.toString(), Modifier.weight(1f))
        }

        BarChartCard(
            title = "Pedidos por Estado",
            subtitle = "Distribución actual del flujo de pedidos",
            items = orderChartItems
        )

        Text("Rendimiento de Entregas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        DonutChartCard(
            title = "Distribución de Entregas",
            subtitle = "Proporción entre pendientes, en ruta y entregadas",
            slices = deliveryChartSlices
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tasa de Cumplimiento de Entregas", fontWeight = FontWeight.SemiBold)
                    Text(
                        "${(deliveryRate * 100).toInt()}%",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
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

        Spacer(Modifier.height(8.dp))
    }
}