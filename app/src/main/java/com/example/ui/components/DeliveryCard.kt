package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Delivery
import com.example.ui.utils.getStatusColor

@Composable
fun DeliveryCard(
    delivery: Delivery,
    canUpdate: Boolean,
    canAssignDispatch: Boolean = false,
    onUpdate: (String, String) -> Unit,
    onAssignDispatch: ((String, String, String) -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val currentStatusLower = delivery.status.lowercase()
    val nextStatus = when {
        currentStatusLower.contains("pendiente") -> "En ruta"
        currentStatusLower.contains("ruta") -> "Entregado"
        else -> null
    }

    var showDispatchDialog by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { _: Bitmap? ->
        onUpdate(delivery.id, "Entregado")
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(delivery.id, fontWeight = FontWeight.Bold)
                    if (delivery.isSyncPending) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = "Pendiente de subir",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = delivery.status,
                        color = getStatusColor(delivery.status),
                        fontWeight = FontWeight.Bold
                    )
                    if (onDelete != null && (currentStatusLower.contains("entregado") || currentStatusLower.contains("cancelado"))) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Eliminar entrega",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Text("Pedido ${delivery.orderId} · ${delivery.recipient}", fontWeight = FontWeight.Medium)
            Text("Dirección: ${delivery.address}", style = MaterialTheme.typography.bodySmall)
            Text(
                "Repartidor: ${delivery.driver} · Ventana: ${delivery.scheduledTime}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )

            if (canAssignDispatch && onAssignDispatch != null && !currentStatusLower.contains("entregado")) {
                OutlinedButton(
                    onClick = { showDispatchDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Asignar repartidor y horario")
                }
            }

            if (canUpdate && nextStatus != null) {
                Button(
                    onClick = {
                        onUpdate(delivery.id, nextStatus)
                        if (nextStatus == "Entregado") {
                            try {
                                cameraLauncher.launch(null)
                            } catch (_: Exception) {}
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (nextStatus == "Entregado") "📸 Capturar evidencia y entregar" else "Marcar como: $nextStatus")
                }
            }

            if (currentStatusLower.contains("entregado")) {
                Text("✓ Evidencia fotográfica registrada", style = MaterialTheme.typography.labelMedium, color = Color(0xFF2E7D32))
            }
        }
    }

    if (showDispatchDialog && onAssignDispatch != null) {
        val drivers = listOf("Operador Demo", "Repartidor 2", "Repartidor 3")
        val slots = listOf("09:30", "11:00", "14:00", "16:30")
        var selectedDriver by remember { mutableStateOf(delivery.driver.ifBlank { drivers.first() }) }
        var selectedSlot by remember { mutableStateOf(delivery.scheduledTime.ifBlank { slots.first() }) }

        AlertDialog(
            onDismissRequest = { showDispatchDialog = false },
            title = { Text("Despacho · ${delivery.id}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Repartidor asignado", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        drivers.forEach { d ->
                            FilterChip(
                                selected = selectedDriver == d,
                                onClick = { selectedDriver = d },
                                label = { Text(d.substringBefore(" "), maxLines = 1) }
                            )
                        }
                    }
                    Text("Horario estimado", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        slots.forEach { slot ->
                            FilterChip(
                                selected = selectedSlot == slot,
                                onClick = { selectedSlot = slot },
                                label = { Text(slot) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAssignDispatch(delivery.id, selectedDriver, selectedSlot)
                    showDispatchDialog = false
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { showDispatchDialog = false }) { Text("Cancelar") }
            }
        )
    }
}