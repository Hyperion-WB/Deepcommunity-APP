package top.deepcommunity.app.core.designsystem.component

import kotlin.math.abs

internal enum class MediaViewerChoice { SaveToGallery, AddToMyStickers, Cancel }

internal data class MediaViewerActions(
    val showMenu: Boolean = false,
    val saving: Boolean = false,
) {
    /** A gesture can open a menu, never produce a save or collection effect. */
    fun open(): MediaViewerActions = if (saving || showMenu) this else copy(showMenu = true)

    fun dismiss(): MediaViewerActions = if (showMenu) copy(showMenu = false) else this

    fun select(choice: MediaViewerChoice, stickerAllowed: Boolean): MediaViewerSelection {
        if (!showMenu || saving) return MediaViewerSelection(this)
        return when (choice) {
            MediaViewerChoice.Cancel -> MediaViewerSelection(dismiss())
            MediaViewerChoice.AddToMyStickers -> if (stickerAllowed) MediaViewerSelection(dismiss(), choice)
                else MediaViewerSelection(this)
            MediaViewerChoice.SaveToGallery -> MediaViewerSelection(MediaViewerActions(saving = true), choice)
        }
    }
}

internal data class MediaViewerSelection(
    val state: MediaViewerActions,
    val effect: MediaViewerChoice? = null,
)

/** Letterbox / empty space is not a long-press target; account for zoom and pan. */
internal fun isOnViewerMedia(
    point: ViewerPoint, viewport: ViewerSize, source: ViewerSize, pan: ViewerPoint, scale: Float,
): Boolean {
    if (viewport.width <= 0f || viewport.height <= 0f || source.width <= 0f || source.height <= 0f ||
        !source.width.isFinite() || !source.height.isFinite() || !scale.isFinite() || scale <= 0f) return false
    val fitted = fitViewerImage(viewport, source)
    return abs(point.x - viewport.width / 2f - pan.x) <= fitted.width * scale / 2f &&
        abs(point.y - viewport.height / 2f - pan.y) <= fitted.height * scale / 2f
}
