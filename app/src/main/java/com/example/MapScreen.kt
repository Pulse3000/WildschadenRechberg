package com.example

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun MapScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val reports by viewModel.allReports.collectAsState()
    
    // Initialize OSMDroid config
    val osmConfig = Configuration.getInstance()
    osmConfig.load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(14.0)
            // Rechberg roughly
            val rechbergPoint = GeoPoint(48.8, 9.7)
            controller.setCenter(rechbergPoint)
        }
    }

    DisposableEffect(reports) {
        mapView.overlays.clear()
        
        reports.forEach { report ->
            // For now, place pins roughly around Rechberg since we don't have real coordinates
            // In a real app we'd parse report.location if possible
            val offsetLat = (Math.random() - 0.5) * 0.05
            val offsetLon = (Math.random() - 0.5) * 0.05
            
            val point = GeoPoint(48.8 + offsetLat, 9.7 + offsetLon)
            val marker = Marker(mapView)
            marker.position = point
            marker.title = report.type
            marker.snippet = "${report.animal}\nStatus: ${report.status}"
            mapView.overlays.add(marker)
        }
        
        mapView.invalidate()
        onDispose {
            mapView.overlays.clear()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = Modifier.fillMaxSize()
    )
}
