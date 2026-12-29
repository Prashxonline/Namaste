package com.noob.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noob.music.R
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.HindiBrandFont
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val FLOWER_CX = 120.00f
private const val FLOWER_CY = 124.00f
private const val STAMEN_TIP_X = 110.17f
private const val STAMEN_TIP_Y = 94.04f
private const val VIEWBOX_SIZE = 240f
private const val EXIT_START_S = 1.42f
private const val EXIT_DURATION_S = 0.28f

private const val STICKER_PATH_DATA = "M 86.15 67.66 C 92.52 63.90 96.19 51.44 102.35 47.53 C 108.50 43.63 119.93 41.06 127.21 41.62 C 134.49 42.18 145.13 46.76 150.87 51.27 C 156.61 55.79 159.71 66.98 165.45 71.72 C 171.18 76.46 183.55 77.79 189.10 82.89 C 194.65 87.99 200.94 98.35 202.46 105.72 C 203.99 113.08 202.78 125.30 199.26 131.98 C 195.74 138.66 183.13 144.30 178.99 150.26 C 174.84 156.22 175.47 166.44 171.62 171.72 C 167.77 176.99 159.45 183.05 153.34 185.40 C 147.23 187.75 137.23 188.14 130.89 187.38 C 124.55 186.63 116.85 181.19 111.07 180.38 C 105.29 179.56 98.28 182.34 92.36 181.95 C 86.43 181.57 76.55 180.89 71.57 177.79 C 66.59 174.69 61.40 166.81 59.14 161.29 C 56.88 155.78 58.98 147.32 56.50 141.02 C 54.02 134.71 45.17 126.71 42.60 119.27 C 40.03 111.83 36.78 98.42 39.36 91.42 C 41.95 84.42 52.82 76.18 59.84 72.62 C 66.86 69.05 79.77 71.42 86.15 67.66 Z"
private const val THROAT_PATH_DATA = "M 115.07 115.80 C 116.21 115.27 115.94 106.26 116.52 105.85 C 117.11 105.44 120.03 111.52 121.09 111.51 C 122.15 111.49 127.01 105.17 127.51 105.68 C 128.01 106.19 125.44 115.86 126.28 116.78 C 127.12 117.69 135.65 114.73 136.23 115.17 C 136.81 115.60 131.91 120.26 132.24 121.29 C 132.58 122.31 140.06 125.09 139.72 125.73 C 139.39 126.37 129.39 126.80 128.74 127.89 C 128.10 128.99 133.33 136.38 133.07 137.07 C 132.80 137.76 126.90 134.40 125.98 135.02 C 125.07 135.64 124.33 143.62 123.61 143.47 C 122.89 143.32 119.68 133.75 118.50 133.45 C 117.33 133.16 112.14 140.41 111.47 140.39 C 110.81 140.38 112.41 133.89 111.61 133.32 C 110.81 132.75 103.32 135.20 103.24 134.54 C 103.16 133.88 110.91 127.67 110.76 126.48 C 110.60 125.28 101.84 122.85 101.61 122.16 C 101.38 121.46 108.07 120.35 108.37 119.30 C 108.68 118.26 104.13 111.68 104.78 111.34 C 105.43 111.00 113.94 116.33 115.07 115.80 Z"
private const val STAMEN_PATH_DATA = "M 120.0 124.0 Q 108.5 107.5 110.2 94.0"
private const val BRUSH_PATH_DATA = "M 5 9 Q 36 2 69 7 T 107 5"

private data class HibiscusPetalSpec(
    val midDeg: Float,
    val pathData: String,
    val veinPaths: List<String>,
)

private data class CompiledPetal(
    val midDeg: Float,
    val path: Path,
    val veins: List<Pair<PathMeasure, Float>>,
)

private data class PollenMoteSpec(
    val angleRad: Float,
    val distance: Float,
    val radius: Float,
    val delayS: Float,
    val lifeS: Float,
    val drift: Float,
    val riseSpeed: Float,
)

