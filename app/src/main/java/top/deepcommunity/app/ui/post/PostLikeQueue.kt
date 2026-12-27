package top.deepcommunity.app.ui.post

/** One running toggle and at most one net follow-up per post, confined to Main. */
internal class PostLikeQueue {
    private val running = mutableSetOf<String>()
    private val queued = mutableSetOf<String>()

    fun start(id: String): Boolean {
        if (running.add(id)) return true
        if (!queued.add(id)) queued.remove(id)
        return false
    }

    fun finish(id: String, confirmed: Boolean): Boolean {
        running.remove(id)
        return queued.remove(id) && confirmed
    }
}
