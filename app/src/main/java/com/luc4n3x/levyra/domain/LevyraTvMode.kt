package com.luc4n3x.levyra.domain

enum class LevyraTvMode(val storageId: String) {
    Auto("auto"),
    Always("always"),
    Never("never");

    fun activeOn(television: Boolean): Boolean = when (this) {
        Auto -> television
        Always -> true
        Never -> false
    }

    companion object {
        fun from(value: String?): LevyraTvMode = entries.firstOrNull { it.storageId == value } ?: Auto
    }
}
