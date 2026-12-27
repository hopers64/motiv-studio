package ru.motiv.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.motiv.studio.model.Adjustments
import ru.motiv.studio.model.CropTransform
import ru.motiv.studio.model.EditorMode
import ru.motiv.studio.model.EditorPreset
import ru.motiv.studio.model.LayerKind
import ru.motiv.studio.model.StickerKind
import ru.motiv.studio.model.StickerPack
import ru.motiv.studio.model.motivationalTemplates

/** Pure-JVM sanity checks for the Android 2.0 document model (no Android framework needed). */
class V2SanityTest {
    @Test
    fun freeCropKeepsMinimumAreaAndBoundsInsideImage() {
        assertTrue(CropTransform.FULL.isIdentity)
        val inverted = CropTransform(left = 0.8f, top = 0.9f, right = 0.2f, bottom = 0.1f, angle = 120f).normalized()
        assertTrue(inverted.left in 0f..inverted.right)
        assertTrue(inverted.top in 0f..inverted.bottom)
        assertTrue(inverted.right <= 1f && inverted.bottom <= 1f)
        assertTrue(inverted.width >= 0.039f && inverted.height >= 0.039f)
        assertEquals(45f, inverted.angle, 0.001f)
        val custom = CropTransform(0.1f, 0.2f, 0.9f, 0.8f, -12.5f).normalized()
        assertEquals(0.8f, custom.width, 0.001f)
        assertEquals(0.6f, custom.height, 0.001f)
        assertEquals(-12.5f, custom.angle, 0.001f)
        assertFalse(custom.isIdentity)
    }

    @Test
    fun editorHasFiveModesAndFifteenPresets() {
        assertEquals(5, EditorMode.entries.size)
        assertEquals(15, EditorPreset.entries.size)
        assertEquals(15, EditorPreset.entries.distinct().size)
    }

    @Test
    fun stickerLibraryHasTwentyFourStickersAcrossAllFivePacks() {
        assertEquals(24, StickerKind.entries.size)
        for (pack in StickerPack.entries) assertTrue("Empty pack $pack", StickerKind.entries.any { it.pack == pack })
    }

    @Test
    fun templatesAreUniqueAndLayersStayInsideCanvas() {
        assertEquals(10, motivationalTemplates.size)
        assertEquals(10, motivationalTemplates.map { it.id }.distinct().size)
        for (template in motivationalTemplates) {
            assertTrue(template.title.isNotBlank())
            assertTrue(template.layers.isNotEmpty())
            for (layer in template.layers) {
                assertTrue("x out of range in ${template.id}", layer.x in 0f..1f)
                assertTrue("y out of range in ${template.id}", layer.y in 0f..1f)
                assertTrue(layer.fontSize in 0.01f..0.5f)
                assertTrue(layer.kind == LayerKind.TEXT || layer.kind == LayerKind.STICKER)
            }
        }
    }

    @Test
    fun smartEnhanceDeltasClampToManualControlRanges() {
        val base = Adjustments(exposure = 45, contrast = 90, sharpness = 90, denoise = 90)
        val boosted = base.enhancedBy(40f, 40f, 40f, 40f, 40f, 40f)
        assertEquals(50, boosted.exposure)
        assertEquals(100, boosted.contrast)
        assertEquals(100, boosted.sharpness)
        assertEquals(100, boosted.denoise)
        val neutral = base.enhancedBy(0f, 0f, 0f, 0f, 0f, 0f)
        assertEquals(base, neutral)
    }
}