private val PETAL_SPECS = listOf(
        HibiscusPetalSpec(
            midDeg = 132.00f,
            pathData = "M 120.00 124.00 Q 117.49 150.04 110.51 182.18 C 108.55 182.07 102.55 181.77 97.76 181.44 C 92.96 181.11 84.09 181.36 79.23 180.02 C 74.37 178.67 69.36 176.35 66.04 172.67 C 62.73 168.98 59.56 160.69 57.62 156.01 C 55.68 151.34 54.04 144.30 53.39 142.18 Q 90.00 130.10 120.00 124.00 Z",
            veinPaths = listOf(
                "M 120.0 124.0 Q 110.6 138.3 104.1 152.9",
                "M 120.0 124.0 Q 103.9 140.9 90.0 157.3",
                "M 120.0 124.0 Q 106.1 135.4 91.6 143.8"
            ),
        ),
        HibiscusPetalSpec(
            midDeg = 61.50f,
            pathData = "M 120.00 124.00 Q 148.01 134.47 180.92 152.15 C 179.88 154.35 177.16 161.90 174.10 166.49 C 171.04 171.08 165.40 179.05 160.94 182.09 C 156.47 185.14 150.40 185.81 144.98 186.37 C 139.56 186.93 130.68 186.34 125.56 185.74 C 120.44 185.15 113.72 182.97 111.58 182.47 Q 114.34 149.54 120.00 124.00 Z",
            veinPaths = listOf(
                "M 120.0 124.0 Q 131.6 138.3 144.4 149.8",
                "M 120.0 124.0 Q 130.2 144.1 140.7 162.1",
                "M 120.0 124.0 Q 125.1 139.6 127.4 154.6"
            ),
        ),
        HibiscusPetalSpec(
            midDeg = 202.00f,
            pathData = "M 120.00 124.00 Q 90.97 133.71 53.20 140.97 C 52.32 138.58 49.86 131.45 47.42 125.36 C 44.99 119.26 37.52 107.59 37.33 101.22 C 37.14 94.84 41.78 88.55 46.21 83.78 C 50.64 79.01 60.43 72.86 66.21 70.08 C 71.99 67.30 81.19 66.33 83.90 65.66 Q 106.02 97.14 120.00 124.00 Z",
            veinPaths = listOf(
                "M 120.0 124.0 Q 99.4 119.7 79.8 118.9",
                "M 120.0 124.0 Q 94.3 112.8 70.0 103.8",
                "M 120.0 124.0 Q 102.9 113.2 88.9 100.7"
            ),
        ),
        HibiscusPetalSpec(
            midDeg = -12.50f,
            pathData = "M 120.00 124.00 Q 139.63 98.41 168.45 69.60 C 170.76 71.04 178.99 74.81 183.54 79.03 C 188.08 83.24 195.01 91.54 198.08 97.10 C 201.15 102.65 204.10 109.03 203.57 115.23 C 203.03 121.44 197.90 132.10 194.62 137.55 C 191.33 143.00 184.07 148.76 182.16 150.79 Q 146.53 137.81 120.00 124.00 Z",
            veinPaths = listOf(
                "M 120.0 124.0 Q 139.6 115.9 156.3 105.4",
                "M 120.0 124.0 Q 146.7 118.8 171.1 112.7",
                "M 120.0 124.0 Q 140.4 123.1 159.3 125.4"
            ),
        ),
        HibiscusPetalSpec(
            midDeg = -85.00f,
            pathData = "M 120.00 124.00 Q 102.85 99.04 85.62 65.34 C 87.46 63.47 92.68 56.65 97.64 53.14 C 102.60 49.63 112.04 43.95 117.96 42.46 C 123.89 40.98 130.60 41.27 136.29 43.45 C 141.98 45.63 150.35 52.80 155.07 56.67 C 159.78 60.54 165.19 66.85 167.03 68.70 Q 142.61 101.00 120.00 124.00 Z",
            veinPaths = listOf(
                "M 120.0 124.0 Q 118.2 103.1 113.4 84.2",
                "M 120.0 124.0 Q 123.0 97.5 124.5 72.9",
                "M 120.0 124.0 Q 125.2 104.5 132.9 87.4"
            ),
        ),
)

