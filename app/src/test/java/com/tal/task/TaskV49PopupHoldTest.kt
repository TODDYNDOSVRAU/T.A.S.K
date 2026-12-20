package com.tal.task

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardActionListener
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.PopupKeysKeyboard
import helium314.keyboard.keyboard.PopupKeysKeyboardView
import helium314.keyboard.keyboard.PopupKeysPanel
import helium314.keyboard.keyboard.internal.PopupKeySpec
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [
        ShadowInputMethodManager2::class,
        ShadowInputMethodService::class,
        ShadowLooper::class
    ]
)
class TaskV49PopupHoldTest {

    private fun setupIme(editorInfo: EditorInfo = EditorInfo()): LatinIME {
        val ctx: Context = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("task_hitbox_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        ctx.prefs().edit()
            .putBoolean(Settings.PREF_LONG_PRESS_NO_DRAG, true)
            .putBoolean(Settings.PREF_POPUP_ADAPTIVE_FIRST, true)
            .commit()
        TaskPopupLearner.reset(ctx)
        val latinIME = Robolectric.setupService(LatinIME::class.java)
        val switcher = KeyboardSwitcher.getInstance()
        switcher.onCreateInputView(latinIME, true)
        Settings.getInstance().loadSettings(
            latinIME,
            latinIME.resources.configuration.locales[0],
            helium314.keyboard.latin.InputAttributes(editorInfo, false, latinIME.packageName)
        )
        switcher.loadKeyboard(editorInfo, Settings.getValues(), 0, null, null)
        TaskHitboxBridge.onFieldStarted(latinIME, editorInfo, "pt-BR")
        return latinIME
    }

    @Test
    fun enterKey_hasNoClipboardOrEmojiPopupInNormalTextField() {
        setupIme(EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEND
        })
        val kb = assertNotNull(KeyboardSwitcher.getInstance().keyboard)
        val enterKey = kb.sortedKeys.firstOrNull { it.hasActionKeyBackground() }
        assertNotNull(enterKey, "Enter/Action key must exist on main keyboard")
        val popups = enterKey.popupKeys
        if (popups != null) {
            assertFalse(popups.any { it.mCode == KeyCode.CLIPBOARD }, "Enter must never show Clipboard popup")
            assertFalse(popups.any { it.mCode == KeyCode.EMOJI }, "Enter must never show Emoji popup")
        }
        assertNull(popups, "Enter should have no popup menu when form does not request Prev/Next navigation")
    }

