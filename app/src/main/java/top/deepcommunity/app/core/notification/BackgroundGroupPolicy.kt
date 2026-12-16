package top.deepcommunity.app.core.notification

internal fun backgroundGroupAction(previous: Int?, count: Int, suppress: Boolean, recentLive: Boolean = false): InboxAction = when {
    count <= 0 || suppress -> InboxAction.CANCEL
    previous == null -> InboxAction.NONE
    count > previous && !recentLive -> InboxAction.ANNOUNCE
    else -> InboxAction.SYNC_ACTIVE
}
