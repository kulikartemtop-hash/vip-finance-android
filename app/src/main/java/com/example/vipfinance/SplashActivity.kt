package com.example.vipfinance

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.max

class SplashActivity : ComponentActivity() {
    companion object {
        const val EXTRA_REPLAY_ONLY = "vip_replay_splash_only"
    }

    private var navigated = false
    private var replayOnly = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val quickAction = intent?.getStringExtra(BalanceWidget.EXTRA_QUICK_ACTION).orEmpty()
        if (quickAction.isNotBlank()) {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    putExtra(BalanceWidget.EXTRA_QUICK_ACTION, quickAction)
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
            finish()
            return
        }
        replayOnly = intent?.getBooleanExtra(EXTRA_REPLAY_ONLY, false) ?: false
        // Explicit launcher re-entry while MainActivity is alive should reveal
        // the existing screen rather than pay another six seconds or reload data.
        // Cold starts and the menu's intentional replay still use the full show.
        if (!replayOnly && MainActivity.hasLiveInstance) {
            openNext()
            return
        }
        if (!replayOnly) {
            // SharedPreferences can mirror thousands of legacy rows. Warm the
            // settings cache while the intentional splash is visible; never open
            // the SQLite ledger or bypass the PIN before authentication.
            lifecycleScope.launch(Dispatchers.IO) {
                runCatching { FinanceStore(applicationContext).loadTheme() }
            }
        }
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContent {
            LuxurySplashScreen(onFinished = { openNext() })
        }
    }

    private fun openNext() {
        if (navigated) return
        navigated = true
        if (!replayOnly) {
            startActivity(Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            })
        }
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }
}


private val champagne = Color(0xFFF5D997)
private val paleGold = Color(0xFFFFF3C8)
private val bronze = Color(0xFF81531F)
private val obsidian = Color(0xFF11141D)
private val taupe = Color(0xFFA69B8B)
private val tau = (2 * PI).toFloat()

