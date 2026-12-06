package com.luc4n3x.levyra.core

import java.nio.file.Files
import java.nio.file.Path

object LevyraSourceRoots {
    private const val PACKAGE_PATH = "com/luc4n3x/levyra"

    private val repositoryRoot: Path = generateSequence(Path.of("").toAbsolutePath().normalize()) { it.parent }
        .first { Files.isRegularFile(it.resolve("settings.gradle.kts")) && Files.isDirectory(it.resolve("app/src/main/java")) }

    val mainRoots: List<Path> = buildList {
        add(repositoryRoot.resolve("app/src/main/java"))
        addAll(childRoots("providers", "android/src/main/java"))
        addAll(childRoots("skins", "src/main/java"))
    }.filter(Files::isDirectory)

    fun packageDirectories(relativeDirectory: String = ""): List<Path> =
        mainRoots.map { it.resolve(PACKAGE_PATH).resolve(relativeDirectory) }.filter(Files::isDirectory)

    fun sourceFile(relativePath: String): Path =
        mainRoots.map { it.resolve(PACKAGE_PATH).resolve(relativePath) }.firstOrNull(Files::isRegularFile)
            ?: error("Source $relativePath not found in $mainRoots")

    fun kotlinFiles(relativeDirectory: String = ""): List<Path> =
        packageDirectories(relativeDirectory).flatMap { directory ->
            Files.walk(directory).use { paths -> paths.filter { it.toString().endsWith(".kt") }.toList() }
        }

    fun allKotlinFiles(): List<Path> =
        mainRoots.flatMap { root ->
            Files.walk(root).use { paths -> paths.filter { it.toString().endsWith(".kt") }.toList() }
        }

    private fun childRoots(parent: String, sourcePath: String): List<Path> {
        val directory = repositoryRoot.resolve(parent)
        if (!Files.isDirectory(directory)) return emptyList()
        return Files.list(directory).use { children -> children.sorted().map { it.resolve(sourcePath) }.toList() }
    }
}
