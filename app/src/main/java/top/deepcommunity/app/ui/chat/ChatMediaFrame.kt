package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.data.model.commentImagePath

internal enum class ChatMediaFrame(val widthDp: Int, val heightDp: Int) {
    Photo(208, 152), InlinePhoto(180, 124), Sticker(136, 136)
}

// Dimensions are selected from message data before fetching the file. Coil success/error
// and intrinsic image proportions must not cause LazyColumn to remeasure this row.
internal fun chatMediaFrame(fullUrl: String, type: String, standalone: Boolean, count: Int): ChatMediaFrame =
    when {
        standalone && count == 1 && (type == "sticker" ||
            fullUrl.commentImagePath()?.startsWith("/uploads/stickers/") == true) -> ChatMediaFrame.Sticker
        standalone -> ChatMediaFrame.Photo
        else -> ChatMediaFrame.InlinePhoto
    }