private val ANTHER_DOTS = listOf(
        Offset(114.83f, 92.53f),
        Offset(113.05f, 98.00f),
        Offset(107.29f, 98.00f),
        Offset(105.51f, 92.53f),
        Offset(110.17f, 89.14f),
)

private class HibiscusAssets {
    val stickerPath: Path = PathParser().parsePathString(STICKER_PATH_DATA).toPath()
    val stickerMeasure: PathMeasure = PathMeasure().apply { setPath(stickerPath, false) }
    val stickerLength: Float = stickerMeasure.length

    val throatPath: Path = PathParser().parsePathString(THROAT_PATH_DATA).toPath()
    val stamenPath: Path = PathParser().parsePathString(STAMEN_PATH_DATA).toPath()
    val stamenMeasure: PathMeasure = PathMeasure().apply { setPath(stamenPath, false) }
    val stamenLength: Float = stamenMeasure.length

    val brushPath: Path = PathParser().parsePathString(BRUSH_PATH_DATA).toPath()
    val brushMeasure: PathMeasure = PathMeasure().apply { setPath(brushPath, false) }
    val brushLength: Float = brushMeasure.length

    val petals: List<CompiledPetal> = PETAL_SPECS.map { spec ->
        val path = PathParser().parsePathString(spec.pathData).toPath()
        val veins = spec.veinPaths.map { vd ->
            val vp = PathParser().parsePathString(vd).toPath()
            val pm = PathMeasure().apply { setPath(vp, false) }
            pm to pm.length
        }
        CompiledPetal(spec.midDeg, path, veins)
    }

    // Single-call 45-degree halftone dot grid matching the app icon screenprint feel.
    val halftoneDots: List<Offset> = buildList {
        val step = 5.8f
        var u = -120f
        while (u <= 120f) {
            var v = -120f
            while (v <= 120f) {
                val x = FLOWER_CX + (u - v) * 0.7071f
                val y = FLOWER_CY + (u + v) * 0.7071f
                val dx = x - FLOWER_CX
                val dy = y - FLOWER_CY
                if (dx * dx + dy * dy <= 96f * 96f) {
                    add(Offset(x, y))
                }
                v += step
            }
            u += step
        }
    }

    val motes: List<PollenMoteSpec> = List(14) { i ->
        PollenMoteSpec(
            angleRad = (-PI + (2.0 * PI) * (i / 14.0) + ((i % 3) - 1) * 0.14).toFloat(),
            distance = 36f + (i % 5) * 18f,
            radius = 1.6f + (i % 3) * 1.0f,
            delayS = 0.30f + (i % 7) * 0.055f,
            lifeS = 0.95f + (i % 4) * 0.18f,
            drift = (if (i % 2 == 0) 1f else -1f) * (9f + (i % 4) * 4f),
            riseSpeed = 0.8f + (i % 3) * 0.22f,
        )
    }

    val petalBrush: Brush = Brush.radialGradient(
        0.00f to Color(0xFF360515),
        0.22f to Color(0xFFB92857),
        0.56f to Color(0xFFE7638F),
        0.86f to Color(0xFFFBCAD9),
        1.00f to Color(0xFFFFF2F6),
        center = Offset(FLOWER_CX, FLOWER_CY),
        radius = 92f,
    )

    val petalShadowBrush: Brush = Brush.radialGradient(
        0.00f to Color(0x8C19030A),
        1.00f to Color(0x0019030A),
        center = Offset(FLOWER_CX, FLOWER_CY),
        radius = 60f,
    )

