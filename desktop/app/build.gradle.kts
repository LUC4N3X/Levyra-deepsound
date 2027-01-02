import java.util.Properties
import org.gradle.language.jvm.tasks.ProcessResources
import org.gradle.api.tasks.Sync
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
}

val versionFile = rootProject.file("../gradle.properties")
val levyraDesktopVersion = Properties().apply {
    versionFile.inputStream().use(::load)
}.getProperty("levyraVersionName")?.trim()
    ?: error("levyraVersionName non trovato in gradle.properties")

require(levyraDesktopVersion.matches(Regex("^[0-9]+\\.[0-9]+\\.[0-9]+([-.+][0-9A-Za-z.-]+)?$"))) {
    "Versione Levyra Desktop non valida: $levyraDesktopVersion"
}

val generatedVersionResources = layout.buildDirectory.dir("generated/resources/desktopVersion")
val generateDesktopVersionResource = tasks.register("generateDesktopVersionResource") {
    inputs.property("levyraDesktopVersion", levyraDesktopVersion)
    outputs.dir(generatedVersionResources)
    doLast {
        val output = generatedVersionResources.get().file("levyra-desktop-version.properties").asFile
        output.parentFile.mkdirs()
        output.writeText("levyraDesktopVersion=$levyraDesktopVersion\n")
    }
}

apply(from = rootProject.file("../gradle/levyra-l10n.gradle.kts"))

@Suppress("UNCHECKED_CAST")
val registerLevyraL10nCompile = extra["registerLevyraL10nCompile"] as (
    String,
    String,
    java.io.File,
    org.gradle.api.provider.Provider<org.gradle.api.file.Directory>
) -> org.gradle.api.tasks.TaskProvider<out org.gradle.api.Task>

val generatedAppL10nResources = layout.buildDirectory.dir("generated/resources/levyraL10nApp")
val compileAppL10n = registerLevyraL10nCompile(
    "compileAppL10n",
    "app",
    rootProject.file("../l10n/app"),
    generatedAppL10nResources
)

val generatedDesktopL10nResources = layout.buildDirectory.dir("generated/resources/levyraL10nDesktop")
val compileDesktopL10n = registerLevyraL10nCompile(
    "compileDesktopL10n",
    "desktop",
    rootProject.file("../l10n/desktop"),
    generatedDesktopL10nResources
)

tasks.named<ProcessResources>("processResources") {
    dependsOn(generateDesktopVersionResource, compileAppL10n, compileDesktopL10n)
    from(generatedVersionResources)
    from(generatedAppL10nResources)
    from(generatedDesktopL10nResources)
}

