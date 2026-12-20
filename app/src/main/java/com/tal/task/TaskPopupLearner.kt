package com.tal.task

import android.content.Context
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.internal.PopupKeySpec
import helium314.keyboard.latin.settings.Settings
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * T.A.S.K. v4.9.0 — Offline Per-Key Adaptive Popup Alternative Learner.
 *
 * Tracks which long-press popup alternative (accent, symbol, punctuation) the user selects most
 * frequently for each parent key using recency-weighted exponential decay so habit shifts adapt
 * smoothly. The top alternative is promoted to index 0 (the default zero-drag hold selection)
 * without altering the key's fixed corner hint label.
 *
 * Privacy: 100% local in SharedPreferences ("task_hitbox_prefs"), strictly disabled in password
 * fields and incognito mode, and cleared/restored together with Dynamic Tap calibration reset.
 */
object TaskPopupLearner {

    private const val PREFS_NAME = "task_hitbox_prefs"
    private const val KEY_POPUP_USAGE = "popup_usage_v1"
    private const val DECAY_FACTOR = 0.92f
    private const val MIN_SCORE_PRUNE = 0.05f
    private const val MAX_PARENTS = 64
    private const val MAX_CHOICES_PER_PARENT = 12

    private val lock = Any()
    private val generation = AtomicInteger(1)
    @Volatile private var loaded = false

    // parentKeyId (normalized lowercase) -> (choiceId (normalized lowercase) -> decayed score)
    private val usageScores = LinkedHashMap<String, LinkedHashMap<String, Float>>(32)

    @JvmStatic
    fun getGeneration(): Int = generation.get()

    @JvmStatic
    fun bumpGeneration() {
        generation.incrementAndGet()
    }

