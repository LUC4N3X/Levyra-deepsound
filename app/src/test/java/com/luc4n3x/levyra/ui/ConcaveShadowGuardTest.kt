package com.luc4n3x.levyra.ui

import com.luc4n3x.levyra.domain.MiniArtworkShape
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConcaveShadowGuardTest {
    @Test
    fun noShadowIsDrawnOnAPolygonOrMorphShape() {
        val violations = uiSources().flatMap { file ->
            val lines = Files.readAllLines(file)
            lines.indices.filter { shadowMarker.containsMatchIn(lines[it]) && !zeroShadow.containsMatchIn(lines[it]) }
                .filter { index -> shadowUsesConcaveShape(lines, index) }
                .map { index -> "${file.invariantSeparatorsPathString}:${index + 1}: ${lines[index].trim()}" }
        }
        assertEquals("Shadows on concave shapes stall the RenderThread (#1397, #1421)", emptyList<String>(), violations)
    }

    @Test
    fun guardDetectsAShadowOnAStarShape() {
        val sample = listOf(
            "val badge = MaterialShapes.Sunny.toShape()",
            "Box(Modifier.shadow(4.dp, badge))"
        )
        assertTrue(shadowUsesConcaveShape(sample, 1))
        assertTrue(shadowUsesConcaveShape(listOf("Surface(", "shape = MaterialShapes.Sunny.toShape(),", "shadowElevation = 4.dp,"), 2))
        assertFalse(shadowUsesConcaveShape(listOf("val card = RoundedCornerShape(12.dp)", "Box(Modifier.shadow(4.dp, card))"), 1))
        assertFalse(
            shadowUsesConcaveShape(
                listOf("graphicsLayer {", "shadowElevation = 20.dp.toPx()", "shape = CircleShape", "}", ".clip(rememberLevyraPlayMorphShape(playing, animated))"),
                1
            )
        )
    }

    @Test
    fun miniArtworkShadowOnlyForConvexShapes() {
        assertFalse(miniArtworkShapeIsConvex(MiniArtworkShape.Cookie))
        assertFalse(miniArtworkShapeIsConvex(MiniArtworkShape.Clover))
        assertTrue(miniArtworkShapeIsConvex(MiniArtworkShape.Circle))
        assertTrue(miniArtworkShapeIsConvex(MiniArtworkShape.Rounded))
        assertTrue(miniArtworkShapeIsConvex(MiniArtworkShape.Square))
    }

    private fun shadowUsesConcaveShape(lines: List<String>, index: Int): Boolean {
        val window = lines.subList((index - WINDOW).coerceAtLeast(0), (index + WINDOW + 1).coerceAtMost(lines.size)).joinToString("\n")
        if (window.contains("IsConvex(")) return false
        val shapes = shapeArgument.findAll(window).map { it.groupValues[1].ifEmpty { it.groupValues[2] }.trim() }.toList()
        if (shapes.isEmpty()) return concaveShape.containsMatchIn(window)
        return shapes.any { shape ->
            concaveShape.containsMatchIn(shape) || (identifier.matches(shape) && definitionIsConcave(lines, index, shape))
        }
    }

    private fun definitionIsConcave(lines: List<String>, index: Int, name: String): Boolean {
        val definition = Regex("""\bval\s+$name\b[^=]*=(.*)""")
        for (line in (index downTo (index - LOOKBACK).coerceAtLeast(0))) {
            val match = definition.find(lines[line]) ?: continue
            return concaveShape.containsMatchIn(match.groupValues[1])
        }
        return false
    }

    private fun uiSources(): List<Path> {
        val root = sequenceOf(Path.of("app/src/main/java/com/luc4n3x/levyra/ui"), Path.of("src/main/java/com/luc4n3x/levyra/ui"))
            .firstOrNull(Files::isDirectory) ?: error("ui sources not found")
        return Files.walk(root).use { paths -> paths.filter { it.extension == "kt" }.toList() }
    }

    private companion object {
        const val WINDOW = 6
        const val LOOKBACK = 60
        val shadowMarker = Regex("""\.shadow\(|shadowElevation\s*=|dropShadow\(""")
        val zeroShadow = Regex("""shadowElevation\s*=\s*0(\.dp|f)?\s*,?\s*$""")
        val concaveShape = Regex("""MaterialShapes\.|\.toShape\(|MorphShape\(|rememberLevyra\w*MorphShape|miniArtworkShape\(""")
        val shapeArgument = Regex("""\bshape\s*=\s*([^,\n]+)|\.shadow\([^,()]+,\s*([A-Za-z_][\w.]*)""")
        val identifier = Regex("""[A-Za-z_]\w*""")
    }
}
