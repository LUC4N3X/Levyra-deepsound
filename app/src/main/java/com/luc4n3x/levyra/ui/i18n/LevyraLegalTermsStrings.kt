package com.luc4n3x.levyra.ui.i18n

internal const val LEGAL_TERMS_VERSION = 1

internal const val LEGAL_NOTICE_URL = "https://github.com/LUC4N3X/Levyra-deepsound/blob/main/docs/legal/LEGAL.md"

internal fun legalTermsRequired(acceptedVersion: Int): Boolean = acceptedVersion < LEGAL_TERMS_VERSION

internal data class LegalTermsSection(val title: String, val body: String)

internal data class LegalTermsCopy(
    val title: String,
    val subtitle: String,
    val summary: String,
    val sections: List<LegalTermsSection>,
    val acceptCheck: String,
    val acceptButton: String,
    val declineButton: String,
    val fullNotice: String
)

internal object LevyraLegalTermsStrings {
    fun forCode(code: String): LegalTermsCopy =
        LevyraL10n.app(code).memo("legal_terms") { p ->
            val titles = p.list("legal_terms_section_title")
            val bodies = p.list("legal_terms_section_body")
            LegalTermsCopy(
                title = p["legal_terms_title"],
                subtitle = p["legal_terms_subtitle"],
                summary = p["legal_terms_summary"],
                sections = titles.zip(bodies).map { (title, body) -> LegalTermsSection(title, body) },
                acceptCheck = p["legal_terms_accept_check"],
                acceptButton = p["legal_terms_accept_button"],
                declineButton = p["legal_terms_decline_button"],
                fullNotice = p["legal_terms_full_notice"]
            )
        }
}
