package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.data.model.ChatMessageDto

internal fun pendingTimelineKey(clientId: String): String = "local:" + clientId
internal fun chatTimelineKey(row: ChatMessageDto, account: String?): String =
    if (account != null && row.senderId == account && !row.clientMsgId.isNullOrBlank())
        pendingTimelineKey(row.clientMsgId)
    else "server:" + row.id

internal fun Set<String>.takeLastChatArrivals(): Set<String> = toList().takeLast(8).toSet()
