package com.example.domain

import android.content.Context
import android.util.Base64
import com.example.BuildConfig
import com.example.viewmodel.FinTrackDashboardData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

const val PLUMB_PC_WEB_URL = "https://YOUR_WEB_APP_URL/"

data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSec: Long,
    val userId: String,
    val email: String?
)

enum class SyncDirection(val label: String) {
    PUSH("Uploaded to Cloud"),
    PULL_AND_MERGE("Synced & Merged"),
    JSON_RESTORE("JSON Restore"),
    PC_SHARE("PC ↔ Mobile Share"),
    ERROR("Sync Issue")
}

enum class SyncStatus(val label: String) {
    SUCCESS("Success"),
    FAILED("Failed"),
    OFFLINE("Offline")
}

data class SyncHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val profileId: String,
    val profileName: String,
    val direction: SyncDirection,
    val status: SyncStatus,
    val rev: Long = 0L,
    val summary: String,
    val detail: String? = null
) {
    val formattedTime: String
        get() = SimpleDateFormat("dd MMM · h:mm a", Locale.getDefault()).format(Date(timestampMillis))
}

data class SyncTombstone(
    val id: String,
    val ref: String? = null,
    val at: String = PlumbBackupCodec.nowIsoUtc()
)

data class SupabaseSyncOutcome(
    val remotePayloadToMerge: ParsedBackupPayload?,
    val remoteDeletedTxIds: Set<String> = emptySet(),
    val newRev: Long,
    val remoteHadUpdates: Boolean,
    val summary: String,
    val direction: SyncDirection
)

data class EncryptedShareResult(
    val code: String,
    val directWebUrl: String
)

