package com.luc4n3x.levyra.data.editorial

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorialTransformationsTest {
    private val blur = object : Transformation() {
        override val cacheKey = "blur"
        override suspend fun transform(input: Bitmap, size: Size) = input
    }

    @Test
    fun badgeRemovalRunsBeforeTheCallerTransformationsWithSoftwareOutput() {
        val chain = editorialTransformations(listOf(blur), allowHardware = true)

        assertEquals(2, chain.size)
        assertFalse((chain.first() as EditorialBadgeRemoval).hardwareOutput)
        assertSame(blur, chain.last())
    }

    @Test
    fun badgeRemovalAloneKeepsTheRequestedHardwareOutput() {
        assertTrue((editorialTransformations(emptyList(), allowHardware = true).single() as EditorialBadgeRemoval).hardwareOutput)
        assertFalse((editorialTransformations(emptyList(), allowHardware = false).single() as EditorialBadgeRemoval).hardwareOutput)
    }
}
