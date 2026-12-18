package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Order
import com.example.ui.utils.formatClp
import com.example.ui.utils.getStatusColor

@Composable
fun OrderCard(
    order: Order,
    canManageOrder: Boolean = false,
    onUpdateStatus: ((String, String) -> Unit)? = null,
    onUpdatePriority: ((String, String) -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    var showStatusMenu by remember { mutableStateOf(false) }
    var showPriorityMenu by remember { mutableStateOf(false) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(order.id, fontWeight = FontWeight.Bold)
                    if (order.isSyncPending) {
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
                        text = order.status,
                        color = getStatusColor(order.status),
                        fontWeight = FontWeight.Bold
                    )
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar pedido", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Text(order.clientName, style = MaterialTheme.typography.titleMedium)
            Text("${order.productName} · Cantidad: ${order.quantity}")
            Text(
                "Total estimado: ${formatClp(order.total)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Prioridad: ${order.priority}", style = MaterialTheme.typography.bodySmall)
                Text(order.date, style = MaterialTheme.typography.bodySmall)
            }

            if (canManageOrder && (onUpdatePriority != null || onUpdateStatus != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onUpdatePriority != null) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { showPriorityMenu = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Prioridad", maxLines = 1)
                            }
                            DropdownMenu(
                                expanded = showPriorityMenu,
                                onDismissRequest = { showPriorityMenu = false }
                            ) {
                                listOf("Baja", "Normal", "Alta").forEach { prio ->
                                    DropdownMenuItem(
                                        text = { Text(prio) },
                                        onClick = {
                                            showPriorityMenu = false
                                            onUpdatePriority(order.id, prio)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (onUpdateStatus != null) {
                        Box(modifier = Modifier.weight(1f)) {
                            FilledTonalButton(
                                onClick = { showStatusMenu = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Estado orden", maxLines = 1)
                            }
                            DropdownMenu(
                                expanded = showStatusMenu,
                                onDismissRequest = { showStatusMenu = false }
                            ) {
                                listOf("Pendiente", "En preparación", "En despacho", "Entregado").forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text(st) },
                                        onClick = {
                                            showStatusMenu = false
                                            onUpdateStatus(order.id, st)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}