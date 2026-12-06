pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.spotify.ruler") {
                useModule("com.spotify.ruler:ruler-gradle-plugin:${requested.version ?: "2.0.0-beta-3"}")
            }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

includeBuild("providers/youtube/extractor") {
    name = "LevyraExtractor"
    dependencySubstitution {
        substitute(module("com.github.LUC4N3X:LevyraExtractor")).using(project(":"))
    }
}

includeBuild("modules/nexus") {
    name = "LevyraNexus"
    dependencySubstitution {
        substitute(module("com.github.LUC4N3X:LevyraNexus")).using(project(":"))
    }
}

includeBuild("modules/automix") {
    name = "LevyraAutoMix"
    dependencySubstitution {
        substitute(module("com.github.LUC4N3X:LevyraAutoMix")).using(project(":"))
    }
}

rootProject.name = "Levyra"
include(":app")
include(":baselineprofile")
include(":levyra-recognition")
include(":levyra-native-audio")
include(":levyra-extraction")
include(":levyra-audio-dsp")
include(":levyra-js")

project(":levyra-recognition").projectDir = file("modules/recognition")
project(":levyra-native-audio").projectDir = file("modules/native-audio")
project(":levyra-extraction").projectDir = file("providers/youtube/player-analysis")
project(":levyra-audio-dsp").projectDir = file("modules/audio-dsp")
project(":levyra-js").projectDir = file("providers/youtube/js-runtime")
project(":baselineprofile").projectDir = file("modules/baselineprofile")