kotlin {
    sourceSets.named("main") {
        val sharedAndroidSources = objects.sourceDirectorySet(
            "sharedAndroidSources",
            "Android sources shared with Levyra Desktop"
        ).apply {
            srcDir(rootProject.file("../app/src/main/java"))
            listOf("apple", "jiosaavn", "lastfm", "qobuz", "spotify", "tidal", "youtube").forEach {
                srcDir(rootProject.file("../providers/$it/android/src/main/java"))
            }
            include("com/luc4n3x/levyra/ui/i18n/**/*.kt")
            include("com/luc4n3x/levyra/data/playlistimport/PlaylistImportResolver.kt")
            include("com/luc4n3x/levyra/data/playlistimport/PlaylistImportSessionStore.kt")
            include("com/luc4n3x/levyra/data/playlistimport/PlaylistImportBatch.kt")
            include("com/luc4n3x/levyra/ui/playlistimport/SpotifyLibraryDialog.kt")
            include("com/luc4n3x/levyra/data/donation/DonationGoal.kt")
            include("com/luc4n3x/levyra/ui/support/DonationGoalVisuals.kt")
            include("com/luc4n3x/levyra/ui/update/LevyraReleaseContent.kt")
            include("com/luc4n3x/levyra/ui/theme/LevyraTypeRhythm.kt")
            include("com/luc4n3x/levyra/update/AppUpdateProgress.kt")
            include("com/luc4n3x/levyra/update/ReleaseHighlights.kt")
            include("com/luc4n3x/levyra/domain/LevyraAudio.kt")
            include("com/luc4n3x/levyra/domain/LevyraAppIcon.kt")
            include("com/luc4n3x/levyra/domain/SouthAsianMusic.kt")
            include("com/luc4n3x/levyra/ui/HomeSoundtrackPortraits.kt")
            include("com/luc4n3x/levyra/ui/CityLandmarks.kt")
            include("com/luc4n3x/levyra/ui/CityLandmarksWorld.kt")
            include("com/luc4n3x/levyra/ui/ChartVinyl.kt")
            include("com/luc4n3x/levyra/ui/player/AudioVersionsList.kt")
            include("com/luc4n3x/levyra/domain/ParametricEqualizer.kt")
            include("com/luc4n3x/levyra/domain/OrbitEqualizer.kt")
            include("com/luc4n3x/levyra/domain/PlaylistImportFailureKind.kt")
            include("com/luc4n3x/levyra/domain/DownloadQualityChoice.kt")
            include("com/luc4n3x/levyra/domain/NightListening.kt")
            include("com/luc4n3x/levyra/domain/SmartAudioProfiles.kt")
            include("com/luc4n3x/levyra/domain/SmartResume.kt")
            include("com/luc4n3x/levyra/domain/AdaptiveListening.kt")
            include("com/luc4n3x/levyra/domain/LyricsProviderPriority.kt")
            include("com/luc4n3x/levyra/domain/GoogleArtworkUrl.kt")
            include("com/luc4n3x/levyra/data/ArtworkResolution.kt")
            include("com/luc4n3x/levyra/data/ArtworkFetchStrategy.kt")
            include("com/luc4n3x/levyra/data/YoutubeAvatarFallbackInterceptor.kt")
            include("com/luc4n3x/levyra/data/editorial/EditorialPicks.kt")
            include("com/luc4n3x/levyra/feature/radio/RadioCategory.kt")
            include("com/luc4n3x/levyra/feature/radio/RadioFavoriteSort.kt")
            include("com/luc4n3x/levyra/domain/Models.kt")
            include("com/luc4n3x/levyra/domain/ArtistIdentity.kt")
            include("com/luc4n3x/levyra/domain/PlaybackManifest.kt")
            include("com/luc4n3x/levyra/domain/VideoQuality.kt")
            include("com/luc4n3x/levyra/domain/LevyraContentLocales.kt")
            include("com/luc4n3x/levyra/domain/LevyraMusicRegion.kt")
            include("com/luc4n3x/levyra/domain/SmartOffline.kt")
            include("com/luc4n3x/levyra/domain/PlaylistOrganization.kt")
            include("com/luc4n3x/levyra/domain/PlaylistAlbums.kt")
            include("com/luc4n3x/levyra/viewmodel/PlaybackTitleKey.kt")
            include("com/luc4n3x/levyra/feature/discovery/BubbleOrbit.kt")
            include("com/luc4n3x/levyra/feature/discovery/DiscoveryModels.kt")
            include("com/luc4n3x/levyra/feature/discovery/DiscoveryDeck.kt")
            include("com/luc4n3x/levyra/feature/discovery/DiscoveryEngine.kt")
            include("com/luc4n3x/levyra/feature/discovery/DiscoveryRanker.kt")
            include("com/luc4n3x/levyra/feature/discovery/DiscoveryFilmScores.kt")
            include("com/luc4n3x/levyra/feature/discovery/DiscoveryInteractionCodec.kt")
            include("com/luc4n3x/levyra/feature/discovery/MusicBrainzScout.kt")
            include("com/luc4n3x/levyra/data/lore/ArtistLoreRepository.kt")
            include("com/luc4n3x/levyra/data/ArtistBiographyRules.kt")
            include("com/luc4n3x/levyra/data/apple/AppleArtistPage.kt")
            include("com/luc4n3x/levyra/data/apple/AppleDeveloperTokenProvider.kt")
            include("com/luc4n3x/levyra/data/apple/AppleExploreCatalog.kt")
            include("com/luc4n3x/levyra/data/apple/AppleMatchScoring.kt")
            include("com/luc4n3x/levyra/data/apple/AppleMusicCatalogPage.kt")
            include("com/luc4n3x/levyra/data/apple/AppleMusicEditorialRepository.kt")
            include("com/luc4n3x/levyra/data/apple/AppleMusicHomeShelves.kt")
            include("com/luc4n3x/levyra/data/apple/AppleTitleMatcher.kt")
            include("com/luc4n3x/levyra/data/apple/AppleTrackMetadata.kt")
            include("com/luc4n3x/levyra/data/apple/AppleSongDetails.kt")
            include("com/luc4n3x/levyra/data/local/ArtistLoreEntity.kt")
            exclude("com/luc4n3x/levyra/ui/i18n/LevyraPersonalizedSearchStrings.kt")
            exclude("com/luc4n3x/levyra/ui/i18n/LevyraPersonalCollectionStrings.kt")
            exclude("com/luc4n3x/levyra/ui/i18n/LevyraSmartOfflineCount.kt")
            exclude("com/luc4n3x/levyra/ui/i18n/LevyraRadioLibraryStrings.kt")
            exclude("com/luc4n3x/levyra/ui/i18n/LevyraHomeCompositionStrings.kt")
            exclude("com/luc4n3x/levyra/ui/i18n/LevyraMoodStyleStrings.kt")
            exclude("com/luc4n3x/levyra/ui/i18n/LevyraFreshDiscoveryStrings.kt")
        }
        kotlin.source(sharedAndroidSources)
    }
}

