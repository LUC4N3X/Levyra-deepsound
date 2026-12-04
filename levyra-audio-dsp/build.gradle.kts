plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin { jvmToolchain(17) }

dependencies { testImplementation(libs.junit) }

tasks.test { useJUnit() }

tasks.processResources {
    from(listOf("NOTICE.md", "LICENSE-SADIE-II.txt")) {
        into("com/luc4n3x/levyra/audio")
    }
}
