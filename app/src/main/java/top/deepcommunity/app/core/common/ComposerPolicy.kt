package top.deepcommunity.app.core.common

internal fun composerCanSend(text: String, attached: Boolean, uploading: Boolean, sending: Boolean): Boolean =
    !uploading && !sending && (text.isNotBlank() || attached)

/** A reading gesture may only hide an idle, empty composer away from either boundary. */
internal fun keepCommentVisible(
    atEdge: Boolean, ime: Boolean, text: String, replying: Boolean, attached: Boolean,
    panel: Boolean, uploading: Boolean, sending: Boolean
): Boolean = atEdge || ime || text.isNotEmpty() || replying || attached || panel || uploading || sending
