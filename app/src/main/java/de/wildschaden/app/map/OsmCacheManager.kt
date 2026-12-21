package de.wildschaden.app.map

import android.content.Context
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.cachemanager.CacheManager
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.views.MapView
import java.io.File

object OsmCacheManager {
    @Volatile
    private var isInitialized: Boolean = false

    @Volatile
    var isOfflineTestMode: Boolean = false

    private const val MAX_CACHE_BYTES = 350L * 1024L * 1024L // 350 MB
    private const val TRIM_CACHE_BYTES = 300L * 1024L * 1024L // 300 MB
    private const val EXPIRATION_EXTENSION_MS = 90L * 24L * 60L * 60L * 1000L // 90 Tage

    // Gemarkung Rechberg & umliegende Jagdbögen
    val RECHBERG_BOUNDING_BOX = BoundingBox(48.825, 9.755, 48.775, 9.690)

    fun initialize(context: Context) {
        if (isInitialized) return
        val appCtx = context.applicationContext
        val osmConfig = Configuration.getInstance()
        val baseDir = File(appCtx.filesDir, "osmdroid").apply { if (!exists()) mkdirs() }
        val tileCacheDir = File(baseDir, "tiles").apply { if (!exists()) mkdirs() }

        val prefs = appCtx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
        osmConfig.load(appCtx, prefs)
        osmConfig.osmdroidBasePath = baseDir
        osmConfig.osmdroidTileCache = tileCacheDir
        osmConfig.tileFileSystemCacheMaxBytes = MAX_CACHE_BYTES
        osmConfig.tileFileSystemCacheTrimBytes = TRIM_CACHE_BYTES
        osmConfig.expirationExtendedDuration = EXPIRATION_EXTENSION_MS
        osmConfig.cacheMapTileCount = 18.toShort()
        osmConfig.cacheMapTileOvershoot = 12.toShort()
        osmConfig.isMapViewHardwareAccelerated = true
        osmConfig.userAgentValue = appCtx.packageName
        osmConfig.save(appCtx, prefs)
        isInitialized = true
    }

    fun configureMapView(mapView: MapView) {
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true)
        mapView.isTilesScaledToDpi = true
        mapView.setUseDataConnection(!isOfflineTestMode)
    }

    fun getCacheSizeMb(context: Context?): Double {
        val filesDir = context?.filesDir ?: return 0.0
        val tileCacheDir = File(filesDir, "osmdroid/tiles")
        if (!tileCacheDir.exists() || !tileCacheDir.isDirectory) return 0.0
        return runCatching {
            var totalBytes = 0L
            val stack = ArrayDeque<File>()
            stack.addLast(tileCacheDir)
            while (stack.isNotEmpty()) {
                val current = stack.removeLast()
                val children = current.listFiles() ?: continue
                for (child in children) {
                    if (child.isDirectory) {
                        stack.addLast(child)
                    } else if (child.isFile) {
                        totalBytes += child.length()
                    }
                }
            }
            totalBytes.toDouble() / (1024.0 * 1024.0)
        }.getOrDefault(0.0)
    }

    fun clearTileCache(context: Context?): Boolean {
        val filesDir = context?.filesDir ?: return false
        val tileCacheDir = File(filesDir, "osmdroid/tiles")
        if (!tileCacheDir.exists()) return true
        return runCatching {
            val deleted = tileCacheDir.deleteRecursively()
            tileCacheDir.mkdirs()
            deleted
        }.getOrDefault(false)
    }

    fun preloadRechbergArea(
        context: Context,
        mapView: MapView,
        onProgress: (current: Int, total: Int) -> Unit,
        onComplete: (success: Boolean) -> Unit
    ) {
        initialize(context)
        try {
            val cacheManager = CacheManager(mapView)
            var totalTiles = 100
            cacheManager.downloadAreaAsync(
                context,
                RECHBERG_BOUNDING_BOX,
                13,
                16,
                object : CacheManager.CacheManagerCallback {
                    override fun onTaskComplete() {
                        onComplete(true)
                    }

                    override fun onTaskFailed(errors: Int) {
                        onComplete(false)
                    }

                    override fun updateProgress(
                        progress: Int,
                        currentZoomLevel: Int,
                        zoomMin: Int,
                        zoomMax: Int
                    ) {
                        onProgress(progress, totalTiles.coerceAtLeast(progress.coerceAtLeast(1)))
                    }

                    override fun downloadStarted() = Unit

                    override fun setPossibleTilesInArea(total: Int) {
                        if (total > 0) totalTiles = total
                    }
                }
            )
        } catch (_: Exception) {
            onComplete(false)
        }
    }
}
