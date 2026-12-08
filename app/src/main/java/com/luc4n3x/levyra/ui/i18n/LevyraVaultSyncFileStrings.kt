package com.luc4n3x.levyra.ui.i18n

data class VaultSyncFileCopy(
    val title: String,
    val steps: String,
    val create: String,
    val createSubtitle: String,
    val useExisting: String,
    val useExistingSubtitle: String,
    val updateNow: String,
    val updateNowSubtitle: String,
    val restore: String,
    val restoreSubtitle: String,
    val unlink: String,
    val unlinkSubtitle: String,
    private val updatedFormat: String,
    val neverUpdated: String,
    val paused: String,
    val accessLost: String,
    val accessRefused: String,
    val linkFailed: String,
    val updateDone: String,
    val updateFailed: String,
    val backupSavedNotSynced: String,
    val section: String
) {
    fun updated(time: String): String = updatedFormat.replace("{time}", time)
}

fun LevyraStrings.vaultSyncFileCopy(): VaultSyncFileCopy =
    LevyraL10n.app(code).memo("vault_sync_file") { p ->
        VaultSyncFileCopy(
            title = p["vault_sync_file_title"],
            steps = p["vault_sync_file_steps"],
            create = p["vault_sync_file_create"],
            createSubtitle = p["vault_sync_file_create_subtitle"],
            useExisting = p["vault_sync_file_use_existing"],
            useExistingSubtitle = p["vault_sync_file_use_existing_subtitle"],
            updateNow = p["vault_sync_file_update_now"],
            updateNowSubtitle = p["vault_sync_file_update_now_subtitle"],
            restore = p["vault_sync_file_restore"],
            restoreSubtitle = p["vault_sync_file_restore_subtitle"],
            unlink = p["vault_sync_file_unlink"],
            unlinkSubtitle = p["vault_sync_file_unlink_subtitle"],
            updatedFormat = p["vault_sync_file_updated_format"],
            neverUpdated = p["vault_sync_file_never_updated"],
            paused = p["vault_sync_file_paused"],
            accessLost = p["vault_sync_file_access_lost"],
            accessRefused = p["vault_sync_file_access_refused"],
            linkFailed = p["vault_sync_file_link_failed"],
            updateDone = p["vault_sync_file_update_done"],
            updateFailed = p["vault_sync_file_update_failed"],
            backupSavedNotSynced = p["vault_sync_file_backup_saved_not_synced"],
            section = p["vault_sync_file_section"]
        )
    }