    @Test
    fun enterKey_keepsOnlyPrevNextInFormNavigationWithoutClipboardOrEmoji() {
        setupIme(EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_DONE or
                EditorInfo.IME_FLAG_NAVIGATE_NEXT or
                EditorInfo.IME_FLAG_NAVIGATE_PREVIOUS
        })
        val kb = assertNotNull(KeyboardSwitcher.getInstance().keyboard)
        val enterKey = kb.sortedKeys.firstOrNull { it.hasActionKeyBackground() }
        assertNotNull(enterKey)
        val popups = assertNotNull(enterKey.popupKeys, "Form navigation should retain Prev/Next popups")
        val codes = popups.map { it.mCode }
        assertTrue(codes.contains(KeyCode.ACTION_PREVIOUS))
        assertTrue(codes.contains(KeyCode.ACTION_NEXT))
        assertFalse(codes.contains(KeyCode.CLIPBOARD))
        assertFalse(codes.contains(KeyCode.EMOJI))
    }

    @Test
    fun popupLearner_promotesMostUsedAlternativeAndAdaptsToHabitChange() {
        val ime = setupIme()
        val kb = assertNotNull(KeyboardSwitcher.getInstance().keyboard)
        val keyA = kb.sortedKeys.first { it.label?.equals("a", ignoreCase = true) == true }
        val specs = assertNotNull(keyA.popupKeys)
        assertTrue(specs.size >= 2, "Key 'a' must have multiple popup alternatives")

        // Pick the last accent in the popup list twice
        val targetSpec = specs.last()
        val targetLabel = assertNotNull(targetSpec.mLabel)
        TaskPopupLearner.recordSelectionInternal(ime, "a", targetLabel)
        TaskPopupLearner.recordSelectionInternal(ime, "a", targetLabel)

        val reordered = assertNotNull(TaskPopupLearner.reorderPopupSpecs(ime, keyA, specs, enabled = true))
        assertEquals(targetLabel, reordered[0].mLabel, "Most-used alternative must move to index 0")

        // When toggle is OFF, original order is preserved
        val disabledOrder = assertNotNull(TaskPopupLearner.reorderPopupSpecs(ime, keyA, specs, enabled = false))
        assertEquals(specs[0].mLabel, disabledOrder[0].mLabel)

        // Habit shift: pick a different alternative repeatedly -> overtakes due to recency decay
        val secondSpec = specs[1]
        val secondLabel = assertNotNull(secondSpec.mLabel)
        repeat(4) { TaskPopupLearner.recordSelectionInternal(ime, "a", secondLabel) }
        val shifted = assertNotNull(TaskPopupLearner.reorderPopupSpecs(ime, keyA, specs, enabled = true))
        assertEquals(secondLabel, shifted[0].mLabel, "New habit should smoothly become index 0")

        // Reset + Undo restores learned popup ordering
        val snap = TaskHitboxBridge.captureCalibrationSnapshot()
        TaskHitboxBridge.resetThumbCalibration(ime)
        val afterReset = assertNotNull(TaskPopupLearner.reorderPopupSpecs(ime, keyA, specs, enabled = true))
        assertEquals(specs[0].mLabel, afterReset[0].mLabel)

        TaskHitboxBridge.restoreCalibrationSnapshot(ime, snap)
        val afterUndo = assertNotNull(TaskPopupLearner.reorderPopupSpecs(ime, keyA, specs, enabled = true))
        assertEquals(secondLabel, afterUndo[0].mLabel)
    }

    @Test
    fun popupLearner_handlesPunctuationKeysAndBlocksPasswordLearning() {
        val ime = setupIme()
        val kb = assertNotNull(KeyboardSwitcher.getInstance().keyboard)
        val periodKey = kb.sortedKeys.firstOrNull { it.label == "." }
        if (periodKey != null && (periodKey.popupKeys?.size ?: 0) >= 2) {
            val specs = periodKey.popupKeys!!
            val target = specs.last()
            val label = assertNotNull(target.mLabel)
            TaskPopupLearner.recordSelectionInternal(ime, ".", label)
            val reordered = assertNotNull(TaskPopupLearner.reorderPopupSpecs(ime, periodKey, specs, enabled = true))
            assertEquals(label, reordered[0].mLabel)
        }

        // Password field must block recording
        TaskPopupLearner.reset(ime)
        val pwEditor = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        TaskHitboxBridge.onFieldStarted(ime, pwEditor, "pt-BR")
        assertFalse(TaskHitboxBridge.isLearningAllowedForField())
        val keyA = kb.sortedKeys.first { it.label?.equals("a", ignoreCase = true) == true }
        val specsA = assertNotNull(keyA.popupKeys)
        val dummyPopupKb = PopupKeysKeyboard.Builder(ime, keyA, kb, false, 80, 100, android.graphics.Paint(), specsA).build()
        val lastKey = dummyPopupKb.sortedKeys.last { !it.isSpacer }
        TaskPopupLearner.recordSelection(ime, "a", lastKey)
        assertTrue(TaskPopupLearner.captureSnapshot().isEmpty(), "Password field must never record popup usage")
    }

    @Test
    fun zeroDragLongPress_selectsAndCommitsDefaultKeyWithoutDraggingUp() {
        val ime = setupIme()
        val kb = assertNotNull(KeyboardSwitcher.getInstance().keyboard)
        val keyA = kb.sortedKeys.first { it.label?.equals("a", ignoreCase = true) == true }
        val specs = assertNotNull(keyA.popupKeys)
        val popupKb = PopupKeysKeyboard.Builder(ime, keyA, kb, false, 80, 100, android.graphics.Paint(), specs).build()
        val expectedDefault = assertNotNull(popupKb.defaultKey, "PopupKeysKeyboard must expose defaultKey")
        assertEquals(specs[0].mCode, expectedDefault.code)

        val panelView = android.view.LayoutInflater.from(ime)
            .inflate(R.layout.popup_keys_keyboard, null)
            .findViewById<PopupKeysKeyboardView>(R.id.popup_keys_keyboard_view)
        panelView.setKeyboard(popupKb)
        panelView.setParentKeyId("a")

        var committedCode = Int.MIN_VALUE
        var committedText: String? = null
        val listener = object : KeyboardActionListener by KeyboardActionListener.EMPTY_LISTENER {
            override fun onCodeInput(codePoint: Int, x: Int, y: Int, isKeyRepeat: Boolean) {
                committedCode = codePoint
            }
            override fun onTextInput(text: String?) {
                committedText = text
            }
        }
        val dummyController = object : PopupKeysPanel.Controller {
            override fun onDismissPopupKeysPanel() {}
            override fun onCancelPopupKeysPanel() {}
            override fun onShowPopupKeysPanel(panel: PopupKeysPanel) {}
        }
        val mListenerField = PopupKeysKeyboardView::class.java.getDeclaredField("mListener").apply { isAccessible = true }
        mListenerField.set(panelView, listener)
        val mControllerField = PopupKeysKeyboardView::class.java.getDeclaredField("mController").apply { isAccessible = true }
        mControllerField.set(panelView, dummyController)

        // Simulate finger holding DOWN on the parent key far BELOW the popup strip (y = popupHeight + 180)
        // and releasing immediately with ZERO upward drag!
        val belowPopupY = popupKb.mOccupiedHeight + 180
        val centerX = popupKb.defaultCoordX
        panelView.onDownEvent(centerX, belowPopupY, 0, 1000L)
        assertTrue(expectedDefault.isPressed, "Default 1st option must highlight immediately on hold")

        panelView.onUpEvent(centerX, belowPopupY, 0, 1150L)
        val gotExpected = (committedCode == expectedDefault.code) || (committedText == expectedDefault.outputText)
        assertTrue(gotExpected, "Releasing without dragging must commit default 1st option (got code=$committedCode text=$committedText)")
    }

    @Test
    fun defaults_haveBothNewPopupTogglesEnabled() {
        assertTrue(Defaults.PREF_LONG_PRESS_NO_DRAG)
        assertTrue(Defaults.PREF_POPUP_ADAPTIVE_FIRST)
    }
}
