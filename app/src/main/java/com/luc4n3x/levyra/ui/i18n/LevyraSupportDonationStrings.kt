package com.luc4n3x.levyra.ui.i18n

internal data class SupportDonationCopy(
    val title: String,
    val subtitle: String,
    val body: String,
    val recurring: String,
    val oneTime: String
)

internal fun supportDonationCopy(code: String): SupportDonationCopy =
    LevyraL10n.app(code).memo("support_donation") { p ->
        SupportDonationCopy(
            title = p["support_donation_title"],
            subtitle = p["support_donation_subtitle"],
            body = p["support_donation_body"],
            recurring = p["support_donation_recurring"],
            oneTime = p["support_donation_one_time"]
        )
    }