    val coreBrush: Brush = Brush.radialGradient(
        0.00f to Color(0xFF140308),
        0.68f to Color(0xFF270510),
        1.00f to Color(0x006B102E),
        center = Offset(FLOWER_CX, FLOWER_CY),
        radius = 32f,
    )

    // Reusable scratch Path so draw calls allocate zero objects per frame.
    val scratch: Path = Path()
}

/** Closed-form under-damped harmonic spring for natural organic motion without frame drift. */
private fun springEval(t: Float, freq: Float = 13f, zeta: Float = 0.60f): Float {
    if (t <= 0f) return 0f
    if (zeta >= 1f) return 1f - exp(-freq * t) * (1f + freq * t)
    val wd = freq * sqrt(1f - zeta * zeta)
    val decay = exp(-zeta * freq * t)
    return 1f - decay * (cos(wd * t) + (zeta * freq / wd) * sin(wd * t))
}

private fun clamp01(x: Float): Float = when {
    x < 0f -> 0f
    x > 1f -> 1f
    else -> x
}

private fun easeOutCubic(x: Float): Float {
    val c = clamp01(x)
    return 1f - (1f - c).pow(3)
}

/**
 * Signature Namaste cold-launch splash screen:
 * - Organic 5-petal halftone hibiscus vector matched to the app icon (95.69% IoU, smooth cubics)
 * - Damped-spring directional unfurling, lazy inner veins, curving stamen & follow-through anthers
 * - Floating golden pollen motes & soft warm ambient glow (no outer framing circle)
 * - Kalam Bold "नमस्ते" wordmark with curved Signal Amber brush underline
 * - Zero external dependencies; respects system reduce-motion.
 */
