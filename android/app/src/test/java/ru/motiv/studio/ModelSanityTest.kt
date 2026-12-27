package ru.motiv.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.motiv.studio.model.EffectSettings
import ru.motiv.studio.model.EffectTool
import ru.motiv.studio.model.RetouchSettings
import ru.motiv.studio.model.RetouchTool
import ru.motiv.studio.model.amount
import ru.motiv.studio.model.autoPortrait
import ru.motiv.studio.model.effectRecipes
import ru.motiv.studio.model.tonesFor
import ru.motiv.studio.model.toolsFor
import ru.motiv.studio.model.withAmount
import ru.motiv.studio.updater.UpdateRepository

class ModelSanityTest {
    @Test
    fun versionComparisonIsStrictlyNewer() {
        assertTrue(UpdateRepository.isNewer(latestVersionCode = 3, currentVersionCode = 2))
        assertFalse(UpdateRepository.isNewer(latestVersionCode = 2, currentVersionCode = 2))
        assertFalse(UpdateRepository.isNewer(latestVersionCode = 1, currentVersionCode = 2))
    }

    @Test
    fun emptyRetouchIsNeutralAndAutoPortraitIsActive() {
        assertFalse(RetouchSettings().isActive)
        val auto = autoPortrait()
        assertTrue(auto.isActive)
        assertTrue(auto.smooth > 0 && auto.eyeBrighten > 0 && auto.teeth > 0)
    }

    @Test
    fun amountsClampToSafeRanges() {
        val settings = RetouchSettings().withAmount(RetouchTool.SMOOTH, 250).withAmount(RetouchTool.FACE_SLIM, -999)
        assertEquals(100, settings.amount(RetouchTool.SMOOTH))
        assertEquals(-50, settings.amount(RetouchTool.FACE_SLIM))
        assertEquals(55, settings.withAmount(RetouchTool.EYE_COLOR, 55).amount(RetouchTool.EYE_COLOR))
    }

    @Test
    fun everyTonePaletteIsNonEmptyAndToolsCoverAllGroups() {
        for (tool in RetouchTool.entries) {
            if (tool.group == ru.motiv.studio.model.RetouchGroup.SKIN && tool != RetouchTool.AUTO) continue
            if (tool.group == ru.motiv.studio.model.RetouchGroup.SHAPE) continue
            if (tool == RetouchTool.TEETH || tool == RetouchTool.EYELINER || tool == RetouchTool.MASCARA || tool == RetouchTool.LIQUIFY) continue
            assertTrue("No palette for $tool", tonesFor(tool).isNotEmpty())
        }
        for (group in ru.motiv.studio.model.RetouchGroup.entries) assertTrue(toolsFor(group).isNotEmpty())
    }

    @Test
    fun effectRecipesAndAmountsAreBounded() {
        assertTrue(effectRecipes.isNotEmpty())
        for ((_, values, _) in effectRecipes) {
            assertTrue(values.isActive)
            for (tool in EffectTool.entries) {
                val value = values.amount(tool)
                assertTrue(value in 0..100)
            }
        }
        assertEquals(100, EffectSettings().withAmount(EffectTool.GLOW, 300).glow)
        assertFalse(EffectSettings(leakTone = 2).isActive)
    }
}
