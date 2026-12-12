package com.luc4n3x.levyra.ui.i18n

internal data class SupportDonationCopy(
    val title: String,
    val subtitle: String,
    val body: String,
    val oneTime: String,
    val goalTitle: String,
    val goalReached: String,
    val goalResets: String
)

internal fun supportDonationCopy(code: String): SupportDonationCopy =
    LevyraL10n.app(code).memo("support_donation") { p ->
        SupportDonationCopy(
            title = p["support_donation_title"],
            subtitle = p["support_donation_subtitle"],
            body = p["support_donation_body"],
            oneTime = p["support_donation_one_time"],
            goalTitle = p["support_donation_goal_title"],
            goalReached = p["support_donation_goal_reached"],
            goalResets = p["support_donation_goal_resets"]
        )
    }

internal fun supportDonationGoalProgress(code: String, raised: String, goal: String): String =
    LevyraL10n.app(code).fill("support_donation_goal_progress", raised, goal)

internal fun supportDonationGoalSupporters(code: String, supporters: Int): String =
    LevyraL10n.app(code).fill("support_donation_goal_supporters", supporters)

internal fun supportDonationUpdateBadge(code: String, version: String): String =
    LevyraL10n.app(code).fill("support_donation_update_badge", version)
