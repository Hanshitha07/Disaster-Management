package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.util.LruCache
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.example.core.location.GeoMath
import com.example.core.location.OfflineMapData
import com.example.core.location.OfflinePlaceType
import com.example.core.location.OfflineVectorLineType
import com.example.core.network.BandwidthTier
import com.example.core.theme.AstraBorder
import com.example.core.theme.AstraCardWhite
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraEmerald
import com.example.core.theme.AstraEmergencyRed
import com.example.core.theme.AstraHighAmber
import com.example.core.theme.AstraMediumBlue
import com.example.core.theme.AstraMutedText
import com.example.core.theme.AstraNavy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

data class MapPin(
    val id: String,
    val label: String,
    val lat: Double,
    val lng: Double,
    val category: MapPinCategory,
    val subtitle: String = ""
)

enum class MapPinCategory {
    SOS_CRITICAL,
    SOS_ACTIVE,
    RESCUE_TEAM,
    VERIFIED_SHELTER,
    MISSING_PERSON,
    CITIZEN_KEPT
}

enum class RealMapLayer(val label: String) {
    STREET("Street"),
    SATELLITE("Satellite"),
    OFFLINE_GRID("Offline Map")
}

data class MapBoundingBox(
    val label: String,
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double,
    val color: Color,
    val dashed: Boolean = false
)

object GeoMapProjection {
    fun latLngToTileXY(lat: Double, lng: Double, zoom: Int): Pair<Double, Double> {
        val n = 2.0.pow(zoom.toDouble())
        val x = (lng.coerceIn(-180.0, 180.0) + 180.0) / 360.0 * n
        val latRad = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
        val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        return x to y
    }

    fun tileXYToLatLng(tx: Double, ty: Double, zoom: Int): Pair<Double, Double> {
        val n = 2.0.pow(zoom.toDouble())
        val lng = (tx / n * 360.0 - 180.0).coerceIn(-180.0, 180.0)
        val latRad = atan(sinh(PI * (1.0 - 2.0 * ty / n)))
        val lat = Math.toDegrees(latRad).coerceIn(-85.0511, 85.0511)
        return lat to lng
    }

    fun computeFitZoom(points: List<Pair<Double, Double>>, fallbackZoom: Int = 12): Int {
        if (points.size <= 1) return fallbackZoom
        val minLat = points.minOf { it.first }
        val maxLat = points.maxOf { it.first }
        val minLng = points.minOf { it.second }
        val maxLng = points.maxOf { it.second }
        val span = maxOf(maxLat - minLat, maxLng - minLng)
        return when {
            span < 0.004 -> 15
            span < 0.015 -> 14
            span < 0.05 -> 13
            span < 0.15 -> 12
            span < 0.4 -> 11
            span < 1.0 -> 10
            span < 3.0 -> 8
            span < 8.0 -> 7
            span < 20.0 -> 5
            else -> 4
        }
    }
}

private object OsmTileCache {
    val cache = LruCache<String, ImageBitmap>(220)
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private fun tileDiskFile(context: Context, layer: RealMapLayer, z: Int, tx: Int, ty: Int): File {
        val dir = File(context.filesDir, "astra_map_tiles/${layer.name}/$z/$tx")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$ty.png")
    }

