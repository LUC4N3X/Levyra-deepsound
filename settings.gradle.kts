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

includeBuild("third_party/LevyraExtractor") {
    dependencySubstitution {
        substitute(module("com.github.LUC4N3X:LevyraExtractor")).using(project(":"))
    }
}

includeBuild("third_party/LevyraNexus") {
    dependencySubstitution {
        substitute(module("com.github.LUC4N3X:LevyraNexus")).using(project(":"))
    }
}

includeBuild("third_party/LevyraAutoMix") {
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
project(":levyra-extraction").projectDir = file("modules/extraction")
project(":levyra-audio-dsp").projectDir = file("modules/audio-dsp")
project(":levyra-js").projectDir = file("modules/js")
project(":baselineprofile").projectDir = file("modules/baselineprofile")
