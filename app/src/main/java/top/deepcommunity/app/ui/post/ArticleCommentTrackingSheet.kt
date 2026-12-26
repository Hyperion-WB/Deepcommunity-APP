package top.deepcommunity.app.ui.post

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import top.deepcommunity.app.ui.navigation.LocalTabletWindow
import top.deepcommunity.app.core.common.LocalFrameVotes
import top.deepcommunity.app.core.common.duringMotion
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.GlyphIcon
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.core.designsystem.component.glassFaceLighting
import top.deepcommunity.app.core.designsystem.component.DockBackdrop
import top.deepcommunity.app.core.designsystem.component.dockGlass
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

internal enum class ArticleCommentStage(val fraction: Float) { Hidden(0f), Half(.51f), Expanded(.92f) }

internal fun settleArticleCommentStage(fraction: Float, velocityDpPerSecond: Float): ArticleCommentStage {
    val x = fraction.coerceIn(0f, .92f)
    return when {
        velocityDpPerSecond < -650f -> if (x < .42f) ArticleCommentStage.Half else ArticleCommentStage.Expanded
        velocityDpPerSecond > 650f -> if (x > .60f) ArticleCommentStage.Half else ArticleCommentStage.Hidden
        x < .27f -> ArticleCommentStage.Hidden
        x < .72f -> ArticleCommentStage.Half
        else -> ArticleCommentStage.Expanded
    }
}

internal fun articleCommentSpringVelocity(from: Float, to: Float, speed: Float): Float =
    if ((to - from) * speed > 0f) speed.coerceIn(-3f, 3f) else 0f

@Composable
internal fun ArticleCommentTrackingSheet(stage: ArticleCommentStage, onStage: (ArticleCommentStage) -> Unit,
    count: Int, writing: Boolean, onWrite: () -> Unit, backdrop: DockBackdrop? = null, list: @Composable () -> Unit) {
    if (LocalTabletWindow.current.compactLandscape) {
        LandscapeArticleComments(stage, onStage, count, writing, onWrite, list)
        return
    }
    val move = rememberThemeMotionAllowed()
    val position = remember { androidx.compose.animation.core.Animatable(0f) }
    var drag by remember { mutableStateOf<Float?>(null) }
    var releasedAt by remember { mutableStateOf<Float?>(null) }
    var releaseSpeed by remember { mutableFloatStateOf(0f) }
    var releaseNumber by remember { mutableIntStateOf(0) }
    LaunchedEffect(stage, move, releaseNumber) {
        val start = releasedAt
        if (start != null) {
            position.snapTo(start)
            releasedAt = null
            drag = null
        } else if (drag != null) {
            if (stage != ArticleCommentStage.Hidden) return@LaunchedEffect
            position.snapTo(drag ?: position.value)
            drag = null
        }
        if (move) position.animateTo(stage.fraction,
            spring(dampingRatio = .92f, stiffness = 410f, visibilityThreshold = .001f),
            initialVelocity = articleCommentSpringVelocity(position.value, stage.fraction,
                if (start != null) releaseSpeed else position.velocity))
        else position.snapTo(stage.fraction)
    }
    val fraction = { drag ?: position.value }
    if (stage == ArticleCommentStage.Hidden && drag == null && position.value <= .002f) return
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
        val density = LocalDensity.current
        val px = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val maximumHeight = maxHeight
        val compactHeader = maxWidth < 315.dp || density.fontScale > 1.32f
        val colors = MaterialTheme.colorScheme
        val dark = DeepTheme.extended.dark
        val shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
        val rim = remember(dark) { Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (dark) .54f else .82f),
            .22f to Color.White.copy(alpha = if (dark) .12f else .35f),
            1f to Color.Transparent
        ) }
        // The source is already recorded by the dock. Only the small header
        // samples it, and only once settled, avoiding expensive moving captures.
        val settled by remember(stage) { derivedStateOf {
            stage != ArticleCommentStage.Hidden && drag == null &&
                kotlin.math.abs(position.value - stage.fraction) < .002f
        } }
        var opticalStage by remember { mutableFloatStateOf(stage.fraction) }
        LaunchedEffect(settled, stage) { if (settled) opticalStage = stage.fraction }
        val sampleAlpha = animateFloatAsState(if (settled) .58f else 0f,
            animationSpec = if (move) tween(if (settled) 140 else 85) else snap(), label = "article-comment-optics")
        // Keep the last bounded sample briefly during fade-out instead of flashing
        // from a refracted layer to solid color at the first touch frame.
        val drawSample by remember { derivedStateOf { sampleAlpha.value > .003f } }
        val setStage = rememberUpdatedState(onStage)
        val controller = rememberDraggableState { delta ->
            drag = (fraction() - delta / px).coerceIn(.02f, .92f)
        }
        val interactions = remember { MutableInteractionSource() }
        val darkness = if (DeepTheme.extended.dark) .51f else .33f
        Box(Modifier.matchParentSize().graphicsLayer { alpha = (fraction() / .51f).coerceIn(0f, 1f) }
            .background(Color.Black.copy(alpha = darkness)).clickable(enabled = !writing,
                interactionSource = interactions, indication = null, onClickLabel = "关闭评论",
                onClick = { onStage(ArticleCommentStage.Hidden) }))
        Surface(modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 720.dp).fillMaxWidth()
            .layout { measurable, constraints ->
                // Read the motion state during measurement, not composition.
                // The list stays scrollable to its real bottom even at half height.
                val h = (px * fraction().coerceIn(0f, .92f)).toInt()
                    .coerceIn(constraints.minHeight, constraints.maxHeight)
                val child = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                layout(child.width, child.height) { child.placeRelative(0, 0) }
            }
            .then(if (writing) Modifier.clearAndSetSemantics {} else Modifier.semantics { paneTitle = "评论" })
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
            shape = shape, color = Color.Transparent, shadowElevation = 14.dp) {
            Column(Modifier.fillMaxSize()
                .background(colors.surface.copy(alpha = if (dark) .93f else .92f))
                .border(.65.dp, rim, shape).navigationBarsPadding()) {
                val expanded = stage == ArticleCommentStage.Expanded
                val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                Box(Modifier.fillMaxWidth()) {
                    if ((settled || drawSample) && backdrop != null) {
                        Box(Modifier.matchParentSize().graphicsLayer { alpha = sampleAlpha.value }.dockGlass(backdrop,
                            (maximumHeight * opticalStage - 72.dp + navBottom).coerceAtLeast(0.dp),
                            dark, corner = 28.dp))
                    }
                    Column(Modifier.fillMaxWidth()
                        .background(colors.surface.copy(alpha = if (dark) .58f else .52f))
                        .glassFaceLighting(GlassPlane.Panel, dark, opticalGain = .86f)
                        .draggable(controller, Orientation.Vertical, enabled = !writing,
                        onDragStarted = {
                            drag = fraction()
                            position.stop()
                        }, onDragStopped = { velocity ->
                            val released = fraction()
                            releaseSpeed = (-velocity / px).coerceIn(-3f, 3f)
                            releasedAt = released
                            releaseNumber++
                            setStage.value(settleArticleCommentStage(released, velocity / density.density))
                        })) {
                        Box(Modifier.fillMaxWidth().height(24.dp).clickable(enabled = !writing,
                            onClickLabel = if (expanded) "缩至半屏" else "展开评论") {
                                onStage(if (expanded) ArticleCommentStage.Half else ArticleCommentStage.Expanded)
                            }, contentAlignment = Alignment.Center) {
                            Box(Modifier.size(36.dp, 4.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .28f),
                                RoundedCornerShape(50)))
                        }
                        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("评论 · $count", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (compactHeader) {
                                GlassIconButton(onClick = onWrite, enabled = !writing) {
                                    GlyphIcon(Icons.Outlined.Edit, "写评论", Modifier.size(19.dp))
                                }
                            } else GlyphTextButton(onClick = onWrite, enabled = !writing) { Text("写评论") }
                            GlassIconButton(onClick = { onStage(ArticleCommentStage.Hidden) }, enabled = !writing) {
                                GlyphIcon(Icons.Default.Close, "关闭评论", Modifier.size(19.dp))
                            }
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()
                    .background(colors.surface.copy(alpha = if (dark) .40f else .34f))) { list() }
            }
        }
    }
}

