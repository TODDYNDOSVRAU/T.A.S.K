package com.tal.task

import android.content.Context
import android.view.inputmethod.EditorInfo
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.common.Links
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.screens.heightScaleDisplayName
import helium314.keyboard.settings.screens.resolveActiveThemeSummary
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class TaskV48PolishTest {

    private fun freshContext(): Context {
        val ctx: Context = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("task_hitbox_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        TaskHitboxBridge::class.java.getDeclaredField("prefsLoaded").apply {
            isAccessible = true
            setBoolean(TaskHitboxBridge, false)
        }
        TaskHitboxBridge.ensureInitialized(ctx)
        TaskHitboxBridge.resetThumbCalibration(ctx)
        TaskHitboxBridge.onFieldStarted(ctx, EditorInfo(), "pt-BR")
        return ctx
    }

    @Test
    fun learnedWords_individualRemovalAndUndoRestorePreservesOtherWords() {
        val ctx = freshContext()
        TaskHitboxBridge.onAutocorrectReverted("RAEL", "REAL")
        TaskHitboxBridge.onAutocorrectReverted("TARKAS", "TARCAS")

        val initial = TaskHitboxBridge.getLearnedWordsList(ctx)
        assertEquals(listOf("TARKAS", "RAEL"), initial)
        assertTrue(TaskHitboxBridge.shouldBlockAutoCorrection("RAEL"))
        assertTrue(TaskHitboxBridge.shouldBlockAutoCorrection("TARKAS"))

        // Remove only RAEL; TARKAS must stay protected
        assertTrue(TaskHitboxBridge.removeLearnedWord(ctx, "RAEL"))
        assertEquals(listOf("TARKAS"), TaskHitboxBridge.getLearnedWordsList(ctx))
        assertFalse(TaskHitboxBridge.shouldBlockAutoCorrection("RAEL"))
        assertTrue(TaskHitboxBridge.shouldBlockAutoCorrection("TARKAS"))

        // Removing again returns false cleanly
        assertFalse(TaskHitboxBridge.removeLearnedWord(ctx, "RAEL"))

        // 1-tap Undo restores RAEL immediately
        TaskHitboxBridge.restoreLearnedWord(ctx, "RAEL")
        assertTrue(TaskHitboxBridge.getLearnedWordsList(ctx).contains("RAEL"))
        assertTrue(TaskHitboxBridge.shouldBlockAutoCorrection("RAEL"))
    }

    @Test
    fun visualizerModeLabels_useClearPortugueseWithoutAcronyms() {
        assertEquals(
            listOf("Desligado", "Sutil", "Zonas", "Técnico"),
            TaskHitboxBridge.VisualizerMode.entries.map { it.label }
        )
    }

    @Test
    fun heightScaleDisplayName_centersFactoryDefaultAsPadrao() {
        assertEquals("Compacto", heightScaleDisplayName(0.96f))
        assertEquals("Padrão", heightScaleDisplayName(Defaults.PREF_KEYBOARD_HEIGHT_SCALE[0]))
        assertEquals("Alto", heightScaleDisplayName(1.12f))
        assertEquals("Extra", heightScaleDisplayName(1.18f))
    }

    @Test
    fun activeThemeSummary_reflectsAutoDayNightAndFixedThemes() {
        val ctx = RuntimeEnvironment.getApplication()
        val prefs = ctx.getSharedPreferences("theme_summary_test", Context.MODE_PRIVATE)

        prefs.edit()
            .putBoolean(Settings.PREF_THEME_DAY_NIGHT, true)
            .putString(Settings.PREF_THEME_COLORS, KeyboardTheme.THEME_TAL_LIGHT)
            .putString(Settings.PREF_THEME_COLORS_NIGHT, KeyboardTheme.THEME_TAL_DARK)
            .commit()
        assertEquals("Automático", resolveActiveThemeSummary(prefs))

        prefs.edit()
            .putBoolean(Settings.PREF_THEME_DAY_NIGHT, false)
            .putString(Settings.PREF_THEME_COLORS, KeyboardTheme.THEME_TAL_LIGHT)
            .putString(Settings.PREF_THEME_COLORS_NIGHT, KeyboardTheme.THEME_TAL_LIGHT)
            .commit()
        assertEquals("Claro", resolveActiveThemeSummary(prefs))

        prefs.edit()
            .putBoolean(Settings.PREF_THEME_DAY_NIGHT, false)
            .putString(Settings.PREF_THEME_COLORS, KeyboardTheme.THEME_TASK_EMERALD)
            .putString(Settings.PREF_THEME_COLORS_NIGHT, KeyboardTheme.THEME_TASK_EMERALD)
            .commit()
        assertEquals("Esmeralda", resolveActiveThemeSummary(prefs))

        prefs.edit()
            .putBoolean(Settings.PREF_THEME_DAY_NIGHT, true)
            .putString(Settings.PREF_THEME_COLORS, KeyboardTheme.THEME_DYNAMIC)
            .putString(Settings.PREF_THEME_COLORS_NIGHT, KeyboardTheme.THEME_DYNAMIC)
            .commit()
        assertEquals("Sistema", resolveActiveThemeSummary(prefs))
    }

    @Test
    fun githubUpdateLinks_areDistinctTargets() {
        assertNotEquals(Links.GITHUB_LATEST_APK, Links.GITHUB_RELEASES)
        assertTrue(Links.GITHUB_LATEST_APK.endsWith("/releases/latest"))
        assertTrue(Links.GITHUB_RELEASES.endsWith("/releases"))
    }
}
