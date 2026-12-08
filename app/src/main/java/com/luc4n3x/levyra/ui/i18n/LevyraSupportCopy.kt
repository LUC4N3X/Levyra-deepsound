package com.luc4n3x.levyra.ui.i18n

internal data class LevyraSupportCopy(
    val reports: String,
    val reportsSubtitle: String,
    val unexpectedClose: String,
    val privacy: String,
    val github: String,
    val copy: String,
    val share: String,
    val close: String,
    val delete: String,
    val empty: String,
    val failed: String,
    val copied: String,
    val pasteOnGithub: String,
    val githubReady: String,
    val keepLogs: String,
    val focus: String,
    val exitFocus: String,
    val focusSubtitle: String
)

internal fun supportCopy(code: String): LevyraSupportCopy =
    LevyraL10n.app(code).memo("support") { p ->
        LevyraSupportCopy(
            reports = p["support_reports"],
            reportsSubtitle = p["support_reports_subtitle"],
            unexpectedClose = p["support_unexpected_close"],
            privacy = p["support_privacy"],
            github = p["support_github"],
            copy = p["support_copy"],
            share = p["support_share"],
            close = p["support_close"],
            delete = p["support_delete"],
            empty = p["support_empty"],
            failed = p["support_failed"],
            copied = p["support_copied"],
            pasteOnGithub = p["support_paste_on_github"],
            githubReady = p["support_github_ready"],
            keepLogs = p["support_keep_logs"],
            focus = p["support_focus"],
            exitFocus = p["support_exit_focus"],
            focusSubtitle = p["support_focus_subtitle"]
        )
    }
