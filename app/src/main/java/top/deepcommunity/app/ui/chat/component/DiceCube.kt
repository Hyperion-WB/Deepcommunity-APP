package top.deepcommunity.app.ui.chat.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sin

private val faces = listOf(intArrayOf(4), intArrayOf(0,8), intArrayOf(0,4,8),
    intArrayOf(0,2,6,8), intArrayOf(0,2,4,6,8), intArrayOf(0,2,3,5,6,8))
private val milk = Brush.verticalGradient(listOf(Color(0xFFFFFDF8), Color(0xFFEBE6DB)))
private val easing = CubicBezierEasing(.20f, .77f, .27f, 1f)

@Composable
fun DiceCube(value: Int, modifier: Modifier = Modifier, animate: Boolean = false, size: Dp = 46.dp) {
    if (value !in 1..6) return
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (animate && !played) 0f else 1f) }
    LaunchedEffect(value, animate) {
        if (animate && !played) {
            played = true
            progress.animateTo(1f, tween(440, easing = easing))
        } else progress.snapTo(1f)
    }
    val shape = RoundedCornerShape(size * .24f)
    Box(modifier.size(size).semantics { contentDescription = "骰子 $value 点" }
        .graphicsLayer {
            val t = progress.value
            val spring = 1f - t
            rotationZ = sin(t * 10f) * spring * 42f
            translationY = -sin(t * Math.PI.toFloat()) * 7.dp.toPx()
            scaleX = 1f - spring * .15f
            scaleY = scaleX
        }.clip(shape).background(milk).border(1.dp, Color(0xFFB8B0A5), shape).padding(size*.16f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cell = this.size.minDimension / 3f
            val color = if (value == 1) Color(0xFF9F302D) else Color(0xFF383431)
            for (pip in faces[value - 1]) drawCircle(color, cell * .28f,
                Offset((pip % 3 + .5f) * cell, (pip / 3 + .5f) * cell))
        }
    }
}
