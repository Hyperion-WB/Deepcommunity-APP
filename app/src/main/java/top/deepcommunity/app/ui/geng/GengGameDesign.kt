package top.deepcommunity.app.ui.geng

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

/** Separate, game-local palette. It must never recolor the community or fork
 * the account/storage contract. Parchment/day and navy/night share gold enamel. */
@Composable
internal fun GengGameTheme(content: @Composable () -> Unit) {
    val dark = DeepTheme.extended.dark
    val colors = remember(dark) {
        if (dark) darkColorScheme(
            primary = Color(0xFFF2CC7B), onPrimary = Color(0xFF30210D),
            primaryContainer = Color(0xFF594322), onPrimaryContainer = Color(0xFFFFE4A7),
            secondary = Color(0xFF83D4CB), onSecondary = Color(0xFF0A3535),
            secondaryContainer = Color(0xFF204745), onSecondaryContainer = Color(0xFFDCF7EE),
            tertiary = Color(0xFFE9AD71), onTertiary = Color(0xFF39210C),
            tertiaryContainer = Color(0xFF523421), onTertiaryContainer = Color(0xFFFFD7A4),
            background = Color(0xFF101C23), onBackground = Color(0xFFF0EADA),
            surface = Color(0xFF1D2D35), onSurface = Color(0xFFF0EADA),
            surfaceVariant = Color(0xFF273B42), onSurfaceVariant = Color(0xFFBBC9C7),
            outline = Color(0xFF7C918D), outlineVariant = Color(0xFF425951),
            error = Color(0xFFF29B91), onError = Color(0xFF481916),
            errorContainer = Color(0xFF532B2A), onErrorContainer = Color(0xFFFFD8CF)
        ) else lightColorScheme(
            primary = Color(0xFF865016), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFF6D796), onPrimaryContainer = Color(0xFF452A0D),
            secondary = Color(0xFF356B62), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFCEE5D8), onSecondaryContainer = Color(0xFF163A34),
            tertiary = Color(0xFF985525), onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFFFDEB7), onTertiaryContainer = Color(0xFF54290B),
            background = Color(0xFFE8E2CD), onBackground = Color(0xFF292C23),
            surface = Color(0xFFF8F2E1), onSurface = Color(0xFF252C27),
            surfaceVariant = Color(0xFFE4DDC5), onSurfaceVariant = Color(0xFF505E50),
            outline = Color(0xFF71806E), outlineVariant = Color(0xFFBDBBA2),
            error = Color(0xFF9A362D), onError = Color.White,
            errorContainer = Color(0xFFF3CEC5), onErrorContainer = Color(0xFF6B241B)
        )
    }
    MaterialTheme(colorScheme = colors) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides colors.onSurface, content = content)
    }
}

internal enum class GengIcon {
    Battle, Team, Recruit, Harvest, Guild, Coin, Exp, Bubble, Jade, Book, Back,
    Chest, Quest, Fish, Shop, Food, Mail, Crown, Gear, Shield, Star, Jar
}

internal data class GengDestination(val key: String, val title: String, val icon: GengIcon, val chapter: String)
internal val gengDestinations = listOf(
    GengDestination("campaign", "战斗", GengIcon.Battle, "远征战线"),
    GengDestination("team", "阵容", GengIcon.Team, "伙伴营地"),
    GengDestination("recruit", "招募", GengIcon.Recruit, "泡泡祭坛"),
    GengDestination("operations", "经营", GengIcon.Harvest, "冒险营地"),
    GengDestination("community", "公会", GengIcon.Guild, "冒险公会")
)

internal fun gengRarityAccent(rarity: String): Color = when (rarity.uppercase()) {
    "SP" -> Color(0xFFF8CA78)
    "SSR" -> Color(0xFFF3A6C8)
    "SR" -> Color(0xFFAEC9F9)
    "R" -> Color(0xFF9BDBAD)
    else -> Color(0xFFC5C3AC)
}

internal fun gengProgress(done: Int, goal: Int): Float =
    if (goal <= 0) 0f else (done.toFloat() / goal.toFloat()).coerceIn(0f, 1f)

/** Only local vectors, no emoji or runtime image dependencies. Each silhouette
 * is legible at HUD scale; accessibility belongs to its surrounding row. */
