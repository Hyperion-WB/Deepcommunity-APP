package top.deepcommunity.app.ui.farm

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

/** The port has its own visual language regardless of the surrounding community
 * theme. A single warm brass/wood palette also keeps every game dialog legible. */
internal object PawnInk {
    val Night = Color(0xFF10191A)
    val Harbor = Color(0xFF1B2828)
    val Desk = Color(0xFF292823)
    val Wood = Color(0xFF362D25)
    val Leather = Color(0xFF47392D)
    val Edge = Color(0xFF786345)
    val Brass = Color(0xFFE9C78D)
    val Gold = Color(0xFFF6D69F)
    val Paper = Color(0xFFF2E5D0)
    val Muted = Color(0xFFC0B5A1)
    val Sage = Color(0xFFA3C5AF)
    val Rose = Color(0xFFF0AF99)
}

private val PawnScheme = darkColorScheme(
    primary = PawnInk.Brass, onPrimary = PawnInk.Night,
    primaryContainer = PawnInk.Leather, onPrimaryContainer = PawnInk.Paper,
    secondary = PawnInk.Sage, onSecondary = PawnInk.Night,
    secondaryContainer = PawnInk.Harbor, onSecondaryContainer = PawnInk.Paper,
    background = PawnInk.Night, onBackground = PawnInk.Paper,
    surface = PawnInk.Desk, onSurface = PawnInk.Paper,
    surfaceVariant = PawnInk.Wood, onSurfaceVariant = PawnInk.Muted,
    outline = PawnInk.Edge, outlineVariant = PawnInk.Edge.copy(alpha = .58f),
    error = PawnInk.Rose, onError = PawnInk.Night,
)

/** Travel selects a station, not a ledger operation. Once the authenticated
 * engine is available it may recover from a missing station projection. Pane
 * controls remain unavailable without a projection and all taps respect busy. */
internal data class PawnNavigationReadiness(
    val canTravel: Boolean,
    val showPanes: Boolean,
    val canUsePanes: Boolean,
)

internal fun pawnNavigationReadiness(
    authenticated: Boolean, engineReady: Boolean, projectionReady: Boolean, busy: Boolean,
): PawnNavigationReadiness {
    val engineAccessible = authenticated && engineReady
    val panes = engineAccessible && projectionReady
    return PawnNavigationReadiness(
        canTravel = engineAccessible && !busy,
        showPanes = panes,
        canUsePanes = panes && !busy,
    )
}

@Composable
internal fun PawnGameTheme(content: @Composable () -> Unit) {
    val type = MaterialTheme.typography
    MaterialTheme(
        colorScheme = PawnScheme,
        typography = type.copy(titleLarge = type.titleLarge.copy(
            fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)),
    ) {
        CompositionLocalProvider(LocalContentColor provides PawnInk.Paper) { content() }
    }
}

