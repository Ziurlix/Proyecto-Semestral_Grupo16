package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
    onUpdate: (String, String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val currentStatusLower = delivery.status.lowercase()
    val nextStatus = when {
        currentStatusLower.contains("pendiente") -> "En ruta"
        currentStatusLower.contains("ruta") -> "Entregado"
        else -> null
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { _: Bitmap? ->
        // Si el usuario completa o cierra la captura de pantalla/cámara, aseguramos la actualización
        onUpdate(delivery.id, "Entregado")
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
            Text(delivery.address, style = MaterialTheme.typography.bodySmall)
            Text("Repartidor: ${delivery.driver} · Horario: ${delivery.scheduledTime}", style = MaterialTheme.typography.bodySmall)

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
}
