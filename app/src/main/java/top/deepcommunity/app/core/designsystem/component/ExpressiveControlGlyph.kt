package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled
import kotlin.math.cos
import kotlin.math.sin

internal enum class ThemeControlGlyph { System, Sun, Moon }

@Composable
internal fun ThemeModeGlyph(
    kind: ThemeControlGlyph, selected: Boolean, tint: Color, touch: State<Float>, modifier: Modifier
) {
    val enabled = LocalGlyphMotionEnabled.current
    val selection = animateFloatAsState(if (selected) 1f else 0f,
        if (enabled) tween(380, easing = glyphEasing) else snap(), label = "theme-icon-ink")
    val moonPath = remember { Path() }
    Canvas(modifier) {
        val u = size.minDimension / 24f
        if (u <= 0f) return@Canvas
        fun xy(x: Float, y: Float) = center + Offset((x - 12f) * u,(y - 12f) * u)
        val p = if (enabled) maxOf(glyphAccent(selection.value), glyphTouchBloom(touch.value)) else 0f
        val stroke = Stroke(1.6f * u, cap = StrokeCap.Round)
        fun line(a: Offset,b: Offset, alpha:Float=1f) = drawLine(tint,a,b,stroke.width,StrokeCap.Round,alpha = alpha)
        when (kind) {
            ThemeControlGlyph.System -> {
                drawRoundRect(tint, topLeft = xy(3.8f,5.1f), size = Size(16.4f*u,11.5f*u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f*u), style = stroke)
                line(xy(12f,17.1f),xy(12f,20f))
                line(xy(8.4f,20f),xy(15.6f,20f))
                val y = 8.8f + p*3.8f
                line(xy(7.6f,y),xy(16.4f,y),.50f+p*.38f)
                if(p>.01f) drawCircle(tint, .9f*u, xy(12f,10.5f),p*.6f)
            }
            ThemeControlGlyph.Sun -> {
                drawCircle(tint,(4.1f+.45f*p)*u,center,style=stroke)
                if(p>.01f) drawCircle(tint,3.4f*u,center,p*.15f)
                repeat(8) { i ->
                    val theta = (i * 0.7853982f + p*.14f)
                    val d = Offset(cos(theta),sin(theta))
                    val ray = glyphStage(p,.02f+(i%4)*.07f,.68f+(i%4)*.07f)
                    line(center+d*((6.55f+ray*.55f)*u),center+d*((8.8f+ray*1.15f)*u))
                }
            }
            ThemeControlGlyph.Moon -> {
                val moon=moonPath.apply {
                    reset()
                    val a=xy(14.15f-p*.68f,4.3f)
                    moveTo(a.x,a.y)
                    fun curve(ax:Float,ay:Float,bx:Float,by:Float,cx:Float,cy:Float) {
                        val l=xy(ax,ay);val m=xy(bx,by);val n=xy(cx,cy)
                        cubicTo(l.x,l.y,m.x,m.y,n.x,n.y)
                    }
                    curve(8f,5f,8.5f,15.8f,18.6f,14.85f+p*.35f)
                    curve(16f,21.6f,3.1f,20.35f,4.1f,11.55f)
                    curve(4.5f,7.2f,8.45f,3.3f,14.15f-p*.68f,4.3f)
                    close()
                }
                drawPath(moon,tint,style=stroke)
                val star=xy(17.35f,8.55f)
                val radius=(1.15f+p*.8f)*u
                line(star-Offset(radius,0f),star+Offset(radius,0f),.69f+p*.31f)
                line(star-Offset(0f,radius),star+Offset(0f,radius),.69f+p*.31f)
            }
        }
    }
}

@Composable
internal fun SettingsMenuGlyph(open: Boolean, tint: Color, description: String, modifier: Modifier) {
    val enabled = LocalGlyphMotionEnabled.current
    val touch = LocalGlyphSignal.current
    val opened = animateFloatAsState(if (open) 1f else 0f,
        if (enabled) tween(250, easing = glyphEasing) else snap(), label = "settings-menu-glyph")
    Canvas(modifier.semantics { contentDescription = description }) {
        val u = size.minDimension / 24f
        if (u <= 0f) return@Canvas
        fun at(x: Float,y: Float) = center + Offset((x-12f)*u,(y-12f)*u)
        val p = opened.value
        val ink = if (enabled) glyphTouchBloom(touch.value) else 0f
        val outer = glyphStage(p, .08f, .92f)
        val inner = glyphStage(p, 0f, .54f)
        fun segment(ax:Float, ay:Float, bx:Float, by:Float, alpha:Float=1f) {
            drawLine(tint,at(ax,ay),at(bx,by),1.9f*u,StrokeCap.Round,alpha = alpha)
        }
        segment(glyphMix(4f,6.3f,outer),glyphMix(6.5f,6.3f,outer),
            glyphMix(20f-ink*2.3f,17.7f,outer),glyphMix(6.5f,17.7f,outer))
        segment(4f+7f*inner,12f,20f-7f*inner,12f,1f-inner)
        segment(glyphMix(4f+ink*1.9f,6.3f,outer),glyphMix(17.5f,17.7f,outer),
            glyphMix(20f,17.7f,outer),glyphMix(17.5f,6.3f,outer))
    }
}

@Composable
internal fun ThemeCheckGlyph(selected: Boolean, tint: Color, modifier: Modifier) {
    val enabled = LocalGlyphMotionEnabled.current
    val phase = animateFloatAsState(if (selected) 1f else 0f,
        if (enabled) tween(if (selected) 275 else 125, easing = glyphEasing) else snap(),
        label = "theme-check-trace")
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val p = phase.value
        if (u <= 0f || p <= 0f) return@Canvas
        val a = center+Offset(-6*u,0f)
        val b = center+Offset(-1.7f*u,4.3f*u)
        val c = center+Offset(6.7f*u,-4.1f*u)
        drawLine(tint,a,a+(b-a)*glyphStage(p,0f,.35f),2.3f*u,StrokeCap.Round)
        if (p>.35f) drawLine(tint,b,b+(c-b)*glyphStage(p,.35f,1f),2.3f*u,StrokeCap.Round)
    }
}
