package com.luc4n3x.levyra.ui.i18n

internal data class MonoCopy(
    val skinBody: String
)

internal object LevyraMonoStrings {
    fun forCode(code: String): MonoCopy =
        LevyraL10n.app(code).memo("mono") { p ->
            MonoCopy(
                skinBody = p["mono_skin_body"]
            )
        }
}
