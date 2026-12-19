package top.deepcommunity.app.ui.geng

internal enum class GengShakeResult { Ignore, RecruitOnce, NotEnoughBubbles }

/** Pure action gate on top of the existing acceleration detector and its lifecycle handling. */
internal fun decideGengShake(
    armed: Boolean,
    pageActive: Boolean,
    canAct: Boolean,
    nowMs: Long,
    previousMs: Long?,
    bubbles: Int?,
    singleAvailable: Boolean,
): GengShakeResult {
    if (!armed || !pageActive || !canAct || nowMs < 0L || bubbles == null) return GengShakeResult.Ignore
    if (previousMs != null && (nowMs < previousMs || nowMs - previousMs < 3_000L)) return GengShakeResult.Ignore
    if (bubbles < 1) return GengShakeResult.NotEnoughBubbles
    return if (singleAvailable) GengShakeResult.RecruitOnce else GengShakeResult.Ignore
}
