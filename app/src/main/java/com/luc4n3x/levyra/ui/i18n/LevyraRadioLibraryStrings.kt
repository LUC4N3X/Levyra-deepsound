package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.feature.radio.CustomRadioError

internal class RadioLibraryCopy(private val values: List<String>) {

    init { require(values.size == 18 && values.all(String::isNotBlank)) }
    val favorites get() = values[0]
    val custom get() = values[1]
    val add get() = values[2]
    val edit get() = values[3]
    val name get() = values[4]
    val stream get() = values[5]
    val image get() = values[6]
    val noResultsHelp get() = values[12]
    val partialSearch get() = values[13]
    val deleteConfirmation get() = values[14]
    val importPlaylist get() = values[15]
    fun imported(added: Int, skipped: Int): String = values[16].replace("{added}", added.toString()).replace("{skipped}", skipped.toString())
    fun error(reason: CustomRadioError): String = values[when (reason) {
        CustomRadioError.Name -> 7
        CustomRadioError.StreamUrl, CustomRadioError.ImageUrl -> 8
        CustomRadioError.Duplicate -> 9
        CustomRadioError.Storage -> 10
        CustomRadioError.Limit -> 11
        CustomRadioError.Playlist -> 17
    }]
}

internal fun radioLibraryCopy(code: String): RadioLibraryCopy =
    LevyraL10n.app(code).memo("radio_library") { p ->
        RadioLibraryCopy(
            values = p.list("radio_library_values")
        )
    }
