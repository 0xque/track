package art.querencia.track.ui

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

/** A wallpaper field shared by both appearances; only the panel changes. */
private const val SCENE = """
uniform float2 viewport;
uniform float2 origin;
uniform float2 panel;
uniform float strength;
uniform float radius;
uniform float test;
half3 scene(float2 pos) {
    float2 uv = clamp(pos / max(viewport, float2(1.0)), 0.0, 1.0);
    float d = length((uv-float2(.68,.2))/float2(.961665,1.131371));
    float e = length((uv-float2(.52,-.38))/float2(.735391,1.951615));
    float3 base = float3(9.,9.,11.) / 255.;
    float3 mid = float3(18.,18.,22.) / 255.;
    float3 start = float3(37.,37.,45.) / 255.;
    float3 top = float3(62.,62.,73.) / 255.;
    float3 field = d < .48 ? mix(start,mid,d/.48) : mix(mid,base,clamp((d-.48)/.30,0.,1.));
    float3 tone = mix(field,top,max(0.,1.-e/.66));
    if(pos.y>=viewport.y) tone=base;
    float stripe = fract((pos.x + pos.y*.58) / max(42.0,viewport.x*.16));
    float line = (1.0-smoothstep(.021,.058,min(stripe,1.0-stripe))) * test;
    return half3(tone) + half3(.10,.25,.55)*line;
}
"""
private const val WALL = SCENE + """
half4 main(float2 xy) { return half4(scene(xy),1); }
"""
private const val LENS = SCENE + """
half4 main(float2 xy) {
    float r = min(radius, min(panel.y*.5, panel.x*.5));
    float2 p = xy-panel*.5;
    float2 box = abs(p)-panel*.5+float2(r);
    float2 outside = max(box,float2(0));
    float d = length(outside) + min(max(box.x,box.y),0.0) - r;
    float2 signP = sign(p+float2(.0001));
    float2 normal = length(outside)>.001 ? normalize(outside)*signP :
        (box.x>box.y ? float2(signP.x,0.) : float2(0.,signP.y));
    float bevel = clamp(1.0+d/max(1.0,r*.78),0.,1.);
    float push = strength * r * (.32*bevel + .45*bevel*bevel);
    float2 src = origin + xy - normal*push;
    half3 mid = scene(src);
    half3 sampled = half3(scene(src-normal*push*.035).r,mid.g,scene(src+normal*push*.055).b);
    float edge = smoothstep(.81,1.,bevel);
    float rim = edge*(.08+.19*max(0.,dot(normal,float2(-.31,-.95))));
    float spec = .13*pow(bevel,6.)*max(0.,dot(normal,float2(.35,.94)));
    return half4(sampled*.83+half3(.045+rim+spec),1.);
}
"""

@RequiresApi(33)
private class NativeStudyShader(program: String) {
    private val shader = RuntimeShader(program)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = this@NativeStudyShader.shader }
    fun wallpaper(w: Float, h: Float, test: Boolean) {
        shader.setFloatUniform("viewport", w, h)
        shader.setFloatUniform("test", if (test) 1f else 0f)
    }
    fun lens(w: Float, h: Float, sizeX: Float, sizeY: Float, offset: Offset, active: Boolean, test: Boolean, radius: Float) {
        wallpaper(w, h, test)
        shader.setFloatUniform("origin", offset.x, offset.y)
        shader.setFloatUniform("panel", sizeX, sizeY)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("strength", if (active) 1f else 0f)
    }
}

@Composable
internal fun Modifier.studyWallpaper(test: Boolean): Modifier {
    val wall = remember { if (Build.VERSION.SDK_INT >= 33) runCatching { NativeStudyShader(WALL) }.getOrNull() else null }
    return drawBehind {
        if (Build.VERSION.SDK_INT >= 33 && wall != null) {
            wall.wallpaper(size.width, minOf(size.height, 790.dp.toPx()), test)
            drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, wall.paint) }
        } else {
            drawRect(Brush.verticalGradient(listOf(Color(0xff222326), Color(0xff101114), Color(0xff191a1c))))
        }
    }
}

@Composable
internal fun Modifier.studySurface(
    glass: Boolean, sceneWidth: Float, sceneHeight: Float, test: Boolean = false, refraction: Boolean = true,
): Modifier {
    val surface = TrackColors.Card
    val border = TrackColors.Border
    val lens = remember(glass) { if (glass && Build.VERSION.SDK_INT >= 33) runCatching { NativeStudyShader(LENS) }.getOrNull() else null }
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { origin = it.positionInRoot() }.drawBehind {
        val radius = minOf(26.dp.toPx(), size.height / 2)
        if (Build.VERSION.SDK_INT >= 33 && lens != null && sceneWidth > 0 && sceneHeight > 0) {
            lens.lens(sceneWidth, minOf(sceneHeight, 790.dp.toPx()), size.width, size.height, origin, refraction, test, radius)
            drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, radius, radius, lens.paint) }
        } else {
            drawRoundRect(surface, cornerRadius = CornerRadius(radius))
            drawRoundRect(border, cornerRadius = CornerRadius(radius), style = Stroke(1.dp.toPx()))
        }
    }
}
