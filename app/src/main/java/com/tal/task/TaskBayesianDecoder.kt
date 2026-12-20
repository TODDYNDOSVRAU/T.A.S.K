package com.tal.task

import android.graphics.Rect
import helium314.keyboard.keyboard.Key
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Pure, zero-allocation Bayesian 2D anisotropic Gaussian spatial-language touch decoder
 * plus offline Layer-2 whole-word recovery (transposition, accidental double-letter, and
 * personal confusion + bigram reranking).
 */
object TaskBayesianDecoder {

    // Hard central core lock (32% of key width/height): deliberate centered taps are never hijacked.
    const val HARD_CORE_LOCK_RATIO = 0.32f

    // Strict anti-drift physical caps for per-key personal centroid offsets.
    const val MAX_KEY_MEAN_DX = 0.18f
    const val MAX_KEY_MEAN_DY = 0.14f
    const val MAX_KEY_GROW_X = 0.28f
    const val MAX_KEY_GROW_Y = 0.22f

    // Asymmetric learning rates: gentle on confirmed hits, 3x faster on detected corrections.
    const val EMA_HIT_ALPHA = 0.055f
    const val EMA_ERROR_ALPHA = 0.18f

    // Elastic spring-back applied on centered hits so stale drift melts away cleanly.
    const val ELASTIC_CENTER_DECAY = 0.992f
    const val ELASTIC_GROW_DECAY = 0.986f

    private const val MIN_LANG_PROB = 0.0025f

    /**
     * Resolves the highest-posterior key index inside [zoneKeys] (0 until [zoneCount]) using a
     * 2D anisotropic Gaussian spatial model anchored on each key's personal learned centroid
     * `(cx + (rowBiasX + keyMeanDx) * W, cy + (rowBiasY + keyMeanDy) * H)` combined with
     * language log-prior and personal confusion history.
     *
     * Returns the chosen index in `0 until zoneCount`, or [geoZoneIdx] when the tap lands inside
     * the hard 32% core lock or does not clear the rescue hysteresis margin.
     */
    @JvmStatic
    fun selectBestKeyIndex(
        touchX: Float,
        touchY: Float,
        geoZoneIdx: Int,
        zoneKeys: Array<Key?>,
        zoneCharIdx: IntArray,
        zoneRows: IntArray,
        zoneCount: Int,
        rowBiasX: FloatArray,
        rowBiasY: FloatArray,
        keyMeanDx: FloatArray,
        keyMeanDy: FloatArray,
        keyGrowLeft: FloatArray,
        keyGrowRight: FloatArray,
        keyGrowTop: FloatArray,
        keyGrowBottom: FloatArray,
        keyConfusion: FloatArray,
        charProbs: FloatArray,
        adaptiveEnabled: Boolean,
        isLandscape: Boolean,
        sensitivityOrdinal: Int,
        prefixLen: Int
    ): Int {
        if (geoZoneIdx !in 0 until zoneCount) return geoZoneIdx
        val geoKey = zoneKeys[geoZoneIdx] ?: return geoZoneIdx
        val gHb = geoKey.hitBox

        // 1. Hard 32% geometric core lock: deliberate center taps are never hijacked.
        val halfCoreW = gHb.width() * HARD_CORE_LOCK_RATIO * 0.5f
        val halfCoreH = gHb.height() * HARD_CORE_LOCK_RATIO * 0.5f
        if (touchX >= (gHb.exactCenterX() - halfCoreW) &&
            touchX <= (gHb.exactCenterX() + halfCoreW) &&
            touchY >= (gHb.exactCenterY() - halfCoreH) &&
            touchY <= (gHb.exactCenterY() + halfCoreH)
        ) {
            return geoZoneIdx
        }

        val baseSigmaX: Float
        val baseSigmaY: Float
        val langLambdaBase: Float
        val rescueMargin: Float
        when (sensitivityOrdinal) {
            0 -> { // SOFT
                baseSigmaX = 0.27f
                baseSigmaY = 0.30f
                langLambdaBase = 0.34f
                rescueMargin = 0.36f
            }
            2 -> { // AGGRESSIVE
                baseSigmaX = 0.33f
                baseSigmaY = 0.36f
                langLambdaBase = 0.50f
                rescueMargin = 0.16f
            }
            else -> { // STANDARD
                baseSigmaX = 0.30f
                baseSigmaY = 0.33f
                langLambdaBase = 0.42f
                rescueMargin = 0.25f
            }
        }

        // At prefixLen == 0 (first letter of word), temper language prior slightly so geometry leads,
        // while still letting personal centroids and strong bigram starters rescue off-center taps.
        val langLambda = if (prefixLen == 0) langLambdaBase * 0.68f else langLambdaBase
        val geoChar = zoneCharIdx[geoZoneIdx]
        val maxSearchX = gHb.width() * 1.45f
        val maxSearchY = gHb.height() * 1.35f

        val geoScore = scoreCandidateKey(
            touchX, touchY, geoKey, geoChar, geoChar, zoneRows[geoZoneIdx],
            rowBiasX, rowBiasY, keyMeanDx, keyMeanDy,
            keyGrowLeft, keyGrowRight, keyGrowTop, keyGrowBottom,
            keyConfusion, charProbs, adaptiveEnabled, isLandscape,
            baseSigmaX, baseSigmaY, langLambda
        )

        var bestIdx = geoZoneIdx
        var bestScore = geoScore

        for (i in 0 until zoneCount) {
            if (i == geoZoneIdx) continue
            val candKey = zoneKeys[i] ?: continue
            val cHb = candKey.hitBox
            if (abs(touchX - cHb.exactCenterX()) > maxSearchX ||
                abs(touchY - cHb.exactCenterY()) > maxSearchY
            ) {
                continue
            }
            val candChar = zoneCharIdx[i]
            val candScore = scoreCandidateKey(
                touchX, touchY, candKey, candChar, geoChar, zoneRows[i],
                rowBiasX, rowBiasY, keyMeanDx, keyMeanDy,
                keyGrowLeft, keyGrowRight, keyGrowTop, keyGrowBottom,
                keyConfusion, charProbs, adaptiveEnabled, isLandscape,
                baseSigmaX, baseSigmaY, langLambda
            )
            if (candScore > bestScore) {
                bestScore = candScore
                bestIdx = i
            }
        }

        if (bestIdx != geoZoneIdx && (bestScore - geoScore) < rescueMargin) {
            return geoZoneIdx
        }
        return bestIdx
    }

