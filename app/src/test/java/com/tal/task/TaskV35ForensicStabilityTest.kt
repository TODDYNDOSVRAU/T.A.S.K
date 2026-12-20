// SPDX-License-Identifier: GPL-3.0-only
package com.tal.task

import android.content.Context
import android.graphics.RectF
import android.view.inputmethod.EditorInfo
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.keyboard.Key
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
import java.util.Random
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [
        ShadowInputMethodManager2::class,
        ShadowInputMethodService::class,
        ShadowLooper::class
    ]
)
class TaskV35ForensicStabilityTest {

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

    private fun geometricHitKey(kb: Keyboard, x: Int, y: Int): Key? {
        var best: Key? = null
        var minDist = Int.MAX_VALUE
        for (k in kb.getNearestKeys(x, y)) {
            if (!k.isOnKey(x, y)) continue
            val d = k.squaredDistanceToEdge(x, y)
            if (best == null || d < minDist || (d == minDist && k.code > best.code)) {
                minDist = d
                best = k
            }
        }
        return best
    }

    @Test
    fun unilateralThumbBiasNeverTeleportsCoreTaps() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyW = assertNotNull(kb.getKey('w'.code))
        val keyE = assertNotNull(kb.getKey('e'.code))
        val keyR = assertNotNull(kb.getKey('r'.code))

        val baselineE = RectF()
        assertTrue(TaskHitboxBridge.getTargetZoneCopyForTest(kb, 'e', baselineE))

        // 150 strongly left-biased taps on 'e' (-0.22 * w)
        val leftTapX = (keyE.hitBox.exactCenterX() - keyE.hitBox.width() * 0.22f).toInt()
        val tapY = keyE.hitBox.centerY()
        repeat(150) {
            TaskHitboxBridge.updateFullTextContext(latinIME, "", "pt-BR")
            val res = TaskHitboxBridge.resolveKeyForPointer(0, kb, leftTapX, tapY, keyE, true)
            assertEquals('e'.code, res?.code)
            TaskHitboxBridge.onTapCommitted(0, 'e'.code)
        }

        val adaptedE = RectF()
        assertTrue(TaskHitboxBridge.getTargetZoneCopyForTest(kb, 'e', adaptedE))
        assertTrue(
            adaptedE.left < baselineE.left - 3f,
            "150 left-biased taps on 'e' must grow E's left boundary leftward (before=${baselineE.left}, after=${adaptedE.left})"
        )
        assertTrue(
            adaptedE.left >= keyW.hitBox.exactCenterX() + keyW.hitBox.width() * 0.25f,
            "E left growth must still protect W's 52% core"
        )