@Composable
internal fun PawnGamePanel(
    modifier: Modifier = Modifier,
    inset: Int = 12,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(13.dp)
    Box(modifier.fillMaxWidth().clip(shape)
        .background(Brush.verticalGradient(listOf(PawnInk.Wood, PawnInk.Desk)))
        .border(1.dp, PawnInk.Edge, shape)) {
        Canvas(Modifier.matchParentSize()) {
            val p = 1.dp.toPx()
            val d = 8.dp.toPx()
            val margin = 5.dp.toPx()
            // The brass corners suggest a hand-bound ledger, not a glass website card.
            for (x in listOf(margin, size.width - margin)) {
                val side = if (x < size.width / 2f) 1f else -1f
                drawLine(PawnInk.Brass.copy(alpha = .6f), Offset(x, margin), Offset(x + side * d, margin), p)
                drawLine(PawnInk.Brass.copy(alpha = .6f), Offset(x, margin), Offset(x, margin + d), p)
                val bottom = size.height - margin
                drawLine(PawnInk.Brass.copy(alpha = .6f), Offset(x, bottom), Offset(x + side * d, bottom), p)
                drawLine(PawnInk.Brass.copy(alpha = .6f), Offset(x, bottom), Offset(x, bottom - d), p)
            }
        }
        Column(Modifier.fillMaxWidth().padding(inset.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content)
    }
}

@Composable
internal fun PawnButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, prominent: Boolean = false, selected: Boolean = false,
) {
    val contact = remember { MutableInteractionSource() }
    val pressed by contact.collectIsPressedAsState()
    val motion = rememberThemeMotionAllowed()
    val scale = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (motion && pressed) .97f else 1f,
        animationSpec = tween(if (motion) 230 else 0, easing = DeepMotion.glide), label = "pawn-key")
    val shape = RoundedCornerShape(8.dp)
    val fill = when {
        !enabled -> PawnInk.Wood
        selected || prominent -> PawnInk.Brass
        else -> PawnInk.Harbor
    }
    val ink = if (enabled && (prominent || selected)) PawnInk.Night else PawnInk.Paper
    Box(modifier.heightIn(min = 48.dp).semantics { if (selected) this.selected = true }
        .clickable(interactionSource = contact, indication = null,
        enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center,
        propagateMinConstraints = true) {
        Box(Modifier.heightIn(min = 48.dp).graphicsLayer {
            scaleX = scale.value; scaleY = scale.value
        }.clip(shape).background(fill).border(1.dp, if (enabled) PawnInk.Edge else PawnInk.Edge.copy(alpha = .4f), shape)
            .padding(horizontal = 8.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(text, color = ink.copy(alpha = if (enabled) 1f else .6f),
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun PawnSeal(label: String, modifier: Modifier = Modifier, warning: Boolean = false) {
    val color = if (warning) PawnInk.Rose else PawnInk.Brass
    val shape = RoundedCornerShape(5.dp)
    Text(label, modifier.clip(shape).background(PawnInk.Night.copy(alpha = .88f))
        .border(1.dp, color.copy(alpha = .65f), shape).padding(horizontal = 7.dp, vertical = 4.dp),
        color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium,
        maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun PawnSectionTitle(label: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.size(10.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val path = Path().apply { moveTo(center.x, 0f); lineTo(size.width, center.y)
                lineTo(center.x, size.height); lineTo(0f, center.y); close() }
            drawPath(path, PawnInk.Brass)
        }
        Text(label, color = PawnInk.Brass, style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold)
        Box(Modifier.weight(1f).height(1.dp).background(PawnInk.Edge.copy(alpha = .6f)))
    }
}

@Composable
internal fun PawnResourceMark(label: String, modifier: Modifier = Modifier) {
    Canvas(modifier.size(19.dp)) {
        val w = size.width; val h = size.height
        val line = 1.4.dp.toPx()
        when (label) {
            "营运银", "估值", "标价" -> {
                drawCircle(PawnInk.Brass, radius = w * .37f, center = Offset(w * .47f, h * .54f), style = Stroke(line))
                drawCircle(PawnInk.Brass.copy(alpha = .8f), radius = w * .24f, center = Offset(w * .47f, h * .54f), style = Stroke(line))
                drawLine(PawnInk.Brass, Offset(w * .47f,h * .36f), Offset(w * .47f,h * .72f), line)
            }
            "库位" -> {
                drawRoundRect(PawnInk.Brass, topLeft = Offset(w*.11f,h*.2f), size=Size(w*.78f,h*.65f),
                    cornerRadius = CornerRadius(2.dp.toPx()), style=Stroke(line))
                drawLine(PawnInk.Brass, Offset(w*.12f,h*.43f), Offset(w*.88f,h*.43f), line)
                drawLine(PawnInk.Brass, Offset(w*.4f,h*.54f), Offset(w*.6f,h*.54f), line)
            }
            "鉴定" -> {
                drawCircle(PawnInk.Sage, radius=w*.29f, center=Offset(w*.42f,h*.42f), style=Stroke(line))
                drawLine(PawnInk.Sage, Offset(w*.64f,h*.64f), Offset(w*.86f,h*.86f), line*1.5f)
            }
            "修理件" -> {
                drawLine(PawnInk.Sage, Offset(w*.18f,h*.82f), Offset(w*.75f,h*.25f), line*2)
                drawCircle(PawnInk.Sage, radius=w*.2f, center=Offset(w*.73f,h*.27f), style=Stroke(line))
            }
            else -> {
                drawCircle(PawnInk.Brass, radius=w*.37f, center=Offset(w*.5f,h*.5f), style=Stroke(line))
                drawLine(PawnInk.Brass, Offset(w*.5f,h*.5f), Offset(w*.5f,h*.24f), line)
                drawLine(PawnInk.Brass, Offset(w*.5f,h*.5f), Offset(w*.72f,h*.61f), line)
            }
        }
    }
}

/** Physical ledger overlay: keyboard/short-screen safe, with a fixed action footer
 * and a scrollable body. Never rests on the community's glass chrome. */
@Composable
internal fun PawnDialog(
    title: @Composable () -> Unit,
    onDismissRequest: () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    val motion = rememberThemeMotionAllowed()
    val reveal = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) reveal.animateTo(1f, tween(300, easing = DeepMotion.glide))
        else reveal.snapTo(1f)
    }
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.padding(14.dp)) {
            val height = maxHeight
            val shape = RoundedCornerShape(16.dp)
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(max = height)
                .graphicsLayer {
                    alpha = reveal.value; scaleX = .965f + .035f * reveal.value
                    scaleY = scaleX; translationY = (1f - reveal.value) * 12.dp.toPx()
                }.clip(shape).background(PawnInk.Desk).border(1.dp, PawnInk.Brass, shape)) {
                Row(Modifier.fillMaxWidth().background(PawnInk.Wood).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(5.dp, 22.dp).background(PawnInk.Brass, RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.titleMedium) { title() }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(PawnInk.Edge))
                Box(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp)) {
                    text()
                }
                Row(Modifier.fillMaxWidth().background(PawnInk.Wood).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (dismissButton != null) Box(Modifier.weight(1f), propagateMinConstraints = true) { dismissButton() }
                    Box(Modifier.weight(1f), propagateMinConstraints = true) { confirmButton() }
                }
            }
        }
    }
}