    fun loadFromDiskBlocking(context: Context, layer: RealMapLayer, z: Int, tx: Int, ty: Int): ImageBitmap? {
        val file = tileDiskFile(context, layer, z, tx, ty)
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }.getOrNull()
    }

    fun fetchTileBlocking(
        context: Context,
        layer: RealMapLayer,
        z: Int,
        tx: Int,
        ty: Int,
        allowNetwork: Boolean
    ): ImageBitmap? {
        loadFromDiskBlocking(context, layer, z, tx, ty)?.let { return it }
        if (!allowNetwork) return null
        val urls = when (layer) {
            RealMapLayer.STREET -> listOf(
                "https://tile.openstreetmap.org/$z/$tx/$ty.png",
                "https://basemaps.cartocdn.com/rastertiles/voyager/$z/$tx/$ty.png"
            )
            RealMapLayer.SATELLITE -> listOf(
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$ty/$tx",
                "https://tile.openstreetmap.org/$z/$tx/$ty.png"
            )
            RealMapLayer.OFFLINE_GRID -> emptyList()
        }
        for (url in urls) {
            val bytes = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) ASTRA-Rescue/1.0")
                    .header("Accept", "image/png,image/jpeg,image/*")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.bytes() else null
                }
            }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                val bmp = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                if (bmp != null) {
                    runCatching {
                        tileDiskFile(context, layer, z, tx, ty).writeBytes(bytes)
                    }
                    return bmp
                }
            }
        }
        return null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AstraInteractiveMap(
    pins: List<MapPin>,
    boundingBoxes: List<MapBoundingBox> = emptyList(),
    routeStart: Pair<Double, Double>? = null,
    routeEnd: Pair<Double, Double>? = null,
    bandwidthTier: BandwidthTier,
    modifier: Modifier = Modifier,
    heightDp: Int = 270,
    titleOverride: String? = null,
    selectedPinId: String? = null,
    onPinSelected: ((MapPin) -> Unit)? = null,
    onLocationPicked: ((Double, Double) -> Unit)? = null,
    defaultPickerZoom: Int = 13
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val tilePx = remember(density) { (256f * density.coerceIn(1f, 2f)).roundToInt().toFloat() }
    val textMeasurer = rememberTextMeasurer()

    val validPins = remember(pins) {
        pins.filter { it.lat in -85.0..85.0 && it.lng in -180.0..180.0 && (it.lat != 0.0 || it.lng != 0.0) }
    }

    val allPoints = remember(validPins, boundingBoxes, routeStart, routeEnd) {
        buildList {
            validPins.forEach { add(it.lat to it.lng) }
            boundingBoxes.forEach {
                add(it.minLat to it.minLng)
                add(it.maxLat to it.maxLng)
            }
            routeStart?.takeIf { it.first != 0.0 || it.second != 0.0 }?.let { add(it) }
            routeEnd?.takeIf { it.first != 0.0 || it.second != 0.0 }?.let { add(it) }
        }
    }

    // Default to Guindy / Anna University (20 km Chennai radius) so offline maps show real local detail immediately
    val defaultCenterLat = remember(allPoints) {
        if (allPoints.isEmpty()) 13.0109 else allPoints.map { it.first }.average()
    }
    val defaultCenterLng = remember(allPoints) {
        if (allPoints.isEmpty()) 80.2354 else allPoints.map { it.second }.average()
    }
    val defaultFitZoom = remember(allPoints, defaultPickerZoom) {
        if (allPoints.isEmpty()) 12
        else GeoMapProjection.computeFitZoom(
            points = allPoints,
            fallbackZoom = if (onLocationPicked != null) defaultPickerZoom else 13
        )
    }

    var mapLayer by remember(bandwidthTier) {
        mutableStateOf(
            if (bandwidthTier == BandwidthTier.OFFLINE) RealMapLayer.OFFLINE_GRID
            else RealMapLayer.STREET
        )
    }

    var hasInitializedCamera by remember { mutableStateOf(false) }
    var lastAutoPointCount by remember { mutableIntStateOf(allPoints.size) }
    var centerLat by remember { mutableDoubleStateOf(defaultCenterLat) }
    var centerLng by remember { mutableDoubleStateOf(defaultCenterLng) }
    var zoomLevel by remember { mutableIntStateOf(defaultFitZoom) }
    var tileTick by remember { mutableIntStateOf(0) }
    var showOfflinePlaces by remember { mutableStateOf(true) }
    var internalSelectedPin by remember { mutableStateOf<MapPin?>(null) }

    LaunchedEffect(allPoints) {
        if (!hasInitializedCamera && allPoints.isNotEmpty()) {
            centerLat = defaultCenterLat
            centerLng = defaultCenterLng
            zoomLevel = defaultFitZoom
            hasInitializedCamera = true
            lastAutoPointCount = allPoints.size
        } else if (onLocationPicked == null && lastAutoPointCount != allPoints.size && allPoints.isNotEmpty()) {
            centerLat = defaultCenterLat
            centerLng = defaultCenterLng
            zoomLevel = defaultFitZoom
            lastAutoPointCount = allPoints.size
        }
    }

    val loadDiskOrOnlineTiles = mapLayer != RealMapLayer.OFFLINE_GRID
    val allowNetworkTiles = bandwidthTier != BandwidthTier.OFFLINE

    val nearestOfflineName = remember(centerLat, centerLng) {
        OfflineMapData.nearestPlaceLabel(centerLat, centerLng, maxKm = 90.0)
    }

    val routeMetrics = remember(routeStart, routeEnd) {
        if (routeStart != null && routeEnd != null &&
            (routeStart.first != 0.0 || routeStart.second != 0.0) &&
            (routeEnd.first != 0.0 || routeEnd.second != 0.0)
        ) {
            val km = GeoMath.haversineKm(routeStart.first, routeStart.second, routeEnd.first, routeEnd.second)
            val mins = GeoMath.estimateRoadTravelMinutes(km)
            km to mins
        } else null
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AstraCardWhite,
        border = BorderStroke(1.dp, AstraBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleOverride ?: when (mapLayer) {
                            RealMapLayer.STREET -> if (allowNetworkTiles) "Live Map + Offline Atlas" else "Cached Map + Offline Atlas"
                            RealMapLayer.SATELLITE -> if (allowNetworkTiles) "Real Satellite Map (World Imagery)" else "Cached Satellite + Offline Atlas"
                            RealMapLayer.OFFLINE_GRID -> "Offline Regional Atlas (Guindy 20km & AP)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AstraNavy
                    )
                    if (onLocationPicked != null) {
                        Text(
                            text = "Tap anywhere on map to keep exact location (works offline too)",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (nearestOfflineName != null) {
                        Text(
                            text = nearestOfflineName,
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraMutedText
                        )
                    }
                }
                Text(
                    text = "Z$zoomLevel • ${validPins.size} pins",
                    style = MaterialTheme.typography.labelSmall,
                    color = AstraMutedText
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Layer switcher (Street | Satellite | Offline Map) + Places toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Layers, contentDescription = null, tint = AstraNavy, modifier = Modifier.size(16.dp))
                RealMapLayer.entries.forEach { layer ->
                    val selected = mapLayer == layer
                    Surface(
                        color = if (selected) AstraNavy else Color(0xFFF1F4F8),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selected) AstraNavy else AstraBorder),
                        modifier = Modifier
                            .clickable { mapLayer = layer }
                            .testTag("map_layer_${layer.name.lowercase(Locale.US)}")
                    ) {
                        Text(
                            text = layer.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else AstraCharcoal,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    color = if (showOfflinePlaces) AstraEmerald.copy(alpha = 0.14f) else Color(0xFFF1F4F8),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (showOfflinePlaces) AstraEmerald else AstraBorder),
                    modifier = Modifier
                        .clickable { showOfflinePlaces = !showOfflinePlaces }
                        .testTag("map_toggle_offline_places")
                ) {
                    Text(
                        text = if (showOfflinePlaces) "Villages ON" else "Villages OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (showOfflinePlaces) AstraEmerald else AstraMutedText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Quick Regional Jump Strip for Guntur, Vijayawada, Amaravati & Surrounding Places (100% Offline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Place, contentDescription = null, tint = AstraEmerald, modifier = Modifier.size(14.dp))
                OfflineMapData.jumpPresets.forEach { preset ->
                    Surface(
                        color = Color(0xFFF4F7FA),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, AstraBorder),
                        modifier = Modifier
                            .clickable {
                                centerLat = preset.centerLat
                                centerLng = preset.centerLng
                                zoomLevel = preset.zoom
                            }
                            .testTag("map_jump_${preset.id}")
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraNavy,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heightDp.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clipToBounds()
                    .background(Color(0xFFF2EFE9))
            ) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(tilePx)
                val heightPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(tilePx)
                val tilesHalfX = ceil(widthPx / (2f * tilePx)).toInt().coerceIn(1, 4)
                val tilesHalfY = ceil(heightPx / (2f * tilePx)).toInt().coerceIn(1, 4)

                // Fetch cached disk tiles (always) + live tiles (when online)
                LaunchedEffect(centerLat, centerLng, zoomLevel, mapLayer, tilesHalfX, tilesHalfY, allowNetworkTiles) {
                    if (!loadDiskOrOnlineTiles) return@LaunchedEffect
                    val z = zoomLevel.coerceIn(3, 17)
                    val (cx, cy) = GeoMapProjection.latLngToTileXY(centerLat, centerLng, z)
                    val baseX = cx.toInt()
                    val baseY = cy.toInt()
                    val maxTile = (1 shl z) - 1
                    val missing = mutableListOf<Triple<Int, Int, Int>>()
                    for (dx in -tilesHalfX..tilesHalfX) {
                        for (dy in -tilesHalfY..tilesHalfY) {
                            val tx = (baseX + dx).coerceIn(0, maxTile)
                            val ty = (baseY + dy).coerceIn(0, maxTile)
                            val cacheKey = "${mapLayer.name}/$z/$tx/$ty"
                            if (OsmTileCache.cache.get(cacheKey) == null) {
                                missing.add(Triple(z, tx, ty))
                            }
                        }
                    }
                    if (missing.isNotEmpty()) {
                        withContext(Dispatchers.IO) {
                            coroutineScope {
                                missing.distinct().map { (mz, tx, ty) ->
                                    async {
                                        val bmp = OsmTileCache.fetchTileBlocking(
                                            context = context,
                                            layer = mapLayer,
                                            z = mz,
                                            tx = tx,
                                            ty = ty,
                                            allowNetwork = allowNetworkTiles
                                        )
                                        if (bmp != null) {
                                            OsmTileCache.cache.put("${mapLayer.name}/$mz/$tx/$ty", bmp)
                                        }
                                    }
                                }.awaitAll()
                            }
                        }
                        tileTick++
                    }
                }

                val latestCenterLat by rememberUpdatedState(centerLat)
                val latestCenterLng by rememberUpdatedState(centerLng)
                val latestZoom by rememberUpdatedState(zoomLevel)
                val latestPins by rememberUpdatedState(validPins)
                val latestOnPinSelected by rememberUpdatedState(onPinSelected)
                val latestOnLocationPicked by rememberUpdatedState(onLocationPicked)
                val touchHitRadiusPx = with(LocalDensity.current) { 30.dp.toPx() }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(widthPx, heightPx, tilePx) {
                            detectTapGestures { tapOffset ->
                                val z = latestZoom.coerceIn(3, 17)
                                val (cxTile, cyTile) = GeoMapProjection.latLngToTileXY(latestCenterLat, latestCenterLng, z)
                                val halfW = widthPx / 2f
                                val halfH = heightPx / 2f

                                // Check if user tapped near an existing pin
                                val hitPin = if (latestPins.isNotEmpty() && (latestOnPinSelected != null || latestOnLocationPicked == null)) {
                                    latestPins.minByOrNull { pin ->
                                        val (pxTile, pyTile) = GeoMapProjection.latLngToTileXY(pin.lat, pin.lng, z)
                                        val sx = halfW + ((pxTile - cxTile) * tilePx).toFloat()
                                        val sy = halfH + ((pyTile - cyTile) * tilePx).toFloat()
                                        hypot((tapOffset.x - sx).toDouble(), (tapOffset.y - sy).toDouble())
                                    }?.let { candidate ->
                                        val (pxTile, pyTile) = GeoMapProjection.latLngToTileXY(candidate.lat, candidate.lng, z)
                                        val sx = halfW + ((pxTile - cxTile) * tilePx).toFloat()
                                        val sy = halfH + ((pyTile - cyTile) * tilePx).toFloat()
                                        val dist = hypot((tapOffset.x - sx).toDouble(), (tapOffset.y - sy).toDouble())
                                        if (dist <= touchHitRadiusPx) candidate else null
                                    }
                                } else null

                                if (hitPin != null) {
                                    internalSelectedPin = hitPin
                                    latestOnPinSelected?.invoke(hitPin)
                                } else {
                                    internalSelectedPin = null
                                    val tapTileX = cxTile + (tapOffset.x - halfW) / tilePx
                                    val tapTileY = cyTile + (tapOffset.y - halfH) / tilePx
                                    val (pickedLat, pickedLng) = GeoMapProjection.tileXYToLatLng(tapTileX, tapTileY, z)
                                    latestOnLocationPicked?.invoke(pickedLat, pickedLng)
                                }
                            }
                        }
                        .pointerInput(tilePx) {
                            var zoomAccum = 1f
                            detectTransformGestures { _, pan, zoom, _ ->
                                val z = latestZoom.coerceIn(3, 17)
                                val (cxTile, cyTile) = GeoMapProjection.latLngToTileXY(latestCenterLat, latestCenterLng, z)
                                val newTileX = cxTile - pan.x / tilePx
                                val newTileY = cyTile - pan.y / tilePx
                                val (nLat, nLng) = GeoMapProjection.tileXYToLatLng(newTileX, newTileY, z)
                                centerLat = nLat
                                centerLng = nLng
                                zoomAccum = (zoomAccum * zoom).coerceIn(0.6f, 1.5f)
                                if (zoomAccum >= 1.28f) {
                                    if (zoomLevel < 17) zoomLevel++
                                    zoomAccum = 1f
                                } else if (zoomAccum <= 0.78f) {
                                    if (zoomLevel > 3) zoomLevel--
                                    zoomAccum = 1f
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val unusedTick = tileTick
                        val z = zoomLevel.coerceIn(3, 17)
                        val (cxTile, cyTile) = GeoMapProjection.latLngToTileXY(centerLat, centerLng, z)
                        val halfW = size.width / 2f
                        val halfH = size.height / 2f

                        fun toScreen(lat: Double, lng: Double): Offset {
                            val (tx, ty) = GeoMapProjection.latLngToTileXY(lat, lng, z)
                            return Offset(
                                x = halfW + ((tx - cxTile) * tilePx).toFloat(),
                                y = halfH + ((ty - cyTile) * tilePx).toFloat()
                            )
                        }

                        // Always draw the Offline Guntur-Vijayawada-Amaravati Vector Atlas underneath
                        // so even when offline or before tiles load, full roads, rivers, towns & villages appear!
                        drawOfflineVectorAtlas(
                            zoom = z,
                            drawPlacesOverlay = mapLayer == RealMapLayer.OFFLINE_GRID || showOfflinePlaces,
                            textMeasurer = textMeasurer,
                            toScreen = ::toScreen
                        )

                        // Overlay real raster tiles (from disk cache or live network) when Street/Satellite active
                        var drawnTileCount = 0
                        if (loadDiskOrOnlineTiles) {
                            val baseX = cxTile.toInt()
                            val baseY = cyTile.toInt()
                            val maxTile = (1 shl z) - 1
                            for (dx in -tilesHalfX..tilesHalfX) {
                                for (dy in -tilesHalfY..tilesHalfY) {
                                    val tx = baseX + dx
                                    val ty = baseY + dy
                                    if (tx in 0..maxTile && ty in 0..maxTile) {
                                        val bmp = OsmTileCache.cache.get("${mapLayer.name}/$z/$tx/$ty")
                                        if (bmp != null) {
                                            val left = (halfW + (tx - cxTile) * tilePx).roundToInt()
                                            val top = (halfH + (ty - cyTile) * tilePx).roundToInt()
                                            drawImage(
                                                image = bmp,
                                                dstOffset = IntOffset(left, top),
                                                dstSize = IntSize(tilePx.roundToInt() + 1, tilePx.roundToInt() + 1)
                                            )
                                            drawnTileCount++
                                        }
                                    }
                                }
                            }
                            // If satellite/street tiles loaded and user kept Villages ON, draw crisp landmark/village overlay labels on top
                            if (drawnTileCount > 0 && showOfflinePlaces) {
                                drawOfflinePlaceMarkers(
                                    zoom = z,
                                    textMeasurer = textMeasurer,
                                    toScreen = ::toScreen,
                                    darkBackdrop = mapLayer == RealMapLayer.SATELLITE
                                )
                            }
                        }

                        // Bounding Boxes (Jurisdictions, Satellite AOI, Optical/SAR Footprint overlays)
                        boundingBoxes.forEach { box ->
                            val topLeft = toScreen(box.maxLat, box.minLng)
                            val bottomRight = toScreen(box.minLat, box.maxLng)
                            val left = minOf(topLeft.x, bottomRight.x)
                            val top = minOf(topLeft.y, bottomRight.y)
                            val width = kotlin.math.abs(bottomRight.x - topLeft.x).coerceAtLeast(8f)
                            val height = kotlin.math.abs(bottomRight.y - topLeft.y).coerceAtLeast(8f)
                            drawRect(
                                color = box.color.copy(alpha = 0.16f),
                                topLeft = Offset(left, top),
                                size = Size(width, height)
                            )
                            drawRect(
                                color = box.color,
                                topLeft = Offset(left, top),
                                size = Size(width, height),
                                style = Stroke(
                                    width = 3f,
                                    pathEffect = if (box.dashed) PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) else null
                                )
                            )
                        }

                        // Route polyline between rescue team and SOS
                        if (routeStart != null && routeEnd != null &&
                            (routeStart.first != 0.0 || routeStart.second != 0.0) &&
                            (routeEnd.first != 0.0 || routeEnd.second != 0.0)
                        ) {
                            val p1 = toScreen(routeStart.first, routeStart.second)
                            val p2 = toScreen(routeEnd.first, routeEnd.second)
                            drawLine(
                                color = AstraNavy,
                                start = p1,
                                end = p2,
                                strokeWidth = 6f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f))
                            )
                        }

                        // Labeled Pins (Alert Zones = Red Halo, Safe Zones = Green Halo, Rescue Teams, Missing Persons)
                        validPins.forEach { pin ->
                            val pt = toScreen(pin.lat, pin.lng)
                            val isSelected = pin.id == selectedPinId || pin.id == internalSelectedPin?.id
                            val isAlertZone = pin.category == MapPinCategory.SOS_CRITICAL ||
                                pin.category == MapPinCategory.SOS_ACTIVE ||
                                pin.category == MapPinCategory.CITIZEN_KEPT
                            val isSafeZone = pin.category == MapPinCategory.VERIFIED_SHELTER
                            val color = when (pin.category) {
                                MapPinCategory.SOS_CRITICAL -> AstraEmergencyRed
                                MapPinCategory.SOS_ACTIVE -> AstraEmergencyRed
                                MapPinCategory.RESCUE_TEAM -> AstraNavy
                                MapPinCategory.VERIFIED_SHELTER -> AstraEmerald
                                MapPinCategory.MISSING_PERSON -> AstraMediumBlue
                                MapPinCategory.CITIZEN_KEPT -> Color(0xFFD81B60)
                            }
                            if (isAlertZone) {
                                val haloRadius = if (isSelected) 42f else 32f
                                drawCircle(
                                    color = AstraEmergencyRed.copy(alpha = if (isSelected) 0.26f else 0.16f),
                                    radius = haloRadius,
                                    center = pt
                                )
                                drawCircle(
                                    color = AstraEmergencyRed.copy(alpha = 0.72f),
                                    radius = haloRadius,
                                    center = pt,
                                    style = Stroke(
                                        width = 2.2f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                                    )
                                )
                            } else if (isSafeZone) {
                                val safeRadius = if (isSelected) 38f else 28f
                                drawCircle(
                                    color = AstraEmerald.copy(alpha = if (isSelected) 0.26f else 0.15f),
                                    radius = safeRadius,
                                    center = pt
                                )
                                drawCircle(
                                    color = AstraEmerald.copy(alpha = 0.72f),
                                    radius = safeRadius,
                                    center = pt,
                                    style = Stroke(
                                        width = 2f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f))
                                    )
                                )
                            } else if (isSelected) {
                                drawCircle(
                                    color = color.copy(alpha = 0.30f),
                                    radius = 30f,
                                    center = pt
                                )
                            }
                            drawCircle(color = Color.White, radius = if (isSelected) 16f else 13f, center = pt)
                            drawCircle(color = color, radius = if (isSelected) 12f else 9.5f, center = pt)

                            val shortLabel = pin.label.take(24)
                            if (shortLabel.isNotBlank()) {
                                val textLayout = textMeasurer.measure(
                                    text = shortLabel,
                                    style = TextStyle(
                                        color = if (isSelected) Color.White else AstraNavy,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                val padX = 10f
                                val padY = 4f
                                val pillW = textLayout.size.width + padX * 2f
                                val pillH = textLayout.size.height + padY * 2f
                                val pillLeft = (pt.x - pillW / 2f).coerceIn(4f, (size.width - pillW - 4f).coerceAtLeast(4f))
                                val pillTop = (pt.y - 20f - pillH).coerceAtLeast(4f)
                                drawRoundRect(
                                    color = if (isSelected) AstraNavy else Color.White.copy(alpha = 0.94f),
                                    topLeft = Offset(pillLeft, pillTop),
                                    size = Size(pillW, pillH),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                                drawRoundRect(
                                    color = color.copy(alpha = 0.75f),
                                    topLeft = Offset(pillLeft, pillTop),
                                    size = Size(pillW, pillH),
                                    cornerRadius = CornerRadius(10f, 10f),
                                    style = Stroke(width = 2f)
                                )
                                drawText(
                                    textLayoutResult = textLayout,
                                    topLeft = Offset(pillLeft + padX, pillTop + padY)
                                )
                            }
                        }

                        if (unusedTick < 0) drawCircle(Color.Transparent, 1f, Offset.Zero)
                    }
                }

                // Attribution & Offline Atlas indicator badge
                Surface(
                    color = Color.White.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = when {
                            mapLayer == RealMapLayer.OFFLINE_GRID || !allowNetworkTiles ->
                                "ASTRA Offline Atlas (Guindy/Anna Univ 20km & AP)"
                            mapLayer == RealMapLayer.SATELLITE -> "Imagery © Esri + Offline Atlas"
                            else -> "© OpenStreetMap + Offline Atlas"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = AstraCharcoal,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Map Zoom & Recenter controls
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(shape = CircleShape, color = AstraCardWhite, shadowElevation = 3.dp) {
                        IconButton(
                            onClick = { if (zoomLevel < 17) zoomLevel++ },
                            modifier = Modifier.size(48.dp).testTag("map_zoom_in")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Zoom in", tint = AstraNavy)
                        }
                    }
                    Surface(shape = CircleShape, color = AstraCardWhite, shadowElevation = 3.dp) {
                        IconButton(
                            onClick = { if (zoomLevel > 3) zoomLevel-- },
                            modifier = Modifier.size(48.dp).testTag("map_zoom_out")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Zoom out", tint = AstraNavy)
                        }
                    }
                    Surface(shape = CircleShape, color = AstraCardWhite, shadowElevation = 3.dp) {
                        IconButton(
                            onClick = {
                                centerLat = defaultCenterLat
                                centerLng = defaultCenterLng
                                zoomLevel = defaultFitZoom
                            },
                            modifier = Modifier.size(48.dp).testTag("map_recenter")
                        ) {
                            Icon(
                                if (onLocationPicked != null) Icons.Default.MyLocation else Icons.Default.CenterFocusStrong,
                                contentDescription = "Recenter map",
                                tint = AstraNavy
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Route metrics & External geo directions
            if (routeMetrics != null && routeEnd != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Est. Distance: ${String.format(Locale.US, "%.2f", routeMetrics.first)} km (~${routeMetrics.second} min road ETA)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = AstraNavy,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val uri = "geo:${routeEnd.first},${routeEnd.second}?q=${routeEnd.first},${routeEnd.second}(ASTRA%20Target)".toUri()
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            if (runCatching { context.startActivity(intent) }.isFailure) {
                                Toast.makeText(context, "No maps app installed on this device.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AstraNavy),
                        modifier = Modifier.testTag("open_external_directions")
                    ) {
                        Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Directions", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Selected Pin Detail Callout (works on tap across Citizen & Rescue maps)
            val displayPin = validPins.firstOrNull { it.id == selectedPinId } ?: internalSelectedPin
            if (displayPin != null) {
                val isSafe = displayPin.category == MapPinCategory.VERIFIED_SHELTER
                val isAlert = displayPin.category == MapPinCategory.SOS_CRITICAL ||
                    displayPin.category == MapPinCategory.SOS_ACTIVE ||
                    displayPin.category == MapPinCategory.CITIZEN_KEPT
                Surface(
                    color = when {
                        isSafe -> AstraEmerald.copy(alpha = 0.12f)
                        isAlert -> AstraEmergencyRed.copy(alpha = 0.10f)
                        else -> Color(0xFFF4F7FA)
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        when {
                            isSafe -> AstraEmerald
                            isAlert -> AstraEmergencyRed
                            else -> AstraNavy
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(
                            text = when {
                                isSafe -> "SAFE ZONE: ${displayPin.label}"
                                isAlert -> "ALERT ZONE: ${displayPin.label}"
                                else -> displayPin.label
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isSafe -> AstraEmerald
                                isAlert -> AstraEmergencyRed
                                else -> AstraNavy
                            }
                        )
                        if (displayPin.subtitle.isNotBlank()) {
                            Text(
                                text = displayPin.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = AstraCharcoal
                            )
                        }
                        Text(
                            text = "GPS: ${String.format(Locale.US, "%.4f, %.4f", displayPin.lat, displayPin.lng)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstraMutedText
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Legend
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (validPins.any { it.category == MapPinCategory.CITIZEN_KEPT }) {
                    MapLegendDot(Color(0xFFD81B60), "Kept Pin")
                }
                MapLegendDot(AstraEmergencyRed, "Alert Zone (Red)")
                MapLegendDot(AstraNavy, "Rescue Team")
                MapLegendDot(AstraEmerald, "Safe Zone (Green)")
                MapLegendDot(AstraMediumBlue, "Missing Person")
                MapLegendDot(Color(0xFF00897B), "Hosp/Relief Atlas")
            }
        }
    }
}

private fun DrawScope.drawOfflineVectorAtlas(
    zoom: Int,
    drawPlacesOverlay: Boolean,
    textMeasurer: TextMeasurer,
    toScreen: (Double, Double) -> Offset
) {
    // Soft topographic cartographic background
    drawRect(color = Color(0xFFF2EFE8), topLeft = Offset.Zero, size = size)

    // Subtle coordinate grid
    val gridStep = 64f
    var gx = 0f
    while (gx < size.width) {
        drawLine(Color(0xFFE3DFD6), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
        gx += gridStep
    }
    var gy = 0f
    while (gy < size.height) {
        drawLine(Color(0xFFE3DFD6), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
        gy += gridStep
    }

    // Regional river & wetland floodplain polygons
    OfflineMapData.waterPolygons.forEach { poly ->
        if (poly.points.size >= 3) {
            val path = Path()
            val first = toScreen(poly.points[0].first, poly.points[0].second)
            path.moveTo(first.x, first.y)
            for (i in 1 until poly.points.size) {
                val p = toScreen(poly.points[i].first, poly.points[i].second)
                path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path = path, color = Color(0xFFB5DCF4))
        }
    }

    // Vector lines: waterways -> railways -> arterials -> state highways -> national highways
    val orderedLines = OfflineMapData.vectorLines
        .filter { zoom >= it.minZoom }
        .sortedBy {
            when (it.type) {
                OfflineVectorLineType.RIVER_KRISHNA -> 0
                OfflineVectorLineType.CANAL -> 1
                OfflineVectorLineType.RAILWAY -> 2
                OfflineVectorLineType.ARTERIAL_ROAD -> 3
                OfflineVectorLineType.STATE_HIGHWAY -> 4
                OfflineVectorLineType.NATIONAL_HIGHWAY -> 5
            }
        }

    orderedLines.forEach { line ->
        if (line.points.size < 2) return@forEach
        val path = Path()
        val p0 = toScreen(line.points[0].first, line.points[0].second)
        path.moveTo(p0.x, p0.y)
        for (i in 1 until line.points.size) {
            val pt = toScreen(line.points[i].first, line.points[i].second)
            path.lineTo(pt.x, pt.y)
        }
        val scaleBoost = ((zoom - 9).coerceIn(0, 6)) * 0.8f
        when (line.type) {
            OfflineVectorLineType.RIVER_KRISHNA -> {
                drawPath(
                    path = path,
                    color = Color(0xFF77BFE8),
                    style = Stroke(width = 7f + scaleBoost * 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            OfflineVectorLineType.CANAL -> {
                drawPath(
                    path = path,
                    color = Color(0xFF8CCAEF),
                    style = Stroke(width = 3.2f + scaleBoost * 0.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            OfflineVectorLineType.RAILWAY -> {
                drawPath(
                    path = path,
                    color = Color(0xFF8D99AE),
                    style = Stroke(
                        width = 2.4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        cap = StrokeCap.Butt
                    )
                )
            }
            OfflineVectorLineType.ARTERIAL_ROAD -> {
                drawPath(
                    path = path,
                    color = Color(0xFFC5BEB1),
                    style = Stroke(width = 4.2f + scaleBoost * 0.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = Color.White,
                    style = Stroke(width = 2.4f + scaleBoost * 0.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            OfflineVectorLineType.STATE_HIGHWAY -> {
                drawPath(
                    path = path,
                    color = Color(0xFFD99A4E),
                    style = Stroke(width = 5.4f + scaleBoost * 0.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = Color(0xFFFDE6B6),
                    style = Stroke(width = 3.2f + scaleBoost * 0.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            OfflineVectorLineType.NATIONAL_HIGHWAY -> {
                drawPath(
                    path = path,
                    color = Color(0xFFCC6B19),
                    style = Stroke(width = 7.2f + scaleBoost * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = Color(0xFFF7B750),
                    style = Stroke(width = 4.6f + scaleBoost * 0.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }

    // Highway & River Shields (Guindy / Chennai & AP Corridor)
    if (zoom >= 9) {
        val shields = listOf(
            Triple("Anna Salai (NH-48)", 13.0380 to 80.2440, Color(0xFFCC6B19)),
            Triple("GST Rd (NH-32)", 12.9780 to 80.1650, Color(0xFFCC6B19)),
            Triple("OMR", 12.9500 to 80.2410, Color(0xFFD99A4E)),
            Triple("Adyar River", 13.0145 to 80.2320, Color(0xFF1565C0)),
            Triple("NH-16", 16.3700 to 80.5150, Color(0xFFCC6B19)),
            Triple("NH-65", 16.5650 to 80.5580, Color(0xFFCC6B19)),
            Triple("Krishna River", 16.5480 to 80.5340, Color(0xFF1565C0))
        )
        shields.forEach { (text, coord, bg) ->
            val pt = toScreen(coord.first, coord.second)
            if (pt.x in 16f..(size.width - 16f) && pt.y in 16f..(size.height - 16f)) {
                val measured = textMeasurer.measure(
                    text = text,
                    style = TextStyle(color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                )
                val w = measured.size.width + 10f
                val h = measured.size.height + 4f
                drawRoundRect(
                    color = bg.copy(alpha = 0.88f),
                    topLeft = Offset(pt.x - w / 2f, pt.y - h / 2f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawText(measured, topLeft = Offset(pt.x - measured.size.width / 2f, pt.y - measured.size.height / 2f))
            }
        }
    }

    if (drawPlacesOverlay) {
        drawOfflinePlaceMarkers(
            zoom = zoom,
            textMeasurer = textMeasurer,
            toScreen = toScreen,
            darkBackdrop = false
        )
    }
}

private fun DrawScope.drawOfflinePlaceMarkers(
    zoom: Int,
    textMeasurer: TextMeasurer,
    toScreen: (Double, Double) -> Offset,
    darkBackdrop: Boolean
) {
    val occupiedRects = mutableListOf<Rect>()
    val visiblePlaces = OfflineMapData.places
        .filter { zoom >= it.minZoom }
        .sortedBy {
            when (it.type) {
                OfflinePlaceType.CITY -> 0
                OfflinePlaceType.RESCUE_HUB -> 1
                OfflinePlaceType.HOSPITAL -> 2
                OfflinePlaceType.TOWN -> 3
                OfflinePlaceType.SHELTER -> 4
                OfflinePlaceType.VILLAGE -> 5
                OfflinePlaceType.LANDMARK -> 6
            }
        }

    visiblePlaces.forEach { place ->
        val pt = toScreen(place.lat, place.lng)
        if (pt.x < -10f || pt.x > size.width + 10f || pt.y < -10f || pt.y > size.height + 10f) return@forEach

        val markerColor = when (place.type) {
            OfflinePlaceType.CITY -> AstraNavy
            OfflinePlaceType.TOWN -> Color(0xFF3949AB)
            OfflinePlaceType.VILLAGE -> Color(0xFF546E7A)
            OfflinePlaceType.HOSPITAL -> Color(0xFF00897B)
            OfflinePlaceType.SHELTER -> AstraEmerald
            OfflinePlaceType.RESCUE_HUB -> Color(0xFF0D47A1)
            OfflinePlaceType.LANDMARK -> AstraMutedText
        }
        val radius = when (place.type) {
            OfflinePlaceType.CITY -> 7f
            OfflinePlaceType.TOWN, OfflinePlaceType.HOSPITAL, OfflinePlaceType.RESCUE_HUB -> 5.5f
            OfflinePlaceType.SHELTER -> 5.5f
            else -> 3.8f
        }
        if (zoom >= 11 && (place.type == OfflinePlaceType.SHELTER || place.type == OfflinePlaceType.HOSPITAL)) {
            drawCircle(
                color = AstraEmerald.copy(alpha = 0.16f),
                radius = 16f,
                center = pt
            )
        }
        drawCircle(color = Color.White, radius = radius + 1.8f, center = pt)
        drawCircle(color = markerColor, radius = radius, center = pt)

        val shortLabel = when (place.type) {
            OfflinePlaceType.HOSPITAL -> "H: ${place.name.removeSuffix(" Hospital").take(18)}"
            OfflinePlaceType.SHELTER -> "S: ${place.name.take(18)}"
            OfflinePlaceType.RESCUE_HUB -> "R: ${place.name.take(18)}"
            else -> place.name.take(18)
        }
        val fontSize = if (place.type == OfflinePlaceType.CITY) 10.sp else 8.8.sp
        val weight = if (place.type == OfflinePlaceType.CITY || place.type == OfflinePlaceType.TOWN) FontWeight.Bold else FontWeight.SemiBold
        val textColor = if (darkBackdrop) Color.White else markerColor

        val layout = textMeasurer.measure(
            text = shortLabel,
            style = TextStyle(color = textColor, fontSize = fontSize, fontWeight = weight)
        )
        val labelLeft = (pt.x + radius + 3f).coerceIn(4f, (size.width - layout.size.width - 6f).coerceAtLeast(4f))
        val labelTop = (pt.y - layout.size.height / 2f).coerceIn(4f, (size.height - layout.size.height - 4f).coerceAtLeast(4f))
        val candidateRect = Rect(
            left = labelLeft - 3f,
            top = labelTop - 2f,
            right = labelLeft + layout.size.width + 3f,
            bottom = labelTop + layout.size.height + 2f
        )

        val overlaps = occupiedRects.any { it.overlaps(candidateRect) }
        if (!overlaps) {
            occupiedRects.add(candidateRect)
            if (!darkBackdrop) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.78f),
                    topLeft = Offset(candidateRect.left, candidateRect.top),
                    size = Size(candidateRect.width, candidateRect.height),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            } else {
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.55f),
                    topLeft = Offset(candidateRect.left, candidateRect.top),
                    size = Size(candidateRect.width, candidateRect.height),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            drawText(layout, topLeft = Offset(labelLeft, labelTop))
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AstraMutedText
        )
    }
}
