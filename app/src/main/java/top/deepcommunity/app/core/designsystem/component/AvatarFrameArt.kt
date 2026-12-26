package top.deepcommunity.app.core.designsystem.component

import top.deepcommunity.app.core.common.Constants

/** Mirrors the published Web art catalog. Never resolve an arbitrary server/user string as a URL. */
private val frameArtCodes = setOf("ember_quill","sprout","sun_dawn","folio","link","echo","pulse","lunar","season","circuit","river","compass","laurel","aurora","crystal","nebula","lotus","codex","anniversary","solstice","crown","atelier","sapphire","obsidian","festival_newyear","festival_valentine","festival_aprilfool","festival_labor","festival_children","festival_halloween","festival_singles","festival_xmas_eve","festival_christmas","festival_spring","festival_lantern","festival_dragonboat","festival_qixi","festival_midautumn","festival_double_ninth","festival_winter_solstice","festival_laba","festival_spring_eve","festival_lichun","festival_qingming","founder_50","founder_100","founder_200","founder_300","founder_500","founder_1000")
private val annualFrame = Regex("year_[0-9]{4}")

internal fun avatarFrameArtUrl(code: String?, gallery: Boolean = false): String? {
    val file = when {
        code == null -> return null
        code == "year_2027" -> "year_2027"
        annualFrame.matches(code) -> "annual"
        code in frameArtCodes -> code
        else -> return null
    }
    // The web publishes compact alpha-aperture artwork and separate gallery thumbnails.
    return frameAssetUrl(file, gallery)
}

private fun frameAssetUrl(file: String, gallery: Boolean): String =
    Constants.BASE_URL.trimEnd('/') + "/avatar-frames/" + file +
        (if (gallery) ".gallery.webp" else ".small.webp") + if (file == "year_2027") "?v=20261227a" else "?v=20261223a"

/** Exact URLs the app itself builds, including variant and revision. */
internal val publicFrameArtwork: Set<String> by lazy {
    (frameArtCodes + setOf("annual", "year_2027")).flatMap { file ->
        listOf(frameAssetUrl(file, false), frameAssetUrl(file, true))
    }.toSet()
}
