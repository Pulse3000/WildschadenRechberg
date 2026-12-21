package de.wildschaden.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Range
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.ZoomState
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class FocusReticleState {
    Hidden,
    Focusing,
    Locked
}

@Immutable
private data class ZoomPreset(
    val ratio: Float,
    val label: String
)

private val CameraZoomPresets: List<ZoomPreset> = listOf(
    ZoomPreset(1f, "1x"),
    ZoomPreset(2f, "2x"),
    ZoomPreset(3f, "3x")
)

@Composable
fun CameraXDirectCaptureCard(
    modifier: Modifier = Modifier,
    onPhotoCaptured: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("camerax_direct_capture_card"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {}
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "CameraX Live-Sucher",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tippen zum Fokussieren · 2-Finger-Zoom",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_camerax_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Kamera schließen"
                    )
                }
            }

            if (hasCameraPermission) {
                CameraXViewfinder(
                    onPhotoCaptured = onPhotoCaptured
                )
            } else {
                CameraPermissionRequestBanner(
                    onRequestPermission = {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionRequestBanner(
    onRequestPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.CameraAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = "Kamera-Berechtigung erforderlich",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Um Schadensbilder direkt im Formular mit CameraX aufzunehmen, benötigt die App Zugriff auf Ihre Kamera.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = onRequestPermission,
            modifier = Modifier.testTag("request_camera_permission_button")
        ) {
            Text("Kamera-Zugriff erlauben")
        }
    }
}

@Composable
fun CameraXViewfinder(
    modifier: Modifier = Modifier,
    onPhotoCaptured: (Uri) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var cameraControl by remember { mutableStateOf<CameraControl?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var isTorchOn by remember { mutableStateOf(false) }
    var currentLensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }

    // Zoom state clamped against CameraInfo.zoomState
    var minZoomRatio by remember { mutableFloatStateOf(1f) }
    var maxZoomRatio by remember { mutableFloatStateOf(3f) }
    var currentZoom by remember { mutableFloatStateOf(1f) }

    // Exposure compensation state clamped against CameraInfo.exposureState
    var exposureSupported by remember { mutableStateOf(false) }
    var exposureRange by remember { mutableStateOf(Range(0, 0)) }
    var exposureIndex by remember { mutableIntStateOf(0) }
    var exposureStepEv by remember { mutableFloatStateOf(0f) }

    // Tap-to-focus reticle state
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusState by remember { mutableStateOf(FocusReticleState.Hidden) }
    var focusRequestId by remember { mutableIntStateOf(0) }

    var showGrid by remember { mutableStateOf(true) }
    var isCapturing by remember { mutableStateOf(false) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var flashTrigger by remember { mutableStateOf(false) }

    val latestOnPhotoCaptured by rememberUpdatedState(onPhotoCaptured)

    val flashAlphaState = animateFloatAsState(
        targetValue = if (flashTrigger) 0.85f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "flash_alpha"
    )
    val reticleScaleState = animateFloatAsState(
        targetValue = when (focusState) {
            FocusReticleState.Focusing -> 1.18f
            FocusReticleState.Locked -> 0.94f
            FocusReticleState.Hidden -> 0.8f
        },
        animationSpec = tween(durationMillis = 180),
        label = "focus_reticle_scale"
    )
    val reticleAlphaState = animateFloatAsState(
        targetValue = if (focusState == FocusReticleState.Hidden) 0f else 1f,
        animationSpec = tween(durationMillis = 200),
        label = "focus_reticle_alpha"
    )

    LaunchedEffect(flashTrigger) {
        if (flashTrigger) {
            delay(160)
            flashTrigger = false
        }
    }

    LaunchedEffect(focusRequestId) {
        if (focusRequestId > 0) {
            delay(1500)
            focusState = FocusReticleState.Hidden
        }
    }

    fun applyClampedZoom(requestedRatio: Float) {
        val safeMax = maxZoomRatio.coerceAtLeast(minZoomRatio)
        val clamped = requestedRatio.coerceIn(minZoomRatio, safeMax)
        currentZoom = clamped
        cameraControl?.setZoomRatio(clamped)
    }

    fun applyClampedExposure(requestedIndex: Int) {
        if (!exposureSupported || exposureRange.upper <= exposureRange.lower) return
        val clamped = requestedIndex.coerceIn(exposureRange.lower, exposureRange.upper)
        exposureIndex = clamped
        cameraControl?.setExposureCompensationIndex(clamped)
    }

    fun triggerTapToFocus(offset: Offset) {
        val control = cameraControl ?: return
        val requestId = focusRequestId + 1
        focusRequestId = requestId
        focusPoint = offset
        focusState = FocusReticleState.Focusing

        val meteringPoint = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
        val action = FocusMeteringAction.Builder(
            meteringPoint,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        )
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()

        val focusFuture = control.startFocusAndMetering(action)
        focusFuture.addListener(
            {
                if (focusRequestId == requestId) {
                    val locked = runCatching { focusFuture.get().isFocusSuccessful }.getOrDefault(false)
                    focusState = if (locked) FocusReticleState.Locked else FocusReticleState.Focusing
                }
            },
            mainExecutor
        )
    }

    val latestTapToFocus by rememberUpdatedState(::triggerTapToFocus)
    val latestPinchZoom by rememberUpdatedState { zoomFactor: Float ->
        applyClampedZoom(currentZoom * zoomFactor)
    }

    DisposableEffect(lifecycleOwner, currentLensFacing) {
        var isDisposed = false
        var boundProvider: ProcessCameraProvider? = null
        var boundCamera: Camera? = null
        var zoomObserver: Observer<ZoomState>? = null

        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        val listener = Runnable {
            if (isDisposed) return@Runnable
            try {
                val cameraProvider = cameraProviderFuture.get()
                if (isDisposed) return@Runnable
                boundProvider = cameraProvider

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val captureUseCase = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()

                val selector = CameraSelector.Builder()
                    .requireLensFacing(currentLensFacing)
                    .build()

                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    captureUseCase
                )
                boundCamera = camera
                cameraControl = camera.cameraControl
                imageCapture = captureUseCase

                val info = camera.cameraInfo
                hasFlashUnit = info.hasFlashUnit()
                if (!hasFlashUnit) {
                    isTorchOn = false
                }

                // Sync & clamp zoom against CameraInfo.zoomState
                val initialZoom = info.zoomState.value
                val minZ = initialZoom?.minZoomRatio ?: 1f
                val maxZ = (initialZoom?.maxZoomRatio ?: 3f).coerceAtLeast(minZ)
                minZoomRatio = minZ
                maxZoomRatio = maxZ
                val clampedZoom = currentZoom.coerceIn(minZ, maxZ)
                currentZoom = clampedZoom
                camera.cameraControl.setZoomRatio(clampedZoom)

                val observer = Observer<ZoomState> { state ->
                    if (!isDisposed) {
                        val stateMin = state.minZoomRatio
                        val stateMax = state.maxZoomRatio.coerceAtLeast(stateMin)
                        minZoomRatio = stateMin
                        maxZoomRatio = stateMax
                        currentZoom = state.zoomRatio.coerceIn(stateMin, stateMax)
                    }
                }
                info.zoomState.observe(lifecycleOwner, observer)
                zoomObserver = observer

                // Sync exposure compensation bounds against CameraInfo.exposureState
                val expState = info.exposureState
                val range = expState.exposureCompensationRange
                exposureSupported = expState.isExposureCompensationSupported && range.upper > range.lower
                exposureRange = range
                exposureStepEv = expState.exposureCompensationStep.toFloat()
                exposureIndex = expState.exposureCompensationIndex.coerceIn(range.lower, range.upper)

                captureError = null
            } catch (e: Exception) {
                if (!isDisposed) {
                    captureError = "Kamera-Initialisierung fehlgeschlagen: ${e.localizedMessage ?: "Unbekannt"}"
                }
            }
        }

        cameraProviderFuture.addListener(listener, mainExecutor)

        onDispose {
            isDisposed = true
            zoomObserver?.let { obs ->
                runCatching { boundCamera?.cameraInfo?.zoomState?.removeObserver(obs) }
            }
            runCatching {
                boundCamera?.cameraControl?.enableTorch(false)
                boundCamera?.cameraControl?.cancelFocusAndMetering()
            }
            runCatching {
                when {
                    boundProvider != null -> boundProvider?.unbindAll()
                    cameraProviderFuture.isDone && !cameraProviderFuture.isCancelled ->
                        cameraProviderFuture.get().unbindAll()
                }
            }
            cameraControl = null
            imageCapture = null
            hasFlashUnit = false
            isTorchOn = false
            focusState = FocusReticleState.Hidden
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("camerax_viewfinder_container")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Gesture surface for tap-to-focus and 2-finger pinch-to-zoom (lets 1-finger scroll pass through)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { offset -> latestTapToFocus(offset) }
                        )
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    if (abs(zoomChange - 1f) > 0.005f) {
                                        latestPinchZoom(zoomChange)
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) {
                                                change.consume()
                                            }
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
            )

            if (showGrid) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val lineColor = Color.White.copy(alpha = 0.35f)
                    drawLine(lineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1.5f)
                    drawLine(lineColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), strokeWidth = 1.5f)
                    drawLine(lineColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1.5f)
                    drawLine(lineColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), strokeWidth = 1.5f)
                }
            }

            // Visual tap-to-focus reticle (draw-phase animation reads avoid per-frame recomposition)
            val activeFocusPoint = focusPoint
            if (activeFocusPoint != null) {
                val reticleColor = if (focusState == FocusReticleState.Locked) {
                    Color(0xFF86EFAC)
                } else {
                    Color(0xFFFACC15)
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("camerax_focus_reticle")
                        .graphicsLayer { alpha = reticleAlphaState.value }
                ) {
                    if (reticleAlphaState.value <= 0.01f) return@Canvas
                    val radius = 34.dp.toPx() * reticleScaleState.value
                    val tick = 8.dp.toPx()
                    val cx = activeFocusPoint.x.coerceIn(radius, (size.width - radius).coerceAtLeast(radius))
                    val cy = activeFocusPoint.y.coerceIn(radius, (size.height - radius).coerceAtLeast(radius))
                    val center = Offset(cx, cy)

                    drawCircle(
                        color = reticleColor,
                        radius = radius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawLine(reticleColor, Offset(cx - radius - tick, cy), Offset(cx - radius + tick, cy), 2.dp.toPx())
                    drawLine(reticleColor, Offset(cx + radius - tick, cy), Offset(cx + radius + tick, cy), 2.dp.toPx())
                    drawLine(reticleColor, Offset(cx, cy - radius - tick), Offset(cx, cy - radius + tick), 2.dp.toPx())
                    drawLine(reticleColor, Offset(cx, cy + radius - tick), Offset(cx, cy + radius + tick), 2.dp.toPx())
                }
            }

            // Top overlay controls (Torch, Grid, Lens Switch)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f)
                    ) {
                        IconButton(
                            enabled = hasFlashUnit,
                            onClick = {
                                val next = !isTorchOn
                                isTorchOn = next
                                cameraControl?.enableTorch(next)
                            },
                            modifier = Modifier
                                .testTag("camerax_torch_button")
                                .semantics {
                                    stateDescription = if (isTorchOn) "Ein" else "Aus"
                                }
                        ) {
                            Icon(
                                imageVector = if (isTorchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                contentDescription = "Blitzlicht umschalten",
                                tint = when {
                                    !hasFlashUnit -> Color.White.copy(alpha = 0.4f)
                                    isTorchOn -> Color(0xFFFACC15)
                                    else -> Color.White
                                }
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f)
                    ) {
                        IconButton(
                            onClick = { showGrid = !showGrid },
                            modifier = Modifier
                                .testTag("camerax_grid_button")
                                .semantics {
                                    stateDescription = if (showGrid) "Aktiv" else "Aus"
                                }
                        ) {
                            Icon(
                                imageVector = if (showGrid) Icons.Filled.GridOn else Icons.Filled.GridOff,
                                contentDescription = "Raster umschalten",
                                tint = if (showGrid) Color(0xFF86EFAC) else Color.White
                            )
                        }
                    }
                }

                // Live zoom indicator badge when custom pinch zoom is active
                if (abs(currentZoom - 1f) > 0.05f) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = String.format(Locale.GERMANY, "%.1fx", currentZoom),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    IconButton(
                        onClick = {
                            currentLensFacing =
                                if (currentLensFacing == CameraSelector.LENS_FACING_BACK) {
                                    CameraSelector.LENS_FACING_FRONT
                                } else {
                                    CameraSelector.LENS_FACING_BACK
                                }
                            isTorchOn = false
                            focusState = FocusReticleState.Hidden
                        },
                        modifier = Modifier.testTag("camerax_flip_lens_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cameraswitch,
                            contentDescription = "Kamera wechseln",
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom Zoom Selector + Shutter Trigger
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Zoom pills (1x, 2x, 3x) clamped to CameraInfo.zoomState with full 48dp touch targets
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CameraZoomPresets.forEach { preset ->
                        val clampedTarget = preset.ratio.coerceIn(minZoomRatio, maxZoomRatio.coerceAtLeast(minZoomRatio))
                        val isSelected = abs(currentZoom - clampedTarget) < 0.15f &&
                            (preset.ratio <= maxZoomRatio + 0.05f || preset.ratio == 1f)
                        Surface(
                            onClick = { applyClampedZoom(preset.ratio) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                Color.Black.copy(alpha = 0.55f)
                            },
                            modifier = Modifier
                                .testTag("camerax_zoom_${preset.label}")
                                .semantics {
                                    contentDescription = "Zoom ${preset.label}"
                                    selected = isSelected
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 32.dp)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = preset.label,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f))
                        .border(3.dp, Color.White, CircleShape)
                        .testTag("camerax_shutter_button")
                        .semantics {
                            contentDescription = if (isCapturing) "Foto wird aufgenommen" else "Foto aufnehmen"
                            role = Role.Button
                        }
                        .clickable(
                            enabled = !isCapturing && imageCapture != null,
                            onClickLabel = "Foto aufnehmen"
                        ) {
                            val capture = imageCapture ?: return@clickable
                            isCapturing = true
                            flashTrigger = true

                            val timestamp = de.wildschaden.app.domain.DateFormats.formatFileStamp()
                            val photoDir = File(context.filesDir, "photos").apply { if (!exists()) mkdirs() }
                            val photoFile = File(photoDir, "camerax_schaden_$timestamp.jpg")
                            val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

                            capture.takePicture(
                                outputOptions,
                                mainExecutor,
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        isCapturing = false
                                        val savedUri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.provider",
                                            photoFile
                                        )
                                        latestOnPhotoCaptured(savedUri)
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isCapturing = false
                                        captureError =
                                            "Aufnahme fehlgeschlagen: ${exception.localizedMessage ?: "Fehler"}"
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }
                Text(
                    text = "Tippen zum Auslösen",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = flashAlphaState.value }
                    .background(Color.White)
            )
        }

        // Exposure Compensation (EV) Control Strip clamped to CameraInfo.exposureState
        if (exposureSupported && exposureRange.upper > exposureRange.lower) {
            val evValue = exposureIndex * exposureStepEv
            val evLabel = remember(exposureIndex, exposureStepEv) {
                val sign = if (evValue > 0.01f) "+" else ""
                String.format(Locale.GERMANY, "%s%.1f EV", sign, evValue)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("camerax_exposure_panel")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Exposure,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Belichtung",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Surface(
                        onClick = { applyClampedExposure(0) },
                        enabled = exposureIndex != 0,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 32.dp)
                            .semantics {
                                contentDescription = "Belichtung $evLabel, tippen zum Zurücksetzen"
                            }
                    ) {
                        Text(
                            text = evLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { applyClampedExposure(exposureIndex - 1) },
                        enabled = exposureIndex > exposureRange.lower,
                        modifier = Modifier.testTag("camerax_exposure_decrease")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "Belichtung verringern"
                        )
                    }
                    Slider(
                        value = exposureIndex.toFloat(),
                        onValueChange = { applyClampedExposure(it.roundToInt()) },
                        valueRange = exposureRange.lower.toFloat()..exposureRange.upper.toFloat(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("camerax_exposure_slider")
                            .semantics {
                                contentDescription = "Belichtungskorrektur $evLabel"
                            }
                    )
                    IconButton(
                        onClick = { applyClampedExposure(exposureIndex + 1) },
                        enabled = exposureIndex < exposureRange.upper,
                        modifier = Modifier.testTag("camerax_exposure_increase")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Belichtung erhöhen"
                        )
                    }
                }
            }
        }

        captureError?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .padding(12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}
