package de.wildschaden.app.map

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.view.HapticFeedbackConstants
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay

class MarkerImpactRippleOverlay : Overlay() {
    var targetPoint: GeoPoint? = null
        private set

    private val shockwavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = 0xFFF47920.toInt() // Hunting Orange
    }

    private val fillGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x4DF47920 // Translucent Hunting Orange
    }

    private val echoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = 0xFF00805F.toInt() // Forest Emerald
    }

    private val beaconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = 0xFFF47920.toInt()
    }

    private var rippleRadius = 0f
    private var rippleAlpha = 0f
    private var echoRadius = 0f
    private var echoAlpha = 0f
    private var isImpactActive = false

    private var beaconRadius = 0f
    private var beaconAlpha = 0f
    private var isBeaconActive = false

    private var impactAnimator: ValueAnimator? = null
    private var beaconAnimator: ValueAnimator? = null

    fun startImpact(
        mapView: MapView,
        point: GeoPoint,
        enableContinuousBeacon: Boolean = true
    ) {
        targetPoint = point
        impactAnimator?.cancel()
        beaconAnimator?.cancel()
        isImpactActive = true

        val density = mapView.context.resources.displayMetrics.density
        val maxRadius = 52f * density
        val maxEchoRadius = 36f * density

        impactAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 650L
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener { va ->
                val f = va.animatedValue as Float
                rippleRadius = f * maxRadius
                rippleAlpha = (1f - f) * 0.95f
                if (f > 0.12f) {
                    val echoF = (f - 0.12f) / 0.88f
                    echoRadius = echoF * maxEchoRadius
                    echoAlpha = (1f - echoF) * 0.8f
                } else {
                    echoAlpha = 0f
                }
                mapView.postInvalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    isImpactActive = false
                    mapView.postInvalidate()
                    if (enableContinuousBeacon) {
                        startContinuousBeacon(mapView, point)
                    }
                }
            })
            start()
        }
    }

    fun startContinuousBeacon(mapView: MapView, point: GeoPoint) {
        targetPoint = point
        beaconAnimator?.cancel()
        isBeaconActive = true

        val density = mapView.context.resources.displayMetrics.density
        val minPulse = 8f * density
        val maxPulse = 26f * density

        beaconAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1800L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            addUpdateListener { va ->
                val f = va.animatedValue as Float
                beaconRadius = minPulse + (maxPulse - minPulse) * f
                beaconAlpha = (if (f < 0.3f) f / 0.3f else 1f - f) * 0.6f
                mapView.postInvalidate()
            }
            start()
        }
    }

    fun stop() {
        impactAnimator?.cancel()
        beaconAnimator?.cancel()
        isImpactActive = false
        isBeaconActive = false
        targetPoint = null
    }

    override fun draw(canvas: Canvas?, mapView: MapView?, shadow: Boolean) {
        if (shadow || canvas == null || mapView == null) return
        val geo = targetPoint ?: return
        val proj = mapView.projection ?: return

        val screenPt = Point()
        proj.toPixels(geo, screenPt)
        val cx = screenPt.x.toFloat()
        val cy = screenPt.y.toFloat()

        if (isImpactActive && rippleAlpha > 0f) {
            fillGlowPaint.alpha = (rippleAlpha * 70f).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, rippleRadius * 0.5f, fillGlowPaint)

            shockwavePaint.alpha = (rippleAlpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, rippleRadius, shockwavePaint)

            if (echoAlpha > 0f) {
                echoPaint.alpha = (echoAlpha * 255f).toInt().coerceIn(0, 255)
                canvas.drawCircle(cx, cy, echoRadius, echoPaint)
            }
        }

        if (isBeaconActive && beaconAlpha > 0f) {
            beaconPaint.alpha = (beaconAlpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, beaconRadius, beaconPaint)
        }
    }
}

object MapMarkerAnimationHelper {
    private var activeDropAnimator: ValueAnimator? = null

    fun animateMarkerEntry(
        mapView: MapView,
        marker: Marker,
        targetPoint: GeoPoint,
        rippleOverlay: MarkerImpactRippleOverlay? = null,
        enableContinuousBeacon: Boolean = true,
        onTouchdown: (() -> Unit)? = null
    ) {
        activeDropAnimator?.cancel()
        marker.position = targetPoint
        marker.closeInfoWindow()

        val startAnchorV = 3.4f
        val targetAnchorV = 1.0f
        marker.setAnchor(Marker.ANCHOR_CENTER, startAnchorV)
        marker.alpha = 0f
        mapView.postInvalidate()

        var hasTriggeredTouchdown = false

        activeDropAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 440L
            interpolator = OvershootInterpolator(2.2f)
            addUpdateListener { va ->
                val fraction = va.animatedFraction
                val currentV = (1f - fraction) * (startAnchorV - targetAnchorV) + targetAnchorV
                marker.setAnchor(Marker.ANCHOR_CENTER, currentV)
                marker.alpha = (3.3f * fraction).coerceIn(0f, 1f)

                if (fraction >= 0.7f && !hasTriggeredTouchdown) {
                    hasTriggeredTouchdown = true
                    rippleOverlay?.startImpact(mapView, targetPoint, enableContinuousBeacon)
                    marker.showInfoWindow()
                    mapView.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    onTouchdown?.invoke()
                }
                mapView.postInvalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    marker.setAnchor(Marker.ANCHOR_CENTER, targetAnchorV)
                    marker.alpha = 1f
                    if (!hasTriggeredTouchdown) {
                        hasTriggeredTouchdown = true
                        rippleOverlay?.startImpact(mapView, targetPoint, enableContinuousBeacon)
                        marker.showInfoWindow()
                        mapView.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        onTouchdown?.invoke()
                    }
                    mapView.postInvalidate()
                }
            })
            start()
        }
    }
}
