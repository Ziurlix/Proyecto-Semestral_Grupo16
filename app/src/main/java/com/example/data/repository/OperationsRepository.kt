package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import com.example.data.remote.DispatchUpdateRequest
import com.example.data.remote.PriorityUpdateRequest
import com.example.data.remote.RemoteOrder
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
    private val api = RetrofitClient.api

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
                val matchedClient = clients.find {
                    it.company.equals(order.clientName, ignoreCase = true) ||
                            it.name.equals(order.clientName, ignoreCase = true)
                }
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

            val orders = dao.getOrdersFlow().firstOrNull() ?: emptyList()
            val dbDeliveries = dao.getDeliveriesFlow().firstOrNull() ?: emptyList()
            val existingOrderIds = dbDeliveries.map { it.orderId }.toSet()

            orders.forEach { order ->
                if (!existingOrderIds.contains(order.id) && !order.isArchived) {
                    val numStr = order.id.removePrefix("PED-")
                    val matchedClient = clients.find {
                        it.company.equals(order.clientName, ignoreCase = true) ||
                                it.name.equals(order.clientName, ignoreCase = true)
                    }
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

                val assocDelivery = dbDeliveries.find { it.orderId == order.id }
                if (assocDelivery != null && assocDelivery.status.equals("Entregado", ignoreCase = true)) {
                    dao.updateOrderStatus(order.id, "Entregado")
                }
            }
        }
    }

    private fun hasInternetConnection(): Boolean {
        val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun estimateOrderTotal(order: Order): Double {
        val unitPrice = products.find { it.name.equals(order.productName, ignoreCase = true) }?.price
            ?: productCatalogPrice[order.productName]
            ?: 119990
        return (unitPrice * order.quantity).toDouble()
    }

    suspend fun refreshFromApi(): Boolean = withContext(Dispatchers.IO) {
        if (!hasInternetConnection()) {
            return@withContext false
        }

        runCatching {
            val currentOrders = dao.getOrdersFlow().firstOrNull() ?: emptyList()
            for (order in currentOrders.filter { it.isSyncPending }) {
                try {
                    api.createOrder(
                        RemoteOrder(
                            id = order.id,
                            client_name = order.clientName,
                            product_name = order.productName,
                            quantity = order.quantity,
                            total = estimateOrderTotal(order),
                            priority = order.priority,
                            status = order.status,
                            date = order.date
                        )
                    )
                    dao.insertOrder(order.copy(isSyncPending = false))
                } catch (_: Exception) {
                }
            }

            val currentDeliveries = dao.getDeliveriesFlow().firstOrNull() ?: emptyList()
            for (delivery in currentDeliveries.filter { it.isSyncPending }) {
                try {
                    api.updateDeliveryDispatch(
                        delivery.id,
                        DispatchUpdateRequest(
                            driver = delivery.driver,
                            scheduled_time = delivery.scheduledTime,
                            status = delivery.status
                        )
                    )
                    dao.updateDeliveryStatus(delivery.id, delivery.status, false)
                } catch (_: Exception) {
                }
            }

            val remoteOrders = api.getOrders().map { ro ->
                Order(
                    id = ro.id,
                    clientName = ro.client_name,
                    productName = ro.product_name,
                    quantity = ro.quantity,
                    priority = ro.priority,
                    status = ro.status,
                    date = ro.date,
                    isSyncPending = false
                )
            }
            val remoteDeliveries = api.getDeliveries().map { rd ->
                Delivery(
                    id = rd.id,
                    orderId = rd.order_id,
                    recipient = rd.recipient,
                    address = rd.address,
                    driver = rd.driver,
                    status = rd.status,
                    scheduledTime = rd.scheduled_time,
                    isSyncPending = false
                )
            }

            if (remoteOrders.isNotEmpty()) {
                dao.insertOrders(remoteOrders)
            }
            if (remoteDeliveries.isNotEmpty()) {
                dao.insertDeliveries(remoteDeliveries)
            }

            true
        }.getOrElse { false }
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

            val matchedClient = clients.find {
                it.company.equals(clientName, ignoreCase = true) ||
                        it.name.equals(clientName, ignoreCase = true)
            }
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
            syncCreatedOrder(order)
            order
        }
    }

    suspend fun updateOrderPriorityLocal(orderId: String, newPriority: String) = withContext(Dispatchers.IO) {
        dao.updateOrderPriority(orderId, newPriority)
        runCatching {
            api.updateOrderPriority(orderId, PriorityUpdateRequest(priority = newPriority))
        }
    }

    suspend fun assignDeliveryDispatchLocal(deliveryId: String, driver: String, scheduledTime: String) = withContext(Dispatchers.IO) {
        val currentDeliveries = dao.getDeliveriesFlow().firstOrNull() ?: emptyList()
        val existing = currentDeliveries.firstOrNull { it.id == deliveryId }
        if (existing != null) {
            dao.assignDeliveryDispatch(deliveryId, driver, scheduledTime)
        } else {
            val orderId = if (deliveryId.startsWith("ENT-")) {
                "PED-${deliveryId.removePrefix("ENT-").toIntOrNull()?.minus(1000) ?: 1005}"
            } else {
                deliveryId
            }
            val order = dao.getOrdersFlow().firstOrNull()?.find { it.id == orderId }
            if (order != null) {
                dao.insertDelivery(
                    Delivery(
                        id = deliveryId,
                        orderId = order.id,
                        recipient = order.clientName,
                        address = "Av. Alameda 1234, Santiago",
                        driver = driver,
                        status = order.status,
                        scheduledTime = scheduledTime,
                        isSyncPending = true
                    )
                )
            }
        }
        runCatching {
            api.updateDeliveryDispatch(
                deliveryId,
                DispatchUpdateRequest(driver = driver, scheduled_time = scheduledTime)
            )
        }
    }

    suspend fun syncCreatedOrder(order: Order): Boolean = withContext(Dispatchers.IO) {
        val success = runCatching {
            api.createOrder(
                RemoteOrder(
                    id = order.id,
                    client_name = order.clientName,
                    product_name = order.productName,
                    quantity = order.quantity,
                    total = estimateOrderTotal(order),
                    priority = order.priority,
                    status = order.status,
                    date = order.date
                )
            )
        }.isSuccess
        if (success) dao.insertOrder(order.copy(isSyncPending = false))
        success
    }

    suspend fun updateDeliveryStatusLocal(deliveryId: String, newStatus: String): Boolean = withContext(Dispatchers.IO) {
        val currentDeliveries = dao.getDeliveriesFlow().firstOrNull() ?: emptyList()
        var selectedDelivery = currentDeliveries.firstOrNull { it.id == deliveryId }

        if (selectedDelivery == null) {
            val orderId = if (deliveryId.startsWith("ENT-")) {
                "PED-${deliveryId.removePrefix("ENT-").toIntOrNull()?.minus(1000) ?: 1005}"
            } else {
                deliveryId
            }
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
        syncDeliveryStatus(deliveryId, newStatus)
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
        runCatching { api.deleteOrder(orderId) }
    }

    suspend fun syncDeliveryStatus(deliveryId: String, newStatus: String): Boolean = withContext(Dispatchers.IO) {
        val success = runCatching {
            api.updateDeliveryDispatch(deliveryId, DispatchUpdateRequest(status = newStatus))
        }.isSuccess
        if (success) dao.updateDeliveryStatus(deliveryId, newStatus, false)
        success
    }
}