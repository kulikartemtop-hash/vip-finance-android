package com.example.vipfinance

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
            startActivity(Intent(this, MainActivity::class.java))
        }
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }
}

private data class GoldParticle(
    val xFraction: Float,
    val startY: Float,
    val speed: Float,
    val radiusDp: Float,
    val alpha: Float
)

@Composable
private fun LuxurySplashScreen(onFinished: () -> Unit) {
    val goldLight = Color(0xFFF5E0A8)
    val gold = Color(0xFFD9B86C)
    val goldDeep = Color(0xFF9A7520)
    val warmWhite = Color(0xFFF4EFE6)
    val stone = Color(0xFF9C968B)

    val particles = remember {
        List(26) { i ->
            val seed = (i * 37 + 13) % 100
            GoldParticle(
                xFraction = ((i * 29 + 7) % 94 + 3) / 100f,
                startY = ((i * 41 + 19) % 100) / 100f,
                speed = 0.25f + (seed % 40) / 100f,
                radiusDp = 1.2f + (i % 3) * 0.9f,
                alpha = 0.22f + (i % 5) * 0.11f
            )
        }
    }

    val ringProgress = remember { Animatable(0f) }
    val innerRingProgress = remember { Animatable(0f) }
    val emblemScale = remember { Animatable(0.45f) }
    val emblemAlpha = remember { Animatable(0f) }
    val ripple1 = remember { Animatable(0f) }
    val ripple2 = remember { Animatable(0f) }
    val lineWidth = remember { Animatable(0f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val shimmerPos = remember { Animatable(-0.5f) }
    val loaderProgress = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    val brandLetters = remember { "VIP FINANCE".toList() }
    val letterProgress = remember { brandLetters.map { Animatable(0f) } }

    val infiniteTransition = rememberInfiniteTransition(label = "splashInfinite")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "orbitAngle"
    )
    val reverseOrbit by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing)),
        label = "reverseOrbit"
    )
    val particlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing)),
        label = "particlePhase"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    LaunchedEffect(Unit) {
        // Wait for Android system launch window fade so user sees 100% of the choreography
        delay(260L)

        // Stage 1: Loader starts smoothly across the full 3.0s choreography
        launch { loaderProgress.animateTo(1f, tween(2750, easing = FastOutSlowInEasing)) }

        // Stage 2: Emblem springs in + concentric golden ripples radiate outward
        launch { emblemAlpha.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
        launch {
            emblemScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
        launch { ringProgress.animateTo(1f, tween(980, easing = FastOutSlowInEasing)) }
        launch {
            delay(140L)
            innerRingProgress.animateTo(1f, tween(880, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180L)
            ripple1.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        }
        launch {
            delay(420L)
            ripple2.animateTo(1f, tween(1150, easing = FastOutSlowInEasing))
        }

        // Stage 3: Staggered letter-by-letter reveal of VIP FINANCE
        delay(420L)
        letterProgress.forEachIndexed { idx, anim ->
            launch {
                delay(idx * 45L)
                anim.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            }
        }

        // Stage 4: Golden hairline & subtitle reveal
        delay(480L)
        launch { lineWidth.animateTo(1f, tween(560, easing = FastOutSlowInEasing)) }
        launch { subtitleAlpha.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }

        // Stage 5: Specular metallic shimmer sweep across the diamond emblem
        delay(220L)
        shimmerPos.animateTo(1.6f, tween(760, easing = FastOutSlowInEasing))

        // Hold cleanly so user can admire the finished state
        delay(560L)

        // Silky zoom-fade exit
        launch { exitScale.animateTo(1.06f, tween(320, easing = FastOutSlowInEasing)) }
        exitAlpha.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF07070C), Color(0xFF100F18), Color(0xFF17130E))
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
    ) {
        // Floating golden stardust + ambient spotlight
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.43f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(gold.copy(alpha = 0.24f * emblemAlpha.value), Color.Transparent),
                    center = center,
                    radius = size.width * 0.68f * glowPulse
                ),
                center = center,
                radius = size.width * 0.68f * glowPulse
            )

            // Expanding golden shockwave ripples
            if (ripple1.value > 0f && ripple1.value < 1f) {
                drawCircle(
                    color = gold.copy(alpha = (1f - ripple1.value) * 0.36f),
                    radius = size.width * (0.18f + ripple1.value * 0.46f),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            if (ripple2.value > 0f && ripple2.value < 1f) {
                drawCircle(
                    color = goldLight.copy(alpha = (1f - ripple2.value) * 0.26f),
                    radius = size.width * (0.18f + ripple2.value * 0.56f),
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Drifting golden stardust particles
            particles.forEach { p ->
                val yNorm = (p.startY - particlePhase * p.speed + 1f) % 1f
                val px = size.width * p.xFraction
                val py = size.height * yNorm
                val edgeFade = sin(yNorm * PI).toFloat().coerceIn(0f, 1f)
                drawCircle(
                    color = goldLight.copy(alpha = p.alpha * edgeFade * emblemAlpha.value),
                    radius = p.radiusDp.dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp)
                .padding(bottom = 36.dp)
        ) {
            // Large 216.dp Centerpiece Emblem
            Box(
                modifier = Modifier
                    .size(216.dp)
                    .graphicsLayer {
                        scaleX = emblemScale.value
                        scaleY = emblemScale.value
                        alpha = emblemAlpha.value
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerStroke = 3.2.dp.toPx()
                    val pad = 8.dp.toPx()
                    val outerSize = Size(size.width - pad * 2, size.height - pad * 2)
                    val outerTopLeft = Offset(pad, pad)

                    // Base ring
                    drawArc(
                        color = gold.copy(alpha = 0.14f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerSize,
                        style = Stroke(width = outerStroke)
                    )

                    // Outer rotating golden orbital arc
                    rotate(orbitAngle) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(Color.Transparent, goldDeep, gold, goldLight, Color.White.copy(alpha = 0.9f), Color.Transparent)
                            ),
                            startAngle = -90f,
                            sweepAngle = 300f * ringProgress.value,
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = outerSize,
                            style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                        )
                    }

                    // Watchmaker precision ticks inside outer ring
                    val tickOuterR = size.width / 2f - 17.dp.toPx()
                    val tickInnerR = tickOuterR - 5.dp.toPx()
                    rotate(reverseOrbit * 0.25f) {
                        for (i in 0 until 36) {
                            val angleRad = (i * 10.0) * PI / 180.0
                            val isMajor = i % 3 == 0
                            val rIn = if (isMajor) tickInnerR - 2.dp.toPx() else tickInnerR
                            val start = Offset(cx + (rIn * cos(angleRad)).toFloat(), cy + (rIn * sin(angleRad)).toFloat())
                            val end = Offset(cx + (tickOuterR * cos(angleRad)).toFloat(), cy + (tickOuterR * sin(angleRad)).toFloat())
                            drawLine(
                                color = gold.copy(alpha = (if (isMajor) 0.48f else 0.20f) * innerRingProgress.value),
                                start = start,
                                end = end,
                                strokeWidth = if (isMajor) 1.6.dp.toPx() else 1.dp.toPx()
                            )
                        }
                    }

                    // Inner sculpted obsidian diamond
                    val r = size.width * 0.30f
                    val diamond = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy)
                        lineTo(cx, cy + r)
                        lineTo(cx - r, cy)
                        close()
                    }
                    drawPath(
                        path = diamond,
                        brush = Brush.linearGradient(listOf(Color(0xFF1F1D2B), Color(0xFF100F18)))
                    )
                    drawPath(
                        path = diamond,
                        brush = Brush.linearGradient(listOf(goldLight, gold, goldDeep)),
                        style = Stroke(width = 2.6.dp.toPx())
                    )

                    // Sculpted Gold V Monogram
                    val vPath = Path().apply {
                        moveTo(cx - r * 0.44f, cy - r * 0.22f)
                        lineTo(cx - r * 0.22f, cy - r * 0.22f)
                        lineTo(cx, cy + r * 0.32f)
                        lineTo(cx + r * 0.22f, cy - r * 0.22f)
                        lineTo(cx + r * 0.44f, cy - r * 0.22f)
                        lineTo(cx + r * 0.10f, cy + r * 0.56f)
                        lineTo(cx - r * 0.10f, cy + r * 0.56f)
                        close()
                    }
                    drawPath(
                        path = vPath,
                        brush = Brush.linearGradient(listOf(goldLight, gold, goldDeep))
                    )

                    // Crown diamond accent dot
                    val crown = Path().apply {
                        moveTo(cx, cy - r * 0.64f)
                        lineTo(cx + r * 0.11f, cy - r * 0.48f)
                        lineTo(cx, cy - r * 0.32f)
                        lineTo(cx - r * 0.11f, cy - r * 0.48f)
                        close()
                    }
                    drawPath(path = crown, color = goldLight)

                    // Specular shimmer sweep across emblem
                    val sx = size.width * shimmerPos.value
                    drawLine(
                        brush = Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.30f), Color.Transparent),
                            start = Offset(sx - 44f, 0f),
                            end = Offset(sx + 44f, size.height)
                        ),
                        start = Offset(sx - 34f, 0f),
                        end = Offset(sx + 34f, size.height),
                        strokeWidth = 28.dp.toPx()
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            // Staggered letter-by-letter brand title reveal
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                brandLetters.forEachIndexed { idx, ch ->
                    val p = letterProgress[idx].value
                    Text(
                        text = ch.toString(),
                        color = warmWhite,
                        fontSize = 31.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .padding(horizontal = if (ch == ' ') 6.dp else 1.8.dp)
                            .graphicsLayer {
                                alpha = p
                                translationY = (1f - p) * 22f
                            }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .width(176.dp * lineWidth.value)
                    .height(2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, goldDeep, goldLight, goldDeep, Color.Transparent)))
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = "OBSIDIAN PRIVATE WEALTH",
                color = gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.2.sp,
                modifier = Modifier.alpha(subtitleAlpha.value)
            )
        }

        // Bottom metallic progress line + subtle skip hint
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 44.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(loaderProgress.value)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(goldDeep, gold, goldLight)))
                )
            }
            Text(
                text = "Нажмите, чтобы пропустить",
                color = stone.copy(alpha = 0.55f * subtitleAlpha.value),
                fontSize = 11.sp,
                letterSpacing = 0.6.sp
            )
        }
    }
}