@Composable
internal fun GengMark(mark: GengIcon, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val dx = (size.width - 24f * u) / 2f
        val dy = (size.height - 24f * u) / 2f
        fun p(x: Float, y: Float) = Offset(dx + x * u, dy + y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float = 2.2f) =
            drawLine(tint, p(x1,y1), p(x2,y2), width * u, StrokeCap.Round)
        fun box(x: Float, y: Float, w: Float, h: Float, outline: Boolean = false) {
            if (outline) drawRoundRect(tint, p(x,y), Size(w*u,h*u), CornerRadius(2*u), style = Stroke(1.6f*u))
            else drawRoundRect(tint, p(x,y), Size(w*u,h*u), CornerRadius(2*u))
        }
        fun ring(x: Float, y: Float, r: Float) =
            drawCircle(tint, r*u, p(x,y), style = Stroke(1.7f*u))
        fun polygon(vararg points: Pair<Float, Float>) {
            val poly = Path()
            val first = p(points[0].first, points[0].second)
            poly.moveTo(first.x,first.y)
            points.drop(1).forEach { val q = p(it.first,it.second); poly.lineTo(q.x,q.y) }
            poly.close(); drawPath(poly,tint)
        }
        when (mark) {
            GengIcon.Battle -> {
                line(4f,4f,20f,20f,3f); line(20f,4f,4f,20f,3f)
                line(4f,14f,10f,20f); line(14f,20f,20f,14f)
                polygon(2f to 2f,9f to 3f,3f to 9f); polygon(22f to 2f,21f to 9f,15f to 3f)
            }
            GengIcon.Team -> {
                drawCircle(tint,3f*u,p(12f,7f)); drawCircle(tint,2.3f*u,p(4.5f,10f)); drawCircle(tint,2.3f*u,p(19.5f,10f))
                box(7f,12f,10f,8f); box(1f,14f,5f,5f); box(18f,14f,5f,5f)
            }
            GengIcon.Recruit, GengIcon.Star -> {
                polygon(12f to 1f,14.5f to 9.5f,23f to 12f,14.5f to 14.5f,12f to 23f,9.5f to 14.5f,1f to 12f,9.5f to 9.5f)
            }
            GengIcon.Harvest, GengIcon.Food -> {
                polygon(3f to 11f,21f to 11f,17f to 21f,7f to 21f)
                line(6f,11f,12f,3f); line(18f,11f,12f,3f); line(10f,13f,10f,18f); line(14f,13f,14f,18f)
            }
            GengIcon.Guild, GengIcon.Shop -> {
                polygon(2f to 8f,12f to 2f,22f to 8f)
                box(4f,10f,16f,12f,true); box(10f,15f,4f,7f); line(7f,11f,7f,14f); line(17f,11f,17f,14f)
            }
            GengIcon.Coin -> { ring(12f,12f,9f); ring(12f,12f,6.5f); line(12f,8f,12f,16f); line(9.5f,10f,14.5f,10f) }
            GengIcon.Exp -> polygon(13f to 1f,4f to 14f,10f to 14f,9f to 23f,20f to 10f,14f to 10f)
            GengIcon.Bubble -> { ring(12f,12f,8.5f); drawCircle(tint,1.6f*u,p(8.5f,8.5f)); ring(18.5f,4.5f,2.4f) }
            GengIcon.Jade -> { polygon(12f to 1f,22f to 10f,12f to 23f,2f to 10f); line(5f,9f,19f,9f,1.1f) }
            GengIcon.Book -> { box(3f,3f,18f,18f,true); line(12f,4f,12f,20f); line(6f,8f,9f,8f); line(15f,12f,18f,12f) }
            GengIcon.Back -> { line(14f,4f,6f,12f); line(6f,12f,14f,20f); line(6f,12f,21f,12f) }
            GengIcon.Chest -> { box(3f,5f,18f,15f,true); line(3f,10f,21f,10f); box(10f,9f,4f,6f) }
            GengIcon.Quest -> { box(5f,3f,14f,18f,true); line(9f,8f,15f,8f); line(9f,12f,15f,12f); line(9f,16f,13f,16f) }
            GengIcon.Fish -> { polygon(3f to 12f,8f to 6f,16f to 6f,18f to 9f,22f to 6f,22f to 18f,18f to 15f,16f to 18f,8f to 18f); ring(8f,11f,1.2f) }
            GengIcon.Mail -> { box(2f,5f,20f,14f,true); line(3f,7f,12f,14f); line(12f,14f,21f,7f) }
            GengIcon.Crown -> polygon(3f to 5f,8f to 11f,12f to 3f,16f to 11f,21f to 5f,19f to 19f,5f to 19f)
            GengIcon.Gear -> { ring(12f,12f,7f); ring(12f,12f,2.6f); for ((x,y) in listOf(12f to 3f,12f to 21f,3f to 12f,21f to 12f)) box(x-1.5f,y-1.5f,3f,3f) }
            GengIcon.Shield -> polygon(12f to 2f,21f to 6f,20f to 14f,16f to 19f,12f to 22f,8f to 19f,4f to 14f,3f to 6f)
            GengIcon.Jar -> { box(6f,6f,12f,15f,true); box(8f,3f,8f,4f); line(8f,13f,16f,13f) }
        }
    }
}

