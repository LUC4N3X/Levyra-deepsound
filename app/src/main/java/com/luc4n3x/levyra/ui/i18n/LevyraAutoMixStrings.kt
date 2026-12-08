package com.luc4n3x.levyra.ui.i18n

internal data class AutoMixCopy(
    val transitions: String,
    val off: String,
    val gapless: String,
    val crossfade: String,
    val description: String,
    val automatic: String,
    val automaticDetail: String,
    val intensity: String,
    val subtle: String,
    val balanced: String,
    val club: String,
    val smartLoopDetail: String,
    val harmonic: String,
    val harmonicDetail: String,
    val model: String,
    val modelDetail: String,
    val download: String,
    val cancel: String,
    val delete: String,
    val installed: String,
    val notInstalled: String,
    val downloading: String,
    val unsupported: String,
    val failed: String,
    val analysisCache: String,
    val analysedTracks: String,
    val clear: String,
    val studioDetail: String,
    val nowPlaying: String,
    val upNext: String,
    val key: String,
    val transitionPoint: String,
    val transition: String,
    val length: String,
    val tempoChange: String,
    val loop: String,
    val beats: String,
    val phaseOff: String,
    val phaseIdle: String,
    val phaseAnalyzing: String,
    val phaseReady: String,
    val phaseMixing: String,
    val phaseFallback: String,
    val phaseUnavailable: String,
    val neural: String,
    val signal: String
) {
    val values: List<String>
        get() = listOf(
            transitions, off, gapless, crossfade, description, automatic, automaticDetail, intensity, subtle, balanced,
            club, smartLoopDetail, harmonic, harmonicDetail, model, modelDetail, download, cancel, delete, installed,
            notInstalled, downloading, unsupported, failed, analysisCache, analysedTracks, clear, studioDetail, nowPlaying,
            upNext, key, transitionPoint, transition, length, tempoChange, loop, beats, phaseOff, phaseIdle, phaseAnalyzing,
            phaseReady, phaseMixing, phaseFallback, phaseUnavailable, neural, signal
        )
}

internal const val AutoMixLabel = "AutoMix"

internal const val AutoMixBetaLabel = "Beta"

internal const val AutoMixStudioLabel = "AutoMix Studio"

internal const val AutoMixSmartLoopLabel = "Smart Loop"

private fun autoMixCopy(vararg values: String): AutoMixCopy {
    require(values.size == 46)
    return AutoMixCopy(
        transitions = values[0],
        off = values[1],
        gapless = values[2],
        crossfade = values[3],
        description = values[4],
        automatic = values[5],
        automaticDetail = values[6],
        intensity = values[7],
        subtle = values[8],
        balanced = values[9],
        club = values[10],
        smartLoopDetail = values[11],
        harmonic = values[12],
        harmonicDetail = values[13],
        model = values[14],
        modelDetail = values[15],
        download = values[16],
        cancel = values[17],
        delete = values[18],
        installed = values[19],
        notInstalled = values[20],
        downloading = values[21],
        unsupported = values[22],
        failed = values[23],
        analysisCache = values[24],
        analysedTracks = values[25],
        clear = values[26],
        studioDetail = values[27],
        nowPlaying = values[28],
        upNext = values[29],
        key = values[30],
        transitionPoint = values[31],
        transition = values[32],
        length = values[33],
        tempoChange = values[34],
        loop = values[35],
        beats = values[36],
        phaseOff = values[37],
        phaseIdle = values[38],
        phaseAnalyzing = values[39],
        phaseReady = values[40],
        phaseMixing = values[41],
        phaseFallback = values[42],
        phaseUnavailable = values[43],
        neural = values[44],
        signal = values[45]
    )
}

internal fun autoMixCopy(code: String): AutoMixCopy =
    LevyraL10n.app(code).memo("auto_mix") { p ->
        AutoMixCopy(
            transitions = p["auto_mix_transitions"],
            off = p["auto_mix_off"],
            gapless = p["auto_mix_gapless"],
            crossfade = p["auto_mix_crossfade"],
            description = p["auto_mix_description"],
            automatic = p["auto_mix_automatic"],
            automaticDetail = p["auto_mix_automatic_detail"],
            intensity = p["auto_mix_intensity"],
            subtle = p["auto_mix_subtle"],
            balanced = p["auto_mix_balanced"],
            club = p["auto_mix_club"],
            smartLoopDetail = p["auto_mix_smart_loop_detail"],
            harmonic = p["auto_mix_harmonic"],
            harmonicDetail = p["auto_mix_harmonic_detail"],
            model = p["auto_mix_model"],
            modelDetail = p["auto_mix_model_detail"],
            download = p["auto_mix_download"],
            cancel = p["auto_mix_cancel"],
            delete = p["auto_mix_delete"],
            installed = p["auto_mix_installed"],
            notInstalled = p["auto_mix_not_installed"],
            downloading = p["auto_mix_downloading"],
            unsupported = p["auto_mix_unsupported"],
            failed = p["auto_mix_failed"],
            analysisCache = p["auto_mix_analysis_cache"],
            analysedTracks = p["auto_mix_analysed_tracks"],
            clear = p["auto_mix_clear"],
            studioDetail = p["auto_mix_studio_detail"],
            nowPlaying = p["auto_mix_now_playing"],
            upNext = p["auto_mix_up_next"],
            key = p["auto_mix_key"],
            transitionPoint = p["auto_mix_transition_point"],
            transition = p["auto_mix_transition"],
            length = p["auto_mix_length"],
            tempoChange = p["auto_mix_tempo_change"],
            loop = p["auto_mix_loop"],
            beats = p["auto_mix_beats"],
            phaseOff = p["auto_mix_phase_off"],
            phaseIdle = p["auto_mix_phase_idle"],
            phaseAnalyzing = p["auto_mix_phase_analyzing"],
            phaseReady = p["auto_mix_phase_ready"],
            phaseMixing = p["auto_mix_phase_mixing"],
            phaseFallback = p["auto_mix_phase_fallback"],
            phaseUnavailable = p["auto_mix_phase_unavailable"],
            neural = p["auto_mix_neural"],
            signal = p["auto_mix_signal"]
        )
    }

internal fun autoMixLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