        // Bug #1 regression guard: tapping 'e' slightly RIGHT of center (+0.12*w, +0.18*w) must NEVER teleport to 'r'
        TaskHitboxBridge.updateFullTextContext(latinIME, "t", "pt-BR")
        for (offset in floatArrayOf(-0.18f, 0.0f, 0.12f, 0.18f)) {
            val probeX = (keyE.hitBox.exactCenterX() + keyE.hitBox.width() * offset).toInt()
            val resolved = TaskHitboxBridge.resolveKeyForPointer(0, kb, probeX, tapY, keyE, false)
            assertEquals(
                'e'.code,
                resolved?.code,
                "Core tap on 'e' at offset=${offset}w must NEVER teleport to neighbor after unilateral bias"
            )
        }
        assertEquals(
            'w'.code,
            TaskHitboxBridge.resolveKeyForPointer(0, kb, keyW.hitBox.centerX(), keyW.hitBox.centerY(), keyW, false)?.code
        )
        assertEquals(
            'r'.code,
            TaskHitboxBridge.resolveKeyForPointer(0, kb, keyR.hitBox.centerX(), keyR.hitBox.centerY(), keyR, false)?.code
        )
    }

    @Test
    fun chatHistoryAndTyposNeverHijackHitboxes() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyR = assertNotNull(kb.getKey('r'.code))
        val keyM = assertNotNull(kb.getKey('m'.code))

        val chatHistory = "bom dia ontem fomos para casa resolver um problema importante sobre trabalho " +
            "depois escrevi cazq sem querer no meio da conversa porque estava correndo muito " +
            "agora vamos falar sobre o ca"
        TaskHitboxBridge.updateFullTextContext(latinIME, chatHistory, "pt-BR")

        val probZ = TaskHitboxBridge.getCharProbForTest('z')
        val probS = TaskHitboxBridge.getCharProbForTest('s')
        val probR = TaskHitboxBridge.getCharProbForTest('r')
        assertTrue(
            probZ < 0.05f,
            "One-off typo 'cazq' in chat history must not poison next-char prob for 'z' (got $probZ)"
        )
        assertTrue(
            probS < 0.48f,
            "Single chat occurrence of 'casa' must not create a >48% Dirac-delta spike on 's' (got $probS)"
        )
        assertTrue(
            probR > 0.04f,
            "Valid lexicon continuation 'r' ('carro'/'carta') must remain healthy alongside topic 'casa' (got $probR)"
        )

        // Masculine cue 'o' before short prefix 'es' ("o estado"/"o espaco") must NEVER spike 'o' ("eso...")
        TaskHitboxBridge.updateFullTextContext(latinIME, "o es", "pt-BR")
        val probOAfterOEs = TaskHitboxBridge.getCharProbForTest('o')
        assertTrue(
            probOAfterOEs < 0.08f,
            "Masculine cue 'o' must not hijack short prefix 'es' (got probO=$probOAfterOEs)"
        )
        // Feminine cue 'a' before short prefix 'es' ("a escola"/"a estrada") must NEVER spike 'a' ("esa...")
        TaskHitboxBridge.updateFullTextContext(latinIME, "a es", "pt-BR")
        val probAAfterAEs = TaskHitboxBridge.getCharProbForTest('a')
        assertTrue(
            probAAfterAEs < 0.08f,
            "Feminine cue 'a' must not hijack short prefix 'es' (got probA=$probAAfterAEs)"
        )

        // Core taps on 'r' and 'm' must still resolve cleanly
        TaskHitboxBridge.updateFullTextContext(latinIME, chatHistory, "pt-BR")
        assertEquals('r'.code, TaskHitboxBridge.resolveKeyForPointer(0, kb, keyR.hitBox.centerX(), keyR.hitBox.centerY(), keyR, false)?.code)
        assertEquals('m'.code, TaskHitboxBridge.resolveKeyForPointer(0, kb, keyM.hitBox.centerX(), keyM.hitBox.centerY(), keyM, false)?.code)
    }

    @Test
    fun twoThumbRolloverTypingPreservesBothPointersAndWordLearning() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyE = assertNotNull(kb.getKey('e'.code))
        val keyN = assertNotNull(kb.getKey('n'.code))

        // 50 overlapping 2-thumb rollover pairs: P0 DOWN 'e' -> P1 DOWN 'n' -> P0 UP 'e' -> P1 UP 'n'
        repeat(50) {
            TaskHitboxBridge.updateFullTextContext(latinIME, "", "pt-BR")
            val r0 = TaskHitboxBridge.resolveKeyForPointer(0, kb, keyE.hitBox.centerX(), keyE.hitBox.centerY(), keyE, true)
            val r1 = TaskHitboxBridge.resolveKeyForPointer(1, kb, keyN.hitBox.centerX(), keyN.hitBox.centerY(), keyN, true)
            assertEquals('e'.code, r0?.code)
            assertEquals('n'.code, r1?.code)
            TaskHitboxBridge.onTapCommitted(0, 'e'.code)
            TaskHitboxBridge.onTapCommitted(1, 'n'.code)
        }
        val afterRollover = TaskHitboxBridge.getTelemetrySnapshot(latinIME)
        assertEquals(100, afterRollover.totalTaps, "All 100 overlapping 2-thumb rollover taps must commit without dropping")

        // Now type "twste" using alternating overlapping pointers P0/P1 and verify onWordCommitted learns!
        TaskHitboxBridge.onTapCommitted(0, ' '.code)
        val baselineE = RectF()
        assertTrue(TaskHitboxBridge.getTargetZoneCopyForTest(kb, 'e', baselineE))

        val word = "twste"
        val keys = word.map { assertNotNull(kb.getKey(it.code)) }
        fun tapXFor(idx: Int): Int =
            if (idx == 1) (keys[idx].hitBox.exactCenterX() + keys[idx].hitBox.width() * 0.18f).toInt()
            else keys[idx].hitBox.centerX()

        // Rollover sequence: down(0), down(1), up(0), down(2), up(1), down(3), up(2), down(4), up(3), up(4)
        TaskHitboxBridge.resolveKeyForPointer(0, kb, tapXFor(0), keys[0].hitBox.centerY(), keys[0], true)
        TaskHitboxBridge.resolveKeyForPointer(1, kb, tapXFor(1), keys[1].hitBox.centerY(), keys[1], true)
        TaskHitboxBridge.onTapCommitted(0, word[0].code)
        TaskHitboxBridge.resolveKeyForPointer(0, kb, tapXFor(2), keys[2].hitBox.centerY(), keys[2], true)
        TaskHitboxBridge.onTapCommitted(1, word[1].code)
        TaskHitboxBridge.resolveKeyForPointer(1, kb, tapXFor(3), keys[3].hitBox.centerY(), keys[3], true)
        TaskHitboxBridge.onTapCommitted(0, word[2].code)
        TaskHitboxBridge.resolveKeyForPointer(0, kb, tapXFor(4), keys[4].hitBox.centerY(), keys[4], true)
        TaskHitboxBridge.onTapCommitted(1, word[3].code)
        TaskHitboxBridge.onTapCommitted(0, word[4].code)

        TaskHitboxBridge.onWordCommitted("twste", "teste")
        val afterWord = TaskHitboxBridge.getTelemetrySnapshot(latinIME)
        assertTrue(
            afterWord.learnedCorrectionPairs >= 1,
            "Rollover typing must keep wordTapLen synchronized so onWordCommitted learns correction pairs"
        )
        val adaptedE = RectF()
        assertTrue(TaskHitboxBridge.getTargetZoneCopyForTest(kb, 'e', adaptedE))
        assertTrue(adaptedE.left < baselineE.left, "Rollover autocorrect 'twste'->'teste' must expand E leftward")
    }

    @Test
    fun actionMoveMicroSlidesNeverCorruptLandingPointOrRescuedState() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyW = assertNotNull(kb.getKey('w'.code))
        val keyE = assertNotNull(kb.getKey('e'.code))
        val keyR = assertNotNull(kb.getKey('r'.code))

        // Context "t" makes 'e' strongly preferred over 'w' at the W/E seam
        TaskHitboxBridge.updateFullTextContext(latinIME, "t", "pt-BR")
        val seamX = keyW.hitBox.right - 2
        val seamY = keyW.hitBox.centerY()

        // ACTION_DOWN records pending rescue W -> E on pointer 0
        val downRes = TaskHitboxBridge.resolveKeyForPointer(0, kb, seamX, seamY, keyW, true)
        assertEquals('e'.code, downRes?.code, "Outer right seam of W after 't' must rescue to E")

        // Simulate 6 high-frequency 120 Hz ACTION_MOVE micro-slides drifting rightward onto R
        for (step in 1..6) {
            val slideX = keyE.hitBox.centerX() + step * (keyE.hitBox.width() / 6)
            val geo = geometricHitKey(kb, slideX, seamY) ?: keyR
            TaskHitboxBridge.resolveKeyForPointer(0, kb, slideX, seamY, geo, false)
        }

        val anchor = IntArray(2)
        val hasAnchor = TaskHitboxBridge.getRescuedAnchor(0, keyE, keyR.hitBox.centerX(), seamY, anchor)
        assertTrue(hasAnchor, "ACTION_MOVE micro-slides must NOT erase pointer 0's rescued landing state")
        assertTrue(
            anchor[0] < keyE.hitBox.centerX(),
            "Rescued anchor must reflect original W-seam landing point (< centerX), not ACTION_MOVE drift onto R"
        )

        TaskHitboxBridge.onTapCommitted(0, 'e'.code)
        val snap = TaskHitboxBridge.getTelemetrySnapshot(latinIME)
        assertEquals(1, snap.totalTaps)
        assertEquals(1, snap.rescuedTaps)
        assertEquals('w', snap.lastGeoChar, "Committed telemetry must preserve original ACTION_DOWN geoChar 'w'")
        assertEquals('e', snap.lastResChar)
    }

    @Test
    fun rescuedTapsNeverTriggerSelfReinforcingFeedbackLoop() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyW = assertNotNull(kb.getKey('w'.code))
        val seamX = keyW.hitBox.right - 2
        val seamY = keyW.hitBox.centerY()

        // 100 consecutive rescued taps (landing on W seam, rescued to E)
        repeat(100) {
            TaskHitboxBridge.updateFullTextContext(latinIME, "t", "pt-BR")
            val res = TaskHitboxBridge.resolveKeyForPointer(0, kb, seamX, seamY, keyW, true)
            assertEquals('e'.code, res?.code)
            TaskHitboxBridge.onTapCommitted(0, 'e'.code)
        }

        val snap = TaskHitboxBridge.getTelemetrySnapshot(latinIME)
        assertEquals(
            0,
            snap.calibrationSamples,
            "Unverified rescued taps must NOT feed updateAdaptiveCalibration (prevents positive-feedback runaway)"
        )
        assertEquals(0f, snap.rowBiasX[0], 0.0001f, "Row bias X must stay 0 across unverified rescues")

        // Every point in W's 44% raw core must remain 100% W
        for (dx in floatArrayOf(-0.20f, -0.10f, 0.0f, 0.10f, 0.20f)) {
            val px = (keyW.hitBox.exactCenterX() + keyW.hitBox.width() * dx).toInt()
            val res = TaskHitboxBridge.resolveKeyForPointer(0, kb, px, seamY, keyW, false)
            assertEquals('w'.code, res?.code, "W raw core at dx=${dx}w must remain 100% W after 100 rescues")
        }
    }

    @Test
    fun softBlendedRescuedAnchorStaysInsideHitboxWithoutDeadCenterForgery() {
        val (latinIME, kb) = setupFreshKeyboard()
        val keyW = assertNotNull(kb.getKey('w'.code))
        val keyE = assertNotNull(kb.getKey('e'.code))

        TaskHitboxBridge.updateFullTextContext(latinIME, "t", "pt-BR")
        val rawX = keyW.hitBox.right - 2
        val rawY = keyW.hitBox.centerY()

        val resolved = TaskHitboxBridge.resolveKeyForPointer(0, kb, rawX, rawY, keyW, true)
        assertEquals('e'.code, resolved?.code)

        val anchorBefore = IntArray(2)
        assertTrue(TaskHitboxBridge.getRescuedAnchor(0, keyE, rawX, rawY, anchorBefore))
        assertTrue(
            anchorBefore[0] > keyE.hitBox.left && anchorBefore[0] < keyE.hitBox.centerX(),
            "Soft-blended anchor (${anchorBefore[0]}) must sit strictly inside E's left half (${keyE.hitBox.left}..${keyE.hitBox.centerX()}) — never dead-center forged"
        )

        TaskHitboxBridge.onTapCommitted(0, 'e'.code)
        val anchorAfter = IntArray(2)
        assertTrue(
            TaskHitboxBridge.getRescuedAnchor(0, keyE, rawX, rawY, anchorAfter),
            "getRescuedAnchor must also succeed right after onTapCommitted for pointer 0"
        )
        assertEquals(anchorBefore[0], anchorAfter[0])
        assertEquals(anchorBefore[1], anchorAfter[1])
    }

    @Test
    fun legacyV1ProfileAutoMigratesToV2PreservingUserShieldsAndSettings() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val prefs = ctx.getSharedPreferences("task_hitbox_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().apply {
            // Simulate a poisoned v3.4.0/v3.4.1 profile (no profile_schema key)
            putInt("sensitivity", TaskHitboxBridge.Sensitivity.SOFT.ordinal)
            putBoolean("adaptive_thumb", true)
            putInt("cal_samples", 950)
            putInt("learned_pairs", 80)
            putInt("blocked_reverts", 5)
            putFloat("rbx_0", -0.14f)
            putFloat("kmx_4", -0.30f)
            putFloat("kgl_4", 0.32f)
            putString("conf_pairs", "22:18;116:15")
            // Valid user revert shield hash for "vc"
            putString("revert_hashes", "abcd1234:3")
            commit()
        }

        TaskHitboxBridge::class.java.getDeclaredField("prefsLoaded").apply {
            isAccessible = true
            setBoolean(TaskHitboxBridge, false)
        }
        TaskHitboxBridge.ensureInitialized(ctx)

        val snap = TaskHitboxBridge.getTelemetrySnapshot(ctx)
        assertTrue(prefs.getInt("profile_schema", 0) >= 2, "Legacy v1 profile must upgrade to schema v2+")
        assertEquals(0, snap.calibrationSamples, "Poisoned v1 calibration samples must be reset")
        assertEquals(0, snap.learnedCorrectionPairs, "Poisoned v1 learned pairs must be reset")
        assertEquals(0f, snap.rowBiasX[0], 0.0001f, "Poisoned v1 rowBiasX must be reset")
        assertEquals(TaskHitboxBridge.Sensitivity.SOFT, snap.sensitivity, "User sensitivity must be preserved")
        assertTrue(snap.adaptiveEnabled, "User adaptive toggle must be preserved")
        assertEquals(1, snap.blockedAutocorrectWords, "User revert-shield hashes must be preserved across migration")
    }

    @Test
    fun thousandTapRealisticPortugueseSessionNeverDegradesOverTime() {
        val (latinIME, kb) = setupFreshKeyboard()
        val corpus = listOf(
            "bom", "dia", "tudo", "bem", "com", "voce", "hoje", "estou", "testando", "teclado",
            "novo", "para", "ver", "como", "ele", "responde", "durante", "uma", "conversa", "longa",
            "sem", "perder", "precisao", "quando", "escrevo", "rapido", "no", "celular", "porque",
            "antes", "ele", "errava", "muitas", "letras", "depois", "de", "alguns", "minutos", "agora",
            "preciso", "garantir", "que", "cada", "toque", "continue", "firme", "mesmo", "com", "ruido",
            "natural", "do", "polegar", "e", "correcoes", "frequentes", "em", "casa", "ou", "trabalho",
            "vamos", "mandar", "mensagem", "sobre", "projeto", "musica", "audio", "sistema", "tempo",
            "melhor", "qualidade", "sempre", "aqui", "na", "tela", "principal", "obrigado", "pela", "ajuda"
        )

        // Personal per-key thumb offsets simulating fast real mobile typing (Azenkot & Zhai sigmaX ~ 0.24w)
        val personalBiasX = FloatArray(26)
        personalBiasX['e' - 'a'] = -0.20f
        personalBiasX['a' - 'a'] = -0.18f
        personalBiasX['s' - 'a'] = -0.18f
        personalBiasX['d' - 'a'] = -0.14f
        personalBiasX['o' - 'a'] = 0.18f
        personalBiasX['i' - 'a'] = 0.18f
        personalBiasX['n' - 'a'] = 0.16f
        personalBiasX['r' - 'a'] = 0.14f
        val personalBiasY = 0.06f

        val rng = Random(20260350L)
        val chat = StringBuilder(4096)
        var totalLetters = 0
        var rawGeoCorrect = 0
        var taskCorrect = 0
        var first250Total = 0
        var first250Correct = 0
        var last250Total = 0
        var last250Correct = 0
        val recentOutcomes = BooleanArray(250)
        var pointerToggle = 0

        var wordIdx = 0
        while (totalLetters < 1050) {
            val word = corpus[wordIdx % corpus.size]
            wordIdx++

            // Occasionally leave a real-world typo in the chat history to stress topicWords immunity
            if (wordIdx % 17 == 0) {
                chat.append("cazq ")
            }

            var ci = 0
            while (ci < word.length && totalLetters < 1050) {
                val targetCh = word[ci]
                val targetKey = assertNotNull(kb.getKey(targetCh.code))
                val hb = targetKey.hitBox
                val cIdx = targetCh - 'a'

                // Generate realistic noisy fast-thumb touch (causes ~10% genuine cross-border misses)
                val noiseX = (rng.nextGaussian() * 0.24).toFloat().coerceIn(-0.68f, 0.68f)
                val noiseY = (rng.nextGaussian() * 0.16).toFloat().coerceIn(-0.48f, 0.48f)
                val touchX = (hb.exactCenterX() + hb.width() * (personalBiasX[cIdx] + noiseX)).toInt()
                    .coerceIn(2, kb.mOccupiedWidth - 2)
                val touchY = (hb.exactCenterY() + hb.height() * (personalBiasY + noiseY)).toInt()
                    .coerceIn(2, kb.mOccupiedHeight - 2)

                TaskHitboxBridge.updateFullTextContext(latinIME, chat, "pt-BR")

                val geoKey = geometricHitKey(kb, touchX, touchY) ?: targetKey
                val pid = pointerToggle and 1
                pointerToggle++

                val resolved = TaskHitboxBridge.resolveKeyForPointer(pid, kb, touchX, touchY, geoKey, true) ?: geoKey

                // Simulate 2 high-frequency ACTION_MOVE micro-slides (must not corrupt pending slot)
                val slideX = (touchX + (if (pid == 0) 6 else -6)).coerceIn(2, kb.mOccupiedWidth - 2)
                val slideGeo = geometricHitKey(kb, slideX, touchY) ?: geoKey
                TaskHitboxBridge.resolveKeyForPointer(pid, kb, slideX, touchY, slideGeo, false)

                TaskHitboxBridge.onTapCommitted(pid, resolved.code)

                val isGeoOk = geoKey.code == targetKey.code
                val isTaskOk = resolved.code == targetKey.code
                if (isGeoOk) rawGeoCorrect++
                if (isTaskOk) taskCorrect++
                if (first250Total < 250) {
                    first250Total++
                    if (isTaskOk) first250Correct++
                }
                recentOutcomes[totalLetters % 250] = isTaskOk
                totalLetters++

                if (isTaskOk) {
                    chat.append(targetCh)
                    ci++
                } else {
                    // User sees wrong letter, presses Backspace, and retypes target cleanly
                    chat.append(resolved.code.toChar())
                    TaskHitboxBridge.onBackspaceCommitted(pid)
                    chat.setLength(chat.length - 1)
                    TaskHitboxBridge.updateFullTextContext(latinIME, chat, "pt-BR")
                    val fixRes = TaskHitboxBridge.resolveKeyForPointer(pid, kb, hb.centerX(), hb.centerY(), targetKey, true)
                    TaskHitboxBridge.onTapCommitted(pid, (fixRes ?: targetKey).code)
                    chat.append(targetCh)
                    ci++
                }
            }
            TaskHitboxBridge.onTapCommitted(0, ' '.code)
            chat.append(' ')
        }

        for (ok in recentOutcomes) {
            last250Total++
            if (ok) last250Correct++
        }

        val rawPct = rawGeoCorrect * 100.0 / totalLetters
        val taskPct = taskCorrect * 100.0 / totalLetters
        val first250Pct = first250Correct * 100.0 / first250Total
        val last250Pct = last250Correct * 100.0 / last250Total

        // Post-1050-tap exhaustive core integrity sweep across ALL 26 letters x 5 core points = 130 probes
        TaskHitboxBridge.updateFullTextContext(latinIME, chat, "pt-BR")
        var coreProbes = 0
        var coreHits = 0
        val offsets = arrayOf(
            0f to 0f,
            -0.18f to 0f,
            0.18f to 0f,
            0f to -0.18f,
            0f to 0.18f
        )
        for (ch in 'a'..'z') {
            val k = kb.getKey(ch.code) ?: continue
            val hb = k.hitBox
            for ((ox, oy) in offsets) {
                coreProbes++
                val px = (hb.exactCenterX() + hb.width() * ox).toInt()
                val py = (hb.exactCenterY() + hb.height() * oy).toInt()
                val res = TaskHitboxBridge.resolveKeyForPointer(0, kb, px, py, k, false)
                if (res?.code == k.code) coreHits++
            }
        }

        val snap = TaskHitboxBridge.getTelemetrySnapshot(latinIME)
        println(
            "TASK_V35_BENCHMARK | taps=$totalLetters | rawGeo=${"%.2f".format(rawPct)}% | " +
                "taskV35=${"%.2f".format(taskPct)}% | first250=${"%.2f".format(first250Pct)}% | " +
                "last250=${"%.2f".format(last250Pct)}% | core=$coreHits/$coreProbes | " +
                "calSamples=${snap.calibrationSamples} | learnedPairs=${snap.learnedCorrectionPairs} | " +
                "top=${snap.topAdaptedSummary}"
        )

        assertTrue(
            taskPct > rawPct + 1.0,
            "T.A.S.K. v3.5.0 (${"%.2f".format(taskPct)}%) must meaningfully beat raw geometric accuracy (${"%.2f".format(rawPct)}%)"
        )
        assertTrue(
            last250Pct >= first250Pct - 2.0,
            "Accuracy must NOT degrade after 1,000+ taps (first250=${"%.2f".format(first250Pct)}%, last250=${"%.2f".format(last250Pct)}%)"
        )
        assertEquals(
            coreProbes,
            coreHits,
            "All $coreProbes/130 core probes across a-z must resolve 100% accurately after 1,050 noisy taps"
        )
    }

    @Test
    fun firstRevertImmediatelyLearnsCustomNameRaelAndSuggestsPrefix() {
        val (latinIME, _) = setupFreshKeyboard()
        assertFalse(TaskHitboxBridge.shouldBlockAutoCorrection("RAEL"))
        assertTrue(TaskHitboxBridge.getLearnedWordMatches("rae", 2).isEmpty())

        // User types RAEL -> autocorrected to REAL -> immediately presses Backspace ONCE
        TaskHitboxBridge.onAutocorrectReverted("RAEL", "REAL")

        assertTrue(
            TaskHitboxBridge.shouldBlockAutoCorrection("RAEL"),
            "First revert must immediately block future autocorrection of RAEL"
        )
        assertTrue(
            TaskHitboxBridge.shouldBlockAutoCorrection("Rael"),
            "Protection must match case-insensitively (Rael)"
        )
        assertTrue(
            TaskHitboxBridge.shouldBlockAutoCorrection("rael"),
            "Protection must match case-insensitively (rael)"
        )
        assertTrue(
            TaskHitboxBridge.getLearnedWordMatches("rae", 2).contains("RAEL"),
            "Prefix 'rae' must immediately surface learned word 'RAEL'"
        )
        assertFalse(TaskHitboxBridge.shouldBlockAutoCorrection("real"))

        // Wait briefly for async SharedPreferences write and verify persistence across cold reload
        Thread.sleep(150L)
        TaskHitboxBridge::class.java.getDeclaredField("prefsLoaded").apply {
            isAccessible = true
            setBoolean(TaskHitboxBridge, false)
        }
        TaskHitboxBridge.ensureInitialized(latinIME)
        assertTrue(
            TaskHitboxBridge.shouldBlockAutoCorrection("RAEL"),
            "Learned word RAEL must persist across restarts"
        )
        assertTrue(
            TaskHitboxBridge.getLearnedWordMatches("rae", 2).contains("RAEL"),
            "Learned word RAEL prefix match must persist across restarts"
        )
    }

    @Test
    fun manualEraseAndRetypeLearnsOnFirstTimeWithoutSecondAutocorrect() {
        setupFreshKeyboard()
        assertFalse(TaskHitboxBridge.shouldBlockAutoCorrection("RAEL"))

        // Autocorrect commits REAL for typed RAEL (e.g. user has instant-revert disabled or erased manually)
        TaskHitboxBridge.onWordCommitted("RAEL", "REAL")
        // User manually deletes REAL with Backspace
        TaskHitboxBridge.onCommittedWordDeleted("REAL")

        // On the very first retype of RAEL, shouldBlockAutoCorrection promotes and protects RAEL immediately
        assertTrue(
            TaskHitboxBridge.shouldBlockAutoCorrection("RAEL"),
            "Erasing REAL and retyping RAEL must learn RAEL on the very first retype"
        )
        assertTrue(
            TaskHitboxBridge.getLearnedWordMatches("rae", 2).contains("RAEL"),
            "Promoted RAEL must be added to learned custom words"
        )
    }

    @Test
    fun explicitlyPickingCorrectionUnshieldsPreviouslyShieldedWord() {
        setupFreshKeyboard()
        TaskHitboxBridge.onAutocorrectReverted("tsete", "teste")
        assertTrue(TaskHitboxBridge.shouldBlockAutoCorrection("tsete"))
        assertTrue(TaskHitboxBridge.getLearnedWordMatches("tse", 2).contains("tsete"))

        // User later taps 'teste' in suggestion strip -> unshields 'tsete' cleanly
        TaskHitboxBridge.onCorrectionExplicitlyAccepted("tsete")
        assertFalse(
            TaskHitboxBridge.shouldBlockAutoCorrection("tsete"),
            "Explicitly accepting a correction must unshield the previously shielded typo"
        )
        assertTrue(TaskHitboxBridge.getLearnedWordMatches("tse", 2).isEmpty())
    }

    @Test
    fun passwordAndNoPersonalizedFieldsNeverLearnRevertedWords() {
        val (latinIME, _) = setupFreshKeyboard()
        val sensitiveInfo = EditorInfo().apply {
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        }
        TaskHitboxBridge.onFieldStarted(latinIME, sensitiveInfo, "pt-BR")

        TaskHitboxBridge.onAutocorrectReverted("segredo", "segundo")
        TaskHitboxBridge.onVerbatimWordPreferred("segredo")

        assertFalse(
            TaskHitboxBridge.shouldBlockAutoCorrection("segredo"),
            "No-personalized-learning / incognito fields must never learn words"
        )
        assertTrue(TaskHitboxBridge.getLearnedWordMatches("seg", 2).isEmpty())
    }
}
