package com.mainstore.app

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.*
import android.graphics.RenderEffect as PlatformEffect

/** The page content, recorded so that glass above it can bend it. */
class GlassSource(val layer: GraphicsLayer) { var origin by mutableStateOf(Offset.Zero) }

@Composable
fun rememberGlassSource(): GlassSource { val layer = rememberGraphicsLayer(); return remember(layer) { GlassSource(layer) } }

fun Modifier.glassSource(source: GlassSource) = onGloballyPositioned { source.origin = it.positionInRoot() }
    .drawWithContent { source.layer.record { this@drawWithContent.drawContent() }; drawLayer(source.layer) }

private const val LENS = """
uniform shader content; uniform float2 size; uniform float radius; uniform float edge;
float sdf(float2 p) { float2 q = abs(p - size * 0.5) - size * 0.5 + radius;
  return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius; }
half4 main(float2 p) {
  float2 n = 0.5 * float2(sdf(p + float2(1, 0)) - sdf(p - float2(1, 0)), sdf(p + float2(0, 1)) - sdf(p - float2(0, 1)));
  float t = clamp(1.0 + sdf(p) / edge, 0.0, 1.0);
  half4 c = content.eval(p - n * t * t * edge);
  float grey = dot(c.rgb, half3(0.2126, 0.7152, 0.0722));
  c.rgb = mix(half3(grey), c.rgb, 1.5) + half(t * t * t * 0.12);
  return c;
}"""

/** Lens glass on Android 13+, frosted glass below that. */
@Composable
fun Modifier.liquidGlass(source: GlassSource, haze: HazeState, style: HazeStyle, radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    val rim = Brush.linearGradient(listOf(Color.White.copy(.7f), Color.White.copy(.05f), Color.White.copy(.35f)))
    val base = if (Build.VERSION.SDK_INT >= 33) lens(source, radius, MaterialTheme.colorScheme.surface.copy(alpha = .4f))
        else clip(shape).hazeEffect(haze, style)
    return base.border(1.dp, rim, shape)
}

@RequiresApi(33)
@Composable
private fun Modifier.lens(source: GlassSource, radius: Dp, tint: Color): Modifier {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val copy = rememberGraphicsLayer()
    val shader = remember { RuntimeShader(LENS) }
    return onGloballyPositioned { origin = it.positionInRoot() }.clip(RoundedCornerShape(radius)).drawWithContent {
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("radius", radius.toPx())
        shader.setFloatUniform("edge", 22.dp.toPx())
        val blur = PlatformEffect.createBlurEffect(3.dp.toPx(), 3.dp.toPx(), Shader.TileMode.CLAMP)
        copy.renderEffect = PlatformEffect.createChainEffect(PlatformEffect.createRuntimeShaderEffect(shader, "content"), blur).asComposeRenderEffect()
        copy.record { translate(source.origin.x - origin.x, source.origin.y - origin.y) { drawLayer(source.layer) } }
        drawLayer(copy)
        drawRect(tint)
        drawContent()
    }
}
