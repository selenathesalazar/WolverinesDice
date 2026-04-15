package com.wolverines.diceroller

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private val Maize      = Color(0xFFFFCB05)
private val Blue       = Color(0xFF00274C)
private val SnakeGreen = Color(0xFF2ECC40)
private val SnakeDark  = Color(0xFF1A8A2A)
private val Gold       = Color(0xFFFFD700)

// ---------------------------------------------------------------------------
// Michigan facts keyed by dice total
// ---------------------------------------------------------------------------

private val MICHIGAN_FACTS = mapOf(
    2  to "2 Heisman winners:\nDesmond Howard (1991)\n& Charles Woodson (1997)",
    4  to "4 straight Big Ten titles\nunder Jim Harbaugh\n(2021–2024)",
    8  to "Michigan football has won\n8 Rose Bowl games —\nmore than any Big Ten team",
    9  to "Michigan ice hockey:\n9 national championships —\nmost in college history",
    10 to "Tom Brady (#10)\nplayed 3 seasons at Michigan\nbefore winning 7 Super Bowls",
    11 to "Michigan football claims\n11 national championships —\nmore than any other program",
    12 to "The Big House holds 107,601 —\nthe largest stadium\nin the Western Hemisphere"
)

// ---------------------------------------------------------------------------
// Shared data
// ---------------------------------------------------------------------------

private data class FwParticle(val originX: Float, val originY: Float, val angle: Float, val color: Color)
private data class RainCoin(val normX: Float, val phase: Float, val scale: Float)
private data class StarShot(val normY: Float, val phase: Float)

// ---------------------------------------------------------------------------
// Activity
// ---------------------------------------------------------------------------

class MainActivity : ComponentActivity() {

