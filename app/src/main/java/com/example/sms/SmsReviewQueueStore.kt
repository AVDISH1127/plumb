package com.example.sms

import android.content.Context
import android.content.SharedPreferences
import com.example.data.EntryType

/**
 * Local-only persistence for parsed SMS drafts and dedupe fingerprints (per profile).
 * Never persists raw SMS text and is never included in cloud sync or exports.
 * Uses pure-Kotlin encoding so it runs identically on Android and pure-JVM unit tests.
 */
class SmsReviewQueueStore internal constructor(
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun loadPendingDrafts(profileScopeKey: String): List<SmsParsedDraft> {
        val raw = prefs.getString("${profileScopeKey}_pending_drafts_v2", null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return raw.split("\n")
            .mapNotNull { line -> decodeDraft(line) }
            .filter { it.id.isNotBlank() && it.amount > 0.0 }
            .sortedByDescending { it.timestampMillis }
    }

    fun isKnownFingerprint(profileScopeKey: String, fingerprint: String): Boolean {
        if (fingerprint.isBlank()) return false
        val pending = loadPendingDrafts(profileScopeKey).any { it.fingerprint == fingerprint }
        return pending ||
            fingerprint in loadDiscardedFingerprints(profileScopeKey) ||
            fingerprint in loadAcceptedFingerprints(profileScopeKey)
    }

    fun enqueueDrafts(
        profileScopeKey: String,
        incoming: List<SmsParsedDraft>
    ): SmsEnqueueResult {
        if (incoming.isEmpty()) return SmsEnqueueResult(emptyList(), 0)
        val currentPending = loadPendingDrafts(profileScopeKey).toMutableList()
        val known = HashSet<String>().apply {
            currentPending.forEach { add(it.fingerprint) }
            addAll(loadDiscardedFingerprints(profileScopeKey))
            addAll(loadAcceptedFingerprints(profileScopeKey))
        }

        val added = mutableListOf<SmsParsedDraft>()
        var skipped = 0
        incoming.forEach { draft ->
            if (known.add(draft.fingerprint)) {
                currentPending.add(0, draft)
                added.add(draft)
            } else {
                skipped++
            }
        }
        if (added.isNotEmpty()) {
            savePendingDrafts(profileScopeKey, currentPending.take(MAX_PENDING_DRAFTS))
        }
        return SmsEnqueueResult(added = added, skippedDuplicates = skipped)
    }

    fun acceptDraft(profileScopeKey: String, draftId: String): SmsParsedDraft? {
        val current = loadPendingDrafts(profileScopeKey)
        val target = current.firstOrNull { it.id == draftId } ?: return null
        savePendingDrafts(profileScopeKey, current.filterNot { it.id == draftId })
        markFingerprintAccepted(profileScopeKey, target.fingerprint)
        return target
    }

    fun acceptAll(profileScopeKey: String): List<SmsParsedDraft> {
        val current = loadPendingDrafts(profileScopeKey)
        if (current.isEmpty()) return emptyList()
        savePendingDrafts(profileScopeKey, emptyList())
        val merged = (loadAcceptedFingerprints(profileScopeKey) + current.map { it.fingerprint })
            .toList()
            .takeLast(MAX_FINGERPRINTS)
            .toSet()
        prefs.edit().putStringSet("${profileScopeKey}_accepted_fps", merged).apply()
        return current
    }

    fun discardDraft(profileScopeKey: String, draftId: String): Boolean {
        val current = loadPendingDrafts(profileScopeKey)
        val target = current.firstOrNull { it.id == draftId } ?: return false
        savePendingDrafts(profileScopeKey, current.filterNot { it.id == draftId })
        markFingerprintDiscarded(profileScopeKey, target.fingerprint)
        return true
    }

    fun markFingerprintAccepted(profileScopeKey: String, fingerprint: String) {
        if (fingerprint.isBlank()) return
        val merged = (loadAcceptedFingerprints(profileScopeKey) + fingerprint)
            .toList()
            .takeLast(MAX_FINGERPRINTS)
            .toSet()
        prefs.edit().putStringSet("${profileScopeKey}_accepted_fps", merged).apply()
    }

    fun markFingerprintDiscarded(profileScopeKey: String, fingerprint: String) {
        if (fingerprint.isBlank()) return
        val merged = (loadDiscardedFingerprints(profileScopeKey) + fingerprint)
            .toList()
            .takeLast(MAX_FINGERPRINTS)
            .toSet()
        prefs.edit().putStringSet("${profileScopeKey}_discarded_fps", merged).apply()
    }

    fun loadDiscardedFingerprints(profileScopeKey: String): Set<String> =
        prefs.getStringSet("${profileScopeKey}_discarded_fps", emptySet()).orEmpty().toSet()

    fun loadAcceptedFingerprints(profileScopeKey: String): Set<String> =
        prefs.getStringSet("${profileScopeKey}_accepted_fps", emptySet()).orEmpty().toSet()

    private fun savePendingDrafts(profileScopeKey: String, drafts: List<SmsParsedDraft>) {
        val encoded = drafts.joinToString("\n") { encodeDraft(it) }
        prefs.edit().putString("${profileScopeKey}_pending_drafts_v2", encoded).apply()
    }

    private fun encodeDraft(d: SmsParsedDraft): String {
        val fields = listOf(
            RECORD_VERSION,
            d.id,
            d.fingerprint,
            d.amount.toString(),
            d.direction.name,
            d.entryType.name,
            d.merchant,
            d.bankName,
            d.instrument.name,
            d.last4.orEmpty(),
            d.reference.orEmpty(),
            d.balance?.toString().orEmpty(),
            d.timestampMillis.toString(),
            d.calendarDayIso,
            d.suggestedCategory,
            d.categoryConfidence.toString(),
            d.createdAtMillis.toString()
        )
        return fields.joinToString("\t") { escapeField(it) }
    }

    private fun decodeDraft(line: String): SmsParsedDraft? {
        if (line.isBlank()) return null
        val parts = line.split("\t")
        if (parts.size < 17 || parts[0] != RECORD_VERSION) return null
        return runCatching {
            val id = unescapeField(parts[1])
            val fp = unescapeField(parts[2])
            val amount = unescapeField(parts[3]).toDoubleOrNull() ?: return null
            val dir = runCatching { SmsDirection.valueOf(unescapeField(parts[4])) }
                .getOrDefault(SmsDirection.DEBIT)
            val entryType = runCatching { EntryType.valueOf(unescapeField(parts[5])) }
                .getOrDefault(EntryType.EXPENSE)
            val merchant = unescapeField(parts[6])
            val bankName = unescapeField(parts[7])
            val inst = runCatching { SmsInstrument.valueOf(unescapeField(parts[8])) }
                .getOrDefault(SmsInstrument.BANK)
            val last4 = unescapeField(parts[9]).takeIf { it.isNotBlank() }
            val ref = unescapeField(parts[10]).takeIf { it.isNotBlank() }
            val balance = unescapeField(parts[11]).toDoubleOrNull()
            val ts = unescapeField(parts[12]).toLongOrNull() ?: System.currentTimeMillis()
            val dayIso = unescapeField(parts[13])
            val cat = unescapeField(parts[14]).ifBlank { "Other" }
            val conf = unescapeField(parts[15]).toFloatOrNull() ?: 0.5f
            val created = unescapeField(parts[16]).toLongOrNull() ?: ts

            SmsParsedDraft(
                id = id,
                fingerprint = fp,
                amount = amount,
                direction = dir,
                entryType = entryType,
                merchant = merchant,
                bankName = bankName,
                instrument = inst,
                last4 = last4,
                reference = ref,
                balance = balance,
                timestampMillis = ts,
                calendarDayIso = dayIso,
                suggestedCategory = cat,
                categoryConfidence = conf,
                createdAtMillis = created
            )
        }.getOrNull()
    }

    private fun escapeField(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("\t", "\\t")
        .replace("\n", "\\n")
        .replace("\r", "")

    private fun unescapeField(encoded: String): String {
        val sb = StringBuilder(encoded.length)
        var i = 0
        while (i < encoded.length) {
            val ch = encoded[i]
            if (ch == '\\' && i + 1 < encoded.length) {
                when (encoded[i + 1]) {
                    't' -> sb.append('\t')
                    'n' -> sb.append('\n')
                    '\\' -> sb.append('\\')
                    else -> sb.append(encoded[i + 1])
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    companion object {
        private const val PREFS_NAME = "plumb_sms_queue_v1"
        private const val RECORD_VERSION = "v1"
        private const val MAX_PENDING_DRAFTS = 150
        private const val MAX_FINGERPRINTS = 500
    }
}
