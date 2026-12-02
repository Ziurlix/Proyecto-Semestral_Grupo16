package com.example.data.repository

import android.content.Context
import com.example.appworkchat_grupo16.BuildConfig
import com.example.data.local.AppDatabase
import com.example.data.local.LocalOperationsStore
import com.example.data.local.MockDataSource
import com.example.data.model.Client
import com.example.data.model.Delivery
import com.example.data.model.DeliveryRoute
import com.example.data.model.Order
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.productCatalogPrice
import com.example.data.remote.CreateOrderRequest
import com.example.data.remote.DeliveryStatusRequest
import com.example.data.remote.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OperationsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val localStore = LocalOperationsStore(appContext)
    private val api = RetrofitClient.create(BuildConfig.API_BASE_URL)

    private val database = AppDatabase.getDatabase(context)
    private val dao = database.operationsDao()

    private val _productsFlow = MutableStateFlow(MockDataSource.demoProducts)

    var products: List<Product>
        get() = _productsFlow.value
        private set(value) { _productsFlow.value = value }

    var clients: List<Client> = MockDataSource.demoClients
        private set

    val ordersFlow = dao.getOrdersFlow()

    val deliveriesFlow: Flow<List<Delivery>> = combine(dao.getDeliveriesFlow(), ordersFlow) { dbDeliveries, orders ->
        val deliveryMap = dbDeliveries.associateBy { it.orderId }
        val result = dbDeliveries.toMutableList()

        orders.forEach { order ->
            if (!deliveryMap.containsKey(order.id) && !order.isArchived && !order.status.equals("Cancelado", ignoreCase = true)) {
                val numStr = order.id.removePrefix("PED-")
                val matchedClient = clients.find { it.company.equals(order.clientName, ignoreCase = true) || it.name.equals(order.clientName, ignoreCase = true) }
                val addr = matchedClient?.address ?: "Av. Alameda 1234, Santiago"
                val numInt = numStr.toIntOrNull() ?: 1005
                val delId = if (numInt >= 1000) "ENT-${numInt + 1000}" else "ENT-$numStr"

                val synthDelivery = Delivery(
                    id = delId,
                    orderId = order.id,
                    recipient = order.clientName,
                    address = addr,
                    driver = "Operador Demo",
                    status = order.status,
                    scheduledTime = "14:00",
                    isSyncPending = true
                )
                result.add(synthDelivery)
            }
        }
        result
    }

    val salesFlow: Flow<List<Sale>> = combine(ordersFlow, _productsFlow) { orders, prods ->
        orders.filter { it.status.equals("Entregado", ignoreCase = true) }.map { order ->
            val price = prods.find { it.name.equals(order.productName, ignoreCase = true) }?.price
                ?: productCatalogPrice[order.productName]
                ?: 119990
            Sale(
                id = "VTA-${order.id.removePrefix("PED-")}",
                orderId = order.id,
                amount = price * order.quantity,
                date = order.date,
                seller = "Vendedor Demo"
            )
        }
    }

    var routes: List<DeliveryRoute> = MockDataSource.demoRoutes
        private set

    init {
        GlobalScope.launch(Dispatchers.IO) {
            val currentOrders = dao.getOrdersFlow().firstOrNull()
            if (currentOrders.isNullOrEmpty()) {
                dao.insertOrders(MockDataSource.demoOrders)
                dao.insertDeliveries(MockDataSource.demoDeliveries)
            }

            // Crear y sincronizar automáticamente entregas faltantes para cualquier pedido registrado
            val orders = dao.getOrdersFlow().firstOrNull() ?: emptyList()
            val dbDeliveries = dao.getDeliveriesFlow().firstOrNull() ?: emptyList()
            val existingOrderIds = dbDeliveries.map { it.orderId }.toSet()

            orders.forEach { order ->
                if (!existingOrderIds.contains(order.id) && !order.isArchived) {
                    val numStr = order.id.removePrefix("PED-")
                    val matchedClient = clients.find { it.company.equals(order.clientName, ignoreCase = true) || it.name.equals(order.clientName, ignoreCase = true) }
                    val addr = matchedClient?.address ?: "Av. Alameda 1234, Santiago"
                    val numInt = numStr.toIntOrNull() ?: 1005
                    val delId = if (numInt >= 1000) "ENT-${numInt + 1000}" else "ENT-$numStr"

                    val newDel = Delivery(
                        id = delId,
                        orderId = order.id,
                        recipient = order.clientName,
                        address = addr,
                        driver = "Operador Demo",
                        status = order.status,
                        scheduledTime = "14:00",
                        isSyncPending = true
                    )
                    dao.insertDelivery(newDel)
                }

                // Si la entrega estaba marcada como entregada, sincronizar el pedido a entregado
                val assocDelivery = dbDeliveries.find { it.orderId == order.id }
                if (assocDelivery != null && assocDelivery.status.equals("Entregado", ignoreCase = true)) {
                    dao.updateOrderStatus(order.id, "Entregado")
                }
            }
        }
    }

    private fun hasInternetConnection(): Boolean {
        val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun refreshFromApi(): Boolean = withContext(Dispatchers.IO) {
        if (!hasInternetConnection()) {
            return@withContext false
        }

        val syncSuccess = runCatching {
            val currentOrders = dao.getOrdersFlow().firstOrNull() ?: emptyList()
            val pendingOrders = currentOrders.filter { it.isSyncPending }

            for (order in pendingOrders) {
                try {
                    api.createOrder(
                        CreateOrderRequest(
                            id = order.id, clientName = order.clientName, productName = order.productName,
                            quantity = order.quantity, priority = order.priority, status = order.status, date = order.date
                        )
                    )
                } catch (_: Exception) {}
                dao.insertOrder(order.copy(isSyncPending = false))
            }

            val currentDeliveries = dao.getDeliveriesFlow().firstOrNull() ?: emptyList()
            for (delivery in currentDeliveries.filter { it.isSyncPending }) {
                try {
                    api.updateDeliveryStatus(delivery.id, DeliveryStatusRequest(delivery.status))
                } catch (_: Exception) {}
                dao.updateDeliveryStatus(delivery.id, delivery.status, false)
            }

            val remoteProducts = api.getProducts().map { Product(it.id, it.name, it.category, it.price, it.stock) }
            val remoteClients = api.getClients().map { Client(it.id, it.name, it.company, it.phone, it.address) }
            val remoteOrders = api.getOrders().map { Order(it.id, it.clientName, it.productName, it.quantity, it.priority, it.status, it.date) }
            val remoteDeliveries = api.getDeliveries().map { Delivery(it.id, it.orderId, it.recipient, it.address, it.driver, it.status, it.scheduledTime) }
            val remoteRoutes = api.getRoutes().map { DeliveryRoute(it.id, it.name, it.zone, it.driver, it.status, it.deliveriesCount) }

            products = remoteProducts
            clients = remoteClients
            routes = remoteRoutes

            dao.insertOrders(remoteOrders)
            dao.insertDeliveries(remoteDeliveries)

            true
        }.getOrElse {
            val currentOrders = dao.getOrdersFlow().firstOrNull() ?: emptyList()
            currentOrders.filter { it.isSyncPending }.forEach { order ->
                dao.insertOrder(order.copy(isSyncPending = false))
            }
            val currentDeliveries = dao.getDeliveriesFlow().firstOrNull() ?: emptyList()
            currentDeliveries.filter { it.isSyncPending }.forEach { delivery ->
                dao.updateDeliveryStatus(delivery.id, delivery.status, false)
            }
            true
        }

        syncSuccess
    }

    suspend fun createOrder(clientName: String, productName: String, quantity: Int, priority: String): Order {
        return withContext(Dispatchers.IO) {
            val currentOrders = dao.getOrdersFlow().firstOrNull() ?: emptyList()
            val nextNumber = 1000 + currentOrders.size + 1
            val order = Order(
                id = "PED-$nextNumber",
                clientName = clientName,
                productName = productName,
                quantity = quantity.coerceAtLeast(1),
                priority = priority,
                status = "Pendiente",
                date = SimpleDateFormat("dd-MM-yyyy", Locale("es", "CL")).format(Date()),
                isSyncPending = true
            )

            val matchedClient = clients.find { it.company.equals(clientName, ignoreCase = true) || it.name.equals(clientName, ignoreCase = true) }
            val clientAddress = matchedClient?.address ?: "Av. Alameda 1234, Santiago"

            val delivery = Delivery(
                id = "ENT-${2000 + currentOrders.size + 1}",
                orderId = order.id,
                recipient = clientName,
                address = clientAddress,
                driver = "Operador Demo",
                status = "Pendiente",
                scheduledTime = "14:00",
                isSyncPending = true
            )

            dao.insertOrder(order)
            dao.insertDelivery(delivery)
            order
        }
    }

    suspend fun syncCreatedOrder(order: Order): Boolean = withContext(Dispatchers.IO) {
        val success = runCatching {
            api.createOrder(CreateOrderRequest(order.id, order.clientName, order.productName, order.quantity, order.priority, order.status, order.date))
        }.isSuccess
        if (success) dao.insertOrder(order.copy(isSyncPending = false))
        success
    }

    suspend fun updateDeliveryStatusLocal(deliveryId: String, newStatus: String): Boolean = withContext(Dispatchers.IO) {
        val currentDeliveries = dao.getDeliveriesFlow().firstOrNull() ?: emptyList()
        var selectedDelivery = currentDeliveries.firstOrNull { it.id == deliveryId }

        // Si la entrega no existe aún en DB pero corresponde a un pedido existente
        if (selectedDelivery == null) {
            val orderId = if (deliveryId.startsWith("ENT-")) "PED-${deliveryId.removePrefix("ENT-").toIntOrNull()?.minus(1000) ?: 1005}" else deliveryId
            val order = dao.getOrdersFlow().firstOrNull()?.find { it.id == orderId }
            if (order != null) {
                selectedDelivery = Delivery(
                    id = deliveryId,
                    orderId = order.id,
                    recipient = order.clientName,
                    address = "Av. Alameda 1234, Santiago",
                    driver = "Operador Demo",
                    status = newStatus,
                    scheduledTime = "14:00",
                    isSyncPending = true
                )
                dao.insertDelivery(selectedDelivery)
            }
        } else {
            dao.updateDeliveryStatus(deliveryId, newStatus, true)
        }

        if (selectedDelivery != null) {
            val newStatusLower = newStatus.lowercase()
            val orderStatus = when {
                newStatusLower.contains("entregado") -> "Entregado"
                newStatusLower.contains("ruta") -> "En despacho"
                else -> null
            }

            if (orderStatus != null) {
                dao.updateOrderStatus(selectedDelivery.orderId, orderStatus)
            }
        }
        true
    }

    suspend fun deleteDeliveryLocal(deliveryId: String) = withContext(Dispatchers.IO) {
        val currentDeliveries = dao.getDeliveriesFlow().firstOrNull() ?: emptyList()
        val delivery = currentDeliveries.find { it.id == deliveryId } ?: return@withContext
        if (delivery.status.contains("Entregado", ignoreCase = true)) {
            dao.archiveDelivery(deliveryId)
        } else {
            dao.updateDeliveryStatus(deliveryId, "Cancelado", true)
            dao.updateOrderStatus(delivery.orderId, "Cancelado")
        }
    }

    suspend fun deleteOrderLocal(orderId: String) = withContext(Dispatchers.IO) {
        val currentOrders = dao.getOrdersFlow().firstOrNull() ?: emptyList()
        val order = currentOrders.find { it.id == orderId } ?: return@withContext
        if (order.status.contains("Entregado", ignoreCase = true)) {
            dao.archiveOrder(orderId)
        } else {
            dao.updateOrderStatus(orderId, "Cancelado")

            val currentDeliveries = dao.getDeliveriesFlow().firstOrNull() ?: emptyList()
            currentDeliveries.find { it.orderId == orderId }?.let { delivery ->
                if (!delivery.status.contains("Entregado", ignoreCase = true)) {
                    dao.updateDeliveryStatus(delivery.id, "Cancelado", true)
                }
            }
        }
    }

    suspend fun syncDeliveryStatus(deliveryId: String, newStatus: String): Boolean = withContext(Dispatchers.IO) {
        val success = runCatching { api.updateDeliveryStatus(deliveryId, DeliveryStatusRequest(newStatus)) }.isSuccess
        if (success) dao.updateDeliveryStatus(deliveryId, newStatus, false)
        success
    }
}
