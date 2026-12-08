package com.luc4n3x.levyra.ui.i18n

internal data class NewsReaderCopy(
    val readOn: String,
    val unavailable: String,
    val close: String,
    val byline: String,
    val readingTime: String
)

internal fun newsReaderCopy(code: String): NewsReaderCopy =
    LevyraL10n.app(code).memo("news_reader") { p ->
        NewsReaderCopy(
            readOn = p["news_reader_read_on"],
            unavailable = p["news_reader_unavailable"],
            close = p["news_reader_close"],
            byline = p["news_reader_byline"],
            readingTime = p["news_reader_reading_time"]
        )
    }