/** A short landscape phone window needs the entire comment viewport height,
 * not a half-height sheet covering the article's tiny remaining space. This
 * is an in-window side panel so its existing writing editor can still open. */
@Composable
private fun LandscapeArticleComments(
    stage: ArticleCommentStage,
    onStage: (ArticleCommentStage) -> Unit,
    count: Int,
    writing: Boolean,
    onWrite: () -> Unit,
    list: @Composable () -> Unit,
) {
    val motion = rememberThemeMotionAllowed()
    val votes = LocalFrameVotes.current
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }
    val shown = stage != ArticleCommentStage.Hidden
    LaunchedEffect(shown, motion) {
        if (motion) votes.duringMotion {
            progress.animateTo(if (shown) 1f else 0f, tween(if (shown) 260 else 200, easing = DeepMotion.sceneReveal))
        } else progress.snapTo(if (shown) 1f else 0f)
    }
    val visible by remember { derivedStateOf { progress.value > .001f } }
    if (!shown && !visible) return
    val colors = MaterialTheme.colorScheme
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val dark = DeepTheme.extended.dark
    val shape = RoundedCornerShape(18.dp)
    val interactions = remember { MutableInteractionSource() }
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
        val density = LocalDensity.current
        val panelWidth = (maxWidth.value * .59f).coerceIn(300f + (density.fontScale.coerceIn(1f, 2f) - 1f) * 70f, 440f)
            .coerceAtMost(maxWidth.value).dp
        Box(Modifier.matchParentSize().drawBehind {
            drawRect(Color.Black.copy(alpha = (if (dark) .44f else .28f) * progress.value))
        }.clickable(enabled = !writing, interactionSource = interactions, indication = null,
            onClickLabel = "关闭评论", onClick = { onStage(ArticleCommentStage.Hidden) }))
        Surface(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp, bottom = 5.dp)
            .width(panelWidth).fillMaxHeight().graphicsLayer {
                translationX = direction * (size.width + 6.dp.toPx()) * (1f - progress.value)
            }.then(if (writing) Modifier.clearAndSetSemantics {} else Modifier.semantics { paneTitle = "横屏评论" })
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
            shape = shape, color = colors.surface, shadowElevation = 6.dp) {
            Column(Modifier.fillMaxSize().border(.8.dp, colors.outlineVariant.copy(alpha = .50f), shape)
                .navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("评论 · $count", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    GlassIconButton(onClick = onWrite, enabled = !writing) {
                        GlyphIcon(Icons.Outlined.Edit, "写评论", Modifier.size(19.dp))
                    }
                    GlassIconButton(onClick = { onStage(ArticleCommentStage.Hidden) }, enabled = !writing) {
                        GlyphIcon(Icons.Default.Close, "关闭评论", Modifier.size(19.dp))
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant.copy(alpha = .45f)))
                Box(Modifier.weight(1f).fillMaxWidth()) { list() }
            }
        }
    }
}
