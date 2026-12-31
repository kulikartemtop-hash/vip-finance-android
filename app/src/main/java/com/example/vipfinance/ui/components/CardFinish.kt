package com.example.vipfinance.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.example.vipfinance.Account
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.vipfinance.VipStyles
import com.example.vipfinance.ui.theme.LocalVipFinish
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun tiltAxis(x: Float, y: Float, rotation: Int): Float = when (rotation) {
    Surface.ROTATION_90 -> -y
    Surface.ROTATION_180 -> -x
    Surface.ROTATION_270 -> y
    else -> x
}

internal fun filteredTilt(value: Float, gravity: Float): Float {
    if (!gravity.isFinite()) return value
    val target = (gravity / 5.5f).coerceIn(-1f, 1f)
    return if (abs(target - value) < .016f) value else value + .20f * (target - value)
}

/** A single listener shared by visible cards. Observe its value only inside the light layer. */
@Composable
internal fun rememberCardTilt(enabled: Boolean): State<Float> {
    val context = LocalContext.current
    val view = LocalView.current
    val tilt = remember { mutableFloatStateOf(0f) }
    LifecycleResumeEffect(enabled, view) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(event: SensorEvent) {
                val axis = tiltAxis(event.values[0], event.values[1], view.display?.rotation ?: 0)
                tilt.floatValue = filteredTilt(tilt.floatValue, axis)
            }
        }
        if (enabled && manager != null && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())) {
            val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (sensor != null) manager.registerListener(listener, sensor, 40_000)
        }
        onPauseOrDispose {
            manager?.unregisterListener(listener)
            tilt.floatValue = 0f
        }
    }
    return tilt
}

internal fun cardPosition(center: Float, viewport: Float): Float =
    if (viewport > 0) ((center / viewport - .5f) * 2f).coerceIn(-1f, 1f) else 0f

/** Read scroll offsets in the layer block so scrolling never invalidates the account list. */
internal fun Modifier.walletPerspective(state: LazyListState, index: Int, selected: Boolean) = graphicsLayer {
    val layout = state.layoutInfo
    val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
    val offset = if (item == null) 0f else cardPosition(
        item.offset + item.size * .5f - layout.viewportStartOffset,
        (layout.viewportEndOffset - layout.viewportStartOffset).toFloat()
    )
    cameraDistance = 32f * density
    rotationY = -offset * 8f
    scaleX = if (selected) 1f else 1f - .043f * abs(offset)
    scaleY = scaleX
}

