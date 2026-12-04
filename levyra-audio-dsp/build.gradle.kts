plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies { testImplementation(libs.junit) }

tasks.test { useJUnit() }

tasks.withType<JavaCompile>().configureEach { options.release.set(17) }

tasks.processResources {
    from(listOf("NOTICE.md", "LICENSE-SADIE-II.txt")) {
        into("com/luc4n3x/levyra/audio")
    }
}
