package com.luc4n3x.levyra.ui.i18n

data class ParametricProfileCopy(
    val profiles: String,
    val yourProfiles: String,
    val autoEq: String,
    val builtIn: String,
    val newProfile: String,
    val edit: String,
    val rename: String,
    val duplicate: String,
    val delete: String,
    val deleteTitle: String,
    val deleteMessage: String,
    val active: String,
    val flat: String,
    val profileName: String,
    val nameRequired: String,
    val nameTaken: String,
    val save: String,
    val discardTitle: String,
    val discardMessage: String,
    val discard: String,
    val keepEditing: String,
    val band: String,
    val range: String,
    val invalidNumber: String,
    val copyName: String,
    val copyNameNumbered: String,
    val previewing: String,
    val emptyCustom: String,
    val profileOptions: String,
    val limitReached: String,
    val responseCurve: String
) {
    fun deleteTitle(name: String): String = deleteTitle.replace("%s", name)
    fun band(number: Int): String = band.replace("%d", number.toString())
    fun range(min: String, max: String): String = range.replace("%1\$s", min).replace("%2\$s", max)
    fun copyName(name: String): String = copyName.replace("%s", name)
    fun copyName(name: String, number: Int): String =
        copyNameNumbered.replace("%1\$s", name).replace("%2\$d", number.toString())
}

internal fun parametricProfileLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

fun LevyraStrings.parametricProfileCopy(): ParametricProfileCopy =
    LevyraL10n.app(code).memo("parametric_profile") { p ->
        ParametricProfileCopy(
            profiles = p["parametric_profile_profiles"],
            yourProfiles = p["parametric_profile_your_profiles"],
            autoEq = p["parametric_profile_auto_eq"],
            builtIn = p["parametric_profile_built_in"],
            newProfile = p["parametric_profile_new_profile"],
            edit = p["parametric_profile_edit"],
            rename = p["parametric_profile_rename"],
            duplicate = p["parametric_profile_duplicate"],
            delete = p["parametric_profile_delete"],
            deleteTitle = p["parametric_profile_delete_title"],
            deleteMessage = p["parametric_profile_delete_message"],
            active = p["parametric_profile_active"],
            flat = p["parametric_profile_flat"],
            profileName = p["parametric_profile_profile_name"],
            nameRequired = p["parametric_profile_name_required"],
            nameTaken = p["parametric_profile_name_taken"],
            save = p["parametric_profile_save"],
            discardTitle = p["parametric_profile_discard_title"],
            discardMessage = p["parametric_profile_discard_message"],
            discard = p["parametric_profile_discard"],
            keepEditing = p["parametric_profile_keep_editing"],
            band = p["parametric_profile_band"],
            range = p["parametric_profile_range"],
            invalidNumber = p["parametric_profile_invalid_number"],
            copyName = p["parametric_profile_copy_name"],
            copyNameNumbered = p["parametric_profile_copy_name_numbered"],
            previewing = p["parametric_profile_previewing"],
            emptyCustom = p["parametric_profile_empty_custom"],
            profileOptions = p["parametric_profile_profile_options"],
            limitReached = p["parametric_profile_limit_reached"],
            responseCurve = p["parametric_profile_response_curve"]
        )
    }
