package com.recall.app.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min

/*
 * RECALL "liquid glass" — an Android take on Apple's iOS 26 material.
 *
 * Every glass surface redraws the screen behind it (the shared backdrop layer recorded in
 * RecallRoot) and then:
 *   Android 13+  blur + vibrancy + real edge refraction and chromatic fringing (AGSL shader)
 *   Android 12   blur + vibrancy
 *   older        an opaque frost, so text always stays readable
 * On top of that come a light tint, a soft top sheen and a specular rim.
 */

/** Colours for glass surfaces and the content placed on them, light and dark. */
data class GlassColors(
    val dark: Boolean,
    val tint: Color,
    val content: Color,
    val secondary: Color,
    val accent: Color,
    val selection: Color,
    val rimLight: Color,
    val rimShade: Color,
    val sheen: Color,
    val shadow: Color,
    val lensFill: Color,
)

@Composable
fun glassColors(): GlassColors {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val live = Build.VERSION.SDK_INT >= 31
    return if (dark) {
        GlassColors(
            dark = true,
            tint = Color(0xFF2A2A2E).copy(alpha = if (live) 0.52f else 0.95f),
            content = Color(0xFFF5F5F7),
            secondary = Color(0xFFAEAEB2),
            accent = Color(0xFF5EA8FF),
            selection = Color.White.copy(alpha = 0.13f),
            rimLight = Color.White.copy(alpha = 0.34f),
            rimShade = Color.White.copy(alpha = 0.10f),
            sheen = Color.White.copy(alpha = 0.07f),
            shadow = Color.Black.copy(alpha = 0.55f),
            lensFill = Color(0xFF16161A),
        )
    } else {
        GlassColors(
            dark = false,
            tint = Color(0xFFF4F4F6).copy(alpha = if (live) 0.60f else 0.96f),
            content = Color(0xFF1C1C1E),
            secondary = Color(0xFF6C6C70),
            accent = scheme.primary,
            selection = Color.Black.copy(alpha = 0.075f),
            rimLight = Color.White.copy(alpha = 0.95f),
            rimShade = Color.White.copy(alpha = 0.45f),
            sheen = Color.White.copy(alpha = 0.30f),
            shadow = Color.Black.copy(alpha = 0.16f),
            lensFill = Color(0xFFF7F7F9),
        )
    }
}

/**
 * The material's optics. [blur] frosts the backdrop, [bezel] is how far in from the edge light
 * bends, [bend] how far it bends at the very rim, [chroma] the colour split at the rim.
 * Holds its own shader, so each surface remembers one.
 */
class GlassEffect internal constructor(
    private val shader: Any?,
    private val corner: Dp?,
    private val blur: Dp,
    private val bezel: Dp,
    private val bend: Dp,
    private val chroma: Dp,
    private val saturation: Float,
) {
    fun build(size: Size, density: Density): RenderEffect? {
        if (size.width < 1f || size.height < 1f) return null
        val blurPx: Float
        val radius: Float
        val bezelPx: Float
        val bendPx: Float
        val chromaPx: Float
        with(density) {
            blurPx = blur.toPx()
            radius = corner?.toPx()?.coerceAtMost(min(size.width, size.height) / 2f) ?: (min(size.width, size.height) / 2f)
            bezelPx = bezel.toPx().coerceAtMost(min(size.width, size.height) / 2f)
            bendPx = bend.toPx()
            chromaPx = chroma.toPx()
        }
        if (Build.VERSION.SDK_INT >= 33 && shader != null && bendPx > 0f) {
            Api33.effect(shader as RuntimeShader, size, radius, bezelPx, bendPx, chromaPx, blurPx, saturation)?.let { return it }
        }
        if (Build.VERSION.SDK_INT >= 31) return Api31.effect(blurPx, saturation)
        return null
    }
}

@Composable
fun rememberGlassEffect(
    corner: Dp? = null,
    blur: Dp = 14.dp,
    bezel: Dp = 16.dp,
    bend: Dp = 9.dp,
    chroma: Dp = 0.8.dp,
    saturation: Float = 1.8f,
): GlassEffect = remember(corner, blur, bezel, bend, chroma, saturation) {
    GlassEffect(
        shader = if (Build.VERSION.SDK_INT >= 33) Api33.create() else null,
        corner = corner, blur = blur, bezel = bezel, bend = bend, chroma = chroma, saturation = saturation,
    )
}

/** Clips to [shape] and runs the glass optics over whatever this layer draws. */
fun Modifier.glassLayer(effect: GlassEffect, shape: Shape): Modifier = graphicsLayer {
    renderEffect = effect.build(size, this)
    this.shape = shape
    clip = true
}

