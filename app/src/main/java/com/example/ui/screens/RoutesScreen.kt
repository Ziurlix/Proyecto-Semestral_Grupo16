package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Delivery
import com.example.data.model.DeliveryRoute
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusYellow
import kotlin.math.sqrt

private data class MapNode(
    val label: String,
    val address: String,
    val status: String,
    val delivery: Delivery?,
    val positionRatio: Offset
)

@Composable
fun RoutesContent(
    routes: List<DeliveryRoute>,
    deliveries: List<Delivery> = emptyList()
) {
    val activeDeliveries = if (deliveries.isNotEmpty()) deliveries else listOf(
        Delivery("ENT-2001", "PED-1001", "Duoc UC Sede Alameda", "Av. España 8, Santiago Centro", "Operador Demo", "Pendiente", "10:30"),
        Delivery("ENT-2002", "PED-1002", "Empresa Tech Chile Ltd", "Av. Providencia 1234, Of. 502", "Operador Demo", "En ruta", "12:00"),
        Delivery("ENT-2003", "PED-1003", "Comercial Las Condes", "Av. Andrés Bello 2680, Las Condes", "Operador Demo", "Entregado", "09:15")
    )

    // Construcción dinámica de nodos del mapa basados en las entregas reales
    val mapNodes = remember(activeDeliveries) {
        val list = mutableListOf(
            MapNode("Base Principal", "Av. Central 0100, Santiago", "Entregado", null, Offset(0.18f, 0.70f))
        )
        val defaultRatios = listOf(
            Offset(0.38f, 0.45f),
            Offset(0.62f, 0.25f),
            Offset(0.82f, 0.70f),
            Offset(0.50f, 0.82f)
        )
        activeDeliveries.take(4).forEachIndexed { idx, del ->
            val ratio = defaultRatios.getOrElse(idx) { Offset(0.3f + idx * 0.15f, 0.5f) }
            list.add(
                MapNode(
                    label = del.recipient,
                    address = del.address,
                    status = del.status,
                    delivery = del,
                    positionRatio = ratio
                )
            )
        }
        list
    }

    var selectedNodeIndex by remember { mutableIntStateOf(1.coerceAtMost(mapNodes.size - 1)) }
    val selectedNode = mapNodes.getOrNull(selectedNodeIndex) ?: mapNodes.first()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Encabezado
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Ruta GPS de Despacho", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Seguimiento en tiempo real con mapa interactivo y coordenadas de terreno", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Tarjeta del Mapa Interactiva
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Navigation, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text("Mapa de Ruta Interactiva", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = StatusGreen.copy(alpha = 0.15f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(modifier = Modifier.size(6.dp).background(StatusGreen, CircleShape))
                            Text("GPS Activo", style = MaterialTheme.typography.labelSmall, color = StatusGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Text(
                    "Toca sobre cualquier punto del mapa para inspeccionar la parada:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Canvas del Mapa Interactivo con Detección de Toques
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(Color(0xFF090E17), RoundedCornerShape(12.dp))
                        .padding(8.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(mapNodes) {
                                detectTapGestures { tapOffset ->
                                    val canvasWidth = size.width
                                    val canvasHeight = size.height

                                    var closestIdx = -1
                                    var minDistance = Float.MAX_VALUE

                                    mapNodes.forEachIndexed { index, node ->
                                        val nodePos = Offset(node.positionRatio.x * canvasWidth, node.positionRatio.y * canvasHeight)
                                        val dx = tapOffset.x - nodePos.x
                                        val dy = tapOffset.y - nodePos.y
                                        val dist = sqrt(dx * dx + dy * dy)

                                        if (dist < minDistance && dist < 100f) {
                                            minDistance = dist
                                            closestIdx = index
                                        }
                                    }

                                    if (closestIdx != -1) {
                                        selectedNodeIndex = closestIdx
                                    }
                                }
                            }
                    ) {
                        val width = size.width
                        val height = size.height

                        // 1. Rejilla GPS
                        val gridColor = Color(0xFF1E293B)
                        for (i in 0..8) {
                            val x = (width / 8) * i
                            drawLine(gridColor, Offset(x, 0f), Offset(x, height), 1f)
                        }
                        for (i in 0..5) {
                            val y = (height / 5) * i
                            drawLine(gridColor, Offset(0f, y), Offset(width, y), 1f)
                        }

                        // 2. Línea discontinua que une los nodos
                        val dashPathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                        val nodeOffsets = mapNodes.map { Offset(it.positionRatio.x * width, it.positionRatio.y * height) }

                        for (i in 0 until nodeOffsets.size - 1) {
                            drawLine(Color(0xFF3B82F6), nodeOffsets[i], nodeOffsets[i + 1], strokeWidth = 5f, pathEffect = dashPathEffect)
                        }

                        // 3. Dibujar Nodos y Anillo Selección
                        val textPaint = android.graphics.Paint().apply {
                            color = android.graphics.Color.parseColor("#94A3B8")
                            textSize = 22f
                            isAntiAlias = true
                        }

                        nodeOffsets.forEachIndexed { index, pos ->
                            val node = mapNodes[index]
                            val nodeColor = when {
                                index == 0 -> Color(0xFF10B981) // Base
                                node.status.equals("Entregado", ignoreCase = true) -> Color(0xFF10B981)
                                node.status.contains("ruta", ignoreCase = true) -> Color(0xFF3B82F6)
                                else -> Color(0xFFF59E0B)
                            }

                            // Si está seleccionado, dibujar anillo exterior animado/resaltado
                            if (index == selectedNodeIndex) {
                                drawCircle(nodeColor.copy(alpha = 0.35f), radius = 26f, center = pos)
                                drawCircle(Color.White, radius = 18f, center = pos)
                            }

                            drawCircle(nodeColor, radius = 12f, center = pos)

                            // Texto de etiqueta
                            drawContext.canvas.nativeCanvas.drawText(
                                node.label.take(16),
                                pos.x - 30f,
                                pos.y + 32f,
                                textPaint
                            )
                        }
                    }
                }

                // Popup interactivo de la parada seleccionada
                AnimatedVisibility(visible = true, enter = fadeIn(), exit = fadeOut()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (selectedNodeIndex == 0) Icons.Default.MyLocation else Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (selectedNodeIndex == 0) "Punto de Partida: ${selectedNode.label}" else "Parada #${selectedNodeIndex}: ${selectedNode.label}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = selectedNode.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                selectedNode.delivery?.let { del ->
                                    Text("Pedido ${del.orderId} · Horario estimado: ${del.scheduledTime}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    selectedNode.status.equals("Entregado", ignoreCase = true) -> StatusGreen.copy(alpha = 0.15f)
                                    selectedNode.status.contains("ruta", ignoreCase = true) -> StatusBlue.copy(alpha = 0.15f)
                                    else -> StatusYellow.copy(alpha = 0.15f)
                                }
                            ) {
                                Text(
                                    text = selectedNode.status.uppercase(),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        selectedNode.status.equals("Entregado", ignoreCase = true) -> StatusGreen
                                        selectedNode.status.contains("ruta", ignoreCase = true) -> StatusBlue
                                        else -> StatusYellow
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Secuencia de Entregas con Selección al Tocar
        Text("Secuencia de Entregas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        activeDeliveries.forEachIndexed { index, delivery ->
            val nodeIndex = index + 1
            val isSelected = selectedNodeIndex == nodeIndex
            val statusColor = when {
                delivery.status.equals("Entregado", ignoreCase = true) -> StatusGreen
                delivery.status.contains("ruta", ignoreCase = true) -> StatusBlue
                else -> StatusYellow
            }

            Card(
                onClick = { selectedNodeIndex = nodeIndex },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Número ordinal
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${index + 1}",
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.primary,
                            fontSize = 16.sp
                        )
                    }

                    Spacer(Modifier.width(14.dp))

                    // Información de cliente y dirección
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(delivery.recipient, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                        Text(delivery.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    // Badge de Estado
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = statusColor.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = delivery.status.uppercase().replace(" ", "_"),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}