    private fun scoreCandidateKey(
        touchX: Float,
        touchY: Float,
        key: Key,
        candChar: Int,
        geoChar: Int,
        row: Int,
        rowBiasX: FloatArray,
        rowBiasY: FloatArray,
        keyMeanDx: FloatArray,
        keyMeanDy: FloatArray,
        keyGrowLeft: FloatArray,
        keyGrowRight: FloatArray,
        keyGrowTop: FloatArray,
        keyGrowBottom: FloatArray,
        keyConfusion: FloatArray,
        charProbs: FloatArray,
        adaptiveEnabled: Boolean,
        isLandscape: Boolean,
        baseSigmaX: Float,
        baseSigmaY: Float,
        langLambda: Float
    ): Float {
        val hb: Rect = key.hitBox
        val keyW = hb.width().toFloat().coerceAtLeast(1f)
        val keyH = hb.height().toFloat().coerceAtLeast(1f)
        val safeRow = row.coerceIn(0, 3)

        val personalDx: Float
        val personalDy: Float
        if (adaptiveEnabled && !isLandscape && candChar in 0..25) {
            personalDx = (rowBiasX[safeRow] + keyMeanDx[candChar]).coerceIn(-0.22f, 0.22f)
            personalDy = (rowBiasY[safeRow] + keyMeanDy[candChar]).coerceIn(-0.14f, 0.20f)
        } else {
            personalDx = 0f
            personalDy = if (!isLandscape) 0.06f else 0f
        }

        val muX = hb.exactCenterX() + personalDx * keyW
        val muY = hb.exactCenterY() + personalDy * keyH
        val dx = touchX - muX
        val dy = touchY - muY

        // Anisotropic directional tail widening: hitting to the left of E widens E's left sigma only.
        var sigmaX = baseSigmaX * keyW
        var sigmaY = baseSigmaY * keyH
        if (adaptiveEnabled && !isLandscape && candChar in 0..25) {
            val growX = if (dx < 0f) keyGrowLeft[candChar] else keyGrowRight[candChar]
            val growY = if (dy < 0f) keyGrowTop[candChar] else keyGrowBottom[candChar]
            sigmaX *= (1f + 1.15f * growX.coerceIn(0f, MAX_KEY_GROW_X))
            sigmaY *= (1f + 1.05f * growY.coerceIn(0f, MAX_KEY_GROW_Y))
        }

        val nx = dx / sigmaX
        val ny = dy / sigmaY
        val spatialLogLikelihood = -0.5f * (nx * nx + ny * ny)

        val pLang = if (candChar in 0..25) max(charProbs[candChar], MIN_LANG_PROB) else MIN_LANG_PROB
        val langLogPrior = langLambda * ln(pLang)

        val confBonus = if (adaptiveEnabled && geoChar in 0..25 && candChar in 0..25 && candChar != geoChar) {
            val c = keyConfusion[geoChar * 26 + candChar].coerceIn(0f, 8f)
            0.26f * ln(1f + c)
        } else {
            0f
        }

        return spatialLogLikelihood + langLogPrior + confBonus
    }

