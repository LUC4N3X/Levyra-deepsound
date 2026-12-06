pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        google()
        maven("https://jitpack.io")
    }
}

includeBuild("../providers/youtube/extractor") {
    name = "LevyraExtractor"
    dependencySubstitution {
        substitute(module("com.github.LUC4N3X:LevyraExtractor")).using(project(":"))
    }
}

rootProject.name = "levyra-desktop"

include(":core")
include(":player")
include(":app")
include(":levyra-audio-dsp")
project(":levyra-audio-dsp").projectDir = file("../modules/audio-dsp")
