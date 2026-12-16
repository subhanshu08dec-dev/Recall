package com.recall.app.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class NavTab(val route: String, val label: String, val icon: ImageVector)

/** Height of the glass tab bar; the + button beside it is a circle of the same size. */
val LiquidBarHeight = 62.dp
private val LensWidth = 96.dp
private val LensHeight = 72.dp
private const val Magnify = 1.18f

/**
 * iOS 26-style liquid glass tab bar.
 *
 * - Glass: the screen behind is blurred, made more vivid and bent at the rim (Android 13+).
 * - Tap: a glass droplet lifts off the current tab, glides to the new one and settles into
 *   the selection capsule.
 * - Touch and hold, or press and slide: a magnifying lens follows the finger, stretching with
 *   speed like liquid; a soft tick plays on each tab. Let go to switch.
 */
@Composable
fun LiquidTabBar(
    tabs: List<NavTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: GraphicsLayer,
    modifier: Modifier = Modifier,
) {
    val colors = glassColors()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val iconsLayer = rememberGraphicsLayer()
    val barEffect = rememberGlassEffect()
    val lensEffect = rememberGlassEffect(blur = 0.dp, bezel = 22.dp, bend = 14.dp, chroma = 4.dp, saturation = 1.15f)

    // The gesture handler outlives recompositions, so always read the latest values.
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)

    var barOrigin by remember { mutableStateOf(Offset.Zero) }
    var barWidthPx by remember { mutableStateOf(0f) }
    val barHeightPx = with(density) { LiquidBarHeight.toPx() }
    val lensWPx = with(density) { LensWidth.toPx() }
    val lensHPx = with(density) { LensHeight.toPx() }

    // Fractional tab position of the selection capsule.
    val indicator = remember { Animatable(selected.coerceAtLeast(0).toFloat()) }
    LaunchedEffect(selected) {
        if (selected >= 0) indicator.animateTo(selected.toFloat(), spring(dampingRatio = 0.72f, stiffness = 380f))
    }
    val lensX = remember { Animatable(0f) }
    val lensScale = remember { Animatable(0f) }
    val press = remember { Animatable(0f) }
    var hover by remember { mutableIntStateOf(selected) }
    var dropletJob by remember { mutableStateOf<Job?>(null) }
    val pill = RoundedCornerShape(percent = 50)

    // ---- Liquid body physics ----
    // A damped spring integrated every frame. It is pulled towards the lens speed (stretch
    // while moving). Stop suddenly and it overshoots past zero: the drop squashes, then
    // springs back a couple of times — the "real wobble" of iOS liquid glass.
    var jelly by remember { mutableFloatStateOf(0f) }
    val jellyVel = remember { floatArrayOf(0f) }
    fun wobble(kick: Float) { jellyVel[0] += kick * 40f }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            // Sleep (no frames, no battery) while the lens is hidden and at rest.
            snapshotFlow { lensScale.value > 0.001f || abs(jelly) > 0.0005f || abs(jellyVel[0]) > 0.001f }.first { it }
            withFrameNanos { now ->
                val dt = if (last == 0L) 1f / 60f else ((now - last) / 1e9f).coerceIn(0.001f, 0.05f)
                last = now
                val speed = abs(lensX.velocity) / with(density) { 1000.dp.toPx() } // ~1 at a fast flick
                val target = (speed * 0.22f).coerceAtMost(0.24f)
                val k = 420f   // stiffness
                val c = 13f    // damping (under-damped → visible wobble)
                val acc = -k * (jelly - target) - c * jellyVel[0]
                jellyVel[0] += acc * dt
                jelly = (jelly + jellyVel[0] * dt).coerceIn(-0.22f, 0.3f)
            }
            if (lensScale.value <= 0.001f && abs(jelly) < 0.0005f) last = 0L
        }
    }

    fun slotOf(x: Float): Int {
        if (barWidthPx <= 0f || tabs.isEmpty()) return currentSelected.coerceAtLeast(0)
        return ((x / barWidthPx) * tabs.size).toInt().coerceIn(0, tabs.lastIndex)
    }
    fun centerOf(i: Int): Float = (i + 0.5f) * barWidthPx / tabs.size.coerceAtLeast(1)

    /** Release: the lens settles onto [target] and shrinks down into the selection capsule. */
    suspend fun settle(target: Int) {
        coroutineScope {
            launch { lensX.animateTo(centerOf(target), spring(dampingRatio = 0.72f, stiffness = 380f)) }
            launch { press.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 380f)) }
            delay(90)
            lensScale.animateTo(0f, spring(dampingRatio = 0.9f, stiffness = 300f))
        }
    }

    /** Tap: the selection lifts into a glass drop, flows to the new tab and sinks back in. */
    fun glideTo(target: Int) {
        val from = currentSelected
        currentOnSelect(target)
        if (barWidthPx <= 0f) return
        dropletJob?.cancel()
        dropletJob = scope.launch {
            lensX.snapTo(centerOf(if (from in tabs.indices) from else target))
            launch { lensScale.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 700f)) }
            launch { press.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 600f)) }
            if (from != target && from in tabs.indices) {
                lensX.animateTo(centerOf(target), spring(dampingRatio = 0.68f, stiffness = 260f))
            } else {
                wobble(0.12f)
                delay(160)
            }
            settle(target)
        }
    }

    Box(modifier.height(LiquidBarHeight)) {
        // ---------------- The glass bar ----------------
        Box(
            Modifier
                .matchParentSize()
                .onGloballyPositioned {
                    barOrigin = it.positionInRoot()
                    barWidthPx = it.size.width.toFloat()
                }
                .graphicsLayer {
                    // iOS glass swells slightly while it is being pressed.
                    // Like iOS: under a held finger the bar gets a little shorter and bulges
                    // taller, as if the liquid were being squeezed towards the bubble.
                    val p = press.value
                    scaleX = 1f - 0.035f * p
                    scaleY = 1f + 0.07f * p
                }
                .shadow(16.dp, pill, clip = false, ambientColor = colors.shadow, spotColor = colors.shadow)
                .pointerInput(tabs.size) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val slop = viewConfiguration.touchSlop
                        var x = down.position.x
                        var released = false
                        var startLens = false
                        // Phase 1: a quick tap, or hold / slide to bring up the lens.
                        val timedOut = withTimeoutOrNull(170L) {
                            while (true) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull { it.id == down.id }
                                if (c == null || !c.pressed) {
                                    released = true
                                    return@withTimeoutOrNull
                                }
                                x = c.position.x
                                if (abs(c.position.x - down.position.x) > slop) {
                                    startLens = true
                                    return@withTimeoutOrNull
                                }
                            }
                        } == null
                        if (released) {
                            glideTo(slotOf(x))
                            return@awaitEachGesture
                        }
                        if (!timedOut && !startLens) return@awaitEachGesture

                        dropletJob?.cancel()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        hover = slotOf(x)
                        scope.launch { lensX.snapTo(x.coerceIn(0f, barWidthPx)) }
                        scope.launch { lensScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 520f)) }
                        scope.launch { press.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 500f)) }

                        // Phase 2: the lens follows the finger until release.
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            c.consume()
                            x = c.position.x.coerceIn(0f, barWidthPx)
                            val target = x
                            scope.launch { lensX.animateTo(target, spring(dampingRatio = 0.75f, stiffness = 520f)) }
                            val h = slotOf(x)
                            if (h != hover) {
                                hover = h
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        val chosen = slotOf(x)
                        currentOnSelect(chosen)
                        dropletJob = scope.launch { settle(chosen) }
                    }
                },
        ) {
            // 1. The screen behind the bar, through the glass.
            Box(
                Modifier
                    .matchParentSize()
                    .glassLayer(barEffect, pill)
                    .drawBehind { translate(-barOrigin.x, -barOrigin.y) { drawLayer(backdrop) } },
            )
            // 2. Tint, sheen and rim.
            Box(Modifier.matchParentSize().glassSurface(colors))
            // 3. Selection capsule: glides between tabs and stretches with speed.
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        if (tabs.isEmpty() || selected < 0) return@drawBehind
                        val slotW = size.width / tabs.size
                        val stretch = 1f + (abs(indicator.velocity) / 16f).coerceAtMost(0.35f)
                        val inset = 4.dp.toPx()
                        val w = (slotW - inset * 0.5f) * stretch
                        val h = size.height - inset * 2
                        val cx = (indicator.value + 0.5f) * slotW
                        val left = (cx - w / 2f).coerceIn(inset, size.width - inset - w.coerceAtMost(size.width - inset * 2))
                        val fade = (1f - lensScale.value * 2.5f).coerceIn(0f, 1f)
                        drawRoundRect(
                            color = colors.selection.copy(alpha = colors.selection.alpha * fade),
                            topLeft = Offset(left, inset),
                            size = Size(w.coerceAtMost(size.width - inset * 2), h),
                            cornerRadius = CornerRadius(h / 2f, h / 2f),
                        )
                    },
            )
            // 4. Icons and labels (also recorded, so the lens can magnify them).
            Row(
                Modifier
                    .matchParentSize()
                    .drawWithContent {
                        iconsLayer.record { this@drawWithContent.drawContent() }
                        drawLayer(iconsLayer)
                    },
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                tabs.forEachIndexed { i, tab ->
                    val isSel = i == selected
                    val tint = if (isSel) colors.accent else colors.content
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                role = Role.Tab
                                this.selected = isSel
                                contentDescription = tab.label
                                onClick(label = tab.label) { glideTo(i); true }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(25.dp))
                        Spacer(Modifier.height(1.dp))
                        Text(
                            tab.label,
                            style = TextStyle(fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
                            color = tint,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        // ---------------- The magnifying lens / droplet ----------------
        if (lensScale.value > 0.01f) {
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (lensX.value - lensWPx / 2f).roundToInt(),
                            ((barHeightPx - lensHPx) / 2f).roundToInt(),
                        )
                    }
                    .size(LensWidth, LensHeight)
                    .graphicsLayer {
                        // Liquid body: stretch along the motion, thin across it (volume kept),
                        // and the wobble overshoots into a squash after a sudden stop.
                        val s = lensScale.value
                        val j = jelly
                        // Shrinking ends at the size of the selection capsule, so the drop
                        // visibly turns into it instead of vanishing.
                        val rest = 0.62f + 0.38f * s
                        scaleX = rest * (1f + j)
                        scaleY = rest / (1f + j * 0.9f)
                        alpha = (s * 3f).coerceIn(0f, 1f)
                    }
                    .shadow(12.dp, pill, clip = false, ambientColor = colors.shadow, spotColor = colors.shadow)
                    .glassLayer(lensEffect, pill)
                    .drawBehind {
                        val c = center
                        drawRect(colors.lensFill)
                        // The layer is scaled by the bubble size; undo that so the view inside is
                        // always exactly aligned, growing from 1x to the full magnification.
                        val s = lensScale.value.coerceAtLeast(0.05f)
                        val inner = (1f + (Magnify - 1f) * s) / (0.62f + 0.38f * s)
                        scale(inner, pivot = c) {
                            // Point under the lens centre, in screen and in bar coordinates.
                            translate(c.x - (barOrigin.x + lensX.value), c.y - (barOrigin.y + barHeightPx / 2f)) {
                                drawLayer(backdrop)
                            }
                            translate(c.x - lensX.value, c.y - barHeightPx / 2f) {
                                drawLayer(iconsLayer)
                            }
                        }
                        // A whisper of tint and a bright top reflection, like clear glass.
                        drawRect(colors.tint.copy(alpha = if (colors.dark) 0.04f else 0.08f))
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.White.copy(alpha = if (colors.dark) 0.16f else 0.30f),
                                0.4f to Color.Transparent,
                                0.85f to Color.Transparent,
                                1f to Color.White.copy(alpha = 0.12f),
                            ),
                        )
                        // Prismatic rim. On Android 13+ the shader already splits colour at
                        // the edge, so this stays faint there; older phones rely on it.
                        val rimAlpha = if (Build.VERSION.SDK_INT >= 33) 0.3f else 0.6f
                        val stroke = 2.dp.toPx()
                        drawRoundRect(
                            brush = Brush.sweepGradient(
                                listOf(
                                    Color(0xFFFF6AD5), Color(0xFF7AA7FF), Color(0xFF62E6FF),
                                    Color.White, Color(0xFFFFC86A), Color(0xFFFF6AD5),
                                ),
                                center = c,
                            ),
                            topLeft = Offset(stroke / 2f, stroke / 2f),
                            size = Size(size.width - stroke, size.height - stroke),
                            cornerRadius = CornerRadius((size.height - stroke) / 2f, (size.height - stroke) / 2f),
                            style = Stroke(stroke),
                            alpha = rimAlpha,
                        )
                    },
            )
        }
    }
}