    /**
     * Checks if a token looks like expressive laughter or elongation (e.g. "kkk", "aaaa", "hahaha", "rsrs")
     * that must NEVER be collapsed by accidental double-letter cleanup.
     */
    @JvmStatic
    fun isExpressiveRepetition(word: String): Boolean {
        if (word.length < 3) return false
        val lower = word.lowercase()
        // 1. Any 3+ consecutive identical characters (kkk, aaa, booom, eee)
        var run = 1
        for (i in 1 until lower.length) {
            if (lower[i] == lower[i - 1]) {
                run++
                if (run >= 3) return true
            } else {
                run = 1
            }
        }
        // 2. Classic PT/EN laughter patterns (haha, hehe, hihi, kaka, rsrs)
        if (lower.length >= 4 && lower.length % 2 == 0) {
            val pair0 = lower[0]
            val pair1 = lower[1]
            var allAlternating = true
            for (i in 2 until lower.length step 2) {
                if (lower[i] != pair0 || lower[i + 1] != pair1) {
                    allAlternating = false
                    break
                }
            }
            if (allAlternating) return true
        }
        return false
    }

    /**
     * Layer-2 offline whole-word recovery for fast typing slips that single-key geometry cannot catch alone:
     * 1) Adjacent character transposition (e.g. "qeu" -> "que", "tduo" -> "tudo", "form" -> "from")
     * 2) Single accidental duplicated letter (e.g. "caasa" -> "casa", "vooce" -> "voce"), strictly
     *    skipping expressive repetitions ("kkk", "aaaa", "haha") and already-valid words.
     *
     * @param foldedTyped ASCII-folded lowercase word
     * @param exactWordFreq returns exact dictionary frequency (>0 if complete word exists in lexicon, 0 otherwise)
     * @param contextBoost returns contextual bigram/trigram/topic boost [0..1.5]
     * @param restoreDisplay maps folded word to preferred accented display form (e.g. "voce" -> "você")
     * @return best rescued word if a high-confidence match exists, or null
     */
    @JvmStatic
    fun findWholeWordRescue(
        foldedTyped: String,
        exactWordFreq: (String) -> Int,
        contextBoost: (String) -> Float,
        restoreDisplay: (String) -> String
    ): String? {
        val len = foldedTyped.length
        if (len !in 3..20) return null
        // Never override a word that already exists in the exact dictionary!
        if (exactWordFreq(foldedTyped) > 0) return null

        var bestCandidate: String? = null
        var bestScore = 0.0

        // 1. Adjacent transposition scan (e.g. "qeu" -> "que", "tduo" -> "tudo")
        val buf = foldedTyped.toCharArray()
        for (i in 0 until len - 1) {
            val a = buf[i]
            val b = buf[i + 1]
            if (a == b) continue
            buf[i] = b
            buf[i + 1] = a
            val swapped = String(buf)
            buf[i] = a
            buf[i + 1] = b

            val freq = exactWordFreq(swapped)
            if (freq > 0) {
                val ctx = contextBoost(swapped)
                val score = ln(1.0 + freq.toDouble()) + ctx * 3.5 + 1.2
                if (score > bestScore) {
                    bestScore = score
                    bestCandidate = swapped
                }
            }
        }

        // 2. Accidental single duplicate-letter collapse (e.g. "caasa" -> "casa", "vooce" -> "você")
        if (!isExpressiveRepetition(foldedTyped) && len >= 4) {
            val sb = StringBuilder(len - 1)
            for (i in 0 until len - 1) {
                if (foldedTyped[i] == foldedTyped[i + 1]) {
                    sb.setLength(0)
                    sb.append(foldedTyped, 0, i + 1)
                    sb.append(foldedTyped, i + 2, len)
                    val collapsed = sb.toString()
                    val freq = exactWordFreq(collapsed)
                    if (freq > 0) {
                        val ctx = contextBoost(collapsed)
                        val score = ln(1.0 + freq.toDouble()) + ctx * 3.5 + 0.8
                        if (score > bestScore) {
                            bestScore = score
                            bestCandidate = collapsed
                        }
                    }
                }
            }
        }

        // Require meaningful lexicon support so obscure rare words don't hijack slang/typos.
        val minScoreThreshold = if (len <= 3) 4.2 else 3.2
        val winner = bestCandidate ?: return null
        if (bestScore < minScoreThreshold) return null
        return restoreDisplay(winner)
    }

    /**
     * Computes a subtle, non-intrusive glyph alpha multiplier in [0.68f, 1.0f] for the optional SUTIL mode.
     * Probable next letters stay crisp (1.0f) while unlikely letters soften cleanly to 0.68f.
     */
    @JvmStatic
    fun computeSubtleGlyphFactor(charBoost: Float): Float {
        val clamped = charBoost.coerceIn(0f, 1f)
        return if (clamped >= 0.55f) {
            1.0f
        } else {
            min(1.0f, 0.68f + (clamped / 0.55f) * 0.32f)
        }
    }

    /**
     * Computes subtle accent tint strength in [0f, 1f] for the top probable next letters in SUTIL mode.
     * Returns 0f below 0.52 boost so only the top 2–5 probable keys receive soft luminance accenting
     * with zero grid, zero borders, and zero visual clutter.
     */
    @JvmStatic
    fun computeSubtleAccentStrength(charBoost: Float): Float {
        val clamped = charBoost.coerceIn(0f, 1f)
        if (clamped < 0.52f) return 0f
        return ((clamped - 0.52f) / 0.48f).coerceIn(0f, 1f)
    }
}
