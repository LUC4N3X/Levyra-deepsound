plugins {
    alias(libs.plugins.kotlin.jvm)
}

val isFdroidBuild = providers.gradleProperty("levyraFdroidBuild")
    .map(String::toBoolean)
    .getOrElse(false)

kotlin {
    jvmToolchain(if (isFdroidBuild || rootProject.name == "levyra-desktop") 21 else 17)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    compileOnly("io.github.dokar3:quickjs-kt-jvm:1.1.0")
    testImplementation("io.github.dokar3:quickjs-kt-jvm:1.1.0")
    testImplementation(libs.junit)
}

tasks.test {
    useJUnit()
}
