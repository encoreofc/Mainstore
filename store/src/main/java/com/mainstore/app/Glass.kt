package com.mainstore.app

import android.graphics.BlurMaskFilter
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.*
import android.graphics.Paint as PlatformPaint
import android.graphics.Path as PlatformPath
import android.graphics.RenderEffect as PlatformEffect

/** The page content, recorded so that glass above it can bend it. */
class GlassSource(val layer: GraphicsLayer) { var origin by mutableStateOf(Offset.Zero) }

@Composable
fun rememberGlassSource(): GlassSource { val layer = rememberGraphicsLayer(); return remember(layer) { GlassSource(layer) } }

fun Modifier.glassSource(source: GlassSource) = onGloballyPositioned { source.origin = it.positionInRoot() }
    .drawWithContent { source.layer.record { this@drawWithContent.drawContent() }; drawLayer(source.layer) }

/** Soft colour behind the white panels, so that glass has something to pick up. */
@Composable
fun Modifier.ambient(): Modifier = background(MaterialTheme.colorScheme.background)

/** A wide, faint shadow drawn only outside the shape, so it never muddies glass. */
fun Modifier.softShadow(radius: Dp, tone: Color, spread: Dp = 22.dp, drop: Dp = 8.dp) = drawBehind {
    val paint = PlatformPaint(PlatformPaint.ANTI_ALIAS_FLAG)
    paint.color = tone.toArgb()
    paint.maskFilter = BlurMaskFilter(spread.toPx(), BlurMaskFilter.Blur.NORMAL)
    val r = radius.toPx().coerceAtMost(size.minDimension / 2)
    val inside = PlatformPath().apply { addRoundRect(0f, 0f, size.width, size.height, r, r, PlatformPath.Direction.CW) }
    drawIntoCanvas {
        val canvas = it.nativeCanvas
        canvas.save()
        canvas.clipOutPath(inside)
        canvas.drawRoundRect(0f, drop.toPx(), size.width, size.height + drop.toPx(), r, r, paint)
        canvas.restore()
    }
}

/** A solid white card. */
@Composable
fun Modifier.panel(radius: Dp = 22.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return softShadow(radius, Color(0x14000000)).clip(shape).background(MaterialTheme.colorScheme.surface)
}

/** Glass look for things that sit on the page itself, where there is nothing behind to bend. */
@Composable
fun Modifier.frost(radius: Dp, sheen: Boolean = false): Modifier {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(radius)
    val fill = Brush.linearGradient(
        if (dark) listOf(Color(0xFF303034), Color(0xFF222225), Color(0xFF29292C))
        else listOf(Color(0xFFFFFFFF), Color(0xFFF3F3F7), Color(0xFFFDFDFE)))
    val rim = Brush.verticalGradient(
        if (dark) listOf(Color(0x33FFFFFF), Color(0x14FFFFFF))
        else listOf(Color(0xFFFFFFFF), Color(0xFFDCDCE4)))
    return softShadow(radius, Color(0x17000000), 14.dp, 5.dp).clip(shape).background(fill).drawBehind {
        if (sheen) {
            val glint = Color.White.copy(if (dark) .09f else .9f)
            drawRect(Brush.linearGradient(
                0f to Color.Transparent, .10f to Color.Transparent, .16f to glint, .24f to Color.Transparent,
                .72f to Color.Transparent, .80f to glint, .88f to Color.Transparent, 1f to Color.Transparent,
                start = Offset.Zero, end = Offset(size.width, size.height * 2.2f)))
        }
    }.border(1.2.dp, rim, shape)
}

/** Shrinks a little while held, then springs back. */
@Composable
fun Modifier.pressScale(source: InteractionSource, down: Float = .96f, damping: Float = .5f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) down else 1f, spring(damping, 600f), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Press bounce plus ripple, clipped to the shape. */
@Composable
fun Modifier.tap(shape: Shape, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return pressScale(source, damping = 1f).clip(shape).clickable(source, ripple(), enabled = enabled, onClick = onClick)
}

private const val LENS = """
uniform shader content; uniform float2 size; uniform float radius; uniform float edge;
float sdf(float2 p) { float2 q = abs(p - size * 0.5) - size * 0.5 + radius;
  return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius; }
half4 main(float2 p) {
  float2 n = 0.5 * float2(sdf(p + float2(1, 0)) - sdf(p - float2(1, 0)), sdf(p + float2(0, 1)) - sdf(p - float2(0, 1)));
  float t = clamp(1.0 + sdf(p) / edge, 0.0, 1.0);
  float2 shift = n * t * t * edge;
  half4 c = content.eval(p - shift);
  c.r = content.eval(p - shift * 1.12).r;
  c.b = content.eval(p - shift * 0.88).b;
  float grey = dot(c.rgb, half3(0.2126, 0.7152, 0.0722));
  c.rgb = mix(half3(grey), c.rgb, 1.7) + half(t * t * t * t * 0.18);
  return c;
}"""

/** Lens glass on Android 13+, frosted glass below that. */
@Composable
fun Modifier.liquidGlass(source: GlassSource, haze: HazeState, radius: Dp): Modifier {
    val dark = isSystemInDarkTheme()
    val surface = MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(radius)
    val rim = Brush.linearGradient(listOf(
        Color.White.copy(if (dark) .45f else 1f),
        Color.White.copy(if (dark) .06f else .15f),
        Color.White.copy(if (dark) .25f else .9f),
    ))
    val fill = surface.copy(alpha = if (dark) .42f else .48f)
    val shadowed = softShadow(radius, Color(0x2E000000), 24.dp, 10.dp)
    val base = if (Build.VERSION.SDK_INT >= 33) shadowed.lens(source, radius, fill)
        else shadowed.clip(shape).hazeEffect(haze, HazeStyle(backgroundColor = surface, tint = HazeTint(fill), blurRadius = 28.dp))
    return base.border(1.2.dp, rim, shape)
}

@RequiresApi(33)
@Composable
private fun Modifier.lens(source: GlassSource, radius: Dp, tint: Color): Modifier {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val copy = rememberGraphicsLayer()
    val shader = remember { RuntimeShader(LENS) }
    return onGloballyPositioned { origin = it.positionInRoot() }.clip(RoundedCornerShape(radius)).drawWithContent {
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("radius", radius.toPx().coerceAtMost(size.minDimension / 2))
        shader.setFloatUniform("edge", 24.dp.toPx())
        val blur = PlatformEffect.createBlurEffect(5.dp.toPx(), 5.dp.toPx(), Shader.TileMode.CLAMP)
        copy.renderEffect = PlatformEffect.createChainEffect(PlatformEffect.createRuntimeShaderEffect(shader, "content"), blur).asComposeRenderEffect()
        copy.record { translate(source.origin.x - origin.x, source.origin.y - origin.y) { drawLayer(source.layer) } }
        drawLayer(copy)
        drawRect(tint)
        drawContent()
    }
}
