package com.luc4n3x.levyra.ui.i18n

internal class LibraryEmptyCopy(private val values: List<String>) {

    init { require(values.size == 4 && values.all(String::isNotBlank)) }
    val albumsTitle get() = values[0]
    val albumsDetail get() = values[1]
    val artistsTitle get() = values[2]
    val artistsDetail get() = values[3]
}

internal fun libraryEmptyCopy(code: String): LibraryEmptyCopy =
    LevyraL10n.app(code).memo("library_empty") { p ->
        LibraryEmptyCopy(
            values = p.list("library_empty_values")
        )
    }