internal val GengPlateShape = RoundedCornerShape(10.dp)
internal val GengButtonShape = RoundedCornerShape(7.dp)

@Composable internal fun GengPlate(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val c = MaterialTheme.colorScheme
    Box(modifier.clip(GengPlateShape)
        .background(Brush.verticalGradient(listOf(if (highlighted) c.primaryContainer else c.surface, c.surface)))
        .border(1.dp, if (highlighted) c.primary.copy(alpha = .70f) else c.outlineVariant, GengPlateShape), content = content)
}

@Composable internal fun GengAction(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, isPrimary: Boolean = true
) {
    val c = MaterialTheme.colorScheme
    val feedback = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = rememberThemeMotionAllowed()
    val press = animateFloatAsState(if (pressed && enabled && motion) .97f else 1f,
        if (motion) spring(dampingRatio = .88f, stiffness = 550f) else snap(), label = "rpg button")
    val top = when {
        !enabled -> c.surfaceVariant
        isPrimary -> Color(0xFFF7D991)
        else -> c.surfaceVariant
    }
    val bottom = if (enabled && isPrimary) Color(0xFFD8A75B) else c.surface
    val ink = if (enabled && isPrimary) Color(0xFF3A2712) else c.onSurfaceVariant
    Box(modifier.fillMaxWidth().heightIn(min = 44.dp)
        .clip(GengButtonShape).clickable(interactionSource = interaction, indication = null,
            enabled = enabled, role = Role.Button, onClick = {
                // A touch click acknowledges the control, not a successful cloud mutation.
                feedback.givePulse(Pulse.Click)
                onClick()
            }), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().graphicsLayer { scaleX = press.value; scaleY = press.value }
            .background(Brush.verticalGradient(listOf(top, bottom)), GengButtonShape)
            .border(1.dp, if (enabled && isPrimary) c.primary else c.outlineVariant, GengButtonShape)
            .padding(horizontal = 9.dp, vertical = 11.dp), contentAlignment = Alignment.Center) {
            // A consistent dark ink on gold enamel in both themes.
            Text(text, color = ink,
                textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold)
        }
    }
}

@Composable internal fun GengSectionHero(
    title: String, detail: String, icon: GengIcon, label: String
) {
    val c = MaterialTheme.colorScheme
    GengPlate(Modifier.fillMaxWidth(), highlighted = true) {
        Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(53.dp).clip(RoundedCornerShape(9.dp))
                .background(c.surfaceVariant).border(1.dp,c.primary.copy(alpha = .5f),RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center) {
                GengMark(icon, Modifier.size(34.dp), c.primary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = c.primary, fontWeight = FontWeight.Black)
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = c.onSurface)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}

@Composable internal fun GengDialog(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    GengGameTheme {
        val colors = MaterialTheme.colorScheme
        Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                val maxPanelHeight = maxHeight.coerceAtMost(620.dp)
                GengPlate(Modifier.widthIn(max = 410.dp).fillMaxWidth(), highlighted = true) {
                    Column(Modifier.fillMaxWidth().heightIn(max = maxPanelHeight).verticalScroll(rememberScrollState()).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides colors.onSurface) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun GengDialogButton(text: String, isPrimary: Boolean, onClick: () -> Unit) {
    GengAction(text, onClick, isPrimary = isPrimary)
}
