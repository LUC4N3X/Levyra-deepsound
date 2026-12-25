package com.luc4n3x.levyra.ui

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.unit.Density
import com.luc4n3x.levyra.ui.theme.QobuzDesign
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class QobuzGridCellTest {
    @Test
    fun cellWidthMatchesTheGridOnEveryPhoneAndTabletWidth() {
        listOf(Density(1f), Density(2f), Density(2.625f), Density(3.5f)).forEach { density ->
            val gap = with(density) { QobuzDesign.itemGap.roundToPx() }
            val padding = with(density) { QobuzDesign.gutter.roundToPx() } * 2
            listOf(GridCells.Adaptive(QobuzDesign.gridCard) to 0, GridCells.Fixed(2) to 2).forEach { (cells, columns) ->
                for (gridWidth in 320..3200 step 7) {
                    val expected = with(cells) { density.calculateCrossAxisCellSizes(gridWidth - padding, gap) }
                    val actual = with(density) { qobuzGridCellWidth(gridWidth, columns).roundToPx() }
                    assertTrue(
                        "density ${density.density}, width $gridWidth, columns $columns: $actual vs $expected",
                        expected.all { abs(it - actual) <= 1 }
                    )
                }
            }
        }
    }
}
