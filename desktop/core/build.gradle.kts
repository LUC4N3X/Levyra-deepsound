plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

val providerNames = listOf("apple", "jiosaavn", "lastfm", "qobuz", "spotify", "tidal", "youtube")
val androidSourceRoots = listOf(rootProject.file("../app/src/main/java")) +
    providerNames.map { rootProject.file("../providers/$it/android/src/main/java") }
val androidTestSourceRoots = listOf(rootProject.file("../app/src/test/java")) +
    providerNames.map { rootProject.file("../providers/$it/android/src/test/java") }
val sharedAudioSources = layout.buildDirectory.dir("generated/sharedAudio")
val prepareSharedAudioSources = tasks.register("prepareSharedAudioSources") {
    val sources = androidSourceRoots.map { root -> fileTree(root) {
        include("com/luc4n3x/levyra/data/hqaudio/**/*.kt")
        exclude("**/HighQualityPlaybackCoordinator.kt")
        include("com/luc4n3x/levyra/data/PlaybackConcurrency.kt")
        include("com/luc4n3x/levyra/domain/HighQualityAudio.kt")
        include("com/luc4n3x/levyra/domain/PlaybackManifest.kt")
        include("com/luc4n3x/levyra/player/offline/TidalDashFlac.kt")
        include("com/luc4n3x/levyra/data/YoutubeMusicPlaylistPageParser.kt")
        include("com/luc4n3x/levyra/data/youtubemusic/YoutubeMusicAuth.kt")
        include("com/luc4n3x/levyra/data/youtubemusic/YoutubeMusicSessionCodec.kt")
        include("com/luc4n3x/levyra/data/youtubemusic/YoutubeMusicAccountParser.kt")
        include("com/luc4n3x/levyra/data/youtubemusic/YoutubeMusicAccountClient.kt")
        include("com/luc4n3x/levyra/data/youtubemusic/YoutubeMusicDeviceLink.kt")
        include("com/luc4n3x/levyra/data/youtubemusic/YoutubeMusicLinkClient.kt")
        include("com/luc4n3x/levyra/data/youtubemusic/YoutubeMusicPagination.kt")
        include("com/luc4n3x/levyra/data/youtubemusic/YoutubeMusicPlaylistSync.kt")
    } }.reduce<FileTree, ConfigurableFileTree> { all, tree -> all + tree }
    inputs.files(sources)
    outputs.dir(sharedAudioSources)
    doLast {
        sync { from(sources); into(sharedAudioSources) }
        sources.forEach { source ->
            var code = source.readText()
            if (source.name == "HighQualityAudioResolver.kt") {
                val marker = "    fun reportPlaybackFailure("
                check(code.contains(marker))
                val refresh = """
    fun refreshStream(identityKey: String) {
        synchronized(inFlightLock) {
            inFlight.remove(identityKey)?.cancel()
            playbackDeadlines.remove(identityKey)
            backgroundLookups.remove(identityKey)
            queuedBackground.remove(identityKey)
            streams.remove(identityKey)
            losslessRetryAfter.remove(identityKey)
            unmatchedIdentities.remove(identityKey)
        }
    }

"""
                code = code.replace(marker, refresh + marker)
            }
            if (source.name == "PlaybackManifest.kt") {
                val start = code.indexOf("enum class PlaybackDeliveryMethod")
                val end = code.indexOf("data class PlaybackStreamProvenance")
                check(start >= 0 && end > start)
                code = "package com.luc4n3x.levyra.domain\n\n" + code.substring(start, end)
            }
            if (source.name == "HighQualityMappingStore.kt") {
                code = code.replace("import android.content.Context", "")
                val start = code.indexOf("internal class SharedPreferencesMappingStorage")
                val end = code.indexOf("data class StoredAlternativeMapping")
                check(start >= 0 && end > start)
                code = code.removeRange(start, end)
            }
            code = code.replace("import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory",
                "import com.luc4n3x.levyra.desktop.core.stream.DesktopProviderNetwork as LevyraHttpClientFactory")
                .replace("import com.luc4n3x.levyra.data.network.LevyraNetworkConfiguration",
                    "import com.luc4n3x.levyra.desktop.core.stream.DesktopProviderNetwork as LevyraNetworkConfiguration")
                .replace("import com.luc4n3x.levyra.data.security.SafeImageUrlPolicy",
                    "import com.luc4n3x.levyra.desktop.core.stream.DesktopProviderNetwork as SafeImageUrlPolicy")
                .replace("import timber.log.Timber",
                    "import com.luc4n3x.levyra.desktop.core.stream.DesktopProviderDiagnostics as Timber")
                .replace("import android.net.Uri", "")
                .replace("Uri.fromFile(file).toString()", "file.toURI().toASCIIString()")
            check(!code.contains("import android.")) { "Unadapted Android source: ${source.name}" }
            val output = sharedAudioSources.get().file(source.relativeTo(androidSourceRoots.first { source.startsWith(it) }).path).asFile
            output.parentFile.mkdirs()
            output.writeText(code)
        }
    }
}

