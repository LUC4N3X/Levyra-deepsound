package com.luc4n3x.levyra.ui.i18n

data class LikeAllCopy(
    val action: String,
    val alreadyLiked: String,
    val failed: String,
    private val likedOne: String,
    private val likedFormat: String
) {
    fun liked(count: Int): String = if (count == 1) likedOne else likedFormat.replace("{count}", count.toString())
}

fun LevyraStrings.likeAllCopy(): LikeAllCopy =
    LevyraL10n.app(code).memo("like_all") { p ->
        LikeAllCopy(
            action = p["like_all_action"],
            alreadyLiked = p["like_all_already_liked"],
            failed = p["like_all_failed"],
            likedOne = p["like_all_liked_one"],
            likedFormat = p["like_all_liked_format"]
        )
    }
