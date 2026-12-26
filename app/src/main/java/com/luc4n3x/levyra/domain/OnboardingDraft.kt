package com.luc4n3x.levyra.domain

data class OnboardingDraft(
    val step: String = "",
    val languageCode: String = "",
    val name: String = "",
    val artistIds: Set<String> = emptySet()
)
