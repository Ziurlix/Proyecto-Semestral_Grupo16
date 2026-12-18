package com.example.ui.screens

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Delivery
import com.example.data.model.DeliveryRoute
import com.example.data.remote.WeatherClient
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusYellow
import com.example.ui.utils.GeoPoint
import com.example.ui.utils.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan

private data class MapStopNode(
    val label: String,
    val address: String,
    val status: String,
    val delivery: Delivery?,
    val coord: GeoPoint?,
    val distanceFromOriginKm: Double?
)

private data class TileCoord(val z: Int, val x: Int, val y: Int)

private val knownSantiagoCoords = listOf(
    "alameda" to GeoPoint(-33.4489, -70.6693),
    "san diego" to GeoPoint(-33.4578, -70.6548),
    "independencia" to GeoPoint(-33.4184, -70.6612),
    "gran avenida" to GeoPoint(-33.4956, -70.6531),
    "providencia" to GeoPoint(-33.4263, -70.6164),
    "las condes" to GeoPoint(-33.4094, -70.5672)
)

private fun resolveStopCoord(address: String): GeoPoint? {
    val lower = address.lowercase(Locale.ROOT)
    return knownSantiagoCoords.firstOrNull { (key, _) -> lower.contains(key) }?.second
}

private fun weatherCodeLabel(code: Int): String = when (code) {
    0 -> "Despejado"
    1, 2, 3 -> "Parcial / Nublado"
    45, 48 -> "Niebla"
    51, 53, 55, 61, 63, 65 -> "Lluvia"
    71, 73, 75 -> "Nieve"
    80, 81, 82 -> "Chubascos"
    95 -> "Tormenta"
    else -> "Variable"
}

private fun latLngToTileFloat(lat: Double, lng: Double, zoom: Int): Pair<Double, Double> {
    val n = 1 shl zoom
    val x = (lng + 180.0) / 360.0 * n
    val latRad = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
    val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    return x to y
}

private suspend fun loadCachedTile(cacheDir: File, tile: TileCoord): Bitmap? = withContext(Dispatchers.IO) {
    val file = File(cacheDir, "z${tile.z}_${tile.x}_${tile.y}.png")
    if (file.exists() && file.length() > 0) {
        return@withContext runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }
    val urlStr = "https://tile.openstreetmap.org/${tile.z}/${tile.x}/${tile.y}.png"
    runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "ArgentosLogisticsApp/1.1 (Android; DuocUC)")
        }
        conn.inputStream.use { input ->
            val bytes = input.readBytes()
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    }.getOrNull()
}