/** Small repeating twill tile: alternating vertical and horizontal fibre bundles. */
private fun twill(cell: Int): Brush {
    val side = cell * 4
    val pixels = IntArray(side * side) { i ->
        val x = i % side
        val y = i / side
        val vertical = ((x / cell + y / cell) % 4) < 2
        val across = (if (vertical) x else y) % cell
        val distance = abs((across + .5f) * 2 / cell - 1f)
        val shine = (1f - distance * distance) * (if (vertical) 37f else 17f)
        val grey = (if (vertical) 15 else 9) + shine.toInt() + 4 * (across % 2)
        android.graphics.Color.rgb(grey, grey + 5, grey + 11)
    }
    val tile = android.graphics.Bitmap.createBitmap(pixels, side, side, android.graphics.Bitmap.Config.ARGB_8888)
    return ShaderBrush(ImageShader(tile.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

@Composable
internal fun PremiumMaterial(modifier: Modifier = Modifier, compact: Boolean = false, tilt: State<Float>? = null) {
    val f = LocalVipFinish.current
    val carbon = f.key == VipStyles.CARBON
    val sapphire = f.key == VipStyles.SAPPHIRE
    val bright = f.highlight
    // Keep fine engraving and paths cached separately from the moving reflection.
    val finishLayer = remember(f, compact) {
        Modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val light = Brush.radialGradient(listOf(f.accent.copy(.23f), Color.Transparent),
                center = Offset(w * .92f, h * .12f), radius = maxOf(1f, w * .50f))
            val rim = Brush.horizontalGradient(listOf(Color.Transparent, bright.copy(.85f), bright.copy(.15f), Color.Transparent))
            val engraving = Brush.linearGradient(listOf(f.deep.copy(.04f), bright.copy(.55f), f.accent.copy(.12f), bright.copy(.65f)),
                Offset(w * .48f, h), Offset(w, h * .1f))
            val count = if (compact) 18 else 31
            val ribbons = if (carbon) emptyList() else List(count) { i ->
                val t = i.toFloat() / count
                Path().apply {
                    if (sapphire) {
                        moveTo(w * (.28f + t * .44f), 1.14f * h)
                        cubicTo(w * (.89f - t * .42f), h * (.99f - t), w * (.57f + t * .22f),
                            h * (t - .56f), w * 1.08f, h * (.26f + t * .58f))
                    } else {
                        moveTo(w * (.45f + t * .42f), 1.15f * h)
                        cubicTo(w * (.86f - t * .40f), h * .82f, w * (.54f + t * .35f),
                            h * (.12f + t * .73f), 1.10f * w, h * (-.22f + t * .63f))
                    }
                }
            }
            val fabric = if (carbon) twill(4.dp.toPx().roundToInt().coerceAtLeast(3)) else null
            val cut = Path().apply {
                moveTo(w * .58f, h); lineTo(w * .86f, 0f); lineTo(w, 0f); lineTo(w,h); close()
            }
            val facet = Path().apply {
                moveTo(w * .52f,h); lineTo(w * .87f,0f); lineTo(w, h * .58f); close()
            }
            val fine = Stroke(.6.dp.toPx())
            val bold = Stroke(1.25.dp.toPx())
            // Rasterize the fine curves once at the measured size. Replaying a list of
            // stroked Bézier paths on every scroll/tilt frame is costly on older GPUs.
            if (w < 1f || h < 1f) return@drawWithCache onDrawBehind { }
            val foil = ImageBitmap(w.roundToInt(), h.roundToInt())
            CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(foil), size) {
                clipRect {
                    if (fabric != null) {
                        clipPath(cut) { drawRect(fabric, alpha = .96f) }
                        drawLine(engraving, Offset(w * .58f, h), Offset(w * .86f, 0f), 1.2.dp.toPx())
                    } else {
                        if (sapphire) drawPath(facet, f.highlight.copy(.07f))
                        ribbons.forEachIndexed { index, p ->
                            drawPath(p, engraving, alpha = if (index % 9 == 0) .94f else .61f,
                                style = if (index % 9 == 0) bold else fine)
                        }
                    }
                    drawRect(light)
                    drawLine(rim, Offset.Zero, Offset(w,0f), 2.dp.toPx())
                }
            }
            foil.prepareToDraw()
            onDrawBehind { drawImage(foil) }
        }
    }
    Box(modifier.then(finishLayer)) {
        if (tilt != null) {
            Box(Modifier.matchParentSize().drawWithCache {
                val w = size.width
                val band = Brush.linearGradient(listOf(Color.Transparent, bright.copy(.05f), bright.copy(.16f),
                    bright.copy(.045f), Color.Transparent), Offset.Zero, Offset(w * .46f, size.height * .21f))
                onDrawBehind {
                    clipRect {
                        translate(w * (.41f - .55f * tilt.value)) { drawRect(band) }
                    }
                }
            })
        }
    }
}

/** Etched chip with insulated contact pads and a subtle bevel. */
@Composable
internal fun CardChip(modifier: Modifier = Modifier) {
    val f = LocalVipFinish.current
    val foil = Brush.linearGradient(listOf(f.deep, f.highlight, f.accent, f.highlight, f.deep))
    Canvas(modifier.size(36.dp, 27.dp)) {
        val w = size.width
        val h = size.height
        val radius = CornerRadius(w * .155f)
        val etch = Color(0xB4212428)
        val stroke = Stroke(width = .8.dp.toPx())
        drawRoundRect(foil, cornerRadius = radius)
        drawRoundRect(Color.White.copy(.65f), cornerRadius = radius, style = stroke)
        val path = Path().apply {
            for (p in listOf(.34f,.66f)) {
                moveTo(0f, p*h); lineTo(.31f*w,p*h)
                moveTo(.69f*w,p*h); lineTo(w,p*h)
            }
            moveTo(w*.22f,0f); lineTo(w*.34f,.22f*h)
            moveTo(w*.78f,0f); lineTo(w*.66f,.22f*h)
            moveTo(w*.22f,h); lineTo(w*.34f,.78f*h)
            moveTo(w*.78f,h); lineTo(w*.66f,.78f*h)
        }
        drawPath(path,etch,style=stroke)
        drawRoundRect(etch, Offset(w*.31f,h*.18f), Size(w*.38f,h*.64f), radius, style=stroke)
    }
}

@Composable
internal fun AccountFace(account: Account, amount: String, selected: Boolean, tilt: State<Float>) {
    val finish = LocalVipFinish.current
    val isCard = account.type == "Карта"
    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(finish.cardStops))) {
        PremiumMaterial(Modifier.matchParentSize(), compact = true, tilt = if (isCard) tilt else null)
        Column(Modifier.fillMaxWidth().heightIn(min = 146.dp).padding(horizontal = 15.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (isCard) CardChip()
                if (!isCard || account.icon != "credit_card") {
                    if (isCard) Spacer(Modifier.width(8.dp))
                    Icon(vipIconVector(account.icon), null, tint = finish.highlight, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.weight(1f))
                if (selected) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = finish.highlight, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(account.currency, color = finish.text, style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(account.name, color = finish.text, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(amount, style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold, color = finish.text, fontFeatureSettings = "tnum",
                    shadow = Shadow(Color.Black.copy(.8f), Offset(0f, 2f), 2f)),
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 21.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(account.type.uppercase(), color = finish.muted, style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.1.sp)
        }
    }
}
