package com.recall.app.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class NavTab(val route: String, val label: String, val icon: ImageVector)

val LiquidBarHeight = 66.dp
private val LensWidth = 104.dp
private val LensHeight = 88.dp

/**
 * iOS-style "liquid glass" tab bar.
 *
 * - The bar is frosted glass: the screen behind it ([backdrop]) is redrawn inside the bar,
 *   blurred (Android 12+) and tinted, with a bright rim.
 * - Tap a tab: the selection pill slides over with a springy, slightly stretchy motion.
 * - Touch and hold (or press and slide): a glass lens appears under your finger, magnifying
 *   the icons and the content beneath it. Slide to any tab and let go to switch.
 */
@Composable
fun LiquidTabBar(
    tabs: List<NavTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: GraphicsLayer,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val barLayer = rememberGraphicsLayer()

    var barOrigin by remember { mutableStateOf(Offset.Zero) }
    var barWidthPx by remember { mutableStateOf(0f) }
    val barHeightPx = with(density) { LiquidBarHeight.toPx() }
    val lensWPx = with(density) { LensWidth.toPx() }
    val lensHPx = with(density) { LensHeight.toPx() }

    // Fractional tab position of the selection pill, animated with a spring.
    val indicator = remember { Animatable(selected.coerceAtLeast(0).toFloat()) }
    LaunchedEffect(selected) {
        if (selected >= 0) indicator.animateTo(selected.toFloat(), spring(dampingRatio = 0.68f, stiffness = 420f))
    }
    val lensX = remember { Animatable(0f) }
    val lensScale = remember { Animatable(0f) }
    var hover by remember { mutableIntStateOf(selected) }

    val accent = if (dark) Color(0xFF4DA3FF) else MaterialTheme.colorScheme.primary
    val idle = if (dark) Color(0xFFF2F2F5) else Color(0xFF1C1C1E)
    val tint = if (Build.VERSION.SDK_INT >= 31) {
        if (dark) Color(0xFF26262B).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.55f)
    } else {
        // No real-time blur before Android 12: use a more opaque frost instead.
        if (dark) Color(0xFF26262B).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.92f)
    }
    val pillColor = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
    val rim = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = if (dark) 0.28f else 0.9f), Color.White.copy(alpha = if (dark) 0.06f else 0.35f)),
    )
    val pill = RoundedCornerShape(percent = 50)

    fun slotOf(x: Float): Int {
        if (barWidthPx <= 0f) return selected.coerceAtLeast(0)
        return ((x / barWidthPx) * tabs.size).toInt().coerceIn(0, tabs.lastIndex)
    }
    fun centerOf(i: Int): Float = (i + 0.5f) * barWidthPx / tabs.size

    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = 8.dp, top = 12.dp),
    ) {
        // ---------------- The glass bar ----------------
        Box(
            Modifier
                .fillMaxWidth()
                .height(LiquidBarHeight)
                .onGloballyPositioned {
                    barOrigin = it.positionInRoot()
                    barWidthPx = it.size.width.toFloat()
                }
                .shadow(10.dp, pill, clip = false, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
                .drawWithContent {
                    barLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(barLayer)
                }
                .pointerInput(tabs.size) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val slop = viewConfiguration.touchSlop
                        var x = down.position.x
                        // Phase 1: tap, or hold/slide to bring up the lens.
                        var released = false
                        var startLens = false
                        val timedOut = withTimeoutOrNull(170L) {
                            while (true) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull { it.id == down.id } ?: run { released = true; return@withTimeoutOrNull }
                                x = c.position.x
                                if (!c.pressed) {
                                    released = true
                                    return@withTimeoutOrNull
                                }
                                if (abs(c.position.x - down.position.x) > slop) {
                                    startLens = true
                                    return@withTimeoutOrNull
                                }
                            }
                        } == null
                        if (released) {
                            onSelect(slotOf(x))
                            return@awaitEachGesture
                        }
                        if (timedOut || startLens) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            hover = slotOf(x)
                            scope.launch { lensX.snapTo(x.coerceIn(0f, barWidthPx)) }
                            scope.launch { lensScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 520f)) }
                        }
                        // Phase 2: the lens follows the finger until release.
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            c.consume()
                            x = c.position.x.coerceIn(0f, barWidthPx)
                            val target = x
                            scope.launch { lensX.animateTo(target, spring(dampingRatio = 0.9f, stiffness = 1600f)) }
                            val h = slotOf(x)
                            if (h != hover) {
                                hover = h
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        val chosen = slotOf(x)
                        onSelect(chosen)
                        scope.launch { lensX.animateTo(centerOf(chosen), spring(dampingRatio = 0.75f, stiffness = 500f)) }
                        scope.launch { lensScale.animateTo(0f, spring(dampingRatio = 1f, stiffness = 380f)) }
                    }
                },
        ) {
            // 1. Frosted backdrop: the screen behind the bar, blurred.
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= 31) {
                            renderEffect = BlurEffect(24.dp.toPx(), 24.dp.toPx(), TileMode.Clamp)
                        }
                        shape = pill
                        clip = true
                    }
                    .drawBehind {
                        translate(-barOrigin.x, -barOrigin.y) { drawLayer(backdrop) }
                    },
            )
            // 2. Tint and specular rim.
            Box(
                Modifier
                    .matchParentSize()
                    .background(tint, pill)
                    .border(1.dp, rim, pill),
            )
            // 3. Selection pill: slides between tabs and stretches with speed.
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        if (tabs.isEmpty() || selected < 0) return@drawBehind
                        val slotW = size.width / tabs.size
                        val stretch = 1f + (abs(indicator.velocity) / 18f).coerceAtMost(0.4f)
                        val inset = 5.dp.toPx()
                        val w = (slotW - inset * 2) * stretch
                        val h = size.height - inset * 2
                        val cx = (indicator.value + 0.5f) * slotW
                        val alpha = (1f - lensScale.value).coerceIn(0f, 1f)
                        drawRoundRect(
                            color = pillColor.copy(alpha = pillColor.alpha * alpha),
                            topLeft = Offset(cx - w / 2f, inset),
                            size = Size(w, h),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f),
                        )
                    },
            )
            // 4. Icons and labels.
            Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.SpaceEvenly) {
                tabs.forEachIndexed { i, tab ->
                    val isSel = i == selected
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                role = Role.Tab
                                this.selected = isSel
                                contentDescription = tab.label
                                onClick(label = tab.label) { onSelect(i); true }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(tab.icon, contentDescription = null, tint = if (isSel) accent else idle, modifier = Modifier.size(24.dp))
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSel) accent else idle,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // ---------------- The magnifying glass lens ----------------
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
                        scaleX = lensScale.value
                        scaleY = lensScale.value
                        alpha = lensScale.value.coerceIn(0f, 1f)
                    }
                    .drawBehind {
                        val oval = Path().apply { addOval(Rect(Offset.Zero, size)) }
                        val c = center
                        clipPath(oval) {
                            drawRect(if (dark) Color(0xFF1A1A1E) else Color(0xFFF4F4F6))
                            scale(1.28f, pivot = c) {
                                // Point under the lens centre, in screen and in bar coordinates.
                                translate(c.x - (barOrigin.x + lensX.value), c.y - (barOrigin.y + barHeightPx / 2f)) {
                                    drawLayer(backdrop)
                                }
                                translate(c.x - lensX.value, c.y - barHeightPx / 2f) {
                                    drawLayer(barLayer)
                                }
                            }
                            // Glassy sheen: bright top, soft bottom reflection.
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.White.copy(alpha = 0.22f),
                                    0.45f to Color.Transparent,
                                    1f to Color.White.copy(alpha = 0.10f),
                                ),
                            )
                        }
                        // Chromatic, refractive rim like iOS liquid glass.
                        drawOval(
                            brush = Brush.sweepGradient(
                                listOf(
                                    Color(0xFFFF6AD5), Color(0xFF7AA7FF), Color(0xFF62E6FF),
                                    Color.White, Color(0xFFFFC86A), Color(0xFFFF6AD5),
                                ),
                                center = c,
                            ),
                            style = Stroke(width = 2.5.dp.toPx()),
                            alpha = 0.85f,
                        )
                        val inset = 3.dp.toPx()
                        drawOval(
                            color = Color.White.copy(alpha = 0.35f),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    },
            )
        }
    }
}