private fun smooth(t: Float, start: Float, end: Float): Float {
    val x = ((t - start) / (end - start)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

private data class Spark(val x: Float, val y: Float, val depth: Float, val phase: Float)
private data class P3(val x: Float, val y: Float, val z: Float = 0f)

// The two orbits use fixed tilt/squash. Their segment endpoints and depth
// flags do not depend on frame time; compute them once, then scale on draw.
private const val ORBIT_SEGMENTS = 72
private class OrbitGeometry(val tilt: Float, val squash: Float) {
    private val ct = cos(tilt)
    private val st = sin(tilt)
    val angles = FloatArray(ORBIT_SEGMENTS + 1) { it * tau / ORBIT_SEGMENTS }
    val front = BooleanArray(ORBIT_SEGMENTS) { sin(angles[it] + .045f) > 0f }
    val points = Array(ORBIT_SEGMENTS + 1) { i -> point(angles[i]) }
    fun point(angle: Float): Offset {
        val x = cos(angle)
        val y = squash * sin(angle)
        return Offset(x * ct - y * st, x * st + y * ct)
    }
}
private val orbitOne = OrbitGeometry(-.42f, .60f)
private val orbitTwo = OrbitGeometry(.53f, .72f)

private fun polygon(points: List<Offset>) = Path().apply {
    moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
    close()
}

private fun DrawScope.star(at: Offset, radius: Float, opacity: Float) {
    if (opacity < .02f || radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(listOf(champagne.copy(alpha = opacity * .35f), Color.Transparent), at, radius * 2.2f),
        radius = radius * 2.2f, center = at
    )
    val path = Path().apply {
        moveTo(at.x, at.y - radius)
        quadraticBezierTo(at.x + radius * .10f, at.y - radius * .12f, at.x + radius * .76f, at.y)
        quadraticBezierTo(at.x + radius * .10f, at.y + radius * .12f, at.x, at.y + radius)
        quadraticBezierTo(at.x - radius * .10f, at.y + radius * .12f, at.x - radius * .76f, at.y)
        quadraticBezierTo(at.x - radius * .10f, at.y - radius * .12f, at.x, at.y - radius)
        close()
    }
    drawPath(path, paleGold.copy(alpha = opacity))
}

@Composable
private fun LuxurySplashScreen(onFinished: () -> Unit) {
    // Animatable obeys Android's animator duration scale; zero made the old splash
    // finish immediately. Use real monotonic frame time instead, after first content draw.
    val timeline = remember { mutableFloatStateOf(0f) }
    val firstDraw = remember { CompletableDeferred<Unit>() }
    val latestFinish by rememberUpdatedState(onFinished)
    val sparks = remember {
        List(49) { i ->
            Spark(((i * 73 + 17) % 101) / 100f, ((i * 41 + 31) % 103) / 102f,
                .28f + (i % 7) * .11f, ((i * 19) % 67) / 67f)
        }
    }

    LaunchedEffect(firstDraw) {
        firstDraw.await()
        val start = withFrameNanos { it }
        if (BuildConfig.DEBUG) android.util.Log.d("VIP_SPLASH", "timeline-start durationMs=$SPLASH_DURATION_MS")
        var elapsedNanos = 0L
        do {
            elapsedNanos = withFrameNanos { frame -> (frame - start).coerceAtLeast(0L) }
            timeline.floatValue = splashProgress(elapsedNanos)
        } while (elapsedNanos < SPLASH_DURATION_MS * 1_000_000L)
        if (BuildConfig.DEBUG) android.util.Log.d("VIP_SPLASH", "timeline-finish elapsedMs=${elapsedNanos / 1_000_000L}")
        latestFinish()
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Color(0xFF08090E))
            .drawWithContent {
                drawContent()
                if (!firstDraw.isCompleted) firstDraw.complete(Unit)
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onFinished)
    ) {
        val emblemSize = minOf(maxWidth * .79f, maxHeight * .40f, 290.dp)
        val compact = maxHeight < 560.dp
        val narrow = maxWidth < 350.dp
        val typeSize = if (narrow) 27.sp else 32.sp

        Canvas(Modifier.fillMaxSize()) {
            val t = timeline.value
            val reveal = smooth(t, 0f, .085f)
            val exit = 1f - smooth(t, .945f, 1f)
            val c = Offset(size.width / 2f, size.height * .40f)
            val r = max(size.width * .91f, size.height * .48f)
            drawRect(Brush.verticalGradient(listOf(Color(0xFF08090E), Color(0xFF151820), Color(0xFF0A0B11), Color(0xFF100D0A))))
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF8E6634).copy(alpha = .22f * reveal * exit),
                    Color(0xFF323341).copy(alpha = .16f * reveal), Color.Transparent), c, r),
                radius = r, center = c
            )
            // Restrained, moving diagonal light curtains behind the jewel.
            for (i in 0..2) {
                val x = size.width * (.12f + i * .36f + .07f * sin(t * tau * 2f + i))
                drawLine(Brush.linearGradient(listOf(Color.Transparent, champagne.copy(alpha = .045f * reveal * exit), Color.Transparent),
                    Offset(x, 0f), Offset(x + size.width * .3f, size.height)),
                    Offset(x, 0f), Offset(x + size.width * .3f, size.height), strokeWidth = size.width * .12f)
            }
            for ((i, p) in sparks.withIndex()) {
                val y = (p.y - t * (.16f + p.depth * .48f) + 1f) % 1f
                val x = (p.x + .021f * sin(t * tau * 3f + p.phase * tau)).coerceIn(0f, 1f)
                val wave = .5f + .5f * sin(t * tau * 5.1f + p.phase * tau)
                val a = (sin(y * PI).toFloat().coerceIn(0f, 1f) * reveal * exit * (.10f + .65f * wave) * p.depth).coerceIn(0f, 1f)
                val point = Offset(size.width * x, size.height * y)
                if (i % 5 == 0) star(point, (2.5f + p.depth * 3.8f).dp.toPx() * (.55f + wave * .45f), a)
                else drawCircle(champagne.copy(alpha = a * .7f), (.55f + p.depth * 1.25f).dp.toPx(), point)
            }
        }

        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 18.dp)
                .graphicsLayer {
                    val e = smooth(timeline.value, .945f, 1f)
                    alpha = 1f - e
                    scaleX = 1f + .035f * e
                    scaleY = scaleX
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(Modifier.size(emblemSize)) {
                val t = timeline.value
                drawLuxuryJewel(t)
            }
            Spacer(Modifier.height(if (compact) 4.dp else 18.dp))
            Text(
                text = "VIP FINANCE",
                color = paleGold,
                fontSize = typeSize,
                fontWeight = FontWeight.Light,
                letterSpacing = if (narrow) 2.0.sp else 3.3.sp,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val a = smooth(timeline.value, .07f, .18f)
                    alpha = a
                    translationY = (1f - a) * 12.dp.toPx()
                }
            )
            Spacer(Modifier.height(12.dp))
            Canvas(Modifier.width(144.dp).height(10.dp)) {
                val reveal = smooth(timeline.value, .14f, .26f)
                val c = Offset(size.width / 2f, size.height / 2f)
                val extent = size.width * .5f * reveal
                if (extent > 0f) {
                    drawLine(Brush.horizontalGradient(listOf(Color.Transparent, champagne.copy(alpha = reveal), Color.Transparent)),
                        Offset(c.x - extent, c.y), Offset(c.x + extent, c.y), 1.dp.toPx())
                    star(c, stateRadius(reveal, size.height), reveal)
                }
            }
            Spacer(Modifier.height(if (compact) 4.dp else 10.dp))
            Text(
                "OBSIDIAN PRIVATE WEALTH",
                fontSize = if (narrow) 8.sp else 9.sp,
                letterSpacing = 2.2.sp, color = champagne, fontWeight = FontWeight.Medium,
                maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = smooth(timeline.value, .16f, .29f) }
            )
        }

        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 36.dp, vertical = if (compact) 12.dp else 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                val t = timeline.value
                val a = smooth(t, 0f, .045f) * (1f - smooth(t, .945f, 1f))
                val y = size.height * .5f
                val endX = (size.width * (t / .945f).coerceIn(0f, 1f))
                drawLine(champagne.copy(alpha = .16f * a), Offset(0f, y), Offset(size.width, y), 1.3.dp.toPx(), StrokeCap.Round)
                if (endX > 1f) {
                    drawLine(Brush.horizontalGradient(listOf(bronze.copy(alpha = a), champagne.copy(alpha = a), paleGold.copy(alpha = a)), endX = endX),
                        Offset(0f, y), Offset(endX, y), 1.8.dp.toPx(), StrokeCap.Round)
                    star(Offset(endX, y), 4.dp.toPx(), a)
                }
            }
            Text("Нажмите, чтобы пропустить", color = taupe, fontSize = 11.sp,
                modifier = Modifier.graphicsLayer { alpha = smooth(timeline.value, .025f, .08f) * (1f - smooth(timeline.value, .945f, 1f)) })
        }
    }
}