/** Tint, top sheen and the bright specular rim (lit from the top left, like iOS). */
fun Modifier.glassSurface(colors: GlassColors, corner: Dp? = null): Modifier = drawBehind {
    val r = corner?.toPx()?.coerceAtMost(min(size.width, size.height) / 2f) ?: (min(size.width, size.height) / 2f)
    val cr = CornerRadius(r, r)
    drawRoundRect(colors.tint, cornerRadius = cr)
    drawRoundRect(
        Brush.verticalGradient(0f to colors.sheen, 0.55f to Color.Transparent),
        cornerRadius = cr,
    )
    val w = 1.dp.toPx()
    drawRoundRect(
        brush = Brush.linearGradient(
            0f to colors.rimLight,
            0.42f to colors.rimShade.copy(alpha = colors.rimShade.alpha * 0.35f),
            0.62f to colors.rimShade.copy(alpha = colors.rimShade.alpha * 0.35f),
            1f to colors.rimShade,
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        topLeft = Offset(w / 2f, w / 2f),
        size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(r - w / 2f, r - w / 2f),
        style = Stroke(w),
    )
}

/**
 * A free-standing glass surface (the "Up next" pill, the + button).
 * [pressed] gives the soft squash iOS glass has under a finger.
 */
@Composable
fun GlassContainer(
    backdrop: GraphicsLayer,
    modifier: Modifier = Modifier,
    corner: Dp? = null,
    pressed: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = glassColors()
    val shape = if (corner == null) RoundedCornerShape(percent = 50) else RoundedCornerShape(corner)
    val effect = rememberGlassEffect(corner = corner)
    var origin by remember { mutableStateOf(Offset.Zero) }
    val squash by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "glassPress",
    )
    Box(
        modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer {
                scaleX = squash
                scaleY = squash
            }
            .shadow(14.dp, shape, clip = false, ambientColor = colors.shadow, spotColor = colors.shadow),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .glassLayer(effect, shape)
                .drawBehind { translate(-origin.x, -origin.y) { drawLayer(backdrop) } },
        )
        Box(Modifier.matchParentSize().glassSurface(colors, corner))
        content()
    }
}

// ---------------------------------------------------------------------------------------------

@RequiresApi(31)
private object Api31 {
    fun effect(blurPx: Float, saturation: Float): RenderEffect? = try {
        frost(blurPx, saturation)?.asComposeRenderEffect()
    } catch (t: Throwable) {
        null
    }

    fun frost(blurPx: Float, saturation: Float): android.graphics.RenderEffect? {
        val blur = if (blurPx > 0f) android.graphics.RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP) else null
        if (saturation == 1f) return blur
        val filter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })
        return if (blur != null) {
            android.graphics.RenderEffect.createColorFilterEffect(filter, blur)
        } else {
            android.graphics.RenderEffect.createColorFilterEffect(filter)
        }
    }
}

@RequiresApi(33)
private object Api33 {
    fun create(): RuntimeShader? = try {
        RuntimeShader(REFRACTION)
    } catch (t: Throwable) {
        null // never let a GPU/driver quirk crash the app: fall back to plain frost
    }

    fun effect(
        shader: RuntimeShader,
        size: Size,
        radius: Float,
        bezel: Float,
        bend: Float,
        chroma: Float,
        blurPx: Float,
        saturation: Float,
    ): RenderEffect? = try {
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("bezel", bezel.coerceAtLeast(1f))
        shader.setFloatUniform("bend", bend)
        shader.setFloatUniform("chroma", chroma.coerceAtMost(bend * 0.5f))
        val refraction = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
        val frost = Api31.frost(blurPx, saturation)
        val chained = if (frost != null) android.graphics.RenderEffect.createChainEffect(refraction, frost) else refraction
        chained.asComposeRenderEffect()
    } catch (t: Throwable) {
        null
    }

    /**
     * Edge refraction for a rounded rectangle / capsule. Deep inside, light passes straight
     * through; within [bezel] of the rim it bends inward along a dome profile (like the
     * rounded edge of a thick glass slab), and red / blue split slightly for the prismatic rim.
     */
    private const val REFRACTION = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float bezel;
uniform float bend;
uniform float chroma;

float sdRound(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    float2 hs = size * 0.5;
    float2 p = coord - hs;
    float d = sdRound(p, hs, radius);
    float t = clamp(1.0 + d / bezel, 0.0, 1.0);
    if (t <= 0.0) {
        return content.eval(coord);
    }
    float2 g = float2(
        sdRound(p + float2(1.0, 0.0), hs, radius) - sdRound(p - float2(1.0, 0.0), hs, radius),
        sdRound(p + float2(0.0, 1.0), hs, radius) - sdRound(p - float2(0.0, 1.0), hs, radius));
    float gl = length(g);
    float2 n = float2(0.0);
    if (gl > 0.0001) {
        n = g / gl;
    }
    float k = 1.0 - sqrt(max(1.0 - t * t, 0.0));
    float2 base = coord - n * (bend * k);
    float2 co = n * (chroma * k);
    half4 mid = content.eval(base);
    half rr = content.eval(base - co).r;
    half bb = content.eval(base + co).b;
    return half4(rr, mid.g, bb, mid.a);
}
"""
}