@Composable
private fun NativeRouteMap(
    origin: GeoPoint,
    stops: List<MapStopNode>,
    selectedIndex: Int,
    onSelectNode: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val zoom = 13
    val tileSizePx = with(density) { 180.dp.toPx() }

    var panOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(origin, stops) {
        panOffset = Offset.Zero
    }

    val infiniteTransition = rememberInfiniteTransition(label = "gps_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val mappedStops = remember(origin, stops) {
        stops.mapIndexedNotNull { index, node ->
            val coord = if (index == 0) origin else node.coord ?: return@mapIndexedNotNull null
            index to (node to coord)
        }
    }

    val centerPoint = remember(origin, mappedStops) {
        val pts = listOf(origin) + mappedStops.drop(1).map { it.second.second }
        GeoPoint(
            lat = pts.map { it.lat }.average(),
            lng = pts.map { it.lng }.average()
        )
    }

    val tileCacheDir = remember(context) { File(context.cacheDir, "osm_tiles_v2").apply { mkdirs() } }
    val tilesMap = remember { mutableStateMapOf<TileCoord, Bitmap>() }

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clipToBounds()
            .background(Color(0xFF0F172A), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp))
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(100f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(100f)
        val centerTile = latLngToTileFloat(centerPoint.lat, centerPoint.lng, zoom)

        fun project(pt: GeoPoint): Offset {
            val t = latLngToTileFloat(pt.lat, pt.lng, zoom)
            val dx = ((t.first - centerTile.first) * tileSizePx + widthPx / 2f + panOffset.x).toFloat()
            val dy = ((t.second - centerTile.second) * tileSizePx + heightPx / 2f + panOffset.y).toFloat()
            return Offset(dx, dy)
        }

        val visibleTiles = remember(centerTile.first, centerTile.second, widthPx, heightPx, panOffset) {
            val maxTile = (1 shl zoom) - 1
            val shiftX = -panOffset.x / tileSizePx
            val shiftY = -panOffset.y / tileSizePx
            val minX = (floor(centerTile.first + shiftX - (widthPx / 2f) / tileSizePx) - 1).toInt().coerceIn(0, maxTile)
            val maxX = (floor(centerTile.first + shiftX + (widthPx / 2f) / tileSizePx) + 1).toInt().coerceIn(0, maxTile)
            val minY = (floor(centerTile.second + shiftY - (heightPx / 2f) / tileSizePx) - 1).toInt().coerceIn(0, maxTile)
            val maxY = (floor(centerTile.second + shiftY + (heightPx / 2f) / tileSizePx) + 1).toInt().coerceIn(0, maxTile)
            buildList {
                for (x in minX..maxX) {
                    for (y in minY..maxY) {
                        add(TileCoord(zoom, x, y))
                    }
                }
            }
        }

        LaunchedEffect(visibleTiles) {
            visibleTiles.forEach { coord ->
                if (!tilesMap.containsKey(coord)) {
                    loadCachedTile(tileCacheDir, coord)?.let { bmp ->
                        tilesMap[coord] = bmp
                    }
                }
            }
        }

        val projectedStops = remember(mappedStops, centerTile, widthPx, heightPx, panOffset) {
            mappedStops.map { (origIdx, pair) ->
                Triple(origIdx, pair.first, project(pair.second))
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        panOffset += dragAmount
                    }
                }
        ) {
            visibleTiles.forEach { coord ->
                val bmp = tilesMap[coord]
                if (bmp != null) {
                    val left = ((coord.x - centerTile.first) * tileSizePx + widthPx / 2f + panOffset.x).toInt()
                    val top = ((coord.y - centerTile.second) * tileSizePx + heightPx / 2f + panOffset.y).toInt()
                    drawImage(
                        image = bmp.asImageBitmap(),
                        dstOffset = IntOffset(left, top),
                        dstSize = IntSize(tileSizePx.toInt() + 1, tileSizePx.toInt() + 1)
                    )
                }
            }

            val offsets = projectedStops.map { it.third }
            if (offsets.size > 1) {
                val path = Path().apply {
                    moveTo(offsets.first().x, offsets.first().y)
                    for (i in 1 until offsets.size) {
                        lineTo(offsets[i].x, offsets[i].y)
                    }
                }
                drawPath(
                    path = path,
                    color = Color(0x663B82F6),
                    style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = Color(0xFF3B82F6),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = Color(0xFF93C5FD),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                    )
                )
            }
        }

        val pinHalfPx = with(density) { 20.dp.toPx() }
        val labelWidthDp = 110.dp
        val labelHalfPx = with(density) { 55.dp.toPx() }
        val labelTopOffsetPx = with(density) { 42.dp.toPx() }

        projectedStops.forEach { (origIdx, node, offset) ->
            val isSelected = origIdx == selectedIndex
            val isOrigin = origIdx == 0

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (offset.x - pinHalfPx).roundToInt(),
                            y = (offset.y - pinHalfPx).roundToInt()
                        )
                    }
                    .size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isOrigin) {
                    Box(
                        modifier = Modifier
                            .size((24 * pulseScale).dp)
                            .background(Color(0xFF3B82F6).copy(alpha = pulseAlpha), CircleShape)
                    )
                    Surface(
                        onClick = { onSelectNode(0) },
                        shape = CircleShape,
                        color = Color(0xFF2563EB),
                        border = BorderStroke(2.dp, Color.White),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                } else {
                    Surface(
                        onClick = { onSelectNode(origIdx) },
                        shape = CircleShape,
                        color = if (isSelected) Color(0xFF3B82F6) else when {
                            node.status.equals("Entregado", ignoreCase = true) -> StatusGreen
                            node.status.contains("ruta", ignoreCase = true) -> StatusBlue
                            else -> StatusYellow
                        },
                        border = BorderStroke(if (isSelected) 3.dp else 2.dp, if (isSelected) Color.White else Color(0xFF0F172A)),
                        shadowElevation = if (isSelected) 8.dp else 4.dp,
                        modifier = Modifier.size(if (isSelected) 30.dp else 24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$origIdx",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = if (isSelected) 13.sp else 11.sp
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (offset.x - labelHalfPx).roundToInt(),
                            y = (offset.y - labelTopOffsetPx).roundToInt()
                        )
                    }
                    .width(labelWidthDp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xEB0F172A),
                    border = BorderStroke(1.dp, if (isSelected) Color(0xFF60A5FA) else Color(0xFF334155))
                ) {
                    Text(
                        text = if (isOrigin) "Mi GPS" else "#$origIdx: ${node.label}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) Color(0xFF60A5FA) else Color(0xFFF8FAFC),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        maxLines = 1
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (panOffset != Offset.Zero) {
                Surface(
                    onClick = { panOffset = Offset.Zero },
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC2563EB)
                ) {
                    Text(
                        "Recentrar",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xCC1E293B)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).background(StatusGreen, CircleShape))
                    Text("Mapa GPS Activo", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun RoutesContent(
    routes: List<DeliveryRoute>,
    deliveries: List<Delivery> = emptyList()
) {
    val context = LocalContext.current

    var currentUserLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var locationStatusText by remember { mutableStateOf("Obteniendo ubicación GPS...") }
    var weatherSummary by remember { mutableStateOf("Cargando clima...") }

    val refreshLocation: () -> Unit = {
        locationStatusText = "Consultando GPS..."
        LocationHelper.fetchCurrentLocation(context) { point, status ->
            if (point != null) {
                currentUserLocation = point
            }
            locationStatusText = status
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        refreshLocation()
    }

    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            refreshLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val effectiveOrigin = currentUserLocation ?: LocationHelper.defaultSantiagoOrigin
    val isUsingRealGps = currentUserLocation != null

    LaunchedEffect(effectiveOrigin.lat, effectiveOrigin.lng) {
        runCatching {
            val resp = WeatherClient.api.getCurrentWeather(
                lat = effectiveOrigin.lat,
                lng = effectiveOrigin.lng
            )
            val cur = resp.current
            weatherSummary = if (cur != null) {
                String.format(
                    Locale.US,
                    "%.1f°C · %s · Viento %.0f km/h",
                    cur.temperature_2m,
                    weatherCodeLabel(cur.weather_code),
                    cur.wind_speed_10m
                )
            } else {
                "Clima no disponible"
            }
        }.onFailure {
            weatherSummary = "Sin conexión al clima"
        }
    }

    val activeDeliveries = remember(deliveries) {
        deliveries.filter { !it.isArchived && !it.status.equals("Cancelado", ignoreCase = true) }
            .ifEmpty {
                listOf(
                    Delivery("ENT-2001", "PED-1001", "Comercial Los Alerces", "Av. Alameda 1234, Santiago", "Operador Demo", "Pendiente", "10:30"),
                    Delivery("ENT-2002", "PED-1002", "Distribuidora Central", "San Diego 455, Santiago", "Operador Demo", "En ruta", "12:00"),
                    Delivery("ENT-2003", "PED-1003", "Oficina Norte", "Av. Independencia 820, Santiago", "Repartidor 2", "Entregado", "09:15")
                )
            }
    }

    val mapNodes = remember(activeDeliveries, effectiveOrigin) {
        val list = mutableListOf(
            MapStopNode(
                label = if (isUsingRealGps) "Mi Ubicación GPS" else "Base Alameda (Ref.)",
                address = String.format(Locale.US, "%.4f, %.4f", effectiveOrigin.lat, effectiveOrigin.lng),
                status = "En ruta",
                delivery = null,
                coord = effectiveOrigin,
                distanceFromOriginKm = 0.0
            )
        )

        activeDeliveries.take(4).forEachIndexed { idx, del ->
            val coord = resolveStopCoord(del.address)
            val dist = coord?.let { LocationHelper.distanceKm(effectiveOrigin, it) }
            list.add(
                MapStopNode(
                    label = del.recipient,
                    address = del.address,
                    status = del.status,
                    delivery = del,
                    coord = coord,
                    distanceFromOriginKm = dist
                )
            )
        }
        list
    }

    var selectedNodeIndex by remember(mapNodes.size) {
        mutableIntStateOf(if (mapNodes.size > 1) 1 else 0)
    }
    val safeSelectedIndex = selectedNodeIndex.coerceIn(0, (mapNodes.size - 1).coerceAtLeast(0))
    val selectedNode = mapNodes[safeSelectedIndex]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Ruta GPS de Despacho", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                locationStatusText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUsingRealGps) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Clima en ruta: $weatherSummary",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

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
                        Text("Mapa de Ruta Urbana", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    IconButton(onClick = {
                        if (LocationHelper.hasLocationPermission(context)) {
                            refreshLocation()
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar ubicación GPS")
                    }
                }

                NativeRouteMap(
                    origin = effectiveOrigin,
                    stops = mapNodes,
                    selectedIndex = safeSelectedIndex,
                    onSelectNode = { selectedNodeIndex = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                )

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
                                        imageVector = if (safeSelectedIndex == 0) Icons.Default.MyLocation else Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (safeSelectedIndex == 0) selectedNode.label else "Parada #$safeSelectedIndex: ${selectedNode.label}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = selectedNode.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (safeSelectedIndex > 0) {
                                    val km = selectedNode.distanceFromOriginKm
                                    if (km != null) {
                                        val etaMin = ((km / 25.0) * 60.0).roundToInt().coerceAtLeast(3)
                                        Text(
                                            String.format(Locale.US, "Distancia aprox: %.1f km · ETA ~%d min", km, etaMin),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Text(
                                            "Coordenada pendiente de geocodificar",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                selectedNode.delivery?.let { del ->
                                    Text(
                                        "Pedido ${del.orderId} · ${del.driver} · ${del.scheduledTime}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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

        Text("Secuencia de Entregas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        activeDeliveries.forEachIndexed { index, delivery ->
            val nodeIndex = index + 1
            val isSelected = safeSelectedIndex == nodeIndex
            val stopCoord = mapNodes.getOrNull(nodeIndex)?.coord
            val distKm = stopCoord?.let { LocationHelper.distanceKm(effectiveOrigin, it) }
            val statusColor = when {
                delivery.status.equals("Entregado", ignoreCase = true) -> StatusGreen
                delivery.status.contains("ruta", ignoreCase = true) -> StatusBlue
                else -> StatusYellow
            }

            Card(
                onClick = { selectedNodeIndex = nodeIndex.coerceAtMost(mapNodes.lastIndex) },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(delivery.recipient, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                        val distText = distKm?.let { String.format(Locale.US, "%.1f km · ", it) } ?: ""
                        Text(
                            "${delivery.address} · $distText${delivery.driver} (${delivery.scheduledTime})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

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

        if (routes.isNotEmpty()) {
            Text("Rutas Programadas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            routes.forEach { route ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${route.name} · ${route.zone}", fontWeight = FontWeight.Bold)
                        Text("Encargado: ${route.driver} · Estado: ${route.status} · Paradas: ${route.deliveriesCount}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}