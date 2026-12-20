package com.tal.task

import android.content.Context
import android.view.inputmethod.EditorInfo
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.LatinIME
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowLooper
import kotlin.math.abs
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
class TaskBayesianDecoderTest {

    init {
        ShadowLog.setupLogging()
        ShadowLog.stream = System.out
    }

    private fun setupFreshKeyboard(): Pair<LatinIME, Keyboard> {
        val ctx: Context = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("task_hitbox_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        TaskHitboxBridge::class.java.getDeclaredField("prefsLoaded").apply {
            isAccessible = true
            setBoolean(TaskHitboxBridge, false)
        }
        TaskHitboxBridge.setPostureOverrideForTest(null)
        val latinIME = Robolectric.setupService(LatinIME::class.java)
        val switcher = KeyboardSwitcher.getInstance()
        switcher.onCreateInputView(latinIME, true)
        switcher.reloadMainKeyboard()
        val kb = assertNotNull(switcher.keyboard)
        TaskHitboxBridge.onFieldStarted(latinIME, EditorInfo(), "pt-BR")
        awaitPtTrieLoaded(latinIME)
        TaskHitboxBridge.resetThumbCalibration(latinIME)
        TaskHitboxBridge.resetTelemetry()
        return latinIME to kb
    }

    private fun awaitPtTrieLoaded(ctx: Context) {
        val deadline = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < deadline) {
            if (TaskHitboxBridge.getTelemetrySnapshot(ctx).estimatedTrieRamKb > 0) return
            Thread.sleep(10L)
        }
    }

    @Test
    fun coreLock32Percent_protectsDeliberateCenteredTaps() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyW = assertNotNull(kb.getKey('w'.code))
        // After 't', 'e' is massively more probable than 'w', yet centered taps inside W's 32% core MUST stay W.
        TaskHitboxBridge.updateFullTextContext(latinIME, "t", "pt-BR")
        for (dx in floatArrayOf(-0.15f, -0.08f, 0.0f, 0.08f, 0.15f)) {
            val px = (keyW.hitBox.exactCenterX() + keyW.hitBox.width() * dx).toInt()
            val res = TaskHitboxBridge.resolveKeyForPointer(0, kb, px, keyW.hitBox.centerY(), keyW, false)
            assertEquals('w'.code, res?.code, "32% core tap on W at dx=$dx must never be hijacked")
        }
    }

    @Test
    fun asymmetricCorrectionLearning_quicklyRescuesLeftBiasedETaps() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyW = assertNotNull(kb.getKey('w'.code))
        val keyE = assertNotNull(kb.getKey('e'.code))
        val tapY = keyW.hitBox.centerY()

        // Train 3 quick Backspace corrections: user hit right edge of W (+0.26w), erased, and typed E
        val wrongX = (keyW.hitBox.exactCenterX() + keyW.hitBox.width() * 0.26f).toInt()
        repeat(3) {
            TaskHitboxBridge.updateFullTextContext(latinIME, "", "pt-BR")
            val rW = TaskHitboxBridge.resolveKeyForPointer(0, kb, wrongX, tapY, keyW, true)
            assertEquals('w'.code, rW?.code)
            TaskHitboxBridge.onTapCommitted(0, 'w'.code)
            TaskHitboxBridge.onBackspaceCommitted(0)
            val rE = TaskHitboxBridge.resolveKeyForPointer(0, kb, keyE.hitBox.centerX(), tapY, keyE, true)
            assertEquals('e'.code, rE?.code)
            TaskHitboxBridge.onTapCommitted(0, 'e'.code)
        }

        val snap = TaskHitboxBridge.getTelemetrySnapshot(latinIME)
        assertTrue(snap.learnedCorrectionPairs >= 3, "All 3 Backspace corrections must be learned")

        // Now after 't', hitting W at +0.26w (outside 32% core) must be rescued cleanly to 'e' by the 2D Gaussian + confusion!
        TaskHitboxBridge.updateFullTextContext(latinIME, "t", "pt-BR")
        val rescued = TaskHitboxBridge.resolveKeyForPointer(0, kb, wrongX, tapY, keyW, false)
        assertEquals('e'.code, rescued?.code, "After 3 W->E corrections, +0.26w on W after 't' must rescue to E")
    }

    @Test
    fun postureSeparation_isolatesOneHandedFromNormalProfile() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyE = assertNotNull(kb.getKey('e'.code))
        val leftTapX = (keyE.hitBox.exactCenterX() - keyE.hitBox.width() * 0.24f).toInt()
        val tapY = keyE.hitBox.centerY()

        // Train ONLY in ONE_HANDED posture
        TaskHitboxBridge.setPostureOverrideForTest(TaskHitboxBridge.Posture.ONE_HANDED)
        assertEquals("Uma mão", TaskHitboxBridge.getTelemetrySnapshot(latinIME).activePostureLabel)
        repeat(20) {
            TaskHitboxBridge.updateFullTextContext(latinIME, "", "pt-BR")
            TaskHitboxBridge.resolveKeyForPointer(0, kb, leftTapX, tapY, keyE, true)
            TaskHitboxBridge.onTapCommitted(0, 'e'.code)
        }
        val ohSnap = TaskHitboxBridge.getTelemetrySnapshot(latinIME)
        assertTrue(ohSnap.calibrationSamples >= 20, "One-handed posture must accumulate its own samples")
        assertTrue(ohSnap.adaptedKeyCount >= 1)

        // Switch back to NORMAL posture -> must remain completely untouched (0 samples)!
        TaskHitboxBridge.setPostureOverrideForTest(TaskHitboxBridge.Posture.NORMAL)
        val normalSnap = TaskHitboxBridge.getTelemetrySnapshot(latinIME)
        assertEquals("Normal", normalSnap.activePostureLabel)
        assertEquals(0, normalSnap.calibrationSamples, "One-handed calibration must NEVER contaminate Normal profile")
        assertEquals(0, normalSnap.adaptedKeyCount)

        TaskHitboxBridge.setPostureOverrideForTest(null)
    }

    @Test
    fun elasticDecayAndBounds_preventRunawayDriftOver500Taps() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyE = assertNotNull(kb.getKey('e'.code))
        val extremeLeftX = (keyE.hitBox.exactCenterX() - keyE.hitBox.width() * 0.35f).toInt()
        val tapY = keyE.hitBox.centerY()

        // 300 extreme left taps -> must saturate cleanly within MAX_KEY_MEAN_DX (0.18f), never explode
        repeat(300) {
            TaskHitboxBridge.updateFullTextContext(latinIME, "", "pt-BR")
            TaskHitboxBridge.resolveKeyForPointer(0, kb, extremeLeftX, tapY, keyE, true)
            TaskHitboxBridge.onTapCommitted(0, 'e'.code)
        }
        val peakSnap = TaskHitboxBridge.captureCalibrationSnapshot()
        val eIdx = 'e' - 'a'
        assertTrue(
            abs(peakSnap.keyMeanDx[eIdx]) <= TaskBayesianDecoder.MAX_KEY_MEAN_DX + 0.0001f,
            "keyMeanDx must stay strictly within ±18% cap (got ${peakSnap.keyMeanDx[eIdx]})"
        )
        assertTrue(peakSnap.keyMeanDx[eIdx] < -0.08f, "Extreme left taps should pull centroid noticeably left")

        // 200 centered taps -> elastic decay must relax centroid smoothly back toward center
        repeat(200) {
            TaskHitboxBridge.updateFullTextContext(latinIME, "", "pt-BR")
            TaskHitboxBridge.resolveKeyForPointer(0, kb, keyE.hitBox.centerX(), tapY, keyE, true)
            TaskHitboxBridge.onTapCommitted(0, 'e'.code)
        }
        val relaxedSnap = TaskHitboxBridge.captureCalibrationSnapshot()
        assertTrue(
            abs(relaxedSnap.keyMeanDx[eIdx]) < abs(peakSnap.keyMeanDx[eIdx]) * 0.4f,
            "Elastic decay on centered hits must pull stale centroid back toward 0"
        )
    }

    @Test
    fun layer2WholeWordRescue_fixesTranspositionsAndDoubleLettersWhilePreservingLaughter() {
        val (latinIME, _) = setupFreshKeyboard()

        // 1. Transpositions in PT-BR
        assertEquals(
            "que",
            TaskHitboxBridge.findLayer2WordRescue("qeu", null, "acho", true, true)
        )
        assertEquals(
            "tudo",
            TaskHitboxBridge.findLayer2WordRescue("tduo", null, "esta", true, true)
        )

        // 2. Accidental double letter -> exact PT word
        assertEquals(
            "casa",
            TaskHitboxBridge.findLayer2WordRescue("caasa", null, "em", true, true)
        )

        // 3. Valid double-letter words MUST NOT be touched
        assertNull(TaskHitboxBridge.findLayer2WordRescue("carro", null, null, true, true))
        assertNull(TaskHitboxBridge.findLayer2WordRescue("isso", null, null, true, true))

        // 4. Expressive laughter & elongations MUST NEVER be collapsed
        assertTrue(TaskBayesianDecoder.isExpressiveRepetition("kkkk"))
        assertTrue(TaskBayesianDecoder.isExpressiveRepetition("aaaa"))
        assertTrue(TaskBayesianDecoder.isExpressiveRepetition("hahaha"))
        assertTrue(TaskBayesianDecoder.isExpressiveRepetition("rsrs"))
        assertNull(TaskHitboxBridge.findLayer2WordRescue("kkkk", null, null, true, true))
        assertNull(TaskHitboxBridge.findLayer2WordRescue("hahaha", null, null, true, true))

        // 5. User-learned words via 1-correction shield MUST NEVER be overridden
        TaskHitboxBridge.onVerbatimWordPreferred("RAEL")
        assertNull(TaskHitboxBridge.findLayer2WordRescue("rael", null, null, true, true))
    }

    @Test
    fun calibratedInputCoords_adjustsForLearnedParallax() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyE = assertNotNull(kb.getKey('e'.code))
        val leftX = (keyE.hitBox.exactCenterX() - keyE.hitBox.width() * 0.20f).toInt()
        val tapY = keyE.hitBox.centerY()

        repeat(40) {
            TaskHitboxBridge.updateFullTextContext(latinIME, "", "pt-BR")
            TaskHitboxBridge.resolveKeyForPointer(0, kb, leftX, tapY, keyE, true)
            TaskHitboxBridge.onTapCommitted(0, 'e'.code)
        }

        val outXY = IntArray(2)
        assertTrue(TaskHitboxBridge.getCalibratedInputCoords(kb, keyE, leftX, tapY, outXY))
        assertTrue(
            outXY[0] > leftX,
            "Left-biased user tap must be calibrated rightward toward E's geometric center for AOSP C++ (raw=$leftX, cal=${outXY[0]})"
        )
    }

    @Test
    fun subtleGlyphCue_staysBoundedAndOffByDefault() {
        val (latinIME, _) = setupFreshKeyboard()
        assertFalse(TaskHitboxBridge.isSubtleGlyphCueActive())
        assertEquals(1.0f, TaskHitboxBridge.getSubtleGlyphAlphaMultiplier('e'.code))

        TaskHitboxBridge.setVisualizerMode(latinIME, TaskHitboxBridge.VisualizerMode.SUBTLE)
        assertTrue(TaskHitboxBridge.isSubtleGlyphCueActive())
        TaskHitboxBridge.updateFullTextContext(latinIME, "t", "pt-BR")
        val alphaE = TaskHitboxBridge.getSubtleGlyphAlphaMultiplier('e'.code)
        val alphaZ = TaskHitboxBridge.getSubtleGlyphAlphaMultiplier('z'.code)
        val accentE = TaskHitboxBridge.getSubtleAccentStrength('e'.code)
        val accentZ = TaskHitboxBridge.getSubtleAccentStrength('z'.code)
        assertTrue(alphaE in 0.68f..1.0f)
        assertTrue(alphaZ in 0.68f..1.0f)
        assertTrue(alphaE > alphaZ, "Probable next letter 'e' after 't' must shine brighter than 'z' ($alphaE vs $alphaZ)")
        assertTrue(accentE > 0.25f, "Probable next letter 'e' after 't' must receive subtle accent highlight ($accentE)")
        assertEquals(0f, accentZ, "Unlikely letter 'z' after 't' must have zero accent tint")

        TaskHitboxBridge.setVisualizerMode(latinIME, TaskHitboxBridge.VisualizerMode.OFF)
        assertFalse(TaskHitboxBridge.isSubtleGlyphCueActive())
    }
}
