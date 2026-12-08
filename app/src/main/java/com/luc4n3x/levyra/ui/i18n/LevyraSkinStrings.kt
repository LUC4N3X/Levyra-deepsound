package com.luc4n3x.levyra.ui.i18n

internal data class SkinCopy(val title: String, val defaultBody: String, val nocturneBody: String)

internal object LevyraSkinStrings {
    fun forCode(code: String): SkinCopy = LevyraL10n.app(code).memo("skin") { p ->
        SkinCopy(title = p["skin_title"], defaultBody = p["skin_default_body"], nocturneBody = p["skin_nocturne_body"])
    }

    fun managedForCode(code: String, skin: String = "Nocturne 78"): String =
        LevyraL10n.app(code)["skin_managed"].replace("Nocturne 78", skin)
}