class SupabaseSyncClient(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val supabaseUrl: String
        get() = normalizeSupabaseUrl(BuildConfig.SUPABASE_URL)

    val publishableKey: String
        get() = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim().trim('"', '\'')

    fun isConfigured(): Boolean {
        val key = publishableKey
        val url = supabaseUrl
        return url.startsWith("https://") &&
            !url.contains("YOUR_PROJECT_REF", ignoreCase = true) &&
            key.isNotBlank() &&
            !key.startsWith("YOUR_")
    }

    private fun normalizeSupabaseUrl(raw: String): String {
        val cleaned = raw.trim().trim('"', '\'').trimEnd('/')
        if (cleaned.isBlank()) return DEFAULT_SUPABASE_URL

        // If the user accidentally pasted the Supabase Dashboard URL, convert it to the project API URL.
        val dashboardMatch = Regex("""supabase\.com/dashboard/project/([a-z0-9]+)""", RegexOption.IGNORE_CASE)
            .find(cleaned)
        if (dashboardMatch != null) {
            return "https://${dashboardMatch.groupValues[1]}.supabase.co"
        }

        val withScheme = if (cleaned.startsWith("http://", ignoreCase = true) || cleaned.startsWith("https://", ignoreCase = true)) {
            cleaned.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
        } else {
            "https://$cleaned"
        }

        val parsed = runCatching { URL(withScheme) }.getOrNull() ?: return DEFAULT_SUPABASE_URL
        val host = parsed.host.lowercase(Locale.US)
        if (host.isBlank() || host.endsWith("workers.dev")) {
            // Avoid hitting the PC web app SPA (which returns HTML for /auth/v1/* paths).
            return DEFAULT_SUPABASE_URL
        }
        val portSuffix = if (parsed.port != -1 && parsed.port != 443) ":${parsed.port}" else ""
        return "https://$host$portSuffix"
    }

    /** Maps local Android default profile id ("default") to Plumb Web's canonical "main" slot. */
    fun resolveVaultProfileId(localProfileId: String): String {
        val clean = localProfileId.trim()
        return if (clean.isBlank() || clean == "default") DEFAULT_REMOTE_PROFILE_ID else clean
    }

    fun authProvidersDashboardUrl(): String {
        val ref = Regex("""https://([a-z0-9-]+)\.supabase\.co""", RegexOption.IGNORE_CASE)
            .find(supabaseUrl)
            ?.groupValues
            ?.getOrNull(1)
        return if (!ref.isNullOrBlank()) {
            "https://supabase.com/dashboard/project/$ref/auth/providers"
        } else {
            "https://supabase.com/dashboard"
        }
    }

    fun getDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = "android_" + UUID.randomUUID().toString().replace("-", "").take(12)
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    fun loadSession(firebaseUid: String): SupabaseSession? {
        val raw = prefs.getString("sb_sess_$firebaseUid", null) ?: return null
        return try {
            val o = JSONObject(raw)
            val at = o.optString("accessToken", "")
            val uid = o.optString("userId", "")
            if (at.isBlank() || uid.isBlank()) return null
            SupabaseSession(
                accessToken = at,
                refreshToken = o.optString("refreshToken", ""),
                expiresAtEpochSec = o.optLong("expiresAtEpochSec", 0L),
                userId = uid,
                email = o.optString("email", "").takeIf { it.isNotBlank() }
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveSession(firebaseUid: String, session: SupabaseSession?) {
        val editor = prefs.edit()
        if (session == null) {
            editor.remove("sb_sess_$firebaseUid")
        } else {
            val o = JSONObject().apply {
                put("accessToken", session.accessToken)
                put("refreshToken", session.refreshToken)
                put("expiresAtEpochSec", session.expiresAtEpochSec)
                put("userId", session.userId)
                put("email", session.email ?: "")
            }
            editor.putString("sb_sess_$firebaseUid", o.toString())
        }
        editor.apply()
    }

    fun loadLastRev(firebaseUid: String, profileId: String): Long {
        val slot = resolveVaultProfileId(profileId)
        val stored = prefs.getLong("sb_rev_${firebaseUid}_$slot", -1L)
        if (stored > 0L) return stored
        return prefs.getLong("sb_rev_${firebaseUid}_$profileId", 1L).coerceAtLeast(1L)
    }

    fun saveLastRev(firebaseUid: String, profileId: String, rev: Long) {
        val slot = resolveVaultProfileId(profileId)
        prefs.edit().putLong("sb_rev_${firebaseUid}_$slot", rev.coerceAtLeast(1L)).apply()
    }

    // --- Local Tombstones ({ id, ref, at }) for Offline Delete Parity ---

    fun recordTombstone(firebaseUid: String, profileId: String, id: String, ref: String? = null) {
        if (id.isBlank() && ref.isNullOrBlank()) return
        recordTombstones(firebaseUid, profileId, listOf(id to ref))
    }

    fun recordTombstones(firebaseUid: String, profileId: String, items: List<Pair<String, String?>>) {
        if (items.isEmpty()) return
        val nowIso = PlumbBackupCodec.nowIsoUtc()
        val existing = loadTombstones(firebaseUid, profileId)
        val incoming = items
            .filter { (id, ref) -> id.isNotBlank() || !ref.isNullOrBlank() }
            .map { (id, ref) -> SyncTombstone(id = id.trim(), ref = ref?.trim()?.takeIf { it.isNotBlank() }, at = nowIso) }
        val merged = mergeTombstoneLists(existing, incoming)
        saveTombstones(firebaseUid, profileId, merged)
    }

    fun loadTombstones(firebaseUid: String, profileId: String): List<SyncTombstone> {
        val slot = resolveVaultProfileId(profileId)
        val raw = prefs.getString("sb_tomb_${firebaseUid}_$slot", null) ?: return emptyList()
        return parseTombstonesJson(runCatching { JSONArray(raw) }.getOrNull())
    }

    private fun saveTombstones(firebaseUid: String, profileId: String, list: List<SyncTombstone>) {
        val slot = resolveVaultProfileId(profileId)
        val arr = tombstonesToJsonArray(list.takeLast(MAX_TOMBSTONES))
        prefs.edit().putString("sb_tomb_${firebaseUid}_$slot", arr.toString()).apply()
    }

    private fun parseTombstonesJson(arr: JSONArray?): List<SyncTombstone> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").trim()
                val ref = o.optString("ref", "").trim().takeIf { it.isNotBlank() }
                val at = o.optString("at", "").trim().ifBlank { PlumbBackupCodec.nowIsoUtc() }
                if (id.isNotBlank() || ref != null) {
                    add(SyncTombstone(id = id, ref = ref, at = at))
                }
            }
        }
    }

    private fun tombstonesToJsonArray(list: List<SyncTombstone>): JSONArray {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject().apply {
                    if (t.id.isNotBlank()) put("id", t.id)
                    if (!t.ref.isNullOrBlank()) put("ref", t.ref)
                    put("at", t.at)
                }
            )
        }
        return arr
    }

    private fun mergeTombstoneLists(
        local: List<SyncTombstone>,
        remote: List<SyncTombstone>
    ): List<SyncTombstone> {
        val byKey = LinkedHashMap<String, SyncTombstone>()
        (local + remote).forEach { t ->
            val key = t.id.ifBlank { "ref:${t.ref.orEmpty()}" }
            if (key.isBlank() || key == "ref:") return@forEach
            val prev = byKey[key]
            if (prev == null || t.at > prev.at) {
                byKey[key] = SyncTombstone(
                    id = t.id.ifBlank { prev?.id.orEmpty() },
                    ref = t.ref ?: prev?.ref,
                    at = t.at
                )
            }
        }
        return byKey.values.toList().takeLast(MAX_TOMBSTONES)
    }

    fun loadSyncHistory(firebaseUid: String): List<SyncHistoryEntry> {
        val raw = prefs.getString("sb_hist_$firebaseUid", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val dir = SyncDirection.entries.firstOrNull { it.name == o.optString("direction") }
                        ?: SyncDirection.PUSH
                    val status = SyncStatus.entries.firstOrNull { it.name == o.optString("status") }
                        ?: SyncStatus.SUCCESS
                    add(
                        SyncHistoryEntry(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
                            profileId = o.optString("profileId", "default"),
                            profileName = o.optString("profileName", "Personal"),
                            direction = dir,
                            status = status,
                            rev = o.optLong("rev", 0L),
                            summary = o.optString("summary", ""),
                            detail = o.optString("detail", "").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun appendSyncHistory(firebaseUid: String, entry: SyncHistoryEntry): List<SyncHistoryEntry> {
        val updated = (listOf(entry) + loadSyncHistory(firebaseUid)).take(MAX_HISTORY_ENTRIES)
        saveSyncHistory(firebaseUid, updated)
        return updated
    }

    fun clearSyncHistory(firebaseUid: String) {
        prefs.edit().remove("sb_hist_$firebaseUid").apply()
    }

    private fun saveSyncHistory(firebaseUid: String, entries: List<SyncHistoryEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("timestampMillis", e.timestampMillis)
                    put("profileId", e.profileId)
                    put("profileName", e.profileName)
                    put("direction", e.direction.name)
                    put("status", e.status.name)
                    put("rev", e.rev)
                    put("summary", e.summary)
                    if (!e.detail.isNullOrBlank()) put("detail", e.detail)
                }
            )
        }
        prefs.edit().putString("sb_hist_$firebaseUid", arr.toString()).apply()
    }

    // --- Supabase Auth Endpoints ---

    /** Exchanges a Google Sign-In ID Token + raw nonce for a Supabase session. */
    suspend fun signInWithGoogleIdToken(
        firebaseUid: String,
        googleIdToken: String,
        rawNonce: String? = null
    ): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(configError())
        runCatching {
            val body = JSONObject().apply {
                put("provider", "google")
                put("id_token", googleIdToken)
                if (!rawNonce.isNullOrBlank()) {
                    put("nonce", rawNonce)
                }
            }
            val resp = httpRequest(
                path = "/auth/v1/token?grant_type=id_token",
                method = "POST",
                body = body.toString()
            )
            if (resp.code !in 200..299) {
                throw IllegalStateException(parseAuthError(resp, "Google link with Supabase failed (${resp.code}). Ensure Google Auth provider is enabled in Supabase."))
            }
            parseAndStoreSession(firebaseUid, resp)
        }
    }

    suspend fun signInWithEmail(
        firebaseUid: String,
        email: String,
        password: String
    ): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(configError())
        runCatching {
            val body = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }
            val resp = httpRequest(
                path = "/auth/v1/token?grant_type=password",
                method = "POST",
                body = body.toString()
            )
            if (resp.code !in 200..299) {
                throw IllegalStateException(parseAuthError(resp, "Supabase sign-in failed (${resp.code})."))
            }
            parseAndStoreSession(firebaseUid, resp)
        }
    }

    suspend fun signUpWithEmail(
        firebaseUid: String,
        email: String,
        password: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(configError())
        runCatching {
            val body = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }
            val resp = httpRequest(
                path = "/auth/v1/signup",
                method = "POST",
                body = body.toString()
            )
            if (resp.code !in 200..299) {
                throw IllegalStateException(parseAuthError(resp, "Supabase sign-up failed (${resp.code})."))
            }
            val json = parseJsonObjectOrThrow(resp, "sign-up")
            if (json.optString("access_token", "").isNotBlank() && json.optJSONObject("user") != null) {
                val sess = parseAndStoreSession(firebaseUid, resp)
                "Signed in as ${sess.email ?: email.trim()}."
            } else {
                "Account created — check ${email.trim()} to confirm, then sign in."
            }
        }
    }

    suspend fun sendMagicLink(email: String): Result<String> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(configError())
        runCatching {
            val body = JSONObject().apply {
                put("email", email.trim())
                put("create_user", true)
                put("options", JSONObject().put("emailRedirectTo", PLUMB_PC_WEB_URL))
            }
            val resp = httpRequest(
                path = "/auth/v1/otp",
                method = "POST",
                body = body.toString()
            )
            if (resp.code !in 200..299) {
                throw IllegalStateException(parseAuthError(resp, "Could not send magic link (${resp.code})."))
            }
            if (looksLikeHtml(resp)) {
                throw IllegalStateException(htmlResponseError(resp, "magic link"))
            }
            "Magic sign-in link sent to ${email.trim()}."
        }
    }

    private suspend fun getValidSession(firebaseUid: String): SupabaseSession? {
        val current = loadSession(firebaseUid) ?: return null
        val nowSec = System.currentTimeMillis() / 1000L
        if (current.expiresAtEpochSec > 0L && nowSec > current.expiresAtEpochSec - 60L && current.refreshToken.isNotBlank()) {
            return refreshSession(firebaseUid, current) ?: current
        }
        return current
    }

    private suspend fun refreshSession(firebaseUid: String, current: SupabaseSession): SupabaseSession? =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().put("refresh_token", current.refreshToken).toString()
                val resp = httpRequest(
                    path = "/auth/v1/token?grant_type=refresh_token",
                    method = "POST",
                    body = body
                )
                if (resp.code in 200..299) {
                    parseAndStoreSession(firebaseUid, resp, fallbackEmail = current.email, fallbackRefresh = current.refreshToken)
                } else {
                    if (resp.code == 400 || resp.code == 401) saveSession(firebaseUid, null)
                    null
                }
            } catch (_: Exception) {
                null
            }
        }

    // --- Bi-Directional Vault Sync (Single Table: public.plumb_vault) ---

    suspend fun syncVault(
        firebaseUid: String,
        profileId: String,
        dashboardData: FinTrackDashboardData,
        e2eePassphrase: String? = null
    ): Result<SupabaseSyncOutcome> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(configError())
        val session = getValidSession(firebaseUid)
            ?: return@withContext Result.failure(IllegalStateException("Sign in to Supabase first to sync with PC Web."))

        runCatching {
            val remoteProfileId = resolveVaultProfileId(profileId)
            val uidEnc = URLEncoder.encode(session.userId, "UTF-8")
            val pidEnc = URLEncoder.encode(remoteProfileId, "UTF-8")
            val getResp = authedRequest(
                firebaseUid = firebaseUid,
                session = session,
                path = "/rest/v1/plumb_vault?user_id=eq.$uidEnc&profile_id=eq.$pidEnc&select=*",
                method = "GET"
            )
            if (getResp.code !in 200..299) {
                throw IllegalStateException(parseTableError(getResp, "plumb_vault", "Cloud fetch failed (${getResp.code})."))
            }

            val localRev = loadLastRev(firebaseUid, remoteProfileId)
            val localTombstones = loadTombstones(firebaseUid, remoteProfileId)
            val localWebState = PlumbBackupCodec.exportToWebVaultState(
                data = dashboardData,
                rev = localRev,
                tombstones = tombstonesToJsonArray(localTombstones)
            )
            val localSum = sha256Hex(localWebState.toString())

            val rows = parseJsonArrayOrThrow(getResp, "vault fetch")
            var remoteToMerge: ParsedBackupPayload? = null
            var remoteDeletedTxIds = emptySet<String>()
            var remoteHadUpdates = false
            var workingWebState = localWebState
            var nextRev = localRev + 1L
            var mergedTombstones = localTombstones

            if (rows.length() > 0) {
                val remRow = rows.getJSONObject(0)
                val remChecksum = remRow.optString("checksum", "")
                val remRev = remRow.optLong("rev", 1L).coerceAtLeast(1L)
                nextRev = maxOf(localRev, remRev) + 1L

                val isEncrypted = remRow.optBoolean("encrypted", false)
                val rawPayload = remRow.optJSONObject("payload")
                    ?: remRow.optString("payload", "").takeIf { it.trimStart().startsWith("{") }
                        ?.let { runCatching { JSONObject(it) }.getOrNull() }
                val decryptedState: JSONObject? = when {
                    rawPayload == null -> null
                    isEncrypted || rawPayload.optInt("e2ee", 0) == 1 -> {
                        val pass = e2eePassphrase?.trim().orEmpty()
                        if (pass.isBlank()) {
                            throw IllegalStateException("Remote vault is encrypted. Enter your E2EE sync passphrase to decrypt.")
                        }
                        e2eeDecrypt(rawPayload, pass)
                    }
                    else -> rawPayload
                }

                if (decryptedState != null) {
                    val remoteTombstones = parseTombstonesJson(decryptedState.optJSONArray("tombstones"))
                    mergedTombstones = mergeTombstoneLists(localTombstones, remoteTombstones)
                    saveTombstones(firebaseUid, remoteProfileId, mergedTombstones)

                    val allTombIds = mergedTombstones.mapNotNull { it.id.takeIf { s -> s.isNotBlank() } }.toSet()
                    val allTombRefs = mergedTombstones.mapNotNull { it.ref?.lowercase(Locale.US) }.toSet()

                    // Honor remote tombstones against local Android transactions so deleted items don't reappear
                    val remTombIds = remoteTombstones.mapNotNull { it.id.takeIf { s -> s.isNotBlank() } }.toSet()
                    val remTombRefs = remoteTombstones.mapNotNull { it.ref?.lowercase(Locale.US) }.toSet()
                    remoteDeletedTxIds = dashboardData.allTransactions
                        .filter { t ->
                            (t.id.isNotBlank() && t.id in remTombIds) ||
                                (!t.refNumber.isNullOrBlank() && t.refNumber.lowercase(Locale.US) in remTombRefs)
                        }
                        .map { it.id }
                        .filter { it.isNotBlank() }
                        .toSet()

                    if (remChecksum != localSum || remoteDeletedTxIds.isNotEmpty()) {
                        val parsedRemote = PlumbBackupCodec.parseWebStateObject(decryptedState, firebaseUid)
                        val deltaPayload = filterNovelRemoteItems(
                            local = dashboardData,
                            remote = parsedRemote,
                            tombstoneIds = allTombIds,
                            tombstoneRefs = allTombRefs
                        )
                        if (deltaPayload.totalItemCount > 0 || remoteDeletedTxIds.isNotEmpty()) {
                            remoteToMerge = deltaPayload.takeIf { it.totalItemCount > 0 }
                            remoteHadUpdates = true
                        }
                        workingWebState = mergeWebStates(
                            local = localWebState,
                            remote = decryptedState,
                            nextRev = nextRev,
                            mergedTombstones = mergedTombstones,
                            tombstoneIds = allTombIds,
                            tombstoneRefs = allTombRefs
                        )
                    } else {
                        workingWebState.put("rev", nextRev)
                        workingWebState.put("tombstones", tombstonesToJsonArray(mergedTombstones))
                        workingWebState.put("updatedAt", PlumbBackupCodec.nowIsoUtc())
                    }
                } else {
                    workingWebState.put("rev", nextRev)
                    workingWebState.put("updatedAt", PlumbBackupCodec.nowIsoUtc())
                }
            } else {
                workingWebState.put("rev", nextRev)
                workingWebState.put("tombstones", tombstonesToJsonArray(mergedTombstones))
                workingWebState.put("updatedAt", PlumbBackupCodec.nowIsoUtc())
            }

            val cleanPass = e2eePassphrase?.trim().orEmpty()
            val finalPayload: JSONObject = if (cleanPass.isNotBlank()) {
                e2eeEncrypt(workingWebState, cleanPass)
            } else {
                workingWebState
            }
            val finalSum = sha256Hex(workingWebState.toString())
            val nowIso = workingWebState.optString("updatedAt", PlumbBackupCodec.nowIsoUtc())

            val upsertBody = JSONObject().apply {
                put("user_id", session.userId)
                put("profile_id", remoteProfileId)
                put("payload", finalPayload)
                put("encrypted", cleanPass.isNotBlank())
                put("rev", nextRev)
                put("checksum", finalSum)
                put("device_id", getDeviceId())
                put("expires_at", JSONObject.NULL)
                put("updated_at", nowIso)
            }

            val putResp = authedRequest(
                firebaseUid = firebaseUid,
                session = session,
                path = "/rest/v1/plumb_vault?on_conflict=user_id,profile_id",
                method = "POST",
                body = upsertBody.toString(),
                extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=representation")
            )
            if (putResp.code !in 200..299) {
                throw IllegalStateException(parseTableError(putResp, "plumb_vault", "Cloud upload failed (${putResp.code})."))
            }

            saveLastRev(firebaseUid, remoteProfileId, nextRev)
            val direction = if (remoteHadUpdates) SyncDirection.PULL_AND_MERGE else SyncDirection.PUSH
            val mergedCount = remoteToMerge?.totalItemCount ?: 0
            val deletedCount = remoteDeletedTxIds.size
            val summary = when {
                mergedCount > 0 && deletedCount > 0 ->
                    "Merged $mergedCount item(s) & removed $deletedCount deleted · slot '$remoteProfileId' · rev #$nextRev"
                mergedCount > 0 ->
                    "Merged $mergedCount item(s) from cloud · slot '$remoteProfileId' · rev #$nextRev"
                deletedCount > 0 ->
                    "Synced & honored $deletedCount deletion(s) · slot '$remoteProfileId' · rev #$nextRev"
                else ->
                    "Synced ${dashboardData.allTransactions.size} entries, ${dashboardData.savingsGoals.size} goals · slot '$remoteProfileId' · rev #$nextRev"
            }

            SupabaseSyncOutcome(
                remotePayloadToMerge = remoteToMerge,
                remoteDeletedTxIds = remoteDeletedTxIds,
                newRev = nextRev,
                remoteHadUpdates = remoteHadUpdates,
                summary = summary,
                direction = direction
            )
        }
    }

    // --- 24h Encrypted PC ↔ Mobile Share Envelope (public.plumb_shares + exact-code SECURITY DEFINER RPC) ---

    suspend fun createEncryptedShareCode(
        firebaseUid: String,
        dashboardData: FinTrackDashboardData,
        passphrase: String
    ): Result<EncryptedShareResult> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(configError())
        if (passphrase.trim().length < MIN_SHARE_PASSPHRASE_LENGTH) {
            return@withContext Result.failure(
                IllegalArgumentException("Passphrase must be at least $MIN_SHARE_PASSPHRASE_LENGTH characters.")
            )
        }
        val session = getValidSession(firebaseUid)
            ?: return@withContext Result.failure(IllegalStateException("Sign in to Supabase first to generate a 24h cloud share code."))

        runCatching {
            val nowMs = System.currentTimeMillis()
            val nowIso = PlumbBackupCodec.isoUtcFromMillis(nowMs)
            val expiresIso = PlumbBackupCodec.isoUtcFromMillis(nowMs + SHARE_TTL_MS)

            val webState = PlumbBackupCodec.exportToWebVaultState(dashboardData, rev = 1L)
            val wrapper = JSONObject().apply {
                put("app", "plumb")
                put("version", 1)
                put("exported", nowIso)
                put("data", webState)
            }
            val env = e2eeEncrypt(wrapper, passphrase.trim())

            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val rnd = ByteArray(8)
            SecureRandom().nextBytes(rnd)
            val code = buildString(8) {
                rnd.forEach { b -> append(alphabet[(b.toInt() and 0xFF) % alphabet.length]) }
            }

            val postBody = JSONObject().apply {
                put("code", code)
                put("owner_id", session.userId)
                put("payload", env.toString())
                put("expires_at", expiresIso)
            }
            val resp = authedRequest(
                firebaseUid = firebaseUid,
                session = session,
                path = "/rest/v1/plumb_shares",
                method = "POST",
                body = postBody.toString(),
                extraHeaders = mapOf("Prefer" to "return=minimal")
            )
            if (resp.code !in 200..299) {
                throw IllegalStateException(parseTableError(resp, "plumb_shares", "Could not create share code (${resp.code})."))
            }
            EncryptedShareResult(
                code = code,
                directWebUrl = "${PLUMB_PC_WEB_URL}?shareCode=$code"
            )
        }
    }

    suspend fun receiveEncryptedShareCode(
        firebaseUid: String,
        codeOrUrl: String,
        passphrase: String
    ): Result<ParsedBackupPayload> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.failure(configError())
        if (passphrase.trim().length < MIN_SHARE_PASSPHRASE_LENGTH) {
            return@withContext Result.failure(
                IllegalArgumentException("Passphrase must be at least $MIN_SHARE_PASSPHRASE_LENGTH characters.")
            )
        }
        val session = getValidSession(firebaseUid)
            ?: return@withContext Result.failure(IllegalStateException("Sign in to Supabase first to receive a share code."))

        runCatching {
            val rpcBody = buildShareLookupRpcBody(codeOrUrl)
            val resp = authedRequest(
                firebaseUid = firebaseUid,
                session = session,
                path = SHARE_LOOKUP_RPC_PATH,
                method = "POST",
                body = rpcBody
            )
            if (resp.code !in 200..299) {
                throw IllegalStateException(parseTableError(resp, "get_plumb_share_by_code", "Could not read share code (${resp.code})."))
            }
            val arr = parseJsonArrayOrThrow(resp, "share lookup")
            val envObj = parseShareLookupEnvelope(arr, System.currentTimeMillis())
            val decrypted = e2eeDecrypt(envObj, passphrase.trim())
            val stateObj = decrypted.optJSONObject("data") ?: decrypted
            PlumbBackupCodec.parseWebStateObject(stateObj, firebaseUid)
        }
    }

    // --- Wire-Compatible AES-256-GCM E2EE ({ e2ee: 1, salt, iv, ct }) ---

    fun e2eeEncrypt(plainObj: JSONObject, passphrase: String): JSONObject {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = deriveAes256Key(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plainObj.toString().toByteArray(Charsets.UTF_8))
        return JSONObject().apply {
            put("e2ee", 1)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("ct", Base64.encodeToString(ct, Base64.NO_WRAP))
        }
    }

    fun e2eeDecrypt(envelope: JSONObject, passphrase: String): JSONObject {
        if (envelope.optInt("e2ee", 0) != 1) {
            throw IllegalArgumentException("Invalid encrypted envelope.")
        }
        val saltB64 = envelope.optString("salt", "").ifBlank { envelope.optString("s", "") }
        if (saltB64.isBlank()) {
            throw IllegalArgumentException("Encrypted envelope missing salt.")
        }
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        val ct = Base64.decode(envelope.getString("ct"), Base64.NO_WRAP)
        val key = deriveAes256Key(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        val plainBytes = try {
            cipher.doFinal(ct)
        } catch (_: Exception) {
            throw IllegalArgumentException("Incorrect E2EE passphrase or corrupted payload.")
        }
        return JSONObject(String(plainBytes, Charsets.UTF_8))
    }

    private fun deriveAes256Key(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 150_000, 256)
        return try {
            val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    // --- Reconciliation Helpers (id / ref + Tombstone Parity) ---

    private fun filterNovelRemoteItems(
        local: FinTrackDashboardData,
        remote: ParsedBackupPayload,
        tombstoneIds: Set<String>,
        tombstoneRefs: Set<String>
    ): ParsedBackupPayload {
        val localTxSigs = local.allTransactions.map { t ->
            "${PlumbBackupCodec.millisToYmd(t.occurredAtMillis)}|${(t.amount * 100).toLong()}|${t.merchant.lowercase(Locale.US)}"
        }.toSet()
        val localTxIds = local.allTransactions.map { it.id }.filter { it.isNotBlank() }.toSet()
        val localTxRefs = local.allTransactions.mapNotNull { it.refNumber?.lowercase(Locale.US) }.toSet()
        val novelTx = remote.transactions.filter { r ->
            val rId = r.id.trim()
            val rRef = r.refNumber?.trim()?.lowercase(Locale.US)
            val isTombstoned = (rId.isNotBlank() && rId in tombstoneIds) ||
                (!rRef.isNullOrBlank() && rRef in tombstoneRefs)
            if (isTombstoned) return@filter false

            val sig = "${PlumbBackupCodec.millisToYmd(r.occurredAtMillis)}|${(r.amount * 100).toLong()}|${r.merchant.lowercase(Locale.US)}"
            val existsById = rId.isNotBlank() && rId in localTxIds
            val existsByRef = !rRef.isNullOrBlank() && rRef in localTxRefs
            !existsById && !existsByRef && sig !in localTxSigs
        }

        val localBudgets = local.categoryBudgetRows
            .filter { (it.limitAmount ?: 0.0) > 0.0 }
            .associate { it.category.lowercase(Locale.US) to (it.limitAmount ?: 0.0) }
        val novelBudgets = remote.budgets.filter { b ->
            val existing = localBudgets[b.category.lowercase(Locale.US)]
            existing == null || kotlin.math.abs(existing - b.limitAmount) > 0.01
        }

        val localGoalNames = local.savingsGoals.map { it.name.lowercase(Locale.US) }.toSet()
        val novelGoals = remote.goals.filter { g ->
            (g.id.isBlank() || g.id !in tombstoneIds) && g.name.lowercase(Locale.US) !in localGoalNames
        }

        val localAcctNames = local.accounts.map { it.name.lowercase(Locale.US) }.toSet()
        val novelAccts = remote.accounts.filter { a ->
            (a.id.isBlank() || a.id !in tombstoneIds) && a.name.lowercase(Locale.US) !in localAcctNames
        }

        val localSplitSigs = local.splits.map {
            "${it.who.lowercase(Locale.US)}|${it.direction}|${(it.amount * 100).toLong()}|${it.dateStr}"
        }.toSet()
        val novelSplits = remote.splits.filter { s ->
            (s.id.isBlank() || s.id !in tombstoneIds) &&
                "${s.who.lowercase(Locale.US)}|${s.direction}|${(s.amount * 100).toLong()}|${s.dateStr}" !in localSplitSigs
        }

        val localRuleKws = local.autoRules.map { it.keyword.lowercase(Locale.US) }.toSet()
        val novelRules = remote.autoRules.filter { it.keyword.lowercase(Locale.US) !in localRuleKws }

        return remote.copy(
            transactions = novelTx,
            budgets = novelBudgets,
            goals = novelGoals,
            accounts = novelAccts,
            splits = novelSplits,
            autoRules = novelRules
        )
    }

    private fun mergeWebStates(
        local: JSONObject,
        remote: JSONObject,
        nextRev: Long,
        mergedTombstones: List<SyncTombstone>,
        tombstoneIds: Set<String>,
        tombstoneRefs: Set<String>
    ): JSONObject {
        val out = JSONObject(local.toString())
        // Merge tx by id, ref, and signature — honoring tombstones so deleted entries never resurrect
        val seenIds = mutableSetOf<String>()
        val seenRefs = mutableSetOf<String>()
        val seenSigs = mutableSetOf<String>()
        val mergedTx = JSONArray()
        fun addTxArray(arr: JSONArray?) {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").trim()
                val ref = o.optString("ref", "").trim().lowercase(Locale.US)
                if ((id.isNotBlank() && id in tombstoneIds) || (ref.isNotBlank() && ref in tombstoneRefs)) {
                    continue
                }
                val sig = "${o.optString("date")}|${o.optLong("amt")}|${o.optString("type")}|${o.optString("note", o.optString("cat")).lowercase(Locale.US)}"
                if ((id.isNotBlank() && id in seenIds) || (ref.isNotBlank() && ref in seenRefs) || sig in seenSigs) {
                    continue
                }
                if (id.isNotBlank()) seenIds.add(id)
                if (ref.isNotBlank()) seenRefs.add(ref)
                seenSigs.add(sig)
                mergedTx.put(o)
            }
        }
        addTxArray(local.optJSONArray("tx"))
        addTxArray(remote.optJSONArray("tx"))
        out.put("tx", mergedTx)

        // Merge budgets map
        val budgetsObj = out.optJSONObject("budgets") ?: JSONObject()
        remote.optJSONObject("budgets")?.let { rb ->
            val keys = rb.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (!budgetsObj.has(k)) budgetsObj.put(k, rb.optLong(k))
            }
        }
        out.put("budgets", budgetsObj)

        // Merge rules map
        val rulesObj = out.optJSONObject("rules") ?: JSONObject()
        remote.optJSONObject("rules")?.let { rr ->
            val keys = rr.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (!rulesObj.has(k)) rulesObj.put(k, rr.optString(k))
            }
        }
        out.put("rules", rulesObj)

        fun mergeArrayByNameOrId(key: String, nameField: String) {
            val dst = JSONArray()
            val seen = mutableSetOf<String>()
            fun ingest(arr: JSONArray?) {
                if (arr == null) return
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    if (id.isNotBlank() && id in tombstoneIds) continue
                    val k = o.optString(nameField, id).lowercase(Locale.US)
                    if (k.isNotBlank() && k !in seen) {
                        seen.add(k)
                        dst.put(o)
                    }
                }
            }
            ingest(out.optJSONArray(key))
            ingest(remote.optJSONArray(key))
            out.put(key, dst)
        }
        mergeArrayByNameOrId("goals", "name")
        mergeArrayByNameOrId("accounts", "name")
        mergeArrayByNameOrId("splits", "id")

        out.put("tombstones", tombstonesToJsonArray(mergedTombstones))
        out.put("rev", nextRev)
        out.put("updatedAt", PlumbBackupCodec.nowIsoUtc())
        return out
    }

    // --- HTTP Helpers ---

    private data class HttpResp(
        val code: Int,
        val body: String,
        val contentType: String = "",
        val finalUrl: String = ""
    )

    private suspend fun authedRequest(
        firebaseUid: String,
        session: SupabaseSession,
        path: String,
        method: String,
        body: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): HttpResp {
        var resp = httpRequest(path, method, body, bearerToken = session.accessToken, extraHeaders = extraHeaders)
        if (resp.code == 401 && session.refreshToken.isNotBlank()) {
            val refreshed = refreshSession(firebaseUid, session)
            if (refreshed != null) {
                resp = httpRequest(path, method, body, bearerToken = refreshed.accessToken, extraHeaders = extraHeaders)
            }
        }
        return resp
    }

    private fun httpRequest(
        path: String,
        method: String,
        body: String? = null,
        bearerToken: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): HttpResp {
        val fullUrl = supabaseUrl + path
        require(fullUrl.startsWith("https://")) { "Supabase URL must use HTTPS." }
        val conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = false
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("apikey", publishableKey)
            // Supabase sb_publishable_* keys are not JWTs; only send Authorization Bearer when
            // we have a user access token or a legacy JWT anon key (three dot-separated segments).
            val authToken = bearerToken ?: publishableKey.takeIf { it.count { ch -> ch == '.' } == 2 }
            if (!authToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $authToken")
            }
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "PlumbAndroid/3.0")
            if (body != null) {
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            if (body != null) {
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val contentType = conn.contentType.orEmpty()
            val finalUrl = conn.url?.toString().orEmpty()
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
            HttpResp(code = code, body = text, contentType = contentType, finalUrl = finalUrl)
        } finally {
            conn.disconnect()
        }
    }

    private fun looksLikeHtml(resp: HttpResp): Boolean {
        val trimmed = resp.body.trimStart()
        return resp.contentType.contains("text/html", ignoreCase = true) ||
            trimmed.startsWith("<html", ignoreCase = true) ||
            trimmed.startsWith("<!doctype", ignoreCase = true) ||
            trimmed.startsWith("<")
    }

    private fun htmlResponseError(resp: HttpResp, endpointLabel: String): String {
        val host = runCatching { URL(resp.finalUrl.ifBlank { supabaseUrl }).host }.getOrDefault(supabaseUrl)
        return "Supabase $endpointLabel returned a web page instead of JSON (HTTP ${resp.code} from $host). " +
            "Verify your internet connection, check that your Supabase project is not paused, and confirm SUPABASE_URL in your local .env file."
    }

    private fun parseJsonObjectOrThrow(resp: HttpResp, endpointLabel: String): JSONObject {
        if (looksLikeHtml(resp)) {
            throw IllegalStateException(htmlResponseError(resp, endpointLabel))
        }
        return try {
            JSONObject(resp.body)
        } catch (_: Exception) {
            throw IllegalStateException("Unexpected response from Supabase $endpointLabel (HTTP ${resp.code}). Please try again.")
        }
    }

    private fun parseJsonArrayOrThrow(resp: HttpResp, endpointLabel: String): JSONArray {
        if (looksLikeHtml(resp)) {
            throw IllegalStateException(htmlResponseError(resp, endpointLabel))
        }
        val text = resp.body.trim().ifBlank { "[]" }
        return try {
            JSONArray(text)
        } catch (_: Exception) {
            throw IllegalStateException("Unexpected list response from Supabase $endpointLabel (HTTP ${resp.code}). Please try again.")
        }
    }

    private fun parseAndStoreSession(
        firebaseUid: String,
        resp: HttpResp,
        fallbackEmail: String? = null,
        fallbackRefresh: String = ""
    ): SupabaseSession {
        val json = parseJsonObjectOrThrow(resp, "sign-in")
        val accessToken = json.optString("access_token", "")
        val userObj = json.optJSONObject("user")
        val uid = userObj?.optString("id", "").orEmpty()
        if (accessToken.isBlank() || uid.isBlank()) {
            throw IllegalStateException("Supabase did not return a valid session.")
        }
        val expiresIn = json.optLong("expires_in", 3600L)
        val session = SupabaseSession(
            accessToken = accessToken,
            refreshToken = json.optString("refresh_token", "").ifBlank { fallbackRefresh },
            expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + expiresIn,
            userId = uid,
            email = userObj?.optString("email", "")?.takeIf { it.isNotBlank() } ?: fallbackEmail
        )
        saveSession(firebaseUid, session)
        return session
    }

    private fun parseAuthError(resp: HttpResp, fallback: String): String {
        if (resp.code in 300..399) {
            return "Supabase redirected the request (HTTP ${resp.code}). Check that SUPABASE_URL in your local .env matches your project API URL."
        }
        if (looksLikeHtml(resp)) {
            return htmlResponseError(resp, "auth")
        }
        return try {
            val o = JSONObject(resp.body)
            o.optString("msg", "").ifBlank {
                o.optString("error_description", "").ifBlank {
                    o.optString("message", "").ifBlank { fallback }
                }
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun parseTableError(resp: HttpResp, table: String, fallback: String): String {
        if (looksLikeHtml(resp)) {
            return htmlResponseError(resp, "table $table")
        }
        return try {
            val o = JSONObject(resp.body)
            val code = o.optString("code", "")
            val msg = o.optString("message", "")
            when {
                resp.code == 404 || code == "PGRST205" || code == "42P01" ->
                    "Table or RPC $table not found in Supabase. Run supabase/setup.sql in your Supabase SQL Editor."
                code == "42501" ->
                    "Supabase permission denied on $table (42501). Run the GRANT statements in supabase/setup.sql."
                msg.isNotBlank() -> msg
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun configError(): IllegalStateException = IllegalStateException(
        "Supabase not configured. Set SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in your local .env file to enable cloud sync."
    )

    private fun sha256Hex(str: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(str.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val DEFAULT_SUPABASE_URL = "https://YOUR_PROJECT_REF.supabase.co"
        private const val DEFAULT_REMOTE_PROFILE_ID = "main"
        private const val SHARE_TTL_MS = 24L * 60L * 60L * 1000L
        const val MIN_SHARE_PASSPHRASE_LENGTH = 8
        const val SHARE_LOOKUP_RPC_PATH = "/rest/v1/rpc/get_plumb_share_by_code"
        private const val MAX_TOMBSTONES = 1500
        private const val PREFS_NAME = "plumb_supabase_sync_v3"
        private const val KEY_DEVICE_ID = "plumb_device_id"
        private const val MAX_HISTORY_ENTRIES = 50

        fun extractShareCode(raw: String): String? {
            val trimmed = raw.trim()
            val match = Regex("shareCode=([A-Za-z0-9]{6,12})").find(trimmed)
            val candidate = (match?.groupValues?.getOrNull(1) ?: trimmed).uppercase(Locale.US)
            return candidate.takeIf { Regex("^[A-Z0-9]{6,12}$").matches(it) }
        }

        fun buildShareLookupRpcBody(codeOrUrl: String): String {
            val cleanCode = extractShareCode(codeOrUrl)
                ?: throw IllegalArgumentException("Enter a valid 6-12 character alphanumeric Plumb share code.")
            return JSONObject().put("p_code", cleanCode).toString()
        }

        fun parseShareLookupEnvelope(arr: JSONArray, nowMs: Long): JSONObject {
            if (arr.length() == 0) {
                throw IllegalStateException("Share code not found or expired (codes expire after 24 hours).")
            }
            val row = arr.getJSONObject(0)
            val expiresAtStr = row.optString("expires_at", "").takeIf { it.isNotBlank() && it != "null" }
            val expiresAtMs = PlumbBackupCodec.parseIsoUtcToMillis(expiresAtStr)
            if (expiresAtMs != null && expiresAtMs <= nowMs) {
                throw IllegalStateException("This share code has expired (24-hour limit).")
            }
            return row.optJSONObject("payload")
                ?: row.optString("payload", "").takeIf { it.trimStart().startsWith("{") }
                    ?.let { JSONObject(it) }
                ?: throw IllegalStateException("Invalid encrypted share payload.")
        }
    }
}