val generatedComposeResources = layout.buildDirectory.dir("generated/composeResources/main")
val prepareComposeResources = tasks.register<Sync>("prepareComposeResources") {
    from(layout.projectDirectory.file("src/main/resources/icons/levyra.png"))
    from(layout.projectDirectory.file("src/main/resources/icons/levyra_mark.png"))
    from(layout.projectDirectory.dir("src/main/launcher-icons"))
    from(layout.projectDirectory.file("../../app/src/main/res/drawable/levyra_logo.png"))
    from(layout.projectDirectory.file("../../app/src/main/res/drawable-nodpi/onboarding_levyra_brand.webp"))
    from(layout.projectDirectory.file("../../app/src/main/res/drawable-nodpi/new_year_hero.webp"))
    into(generatedComposeResources.map { it.dir("drawable") })
}

dependencies {
    implementation(project(":core"))
    implementation(project(":player"))

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.material3)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.resources)

    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.json)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okio)
    implementation(libs.jna)
    implementation(libs.jna.platform)
    implementation(libs.dbus.core)
    runtimeOnly(libs.dbus.unixsocket)

    implementation(libs.slf4j.api)
    compileOnly(libs.room.common)

    runtimeOnly(libs.slf4j.simple)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.luc4n3x.levyra.desktop.app.generated.resources"
    customDirectory("main", prepareComposeResources.map { generatedComposeResources.get() })
}

tasks.withType<AbstractJPackageTask>().configureEach {
    if (name.endsWith("Rpm")) {
        freeArgs.addAll(
            "--linux-package-deps",
            "\"libvlc.so.5()(64bit), (vlc-plugins-base if vlc-libs), (vlc-plugins-extra if vlc-libs), " +
                "(vlc-plugin-ffmpeg if vlc-libs), (vlc-plugin-pulseaudio if vlc-libs)\"",
        )
    }
}

compose.desktop {
    application {
        mainClass = "com.luc4n3x.levyra.desktop.app.MainKt"
        if (System.getProperty("os.name") == "Linux") {
            jvmArgs += "--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED"
        }

        buildTypes.release.proguard {
            isEnabled.set(false)
        }

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.Dmg)
            packageName = "Levyra"
            packageVersion = levyraDesktopVersion.substringBefore('-').substringBefore('+')
            description = "Levyra Desktop"
            copyright = "Copyright (c) LUC4N3X"
            vendor = "LUC4N3X"
            licenseFile.set(rootProject.file("packaging/windows/TERMS.txt"))
            includeAllModules = true
            appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))

            linux {
                iconFile.set(layout.projectDirectory.file("src/main/resources/icons/levyra.png"))
                packageName = "levyra"
                shortcut = true
                menuGroup = "AudioVideo"
                appCategory = "AudioVideo"
                debMaintainer = "LUC4N3X"
                rpmLicenseType = "GPL-3.0-only"
            }

            macOS {
                iconFile.set(rootProject.file("packaging/macos/levyra.icns"))
                bundleID = "io.github.LUC4N3X.Levyra"
                appCategory = "public.app-category.music"
                minimumSystemVersion = "11.0"
                infoPlist {
                    extraKeysRawXml = """
                        <key>CFBundleURLTypes</key>
                        <array>
                            <dict>
                                <key>CFBundleURLName</key>
                                <string>io.github.LUC4N3X.Levyra</string>
                                <key>CFBundleURLSchemes</key>
                                <array>
                                    <string>levyra</string>
                                </array>
                            </dict>
                        </array>
                    """.trimIndent()
                }
            }

            windows {
                iconFile.set(rootProject.file("packaging/windows/levyra.ico"))
                menu = true
                menuGroup = "Levyra"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "0f3f2d8c-2f1e-4a7b-9a51-6d9c2a1f5b74"
            }
        }
    }
}