val sharedAudioFixtures = layout.buildDirectory.dir("generated/sharedAudioTest")
val prepareSharedAudioFixtures = tasks.register("prepareSharedAudioFixtures") {
    val fixture = rootProject.file("../app/src/test/java/com/luc4n3x/levyra/data/hqaudio/HighQualityTestFixtures.kt")
    inputs.file(fixture)
    outputs.dir(sharedAudioFixtures)
    doLast {
        var code = fixture.readText()
        val start = code.indexOf("internal fun playbackTrack(")
        val end = code.indexOf("internal class InMemoryMappingStorage")
        check(start >= 0 && end > start)
        code = code.removeRange(start, end)
        listOf("PlaybackStreamDescriptor", "PlaybackStreamKind", "ResolvedPlaybackManifest", "Track").forEach {
            code = code.replace("import com.luc4n3x.levyra.domain.$it", "")
        }
        val target = sharedAudioFixtures.get().file("HighQualityTestFixtures.kt").asFile
        target.parentFile.mkdirs()
        target.writeText(code)
    }
}

kotlin {
    sourceSets.named("main") {
        kotlin.srcDir(rootProject.file("../modules/nexus/src/main/kotlin"))
        kotlin.srcDir(rootProject.file("../modules/automix/src/main/kotlin"))
        kotlin.srcDir(sharedAudioSources)
        val sharedCatalogSources = objects.sourceDirectorySet("sharedCatalogSources", "Shared catalog rules").apply {
            androidSourceRoots.forEach { srcDir(it) }
            srcDir(rootProject.file("../providers/youtube/js-runtime/src/main/java"))
            srcDir(rootProject.file("../providers/youtube/player-analysis/src/main/kotlin"))
            include("com/luc4n3x/levyra/js/QuickJsEngine.kt")
            include("com/luc4n3x/levyra/extraction/youtube/*.kt")
            include("com/luc4n3x/levyra/data/YoutubePlayerCipher.kt")
            include("com/luc4n3x/levyra/data/YoutubePlayerConfigVerification.kt")
            include("com/luc4n3x/levyra/domain/ReleaseType.kt")
            include("com/luc4n3x/levyra/domain/YoutubeMusicViewCount.kt")
            include("com/luc4n3x/levyra/domain/ArtistIdentity.kt")
            include("com/luc4n3x/levyra/domain/AiMusicFilter.kt")
            include("com/luc4n3x/levyra/domain/PlaylistTrackSort.kt")
            include("com/luc4n3x/levyra/domain/ListeningBreakdownStats.kt")
            include("com/luc4n3x/levyra/domain/FluidMotion.kt")
            include("com/luc4n3x/levyra/domain/ArtworkBlur.kt")
            include("com/luc4n3x/levyra/domain/MotionPreset.kt")
            include("com/luc4n3x/levyra/domain/AudioQualityTier.kt")
            include("com/luc4n3x/levyra/domain/AudioVersion*.kt")
            include("com/luc4n3x/levyra/data/spotify/SpotifyArtistAudience.kt")
            include("com/luc4n3x/levyra/data/spotify/SpotifyHttpBody.kt")
            include("com/luc4n3x/levyra/feature/relay/Relay*.kt")
        }
        kotlin.source(sharedCatalogSources)
    }
    sourceSets.named("test") {
        resources.srcDir(rootProject.file("../app/src/test/resources"))
        kotlin.srcDir(rootProject.file("../modules/nexus/src/test/kotlin"))
        kotlin.srcDir(rootProject.file("../modules/automix/src/test/kotlin"))
        val sharedAudioTests = objects.sourceDirectorySet("sharedAudioTests", "Shared audio regression tests").apply {
            androidTestSourceRoots.forEach { srcDir(it) }
            include("com/luc4n3x/levyra/data/hqaudio/**/*.kt")
            include("com/luc4n3x/levyra/core/LevyraSourceRoots.kt")
            include("com/luc4n3x/levyra/domain/ArtistIdentityTest.kt")
            include("com/luc4n3x/levyra/domain/PlaylistTrackSortTest.kt")
            include("com/luc4n3x/levyra/domain/ListeningBreakdownStatsTest.kt")
            include("com/luc4n3x/levyra/domain/FluidMotionTest.kt")
            include("com/luc4n3x/levyra/domain/ArtworkBlurTest.kt")
            include("com/luc4n3x/levyra/domain/MotionPresetTest.kt")
            include("com/luc4n3x/levyra/domain/AudioQualityTierTest.kt")
            include("com/luc4n3x/levyra/feature/relay/Relay*.kt")
            exclude("**/HighQualityPlaybackCoordinatorTest.kt")
            exclude("**/HighQualityTestFixtures.kt")
        }
        kotlin.source(sharedAudioTests)
        kotlin.srcDir(sharedAudioFixtures)
    }
}

tasks.named("compileKotlin") { dependsOn(prepareSharedAudioSources) }
tasks.named("compileTestKotlin") { dependsOn(prepareSharedAudioFixtures) }
tasks.withType<Test>().configureEach {
    workingDir(rootProject.projectDir.parentFile)
    val nativeDecoder = fileTree(rootProject.file("app/resources")) { include("*/${System.mapLibraryName("levyrajs")}") }
    inputs.files(nativeDecoder).withPathSensitivity(PathSensitivity.RELATIVE)
    nativeDecoder.files.singleOrNull()?.let { systemProperty("levyra.js.library", it.absolutePath) }
}

dependencies {
    api(libs.levyra.extractor)
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
    api(libs.okhttp)
    implementation(libs.okhttp.brotli)
    api(libs.json)
    implementation(libs.jna)
    implementation(libs.jna.platform)
    implementation(libs.sqlite.jdbc)
    implementation(libs.zxing.core)
    implementation(libs.jmdns)

    testImplementation(libs.junit)
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
}
