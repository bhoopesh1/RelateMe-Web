package com.example

import com.example.domain.model.AppThemePalette
import com.example.domain.model.ConnectionStyleConfig
import com.example.domain.model.ConnectionStyleSpec
import com.example.domain.model.EdgeColorToken
import com.example.domain.model.EdgeLineStyle
import com.example.domain.model.RelationshipType
import com.example.domain.model.TreeViewMode
import com.example.domain.model.VisualMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAndConnectionStyleTest {

    @Test
    fun `connectionStyleConfig serializes and deserializes all styles cleanly`() {
        val customConfig = ConnectionStyleConfig(
            parentChild = ConnectionStyleSpec(EdgeLineStyle.ARROW, EdgeColorToken.EMERALD),
            partnership = ConnectionStyleSpec(EdgeLineStyle.DOUBLE, EdgeColorToken.ROSE),
            guardianship = ConnectionStyleSpec(EdgeLineStyle.WAVE, EdgeColorToken.TEAL),
            siblingFallback = ConnectionStyleSpec(EdgeLineStyle.DASH_DOT, EdgeColorToken.GOLD),
            customDefault = ConnectionStyleSpec(EdgeLineStyle.GLOW, EdgeColorToken.PURPLE),
            nonBioOverrideStyle = EdgeLineStyle.DOTTED
        )

        val serialized = customConfig.serialize()
        val restored = ConnectionStyleConfig.deserialize(serialized)

        assertEquals(customConfig, restored)
        assertEquals(EdgeLineStyle.ARROW, restored.specFor(RelationshipType.PARENT_CHILD).lineStyle)
        assertEquals(EdgeColorToken.EMERALD, restored.specFor(RelationshipType.PARENT_CHILD).colorToken)
        assertEquals(EdgeLineStyle.DOUBLE, restored.specFor(RelationshipType.PARTNERSHIP).lineStyle)
        assertEquals(EdgeColorToken.ROSE, restored.specFor(RelationshipType.PARTNERSHIP).colorToken)
        assertEquals(EdgeLineStyle.DOTTED, restored.nonBioOverrideStyle)
    }

    @Test
    fun `connectionStyleConfig deserialize handles blank and malformed input with defaults`() {
        val defaults = ConnectionStyleConfig()
        assertEquals(defaults, ConnectionStyleConfig.deserialize(null))
        assertEquals(defaults, ConnectionStyleConfig.deserialize(""))
        assertEquals(defaults, ConnectionStyleConfig.deserialize("UNKNOWN_TOKEN:FOO"))

        val partial = ConnectionStyleConfig.deserialize("PARTNERSHIP:GLOW:ROSE;BROKEN")
        assertEquals(EdgeLineStyle.GLOW, partial.partnership.lineStyle)
        assertEquals(EdgeColorToken.ROSE, partial.partnership.colorToken)
        assertEquals(defaults.parentChild, partial.parentChild)
    }

    @Test
    fun `connectionStyleConfig withSpec updates only targeted relationship type`() {
        val base = ConnectionStyleConfig()
        val updated = base.withSpec(
            RelationshipType.GUARDIANSHIP,
            ConnectionStyleSpec(EdgeLineStyle.ARROW, EdgeColorToken.CORAL)
        )
        assertEquals(EdgeLineStyle.ARROW, updated.guardianship.lineStyle)
        assertEquals(EdgeColorToken.CORAL, updated.guardianship.colorToken)
        assertEquals(base.parentChild, updated.parentChild)
        assertEquals(base.partnership, updated.partnership)
    }

    @Test
    fun `all theme palettes, edge styles, and 5 visual tree styles resolve safely`() {
        assertEquals(6, AppThemePalette.entries.size)
        AppThemePalette.entries.forEach { palette ->
            assertEquals(palette, AppThemePalette.safeValueOf(palette.name))
        }
        assertEquals(AppThemePalette.HERITAGE_NAVY, AppThemePalette.safeValueOf("NON_EXISTENT"))

        assertEquals(8, EdgeLineStyle.entries.size)
        EdgeLineStyle.entries.forEach { style ->
            assertEquals(style, EdgeLineStyle.safeValueOf(style.name))
        }
        assertEquals(EdgeLineStyle.SOLID, EdgeLineStyle.safeValueOf("UNKNOWN"))

        assertEquals(8, EdgeColorToken.entries.size)
        EdgeColorToken.entries.forEach { token ->
            assertEquals(token, EdgeColorToken.safeValueOf(token.name))
        }
        assertEquals(EdgeColorToken.GOLD, EdgeColorToken.safeValueOf(null))

        assertEquals(3, VisualMode.entries.size)
        VisualMode.entries.forEach { mode ->
            assertEquals(mode, VisualMode.safeValueOf(mode.name))
        }
        assertEquals(VisualMode.TRADITIONAL_TREE, VisualMode.safeValueOf("INVALID_STYLE"))
        assertTrue(TreeViewMode.entries.contains(TreeViewMode.SINGLE_BRANCH))
    }
}
