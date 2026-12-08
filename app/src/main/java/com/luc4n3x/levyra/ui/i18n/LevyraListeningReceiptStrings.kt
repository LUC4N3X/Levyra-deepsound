package com.luc4n3x.levyra.ui.i18n

internal val listeningReceiptKeys: Set<String> = linkedSetOf(
    "receiptTitle",
    "receiptEntryTitle",
    "receiptEntrySubtitle",
    "receiptPreviewDescription",
    "receiptStyleAurora",
    "receiptStyleNoir",
    "receiptStylePaper",
    "receiptMinutesListened",
    "receiptTopArtist",
    "receiptSaved",
    "receiptSaveFailed",
    "receiptEmpty",
    "receiptCaption",
    "wrappedEntryTitle",
    "wrappedEntrySubtitle",
    "wrappedYearInMusic",
    "wrappedTapToBegin",
    "wrappedMinutesTitle",
    "wrappedMinutesUnit",
    "wrappedHours",
    "wrappedTrendUp",
    "wrappedTrendDown",
    "wrappedArtistTitle",
    "wrappedTracksTitle",
    "wrappedRhythmTitle",
    "wrappedPeakHour",
    "wrappedFinaleTitle",
    "wrappedEmpty",
    "wrappedReceiptTitle"
)

internal val listeningReceiptBundles: Map<String, Map<String, String>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
    supportedLocalizationCodes().associateWith(::listeningReceiptLocalizationEntries)
}

internal fun listeningReceiptLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, listeningReceiptKeys)