    @JvmStatic
    fun ensureLoaded(context: Context?) {
        if (loaded || context == null) return
        synchronized(lock) {
            if (loaded) return
            loaded = true
            usageScores.clear()
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_POPUP_USAGE, "")
                .orEmpty()
            if (raw.isNotEmpty()) {
                deserializeLocked(raw)
            }
        }
    }

    /**
     * Derives a stable, case-insensitive key identifier for a parent key (e.g. "a", "e", ".").
     * Returns null for non-learnable functional/action keys.
     */
    @JvmStatic
    fun parentKeyIdFor(key: Key?): String? {
        if (key == null || key.hasActionKeyPopups() || key.isPopupKeysFixedOrder) return null
        val label = key.label?.trim()
        if (!label.isNullOrEmpty() && label.length <= 4) {
            return label.lowercase(Locale.ROOT)
        }
        val code = key.code
        if (code > 32 && Character.isDefined(code)) {
            return String(Character.toChars(code)).lowercase(Locale.ROOT)
        }
        return null
    }

    private fun choiceIdForSpec(spec: PopupKeySpec?): String? {
        if (spec == null) return null
        val out = spec.mOutputText?.trim()
        if (!out.isNullOrEmpty()) return out.lowercase(Locale.ROOT)
        val label = spec.mLabel?.trim()
        if (!label.isNullOrEmpty()) return label.lowercase(Locale.ROOT)
        val code = spec.mCode
        if (code > 0 && Character.isDefined(code)) {
            return String(Character.toChars(code)).lowercase(Locale.ROOT)
        }
        return null
    }

    private fun choiceIdForKey(key: Key?): String? {
        if (key == null) return null
        val out = key.outputText?.trim()
        if (!out.isNullOrEmpty()) return out.lowercase(Locale.ROOT)
        val label = key.label?.trim()
        if (!label.isNullOrEmpty()) return label.lowercase(Locale.ROOT)
        val code = key.code
        if (code > 0 && Character.isDefined(code)) {
            return String(Character.toChars(code)).lowercase(Locale.ROOT)
        }
        return null
    }

    /**
     * Reorders [specs] so the user's most-frequently selected alternative for [parentKey] is at
     * index 0 (becoming the default zero-drag hold selection), preserving relative order of others.
     */
    @JvmStatic
    fun reorderPopupSpecs(
        context: Context?,
        parentKey: Key?,
        specs: Array<PopupKeySpec>?,
        enabled: Boolean
    ): Array<PopupKeySpec>? {
        if (specs == null || specs.size <= 1 || !enabled) return specs
        val parentId = parentKeyIdFor(parentKey) ?: return specs
        ensureLoaded(context)

        val winnerIndex: Int
        synchronized(lock) {
            val map = usageScores[parentId] ?: return specs
            if (map.isEmpty()) return specs
            var bestIdx = -1
            var bestScore = 0f
            for (i in specs.indices) {
                val cid = choiceIdForSpec(specs[i]) ?: continue
                val score = map[cid] ?: 0f
                if (score > bestScore) {
                    bestScore = score
                    bestIdx = i
                }
            }
            winnerIndex = bestIdx
        }

        if (winnerIndex <= 0) return specs
        val reordered = specs.copyOf()
        val winner = reordered[winnerIndex]
        System.arraycopy(reordered, 0, reordered, 1, winnerIndex)
        reordered[0] = winner
        return reordered
    }

    /**
     * Records a popup alternative selection by the user and bumps cache generation if order changed.
     */
    @JvmStatic
    fun recordSelection(context: Context?, parentKeyId: String?, chosenKey: Key?) {
        if (context == null || parentKeyId.isNullOrEmpty() || chosenKey == null) return
        val sv = Settings.getValues()
        if (sv == null || !sv.mPopupAdaptiveFirst || sv.mIncognitoModeEnabled) return
        if (!TaskHitboxBridge.isLearningAllowedForField()) return
        val choiceId = choiceIdForKey(chosenKey) ?: return
        recordSelectionInternal(context, parentKeyId, choiceId)
    }

    /**
     * Direct helper used by recordSelection and unit tests.
     */
    internal fun recordSelectionInternal(context: Context?, parentKeyId: String, choiceId: String) {
        val normParent = sanitizeToken(parentKeyId.lowercase(Locale.ROOT))
        val normChoice = sanitizeToken(choiceId.lowercase(Locale.ROOT))
        if (normParent.isEmpty() || normChoice.isEmpty()) return
        ensureLoaded(context)

        val serialized: String
        synchronized(lock) {
            val prevTop = topChoiceLocked(normParent)
            val map = usageScores.getOrPut(normParent) { LinkedHashMap(8) }
            // Decay existing scores for this parent so habit changes adapt smoothly
            val iter = map.entries.iterator()
            while (iter.hasNext()) {
                val e = iter.next()
                val decayed = e.value * DECAY_FACTOR
                if (decayed < MIN_SCORE_PRUNE && e.key != normChoice) {
                    iter.remove()
                } else {
                    e.setValue(decayed)
                }
            }
            map[normChoice] = (map[normChoice] ?: 0f) + 1.0f

            // Cap entries per parent
            while (map.size > MAX_CHOICES_PER_PARENT) {
                val minKey = map.entries.minByOrNull { it.value }?.key ?: break
                map.remove(minKey)
            }
            // Cap total tracked parent keys (evict oldest)
            while (usageScores.size > MAX_PARENTS) {
                val first = usageScores.keys.firstOrNull() ?: break
                usageScores.remove(first)
            }

            val newTop = topChoiceLocked(normParent)
            if (newTop != prevTop) {
                generation.incrementAndGet()
            }
            serialized = serializeLocked()
        }

        context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_POPUP_USAGE, serialized)
            ?.apply()
    }

    @JvmStatic
    fun captureSnapshot(): Map<String, Map<String, Float>> {
        synchronized(lock) {
            val copy = LinkedHashMap<String, Map<String, Float>>(usageScores.size)
            for ((k, v) in usageScores) {
                copy[k] = LinkedHashMap(v)
            }
            return copy
        }
    }

    @JvmStatic
    fun restoreSnapshot(context: Context?, snapshot: Map<String, Map<String, Float>>) {
        val serialized: String
        synchronized(lock) {
            usageScores.clear()
            for ((parent, choices) in snapshot) {
                val inner = LinkedHashMap<String, Float>(choices.size)
                inner.putAll(choices)
                usageScores[parent] = inner
            }
            loaded = true
            generation.incrementAndGet()
            serialized = serializeLocked()
        }
        context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_POPUP_USAGE, serialized)
            ?.apply()
    }

    @JvmStatic
    fun reset(context: Context?) {
        synchronized(lock) {
            usageScores.clear()
            loaded = true
            generation.incrementAndGet()
        }
        context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(KEY_POPUP_USAGE)
            ?.apply()
    }

    private fun topChoiceLocked(parentId: String): String? {
        val map = usageScores[parentId] ?: return null
        return map.entries.maxByOrNull { it.value }?.key
    }

    // Use ASCII control separators (\u001E record, \u001F field, \u001D pair) so punctuation keys like ',', ';', ':' never collide!
    private const val SEP_PARENT = '\u001E'
    private const val SEP_HEADER = '\u001F'
    private const val SEP_CHOICE = '\u001D'
    private const val SEP_KV = '\u001C'

    private fun sanitizeToken(s: String): String =
        s.filter { it != SEP_PARENT && it != SEP_HEADER && it != SEP_CHOICE && it != SEP_KV }

    private fun serializeLocked(): String {
        if (usageScores.isEmpty()) return ""
        val sb = StringBuilder(256)
        var firstParent = true
        for ((parent, choices) in usageScores) {
            if (choices.isEmpty()) continue
            if (!firstParent) sb.append(SEP_PARENT)
            firstParent = false
            sb.append(parent).append(SEP_HEADER)
            var firstChoice = true
            for ((choice, score) in choices) {
                if (!firstChoice) sb.append(SEP_CHOICE)
                firstChoice = false
                sb.append(choice).append(SEP_KV).append(String.format(Locale.US, "%.3f", score))
            }
        }
        return sb.toString()
    }

    private fun deserializeLocked(raw: String) {
        for (parentEntry in raw.split(SEP_PARENT)) {
            val hIdx = parentEntry.indexOf(SEP_HEADER)
            if (hIdx <= 0) continue
            val parent = parentEntry.substring(0, hIdx)
            val rest = parentEntry.substring(hIdx + 1)
            val map = LinkedHashMap<String, Float>()
            for (choiceEntry in rest.split(SEP_CHOICE)) {
                val kvIdx = choiceEntry.indexOf(SEP_KV)
                if (kvIdx <= 0) continue
                val choice = choiceEntry.substring(0, kvIdx)
                val score = choiceEntry.substring(kvIdx + 1).toFloatOrNull() ?: continue
                if (score >= MIN_SCORE_PRUNE && map.size < MAX_CHOICES_PER_PARENT) {
                    map[choice] = score
                }
            }
            if (map.isNotEmpty() && usageScores.size < MAX_PARENTS) {
                usageScores[parent] = map
            }
        }
    }
}
