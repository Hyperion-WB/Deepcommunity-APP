package top.deepcommunity.app.ui.chat

/** Per-account/per-conversation bounded recall signal, not media persistence. */
internal fun ChatUiState.withViewerRecalls(ids: Iterable<String>, refreshGallery: Boolean): ChatUiState {
    val added = ids.filter { it.isNotBlank() && it !in viewerRecallIds }.distinct()
    if (added.isEmpty()) return this
    return copy(
        viewerRecallIds = (viewerRecallIds + added).toList().takeLast(1024).toSet(),
        viewerRecallRevision = viewerRecallRevision + 1,
        galleryRevision = galleryRevision + if (refreshGallery) 1 else 0
    )
}

/** A frozen swipe snapshot may include a recalled item other than the selected
 * index. Close that snapshot before any swipe/save/locate can expose the row. */
internal fun viewerRecallAffectsSnapshot(selectedId: String?, snapshotIds: List<String>, recalledIds: Set<String>): Boolean =
    (selectedId != null && selectedId in recalledIds) || snapshotIds.any { it in recalledIds }

/** The gallery endpoint hides artist results when their request or progress
 * message is recalled. It intentionally does not expose those linked IDs.
 * A previously authorized AI gallery snapshot cannot prove a new recall is
 * unrelated, so invalidate it until the authoritative gallery read settles. */
internal fun linkedArtistSnapshotInvalidated(hasArtist: Boolean, openedRecallRevision: Long, currentRecallRevision: Long): Boolean =
    hasArtist && openedRecallRevision != currentRecallRevision

internal fun galleryAccessDenied(code: Int?): Boolean = code == 401 || code == 403 || code == 404
