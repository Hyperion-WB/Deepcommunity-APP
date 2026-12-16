package top.deepcommunity.app.core.designsystem.component

import kotlin.math.min

internal data class ViewerSize(val width: Float, val height: Float)
internal data class ViewerPoint(val x: Float, val y: Float)

internal fun fitViewerImage(view: ViewerSize, image: ViewerSize): ViewerSize {
    if (view.width <= 0f || view.height <= 0f) return ViewerSize(0f, 0f)
    if (!image.width.isFinite() || !image.height.isFinite() || image.width <= 0f || image.height <= 0f) return view
    val ratio = min(view.width / image.width, view.height / image.height)
    return ViewerSize(image.width * ratio, image.height * ratio)
}

internal fun restrictViewerPan(pan: ViewerPoint, view: ViewerSize, image: ViewerSize, scale: Float): ViewerPoint {
    val fitted = fitViewerImage(view, image)
    val x = ((fitted.width * scale - view.width) * .5f).coerceAtLeast(0f)
    val y = ((fitted.height * scale - view.height) * .5f).coerceAtLeast(0f)
    return ViewerPoint(if (x == 0f) 0f else pan.x.coerceIn(-x, x), if (y == 0f) 0f else pan.y.coerceIn(-y, y))
}

internal fun viewerFocalPan(previous: ViewerPoint, centroidFromCenter: ViewerPoint, movement: ViewerPoint, ratio: Float): ViewerPoint =
    ViewerPoint(
        previous.x * ratio + centroidFromCenter.x * (1f - ratio) + movement.x,
        previous.y * ratio + centroidFromCenter.y * (1f - ratio) + movement.y
    )