@Composable
fun NamasteSplashOverlay(onFinished: () -> Unit) {
    val colors = AppTheme.colors
    val reduce = AppTheme.motion.reduce
    val assets = remember { HibiscusAssets() }

    var elapsedS by remember { mutableFloatStateOf(if (reduce) 1.35f else 0f) }

    LaunchedEffect(reduce) {
        if (reduce) {
            delay(260)
            onFinished()
            return@LaunchedEffect
        }
        val totalS = EXIT_START_S + EXIT_DURATION_S
        var startNs = 0L
        while (true) {
            val done = withFrameNanos { now ->
                if (startNs == 0L) startNs = now
                val t = (now - startNs) / 1_000_000_000f
                elapsedS = t
                t >= totalS
            }
            if (done) break
        }
        onFinished()
    }

    val t = elapsedS
    val exitProgress = if (reduce) 0f else easeOutCubic((t - EXIT_START_S) / EXIT_DURATION_S)
    val exitAlpha = 1f - exitProgress
    val exitScale = 1f + 0.032f * exitProgress

    val glowOpen = easeOutCubic(t / 0.85f)
    val settleBreath = clamp01((t - 0.92f) / 0.45f)
    val breathWave = sin(t * 2.2f) * 0.04f * settleBreath
    val accentColor = colors.accent
    val roseGlow = if (colors.isDark) Color(0xFFE6628E).copy(alpha = 0.18f) else Color(0xFFC93E6A).copy(alpha = 0.11f)
    val amberGlow = accentColor.copy(alpha = if (colors.isDark) 0.19f else 0.11f)

    val wordSpring = springEval(t - 0.42f, freq = 10.8f, zeta = 0.78f)
    val wordAlpha = clamp01((t - 0.40f) / 0.30f)
    val wordShiftY = (1f - wordSpring) * 18f
    val wordScale = 0.93f + 0.07f * wordSpring
    val brushProgress = easeOutCubic((t - 0.66f) / 0.44f)
    val footAlpha = clamp01((t - 0.82f) / 0.34f)
    val footShiftY = (1f - easeOutCubic((t - 0.82f) / 0.40f)) * 8f

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha
                scaleX = exitScale
                scaleY = exitScale
            }
            .background(colors.canvas)
            .drawBehind {
                val baseAlpha = (0.28f + 0.72f * glowOpen + breathWave * 1.4f).coerceIn(0f, 1f)
                val amberCenter = Offset(size.width * 0.5f, size.height * 0.46f)
                val roseCenter = Offset(size.width * 0.5f, size.height * 0.43f)
                val amberR = size.minDimension * (0.72f + 0.10f * glowOpen + breathWave * 0.25f)
                val roseR = size.minDimension * (0.48f + 0.06f * glowOpen + breathWave * 0.20f)
                // Zero-allocation concentric radial glow rings (avoids per-frame Brush creation on low-end GPUs).
                for (step in 0..3) {
                    val f = 1f - step * 0.22f
                    val layerAlpha = baseAlpha * (0.28f + step * 0.12f)
                    drawCircle(
                        color = amberGlow.copy(alpha = amberGlow.alpha * layerAlpha),
                        radius = amberR * f,
                        center = amberCenter,
                    )
                    drawCircle(
                        color = roseGlow.copy(alpha = roseGlow.alpha * layerAlpha),
                        radius = roseR * f,
                        center = roseCenter,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.offset(y = (-12).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Pure floating hibiscus emblem (no outer framing circle)
            Canvas(Modifier.size(192.dp)) {
                val fitScale = size.minDimension / VIEWBOX_SIZE
                val headDrop = (1f - easeOutCubic(t / 0.52f)) * 10f
                val wholeRot = sin(t * 1.7f) * 1.4f * settleBreath
                val wholeScale = 1f + sin(t * 2.2f) * 0.013f * settleBreath

                withTransform({
                    scale(fitScale, fitScale, pivot = Offset.Zero)
                    translate(left = 0f, top = headDrop)
                    translate(left = FLOWER_CX, top = FLOWER_CY)
                    rotate(degrees = wholeRot, pivot = Offset.Zero)
                    scale(wholeScale, wholeScale, pivot = Offset.Zero)
                    translate(left = -FLOWER_CX, top = -FLOWER_CY)
                }) {
                    // Subtle warm shadow behind white sticker rim in light theme for crisp edge separation.
                    val rimP = easeOutCubic((t - 0.30f) / 0.68f)
                    val rimAlpha = clamp01((t - 0.26f) / 0.18f)
                    if (rimAlpha > 0.01f && rimP > 0.005f) {
                        assets.scratch.reset()
                        assets.stickerMeasure.getSegment(0f, assets.stickerLength * rimP, assets.scratch, true)
                        if (!colors.isDark) {
                            drawPath(
                                path = assets.scratch,
                                color = Color(0xFF171512).copy(alpha = 0.14f * rimAlpha),
                                style = Stroke(width = 7.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                        drawPath(
                            path = assets.scratch,
                            color = Color.White.copy(alpha = rimAlpha),
                            style = Stroke(width = 5.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }

                    // 5 overlapping petals clipped to crisp Namaste icon silhouette.
                    clipPath(assets.stickerPath) {
                        for (i in assets.petals.indices) {
                            val petal = assets.petals[i]
                            val lt = t - (0.08f + i * 0.068f)
                            val op = clamp01(lt / 0.14f)
                            if (op <= 0.005f) continue

                            // Real botanical unfurl: lengthens radially FIRST, then fans wide with curl sway.
                            val lenS = springEval(lt, freq = 12.2f, zeta = 0.60f).coerceAtLeast(0.01f)
                            val widS = springEval(lt - 0.06f, freq = 10.6f, zeta = 0.56f).coerceAtLeast(0.02f)
                            val curlRest = springEval(lt, freq = 10.0f, zeta = 0.52f)
                            val curlDeg = (1f - curlRest) * (if (i % 2 == 0) -18f else 16f) +
                                sin(t * 2.4f + i * 1.25f) * 0.85f * settleBreath

                            withTransform({
                                translate(left = FLOWER_CX, top = FLOWER_CY)
                                rotate(degrees = petal.midDeg + curlDeg, pivot = Offset.Zero)
                                scale(scaleX = lenS, scaleY = widS, pivot = Offset.Zero)
                                rotate(degrees = -petal.midDeg, pivot = Offset.Zero)
                                translate(left = -FLOWER_CX, top = -FLOWER_CY)
                            }) {
                                drawPath(path = petal.path, brush = assets.petalBrush, alpha = op)
                                drawPath(
                                    path = petal.path,
                                    color = Color(0xFF7F193B).copy(alpha = 0.28f * op),
                                    style = Stroke(width = 0.9f, join = StrokeJoin.Round),
                                )
                                drawPath(path = petal.path, brush = assets.petalShadowBrush, alpha = 0.68f * op)

                                // Secondary action: delicate inner veins draw lazily after petal opens.
                                petal.veins.forEachIndexed { vi, (pm, vLen) ->
                                    val vp = easeOutCubic((lt - 0.16f - vi * 0.03f) / 0.44f)
                                    if (vp > 0.01f) {
                                        assets.scratch.reset()
                                        pm.getSegment(0f, vLen * vp, assets.scratch, true)
                                        drawPath(
                                            path = assets.scratch,
                                            color = Color(0xFF4D0A22).copy(alpha = 0.38f * vp * op),
                                            style = Stroke(width = 1.25f, cap = StrokeCap.Round),
                                        )
                                    }
                                }
                            }
                        }

                        // Single GPU call halftone screenprint overlay fading in once petals fill the silhouette.
                        val dotsAlpha = easeOutCubic((t - 0.54f) / 0.34f) * 0.34f
                        if (dotsAlpha > 0.01f) {
                            drawPoints(
                                points = assets.halftoneDots,
                                pointMode = PointMode.Points,
                                color = Color(0xFF9A1B46).copy(alpha = dotsAlpha),
                                strokeWidth = 2.1f,
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Dark velvet center throat coil (Anticipation -> Expand -> Settle).
                    val coreA = clamp01(t / 0.18f)
                    if (coreA > 0.01f) {
                        val coreS = (0.25f + 0.75f * springEval(t - 0.02f, freq = 13.5f, zeta = 0.54f))
                            .coerceAtLeast(0.05f)
                        withTransform({
                            translate(left = FLOWER_CX, top = FLOWER_CY)
                            scale(coreS, coreS, pivot = Offset.Zero)
                            translate(left = -FLOWER_CX, top = -FLOWER_CY)
                        }) {
                            drawPath(path = assets.throatPath, brush = assets.coreBrush, alpha = coreA)
                        }
                    }

                    // Curving stamen filament + follow-through sway.
                    val stP = easeOutCubic((t - 0.38f) / 0.52f)
                    val stA = clamp01((t - 0.36f) / 0.10f)
                    val stSway = (1f - springEval(t - 0.42f, freq = 9.2f, zeta = 0.42f)) * -10f +
                        sin(t * 2.6f - 0.8f) * 1.4f * settleBreath
                    if (stA > 0.01f && stP > 0.005f) {
                        assets.scratch.reset()
                        assets.stamenMeasure.getSegment(0f, assets.stamenLength * stP, assets.scratch, true)
                        withTransform({
                            translate(left = FLOWER_CX, top = FLOWER_CY)
                            rotate(degrees = stSway, pivot = Offset.Zero)
                            translate(left = -FLOWER_CX, top = -FLOWER_CY)
                        }) {
                            drawPath(
                                path = assets.scratch,
                                color = Color(0xFF24040E).copy(alpha = stA),
                                style = Stroke(width = 3.2f, cap = StrokeCap.Round),
                            )
                        }
                    }

                    // Anther star crown pops last (classic overlapping action + overshoot).
                    val anA = clamp01((t - 0.68f) / 0.12f)
                    if (anA > 0.01f) {
                        val anS = springEval(t - 0.70f, freq = 15.0f, zeta = 0.48f).coerceAtLeast(0.01f)
                        val anR = (1f - springEval(t - 0.70f, freq = 11.5f, zeta = 0.52f)) * -42f + stSway * 1.25f
                        withTransform({
                            translate(left = STAMEN_TIP_X, top = STAMEN_TIP_Y)
                            rotate(degrees = anR, pivot = Offset.Zero)
                            scale(anS, anS, pivot = Offset.Zero)
                            translate(left = -STAMEN_TIP_X, top = -STAMEN_TIP_Y)
                        }) {
                            drawCircle(
                                color = Color(0xFF1B040B).copy(alpha = anA),
                                radius = 3.6f,
                                center = Offset(STAMEN_TIP_X, STAMEN_TIP_Y),
                            )
                            for (dot in ANTHER_DOTS) {
                                drawCircle(
                                    color = accentColor.copy(alpha = anA),
                                    radius = 2.0f,
                                    center = dot,
                                )
                            }
                        }
                    }

                    // Soft drifting golden pollen motes.
                    for (m in assets.motes) {
                        val age = t - m.delayS
                        if (age <= 0f) continue
                        val u = age / m.lifeS
                        if (u >= 1f) continue
                        val eu = easeOutCubic(u)
                        val x = FLOWER_CX + cos(m.angleRad) * m.distance * eu + sin(u * 5f) * m.drift * u
                        val y = FLOWER_CY + sin(m.angleRad) * m.distance * eu - u * 24f * m.riseSpeed
                        val fade = if (u < 0.22f) u / 0.22f else (1f - u) / 0.78f
                        // Zero-allocation soft halo + bright golden core per pollen mote.
                        drawCircle(
                            color = accentColor.copy(alpha = 0.26f * fade),
                            radius = m.radius * 2.4f,
                            center = Offset(x, y),
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = 0.48f * fade),
                            radius = m.radius * 1.4f,
                            center = Offset(x, y),
                        )
                        drawCircle(
                            color = Color(0xFFFFE0AE).copy(alpha = 0.90f * fade),
                            radius = m.radius * 0.72f,
                            center = Offset(x, y),
                        )
                    }
                }
            }

            // Expressive Kalam Bold "नमस्ते" wordmark
            Text(
                text = stringResource(R.string.app_title_hindi),
                fontFamily = HindiBrandFont,
                fontSize = 58.sp,
                lineHeight = 72.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .graphicsLayer {
                        alpha = wordAlpha
                        translationY = wordShiftY
                        scaleX = wordScale
                        scaleY = wordScale
                    },
            )

            // Curved Signal Amber brush underline drawn left-to-right
            Canvas(
                Modifier
                    .width(112.dp)
                    .height(14.dp)
                    .offset(y = (-4).dp),
            ) {
                if (brushProgress > 0.005f) {
                    val sx = size.width / 112f
                    val sy = size.height / 14f
                    assets.scratch.reset()
                    assets.brushMeasure.getSegment(0f, assets.brushLength * brushProgress, assets.scratch, true)
                    withTransform({ scale(sx, sy, pivot = Offset.Zero) }) {
                        drawPath(
                            path = assets.scratch,
                            color = accentColor.copy(alpha = clamp01((t - 0.64f) / 0.12f)),
                            style = Stroke(width = 3.1f, cap = StrokeCap.Round),
                        )
                    }
                }
            }
        }

        AppText(
            text = "${stringResource(R.string.app_name).lowercase()} · offline first",
            style = AppTheme.type.caption,
            color = colors.textSecondary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp)
                .graphicsLayer {
                    alpha = footAlpha
                    translationY = footShiftY
                },
        )
    }
}