    private val die1State      = mutableStateOf(Random.nextInt(1, 7))
    private val die2State      = mutableStateOf(Random.nextInt(1, 7))
    private val twoDiceState   = mutableStateOf(true)
    private val isRollingState = mutableStateOf(false)
    // null = none showing; 1-6 = the matching double that was rolled
    private val easterEggState = mutableStateOf<Int?>(null)
    private val factState      = mutableStateOf<String?>(null)

    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var lastShakeTime = 0L

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
            val magnitude = sqrt(x * x + y * y + z * z)
            val now = System.currentTimeMillis()
            if (magnitude > 15f && now - lastShakeTime > 800L) {
                lastShakeTime = now
                rollDice()
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private fun rollDice() {
        isRollingState.value = true
        die1State.value = Random.nextInt(1, 7)
        if (twoDiceState.value) die2State.value = Random.nextInt(1, 7)
        Handler(Looper.getMainLooper()).postDelayed({
            isRollingState.value = false
            val total    = if (twoDiceState.value) die1State.value + die2State.value else die1State.value
            val isDouble = twoDiceState.value && die1State.value == die2State.value
            if (isDouble) {
                // Easter egg takes the screen — no fact shown
                easterEggState.value = die1State.value
            } else {
                // Michigan fact only when there's no easter egg competing for attention
                factState.value = MICHIGAN_FACTS[total]
                if (factState.value != null) {
                    Handler(Looper.getMainLooper()).postDelayed({ factState.value = null }, 4000)
                }
            }
        }, 600)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        setContent {
            MaterialTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    DiceApp(
                        die1      = die1State.value,
                        die2      = die2State.value,
                        twoDice   = twoDiceState.value,
                        isRolling = isRollingState.value,
                        fact      = factState.value,
                        onToggle  = { twoDiceState.value = !twoDiceState.value },
                        onRoll    = { rollDice() }
                    )

                    // Remember last non-null egg so the exit fade-out still shows content
                    var lastEgg by remember { mutableStateOf<Int?>(null) }
                    if (easterEggState.value != null) lastEgg = easterEggState.value

                    AnimatedVisibility(
                        visible = easterEggState.value != null,
                        enter   = fadeIn(tween(250)),
                        exit    = fadeOut(tween(500))
                    ) {
                        val dismiss = { easterEggState.value = null }
                        when (lastEgg) {
                            1 -> SnakeOverlay(dismiss)
                            2 -> GooglyEyesOverlay(dismiss)
                            3 -> ShootingStarsOverlay(dismiss)
                            4 -> SpiderOverlay(dismiss)
                            5 -> FireworksOverlay(dismiss)
                            6 -> JackpotOverlay(dismiss)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        accelerometer?.let {
            sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(sensorListener)
    }
}

// ---------------------------------------------------------------------------
// Root composable
// ---------------------------------------------------------------------------

@Composable
fun DiceApp(
    die1: Int, die2: Int, twoDice: Boolean, isRolling: Boolean,
    fact: String?,
    onToggle: () -> Unit, onRoll: () -> Unit
) {
    val total = if (twoDice) die1 + die2 else die1

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null, onClick = onRoll
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(text = total.toString(), color = Maize,
                fontSize = if (twoDice) 22.sp else 32.sp,
                modifier = Modifier.padding(bottom = 6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Die(die1, Maize, Blue, Color.White, isRolling, if (twoDice) 64 else 80)
                if (twoDice) Die(die2, Blue, Maize, Maize, isRolling, 64)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Blue)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(if (twoDice) "1 Die" else "2 Dice", color = Maize, fontSize = 11.sp)
            }
        }

        // Michigan fact banner — fades in when the total matches a known number
        AnimatedVisibility(
            visible = fact != null,
            enter   = fadeIn(tween(400)),
            exit    = fadeOut(tween(600)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Text(
                text      = fact ?: "",
                color     = Maize.copy(alpha = 0.80f),
                fontSize  = 8.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 11.sp,
                modifier  = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Die
// ---------------------------------------------------------------------------

@Composable
fun Die(value: Int, background: Color, dotColor: Color, borderColor: Color, isRolling: Boolean, sizeDp: Int) {
    val scale by animateFloatAsState(
        targetValue = if (isRolling) 1.22f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "dieScale"
    )
    Canvas(modifier = Modifier.size(sizeDp.dp).scale(scale)) {
        val corner = size.width * 0.18f
        val cr = CornerRadius(corner, corner)
        drawIntoCanvas { canvas ->
            val glowPaint = Paint().apply {
                asFrameworkPaint().apply {
                    isAntiAlias = true
                    color = background.copy(alpha = 0f).toArgb()
                    setShadowLayer(size.width * 0.25f, 0f, 0f, background.copy(alpha = 0.7f).toArgb())
                }
            }
            canvas.drawRoundRect(0f, 0f, size.width, size.height, corner, corner, glowPaint)
        }
        drawRoundRect(color = background, cornerRadius = cr)
        drawRoundRect(color = borderColor, cornerRadius = cr, style = Stroke(width = 2.5.dp.toPx()))
        drawPips(value, dotColor)
    }
}

// ---------------------------------------------------------------------------
// 1+1 — Snake eyes
// ---------------------------------------------------------------------------

@Composable
fun SnakeOverlay(onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { delay(4500); onDismiss() }

    val tr = rememberInfiniteTransition(label = "snake")
    val phase by tr.animateFloat(0f, (2f * PI).toFloat(),
        infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "phase")
    val tonguePhase by tr.animateFloat(0f, 1f,
        infiniteRepeatable(keyframes {
            durationMillis = 700; 0f at 0; 1f at 175; 0f at 350; 0f at 700
        }), label = "tongue")

    EggBox(onDismiss) {
        Canvas(Modifier.fillMaxSize()) { drawSnake(phase, tonguePhase) }
        Text("SNAKE EYES!", color = Color.Red, fontSize = 16.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 22.dp))
        Text("tap to dismiss", color = Color.DarkGray, fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
    }
}

private fun DrawScope.drawSnake(phase: Float, tonguePhase: Float) {
    val segCount = 28; val cx = size.width / 2f; val cy = size.height * 0.60f
    val span = size.width * 0.84f; val amp = size.height * 0.10f; val maxR = size.width * 0.052f

    val segs = (0..segCount).map { i ->
        val t = i.toFloat() / segCount
        Offset(cx - span / 2f + t * span, cy + amp * sin(t * 2.3f * 2f * PI.toFloat() + phase))
    }
    for (i in 0 until segs.size - 1) {
        val t = i.toFloat() / (segs.size - 1)
        drawCircle(if ((i / 3) % 2 == 0) SnakeGreen else SnakeDark, maxR * (0.25f + t * 0.75f), segs[i])
    }
    val head = segs.last(); val headR = maxR * 1.35f
    drawCircle(SnakeGreen, headR, head)

    val prev = segs[segs.size - 2]
    val len = sqrt((head.x - prev.x).let { it * it } + (head.y - prev.y).let { it * it }).coerceAtLeast(0.01f)
    val nx = (head.x - prev.x) / len; val ny = (head.y - prev.y) / len
    val px = -ny; val py = nx

    listOf(-1f, 1f).forEach { side ->
        val ec = Offset(head.x + nx * headR * 0.35f + px * side * headR * 0.52f,
                        head.y + ny * headR * 0.35f + py * side * headR * 0.52f)
        drawCircle(Color.Yellow, headR * 0.27f, ec)
        drawCircle(Color(0xFF111111), headR * 0.13f, ec)
    }

    if (tonguePhase > 0.5f) {
        val tb = Offset(head.x + nx * headR * 1.15f, head.y + ny * headR * 1.15f)
        val tLen = headR * 1.5f; val forkW = headR * 0.45f
        val fork = Offset(tb.x + nx * tLen * 0.55f, tb.y + ny * tLen * 0.55f)
        val sw = 2.2f.dp.toPx()
        drawLine(Color.Red, tb, fork, sw, StrokeCap.Round)
        drawLine(Color.Red, fork, Offset(fork.x + nx * tLen * 0.45f - px * forkW, fork.y + ny * tLen * 0.45f - py * forkW), sw, StrokeCap.Round)
        drawLine(Color.Red, fork, Offset(fork.x + nx * tLen * 0.45f + px * forkW, fork.y + ny * tLen * 0.45f + py * forkW), sw, StrokeCap.Round)
    }
}

// ---------------------------------------------------------------------------
// 2+2 — Googly eyes
// ---------------------------------------------------------------------------

@Composable
fun GooglyEyesOverlay(onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { delay(4000); onDismiss() }

    val tr = rememberInfiniteTransition(label = "eyes")
    val angle by tr.animateFloat(0f, (2f * PI).toFloat(),
        infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "angle")

    EggBox(onDismiss) {
        Canvas(Modifier.fillMaxSize()) {
            val eyeR = size.width * 0.20f
            val lC = Offset(size.width * 0.30f, size.height * 0.54f)
            val rC = Offset(size.width * 0.70f, size.height * 0.54f)

            drawCircle(Color.White, eyeR, lC)
            drawCircle(Color.White, eyeR, rC)
            drawCircle(Color.DarkGray, eyeR, lC, style = Stroke(1.5.dp.toPx()))
            drawCircle(Color.DarkGray, eyeR, rC, style = Stroke(1.5.dp.toPx()))

            val dist = eyeR * 0.38f; val pupilR = eyeR * 0.40f
            // Pupils orbit opposite directions
            val lPupil = Offset(lC.x + cos(angle) * dist, lC.y + sin(angle) * dist)
            val rPupil = Offset(rC.x + cos(angle + PI.toFloat()) * dist, rC.y + sin(angle + PI.toFloat()) * dist)
            drawCircle(Color.Black, pupilR, lPupil)
            drawCircle(Color.Black, pupilR, rPupil)
            // Glint
            val glintR = pupilR * 0.28f
            drawCircle(Color.White, glintR, Offset(lPupil.x + pupilR * 0.28f, lPupil.y - pupilR * 0.28f))
            drawCircle(Color.White, glintR, Offset(rPupil.x + pupilR * 0.28f, rPupil.y - pupilR * 0.28f))
        }
        Text("PAIR OF TWOS!", color = Maize, fontSize = 13.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 22.dp))
        Text("tap to dismiss", color = Color.DarkGray, fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
    }
}

// ---------------------------------------------------------------------------
// 3+3 — Shooting stars
// ---------------------------------------------------------------------------

@Composable
fun ShootingStarsOverlay(onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { delay(4000); onDismiss() }

    // 6 stars, staggered Y and phase
    val stars = remember {
        listOf(0.20f, 0.35f, 0.50f, 0.62f, 0.28f, 0.45f)
            .mapIndexed { i, y -> StarShot(y, i / 6f) }
    }

    val tr = rememberInfiniteTransition(label = "stars")
    val t by tr.animateFloat(0f, 1f,
        infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "t")

    EggBox(onDismiss) {
        Canvas(Modifier.fillMaxSize()) {
            val starR = size.width * 0.038f
            stars.forEach { star ->
                val progress = ((star.phase + t) % 1.0f)
                val x = lerp(-starR * 3, size.width + starR * 3, progress)
                val y = star.normY * size.height
                val alpha = when {
                    progress < 0.1f -> progress / 0.1f
                    progress > 0.85f -> (1f - progress) / 0.15f
                    else -> 1f
                }
                // Trailing line
                drawLine(Gold.copy(alpha = alpha * 0.5f),
                    Offset(x - starR * 5, y), Offset(x, y),
                    starR * 0.6f, StrokeCap.Round)
                // 4-pointed sparkle
                drawSparkle(Offset(x, y), starR, Gold.copy(alpha = alpha))
            }
        }
        Text("LUCKY SIXES!", color = Gold, fontSize = 14.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 22.dp))
        Text("tap to dismiss", color = Color.DarkGray, fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
    }
}

// ---------------------------------------------------------------------------
// 4+4 — Spider drops down on a thread
// ---------------------------------------------------------------------------

@Composable
fun SpiderOverlay(onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { delay(4800); onDismiss() }

    var dropped by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(120); dropped = true }

    val dropY by animateFloatAsState(
        targetValue   = if (dropped) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 55f),
        label         = "drop"
    )

    EggBox(onDismiss) {
        Canvas(Modifier.fillMaxSize()) { drawSpider(dropY) }
        Text("EIGHTS!", color = Color(0xFFAA2222), fontSize = 15.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 22.dp))
        Text("tap to dismiss", color = Color.DarkGray, fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
    }
}

private fun DrawScope.drawSpider(dropY: Float) {
    val targetY = size.height * 0.56f
    val startY  = size.height * 0.04f
    val spiderY = startY + dropY * (targetY - startY)
    val spiderX = size.width / 2f
    val bodyR   = size.width * 0.115f
    val headR   = bodyR * 0.62f

    // Silk thread from top
    drawLine(Color.White.copy(alpha = 0.45f), Offset(spiderX, 0f), Offset(spiderX, spiderY - bodyR), 1.dp.toPx())

    // Legs (extend outward as spider drops)
    val legExtend = dropY.coerceIn(0f, 1f)
    drawSpiderLegs(Offset(spiderX, spiderY), bodyR, legExtend)

    // Body
    drawCircle(Color(0xFF1A1A1A), bodyR, Offset(spiderX, spiderY))
    // Abdomen pattern
    drawCircle(Color(0xFF2A2A2A), bodyR * 0.55f, Offset(spiderX, spiderY + bodyR * 0.15f))

    // Head
    val headCenter = Offset(spiderX, spiderY - bodyR - headR * 0.6f)
    drawCircle(Color(0xFF1A1A1A), headR, headCenter)

    // 8 red eyes on head (spider eyes!)
    val eyeR = headR * 0.18f
    val eyeOffsets = listOf(
        Offset(-headR * 0.50f, -headR * 0.10f), Offset(-headR * 0.22f, -headR * 0.28f),
        Offset( headR * 0.22f, -headR * 0.28f), Offset( headR * 0.50f, -headR * 0.10f),
        Offset(-headR * 0.44f,  headR * 0.14f), Offset(-headR * 0.16f,  headR * 0.26f),
        Offset( headR * 0.16f,  headR * 0.26f), Offset( headR * 0.44f,  headR * 0.14f),
    )
    eyeOffsets.forEach { off ->
        drawCircle(Color.Red, eyeR, Offset(headCenter.x + off.x, headCenter.y + off.y))
    }
}

private fun DrawScope.drawSpiderLegs(body: Offset, bodyR: Float, extend: Float) {
    // 4 legs each side, spread at angles
    val legAngles = listOf(35f, 60f, 120f, 145f, 215f, 240f, 300f, 325f)
    val upperLen  = bodyR * 1.6f * extend
    val lowerLen  = bodyR * 1.3f * extend
    val sw        = 1.8f.dp.toPx()

    legAngles.forEach { deg ->
        val rad  = deg * PI.toFloat() / 180f
        val knee = Offset(body.x + cos(rad) * upperLen, body.y + sin(rad) * upperLen)
        // Foot droops slightly downward from knee
        val footRad = (deg + if (deg < 180f) 35f else -35f) * PI.toFloat() / 180f
        val foot = Offset(knee.x + cos(footRad) * lowerLen, knee.y + sin(footRad) * lowerLen + bodyR * 0.2f * extend)
        drawLine(Color(0xFF444444), body, knee, sw, StrokeCap.Round)
        drawLine(Color(0xFF444444), knee, foot, sw, StrokeCap.Round)
    }
}

// ---------------------------------------------------------------------------
// 5+5 — Fireworks
// ---------------------------------------------------------------------------

@Composable
fun FireworksOverlay(onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { delay(4500); onDismiss() }

    // 3 burst origins × 10 particles each, alternating Maize/Blue
    val particles = remember {
        listOf(Pair(0.50f, 0.44f), Pair(0.28f, 0.60f), Pair(0.72f, 0.60f))
            .flatMap { (ox, oy) ->
                (0 until 10).map { i ->
                    FwParticle(ox, oy, i * 36f, if (i % 2 == 0) Maize else Color(0xFF4499FF))
                }
            }
    }

    val tr = rememberInfiniteTransition(label = "fw")
    val t by tr.animateFloat(0f, 1f,
        infiniteRepeatable(tween(1500, easing = FastOutLinearInEasing), RepeatMode.Restart), label = "t")

    EggBox(onDismiss) {
        Canvas(Modifier.fillMaxSize()) {
            val maxDist = size.width * 0.34f
            particles.forEach { p ->
                val dist  = t * maxDist
                val alpha = (1f - t * t).coerceIn(0f, 1f)
                val rad   = p.angle * PI.toFloat() / 180f
                val pos   = Offset(p.originX * size.width + cos(rad) * dist,
                                   p.originY * size.height + sin(rad) * dist)
                drawCircle(p.color.copy(alpha = alpha), size.width * 0.028f, pos)
            }
        }
        Text("HIGH FIVES!", color = Maize, fontSize = 15.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 22.dp))
        Text("tap to dismiss", color = Color.DarkGray, fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
    }
}

// ---------------------------------------------------------------------------
// 6+6 — Jackpot / Boxcars
// ---------------------------------------------------------------------------

@Composable
fun JackpotOverlay(onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { delay(5000); onDismiss() }

    val coins = remember {
        List(12) { RainCoin(Random.nextFloat(), Random.nextFloat(), 0.7f + Random.nextFloat() * 0.6f) }
    }

    val tr = rememberInfiniteTransition(label = "jackpot")
    val t by tr.animateFloat(0f, 1f,
        infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "t")
    // Pulse for the title text
    val pulse by tr.animateFloat(0.88f, 1.12f,
        infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "pulse")

    EggBox(onDismiss) {
        Canvas(Modifier.fillMaxSize()) {
            val baseR = size.width * 0.055f
            coins.forEach { coin ->
                val y = ((coin.phase + t) % 1.15f) * size.height * 1.15f - baseR * 2
                val r = baseR * coin.scale
                val x = coin.normX * size.width
                drawCircle(Gold, r, Offset(x, y))
                drawCircle(Color(0xFFB8860B), r, Offset(x, y), style = Stroke(r * 0.22f))
            }
            // Background sparkles
            listOf(0.18f to 0.22f, 0.82f to 0.28f, 0.12f to 0.70f, 0.88f to 0.65f,
                   0.50f to 0.18f, 0.35f to 0.82f, 0.65f to 0.78f).forEach { (nx, ny) ->
                drawSparkle(Offset(nx * size.width, ny * size.height), size.width * 0.025f,
                    Gold.copy(alpha = 0.6f))
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(18.dp))
            Text("BOXCARS!", color = Gold, fontSize = (18f * pulse).sp)
            Text("JACKPOT!", color = Maize, fontSize = 12.sp)
            Spacer(Modifier.height(80.dp))
            Text("tap to dismiss", color = Color.DarkGray, fontSize = 9.sp)
        }
    }
}

// ---------------------------------------------------------------------------
// Shared overlay container
// ---------------------------------------------------------------------------

@Composable
private fun EggBox(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.93f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null, onClick = onDismiss
            ),
        content = content
    )
}

// ---------------------------------------------------------------------------
// Drawing helpers
// ---------------------------------------------------------------------------

/** 4-pointed sparkle star */
private fun DrawScope.drawSparkle(center: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x,           center.y - r)
        lineTo(center.x + r * 0.22f, center.y - r * 0.22f)
        lineTo(center.x + r,       center.y)
        lineTo(center.x + r * 0.22f, center.y + r * 0.22f)
        lineTo(center.x,           center.y + r)
        lineTo(center.x - r * 0.22f, center.y + r * 0.22f)
        lineTo(center.x - r,       center.y)
        lineTo(center.x - r * 0.22f, center.y - r * 0.22f)
        close()
    }
    drawPath(path, color)
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

// ---------------------------------------------------------------------------
// Pip positions for each face value
// ---------------------------------------------------------------------------

private fun DrawScope.drawPips(value: Int, color: Color) {
    val pad = size.width * 0.22f
    val cx  = size.width  / 2f
    val cy  = size.height / 2f
    val r   = size.width  * 0.105f

    val positions: List<Offset> = when (value) {
        1 -> listOf(Offset(cx, cy))
        2 -> listOf(Offset(size.width - pad, pad), Offset(pad, size.height - pad))
        3 -> listOf(Offset(size.width - pad, pad), Offset(cx, cy), Offset(pad, size.height - pad))
        4 -> listOf(Offset(pad, pad), Offset(size.width - pad, pad),
                    Offset(pad, size.height - pad), Offset(size.width - pad, size.height - pad))
        5 -> listOf(Offset(pad, pad), Offset(size.width - pad, pad), Offset(cx, cy),
                    Offset(pad, size.height - pad), Offset(size.width - pad, size.height - pad))
        6 -> listOf(Offset(pad, pad), Offset(size.width - pad, pad),
                    Offset(pad, cy), Offset(size.width - pad, cy),
                    Offset(pad, size.height - pad), Offset(size.width - pad, size.height - pad))
        else -> emptyList()
    }
    positions.forEach { drawCircle(color = color, radius = r, center = it) }
}