private fun stateRadius(reveal: Float, height: Float) = reveal * height * .38f

/** A perspective-projected, bevelled solid: each visible side responds to the moving light.
 * The front facets, monogram, and reflections share the same three-dimensional transform. */
private fun DrawScope.drawLuxuryJewel(t: Float) {
    val c = center
    val u = size.minDimension * .5f
    val appear = smooth(t, 0f, .085f)
    val orbitReveal = smooth(t, 0f, .12f)
    val orbitPhase = t * tau * 3.25f
    val radius = u * .89f
    val flare = smooth(t, .055f, .10f) * (1f - smooth(t, .11f, .19f))

    // The orbital trails are elliptical, inclined and counter-rotating, not a flat spinner.
    drawCircle(brush = Brush.radialGradient(listOf(champagne.copy(alpha = .16f * appear), Color.Transparent), c, u),
        radius = u, center = c)
    fun trail(phase: Float, orbit: OrbitGeometry, r: Float, front: Boolean) {
        for (i in 0 until ORBIT_SEGMENTS) {
            val a0 = orbit.angles[i]
            if (orbit.front[i] != front) continue
            val distance = ((phase - a0) % tau + tau) % tau
            val glow = (1f - distance / (tau * .64f)).coerceIn(0f, 1f)
            val opacity = (if (front) .10f + glow * glow * .70f else .055f + glow * glow * .30f) * orbitReveal
            drawLine(champagne.copy(alpha = opacity), c + orbit.points[i] * r, c + orbit.points[i + 1] * r,
                (if (front) .8f + glow * 1.2f else .7f).dp.toPx(), StrokeCap.Round)
        }
        if ((sin(phase) > 0f) == front) {
            star(c + orbit.point(phase) * r, u * .052f, orbitReveal * if (front) .95f else .55f)
        }
    }
    trail(orbitPhase, orbitOne, radius, false)
    trail(-orbitPhase * .77f + 1.8f, orbitTwo, radius * .97f, false)
    drawCircle(champagne.copy(alpha = .075f * orbitReveal), radius = u * .97f, center = c, style = Stroke(.7.dp.toPx()))
    if (flare > 0f) {
        drawCircle(champagne.copy(alpha = flare * .35f), radius = u * (.55f + smooth(t, .055f, .19f) * .45f), center = c, style = Stroke(1.1.dp.toPx()))
    }

    // A slow, graceful 3D turn settles to face-on, with no hard resets or clipping.
    val settle = smooth(t, 0f, .16f)
    val yaw = (-1.05f * (1f - settle)) + .29f * sin(t * tau * 3.1f) * (1f - smooth(t, .88f, .97f))
    val pitch = .23f * (1f - settle) - .11f + .12f * sin(t * tau * 3.2f)
    val scale = u * (.77f + .23f * appear)
    val hover = -u * .029f * sin(t * tau)
    val cy = cos(yaw)
    val sy = sin(yaw)
    val cp = cos(pitch)
    val sp = sin(pitch)
    fun rotated(p: P3): P3 {
        val x = p.x * cy + p.z * sy
        val z = -p.x * sy + p.z * cy
        return P3(x, p.y * cp - z * sp, p.y * sp + z * cp)
    }
    fun project(p: P3): Offset {
        val q = rotated(p)
        val pers = 3.8f / (3.8f - q.z)
        return c + Offset(q.x * scale * pers, q.y * scale * pers + hover)
    }
    fun poly(points: List<P3>) = polygon(points.map(::project))
    fun diamond(r: Float, z: Float) = listOf(P3(0f, -r, z), P3(r, 0f, z), P3(0f, r, z), P3(-r, 0f, z))
    val front = diamond(.66f, .105f)
    val back = diamond(.66f, -.105f)
    val inset = diamond(.58f, .16f)
    // Side faces and bevels ordered from far to near.
    val sideOrder = (0..3).sortedBy { i -> (rotated(front[i]).z + rotated(front[(i + 1) % 4]).z) / 2f }
    for (i in sideOrder) {
        val j = (i + 1) % 4
        val face = poly(listOf(back[i], back[j], front[j], front[i]))
        drawPath(face, Brush.linearGradient(listOf(bronze.copy(alpha = appear), Color(0xFFCC9951).copy(alpha = appear), Color(0xFF493018).copy(alpha = appear)),
            project(back[i]), project(front[j])))
    }
    for (i in 0..3) {
        val j = (i + 1) % 4
        val edge = poly(listOf(front[i], front[j], inset[j], inset[i]))
        val a = .5f + .5f * sin(t * tau * 4.0f + i * 1.57f)
        drawPath(edge, Brush.linearGradient(listOf(bronze.copy(alpha = appear), lerp(champagne, paleGold, a).copy(alpha = appear), bronze.copy(alpha = appear)), project(front[i]), project(inset[j])))
    }
    val face = poly(inset)
    drawPath(face, Brush.linearGradient(listOf(Color(0xFF444552).copy(alpha = appear), obsidian.copy(alpha = appear), Color(0xFF07090E).copy(alpha = appear)), project(inset[0]), project(inset[2])))
    // Dark jewel facets create the sensation of cut crystal.
    val core = P3(-.035f, -.025f, .16f)
    val facets = listOf(Color(0xFF323542), Color(0xFF171923), Color(0xFF080A11), Color(0xFF222532))
    for (i in 0..3) {
        drawPath(poly(listOf(inset[i], inset[(i + 1) % 4], core)), facets[i].copy(alpha = .68f * appear))
    }
    drawPath(face, champagne.copy(alpha = .75f * appear), style = Stroke(.85.dp.toPx()))
    drawPath(poly(front), paleGold.copy(alpha = .45f * appear), style = Stroke(.7.dp.toPx()))

    // Sculpted V and floating crown inset, with extruded metallic shadow and moving specular.
    val v = listOf(P3(-.257f,-.14f,.181f), P3(-.142f,-.14f,.181f), P3(0f,.19f,.181f),
        P3(.142f,-.14f,.181f), P3(.257f,-.14f,.181f), P3(.065f,.31f,.181f), P3(-.065f,.31f,.181f))
    val crown = listOf(P3(0f,-.39f,.181f),P3(.073f,-.295f,.181f),P3(0f,-.20f,.181f),P3(-.073f,-.295f,.181f))
    for (shape in listOf(v, crown)) {
        drawPath(poly(shape.map { P3(it.x + .015f,it.y + .018f,it.z - .012f) }), Color(0xFF65451B).copy(alpha = appear))
        val p = poly(shape)
        val shift = u * (.7f * sin(t * tau * 3.7f))
        drawPath(p, Brush.linearGradient(listOf(bronze.copy(alpha = appear), champagne.copy(alpha = appear), paleGold.copy(alpha = appear), Color(0xFFAF792E).copy(alpha = appear)),
            c + Offset(-u * .55f + shift, -u * .45f), c + Offset(u * .45f + shift, u * .40f)))
        drawPath(p, paleGold.copy(alpha = .65f * appear), style = Stroke(.65.dp.toPx()))
    }
    val sweepCycle = (t * 3.7f + .05f) % 1f
    val sweep = smooth(sweepCycle, .12f, .70f)
    if (sweep > 0f && sweep < 1f) {
        clipPath(face) {
            val sx = c.x + u * (-1.15f + sweep * 2.30f)
            drawRect(Brush.linearGradient(listOf(Color.Transparent, paleGold.copy(alpha = .21f * appear), Color.Transparent),
                Offset(sx - u * .15f, c.y - u), Offset(sx + u * .37f, c.y + u)),
                topLeft = Offset(sx - u * .37f, c.y - u), size = Size(u * .9f, u * 2f))
        }
    }
    // Crisp four-point highlights anchored to the rotating physical corners.
    star(project(front[0]), u * .105f, appear * (.55f + .45f * sin(t * tau * 5f)))
    star(project(front[1]), u * .072f, appear * (.48f + .48f * cos(t * tau * 6f)))
    star(project(crown[0]), u * .074f, appear * (.3f + .7f * sin(t * tau * 4.4f).let { it * it }))

    trail(orbitPhase, orbitOne, radius, true)
    trail(-orbitPhase * .77f + 1.8f, orbitTwo, radius * .97f, true)
}
