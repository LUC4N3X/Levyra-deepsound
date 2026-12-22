package com.luc4n3x.levyra.desktop.core.localmusic

import java.util.Locale

class LocalFolderNode internal constructor(
    val key: String,
    val name: String,
    val path: String,
    val parentKey: String?,
    val subfolders: List<LocalFolderNode>,
    val ownTracks: List<LocalTrack>
) {
    val tracks: List<LocalTrack> = ownTracks + subfolders.flatMap { it.tracks }
    val durationMs: Long = tracks.sumOf { it.durationMs }
}

class LocalFolderTree private constructor(val roots: List<LocalFolderNode>) {
    private val nodes = HashMap<String, LocalFolderNode>().apply { roots.forEach { register(it) } }

    fun node(key: String): LocalFolderNode? = nodes[key]

    private fun HashMap<String, LocalFolderNode>.register(node: LocalFolderNode) {
        put(node.key, node)
        node.subfolders.forEach { register(it) }
    }

    private class Draft(val key: String, val path: String) {
        val name = separators(path).let { path.trimEnd(*it).takeLastWhile { char -> char !in it } }.ifEmpty { path }
        val children = ArrayList<Draft>()
        val tracks = ArrayList<LocalTrack>()

        fun build(parentKey: String?): LocalFolderNode = LocalFolderNode(
            key = key,
            name = name,
            path = path,
            parentKey = parentKey,
            subfolders = children.sortedBy { it.name.lowercase(Locale.ROOT) }.map { it.build(key) },
            ownTracks = tracks
        )
    }

    private class Builder(folders: List<LocalFolder>) {
        private val libraryRoots = folders.map { folderKey(it.path) }.toSet().let { keys ->
            keys.filter { key -> keys.none { isInside(key, it) } }
        }
        private val drafts = HashMap<String, Draft>()
        private val roots = ArrayList<Draft>()

        fun folder(path: String): Draft {
            val key = folderKey(path)
            drafts[key]?.let { return it }
            val draft = Draft(key, path)
            drafts[key] = draft
            val nested = key !in libraryRoots && libraryRoots.any { isInside(key, it) }
            val siblings = if (nested) folder(parentPath(path)).children else roots
            siblings += draft
            return draft
        }

        fun build(): List<LocalFolderNode> =
            roots.sortedBy { it.name.lowercase(Locale.ROOT) }.map { it.build(null) }
    }

    companion object {
        private const val DRIVE_SEPARATOR_INDEX = 2
        private val POSIX_SEPARATORS = charArrayOf('/')

        fun of(folders: List<LocalFolder>, tracks: List<LocalTrack>): LocalFolderTree {
            val builder = Builder(folders)
            tracks.groupBy { parentPath(it.path) }.forEach { (path, items) -> builder.folder(path).tracks += items }
            return LocalFolderTree(builder.build())
        }

        private fun isPosix(path: String): Boolean = path.startsWith('/')

        private fun separators(path: String): CharArray = if (isPosix(path)) POSIX_SEPARATORS else PATH_SEPARATORS

        private fun folderKey(path: String): String =
            if (isPosix(path)) path.trimEnd('/').ifEmpty { "/" } else LocalMusicIdentity.normalizePathKey(path)

        private fun isInside(key: String, rootKey: String): Boolean =
            key != rootKey && key.startsWith(if (rootKey.endsWith('/')) rootKey else "$rootKey/")

        private fun parentPath(path: String): String {
            val end = path.lastIndexOfAny(separators(path))
            val isFileSystemRoot = end == if (isPosix(path)) 0 else DRIVE_SEPARATOR_INDEX
            return path.take(if (isFileSystemRoot) end + 1 else end.coerceAtLeast(0))
        }
    }
}
