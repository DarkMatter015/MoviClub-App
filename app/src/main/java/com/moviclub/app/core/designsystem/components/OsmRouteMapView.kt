package com.moviclub.app.core.designsystem.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.core.util.LatLngPoint
import kotlin.math.roundToInt
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/**
 * Componente Compose que encapsula o [MapView] do OSMDroid via [AndroidView] para exibir
 * rotas GPS em tempo real ou resumos de treinos concluídos.
 *
 * Gerencia explicitamente ciclo de vida (`onResume`/`onPause`/`onDetach`), bloqueio de
 * interceptação de toque em containers roláveis e a distinção entre pan manual do usuário e
 * reposicionamento programático da câmera.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun OsmRouteMapView(
    routePoints: List<LatLngPoint>,
    modifier: Modifier = Modifier,
    currentLocation: LatLngPoint? = routePoints.lastOrNull(),
    followCurrentLocation: Boolean = false,
    showStartAndEndMarkers: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    val routeColorArgb = MaterialTheme.colorScheme.secondary.toArgb()
    val currentMarkerArgb = MaterialTheme.colorScheme.secondary.toArgb()
    val startMarkerArgb = MoviClubTheme.colors.success.toArgb()
    val endMarkerArgb = MaterialTheme.colorScheme.primary.toArgb()
    val markerBorderArgb = MaterialTheme.colorScheme.onSecondary.toArgb()
    val boundingBoxPaddingPx = with(density) { 48.dp.toPx().roundToInt() }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var isUserPanning by remember { mutableStateOf(false) }
    var isUserTouching by remember { mutableStateOf(false) }
    // Janela de proteção para impedir que animações/zoom programáticos sejam interpretados como pan manual.
    var ignoreProgrammaticScrollUntilMs by remember { mutableLongStateOf(0L) }
    var hasInitializedCamera by remember { mutableStateOf(false) }
    var lastFittedRouteSize by remember { mutableIntStateOf(0) }

    val startMarkerIcon = remember(context, startMarkerArgb, markerBorderArgb) {
        createCircleMarkerDrawable(
            context = context,
            fillColor = startMarkerArgb,
            strokeColor = markerBorderArgb,
            sizeDp = 16
        )
    }
    val endMarkerIcon = remember(context, endMarkerArgb, markerBorderArgb) {
        createCircleMarkerDrawable(
            context = context,
            fillColor = endMarkerArgb,
            strokeColor = markerBorderArgb,
            sizeDp = 16
        )
    }
    val currentMarkerIcon = remember(context, currentMarkerArgb, markerBorderArgb) {
        createCircleMarkerDrawable(
            context = context,
            fillColor = currentMarkerArgb,
            strokeColor = markerBorderArgb,
            sizeDp = 18
        )
    }

    val mapView = remember(context) {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            isTilesScaledToDpi = true
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 3.0
            maxZoomLevel = 20.0

            // Impede que ScrollViews/LazyColumns pais roubem o gesto de arrastar/pinça enquanto o dedo estiver no mapa.
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_MOVE,
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        isUserTouching = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }

                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL -> {
                        isUserTouching = false
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
                false
            }

            addMapListener(
                object : MapListener {
                    override fun onScroll(event: ScrollEvent?): Boolean {
                        if (isUserTouching ||
                            System.currentTimeMillis() > ignoreProgrammaticScrollUntilMs
                        ) {
                            isUserPanning = true
                        }
                        return false
                    }

                    override fun onZoom(event: ZoomEvent?): Boolean = false
                }
            )
        }
    }

    // Sincroniza onResume/onPause do MapView legado com o LifecycleOwner do Compose.
    DisposableEffect(lifecycleOwner, mapView) {
        mapViewRef = mapView
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapViewRef = null
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                val geoPoints = routePoints.map { GeoPoint(it.latitude, it.longitude) }
                view.overlays.clear()

                if (geoPoints.size >= 2) {
                    val polyline = Polyline(view).apply {
                        outlinePaint.color = routeColorArgb
                        outlinePaint.strokeWidth = 10f
                        outlinePaint.strokeCap = Paint.Cap.ROUND
                        outlinePaint.strokeJoin = Paint.Join.ROUND
                        setPoints(geoPoints)
                    }
                    view.overlays.add(polyline)
                }

                if (showStartAndEndMarkers && geoPoints.isNotEmpty()) {
                    val startMarker = Marker(view).apply {
                        position = geoPoints.first()
                        title = "Início"
                        icon = startMarkerIcon
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    }
                    view.overlays.add(startMarker)

                    if (geoPoints.size > 1) {
                        val endMarker = Marker(view).apply {
                            position = geoPoints.last()
                            title = "Fim"
                            icon = endMarkerIcon
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        }
                        view.overlays.add(endMarker)
                    }
                } else if (currentLocation != null) {
                    val currentMarker = Marker(view).apply {
                        position = GeoPoint(currentLocation.latitude, currentLocation.longitude)
                        title = "Posição atual"
                        icon = currentMarkerIcon
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    }
                    view.overlays.add(currentMarker)
                }

                if (!hasInitializedCamera) {
                    hasInitializedCamera = true
                    ignoreProgrammaticScrollUntilMs = System.currentTimeMillis() + 700L
                    when {
                        followCurrentLocation && currentLocation != null -> {
                            view.controller.setZoom(16.5)
                            view.controller.setCenter(
                                GeoPoint(currentLocation.latitude, currentLocation.longitude)
                            )
                        }

                        // Aguarda o layout inicial (view.post) para que o MapView tenha dimensões válidas antes de calcular o BoundingBox.
                        geoPoints.size >= 2 -> {
                            lastFittedRouteSize = geoPoints.size
                            view.post {
                                ignoreProgrammaticScrollUntilMs = System.currentTimeMillis() + 700L
                                fitRouteToBounds(
                                    mapView = view,
                                    geoPoints = geoPoints,
                                    paddingPx = boundingBoxPaddingPx,
                                    animated = false
                                )
                            }
                        }

                        currentLocation != null -> {
                            view.controller.setZoom(16.0)
                            view.controller.setCenter(
                                GeoPoint(currentLocation.latitude, currentLocation.longitude)
                            )
                        }

                        geoPoints.size == 1 -> {
                            view.controller.setZoom(16.0)
                            view.controller.setCenter(geoPoints.first())
                        }

                        else -> {
                            view.controller.setZoom(14.0)
                            view.controller.setCenter(DEFAULT_FALLBACK_POINT)
                        }
                    }
                } else if (followCurrentLocation && !isUserPanning && currentLocation != null) {
                    ignoreProgrammaticScrollUntilMs = System.currentTimeMillis() + 700L
                    if (view.zoomLevelDouble < 15.0) {
                        view.controller.setZoom(16.5)
                    }
                    view.controller.animateTo(
                        GeoPoint(currentLocation.latitude, currentLocation.longitude)
                    )
                } else if (!followCurrentLocation &&
                    !isUserPanning &&
                    geoPoints.size >= 2 &&
                    lastFittedRouteSize < 2
                ) {
                    lastFittedRouteSize = geoPoints.size
                    view.post {
                        ignoreProgrammaticScrollUntilMs = System.currentTimeMillis() + 700L
                        fitRouteToBounds(
                            mapView = view,
                            geoPoints = geoPoints,
                            paddingPx = boundingBoxPaddingPx,
                            animated = false
                        )
                    }
                }

                view.invalidate()
            },
            onRelease = { view ->
                view.onDetach()
            }
        )

        if (routePoints.isEmpty()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text(
                    text = "Arraste ou faça pinça para explorar o mapa",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            MapControlIconButton(
                icon = Icons.Outlined.Add,
                contentDescription = "Aumentar zoom",
                onClick = {
                    mapViewRef?.let { view ->
                        ignoreProgrammaticScrollUntilMs = System.currentTimeMillis() + 450L
                        view.controller.zoomIn()
                    }
                }
            )

            MapControlIconButton(
                icon = Icons.Outlined.Remove,
                contentDescription = "Diminuir zoom",
                onClick = {
                    mapViewRef?.let { view ->
                        ignoreProgrammaticScrollUntilMs = System.currentTimeMillis() + 450L
                        view.controller.zoomOut()
                    }
                }
            )

            val isFollowingPaused = followCurrentLocation && isUserPanning
            Surface(
                onClick = {
                    isUserPanning = false
                    mapViewRef?.let { view ->
                        ignoreProgrammaticScrollUntilMs = System.currentTimeMillis() + 750L
                        val geoPoints = routePoints.map { GeoPoint(it.latitude, it.longitude) }
                        when {
                            (followCurrentLocation || geoPoints.size < 2) && currentLocation != null -> {
                                if (view.zoomLevelDouble < 15.5) {
                                    view.controller.setZoom(16.5)
                                }
                                view.controller.animateTo(
                                    GeoPoint(currentLocation.latitude, currentLocation.longitude)
                                )
                            }

                            geoPoints.size >= 2 -> {
                                fitRouteToBounds(
                                    mapView = view,
                                    geoPoints = geoPoints,
                                    paddingPx = boundingBoxPaddingPx,
                                    animated = true
                                )
                            }

                            geoPoints.size == 1 -> {
                                view.controller.setZoom(16.5)
                                view.controller.animateTo(geoPoints.first())
                            }
                        }
                    }
                },
                shape = CircleShape,
                color = if (isFollowingPaused) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isFollowingPaused) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = "Centralizar mapa",
                        tint = if (isFollowingPaused) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Centralizar",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isFollowingPaused) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MapControlIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun fitRouteToBounds(
    mapView: MapView,
    geoPoints: List<GeoPoint>,
    paddingPx: Int,
    animated: Boolean
) {
    if (geoPoints.size < 2) return
    runCatching {
        val boundingBox = BoundingBox.fromGeoPointsSafe(geoPoints)
        mapView.zoomToBoundingBox(boundingBox, animated, paddingPx)
    }
}

private fun createCircleMarkerDrawable(
    context: Context,
    fillColor: Int,
    strokeColor: Int,
    sizeDp: Int
): Drawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (sizeDp * density).roundToInt().coerceAtLeast(12)
    val strokePx = (2.5f * density).roundToInt().coerceAtLeast(2)
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fillColor)
        setStroke(strokePx, strokeColor)
        setSize(sizePx, sizePx)
    }
}

private val DEFAULT_FALLBACK_POINT = GeoPoint(-23.5505, -46.6333)
