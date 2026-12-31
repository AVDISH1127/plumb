package com.example.data

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class ProfileLockMode(val key: String, val label: String) {
    NONE("none", "No lock"),
    PIN("pin", "4–8 digit PIN"),
    PASSWORD("password", "Password");

    companion object {
        fun fromKey(key: String?): ProfileLockMode =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

data class PlumbLocalProfile(
    val id: String,
    val name: String,
    val avatarColorHex: Long = 0xFF0B5C57L,
    val persona: UserPersona = UserPersona.EVERYTHING,
    val lockMode: ProfileLockMode = ProfileLockMode.NONE,
    val lockSaltB64: String? = null,
    val lockHashB64: String? = null,
    val lockOnLaunch: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val isLocked: Boolean
        get() = lockMode != ProfileLockMode.NONE && !lockSaltB64.isNullOrBlank() && !lockHashB64.isNullOrBlank()
}

object ProfileAvatarColors {
    val Palette: List<Long> = listOf(
        0xFF0B5C57L, // Deep Pine Teal
        0xFF1F5F8BL, // Ocean Blue
        0xFF2D6A4FL, // Forest Green
        0xFFB55436L, // Terracotta
        0xFF4F46A5L, // Indigo
        0xFF8C3B64L, // Berry
        0xFF8A5A00L, // Warm Ochre
        0xFF3E5663L  // Slate
    )
}

object ProfilePinHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun hashSecret(secret: String): Pair<String, String> {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val hash = derive(secret.toCharArray(), salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP) to Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifySecret(secret: String, saltB64: String?, expectedHashB64: String?): Boolean {
        if (saltB64.isNullOrBlank() || expectedHashB64.isNullOrBlank()) return false
        return try {
            val salt = Base64.decode(saltB64, Base64.NO_WRAP)
            val expected = Base64.decode(expectedHashB64, Base64.NO_WRAP)
            val actual = derive(secret.toCharArray(), salt)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    private fun derive(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

class ProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProfiles(userId: String, defaultDisplayName: String): List<PlumbLocalProfile> {
        val raw = prefs.getString("profiles_$userId", null)
        val parsed = if (!raw.isNullOrBlank()) parseList(raw) else emptyList()
        if (parsed.isNotEmpty()) return parsed

        val defaultProfile = PlumbLocalProfile(
            id = DEFAULT_PROFILE_ID,
            name = defaultDisplayName.trim().ifBlank { "Personal" }.take(32),
            avatarColorHex = ProfileAvatarColors.Palette.first(),
            persona = UserPersona.EVERYTHING
        )
        saveProfiles(userId, listOf(defaultProfile))
        setActiveProfileId(userId, defaultProfile.id)
        return listOf(defaultProfile)
    }

    fun getActiveProfileId(userId: String): String {
        return prefs.getString("active_profile_$userId", DEFAULT_PROFILE_ID)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_PROFILE_ID
    }

    fun setActiveProfileId(userId: String, profileId: String) {
        prefs.edit().putString("active_profile_$userId", profileId).apply()
    }

    fun saveProfiles(userId: String, profiles: List<PlumbLocalProfile>) {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("avatarColorHex", p.avatarColorHex)
                    put("persona", p.persona.id)
                    put("lockMode", p.lockMode.key)
                    if (!p.lockSaltB64.isNullOrBlank()) put("lockSaltB64", p.lockSaltB64)
                    if (!p.lockHashB64.isNullOrBlank()) put("lockHashB64", p.lockHashB64)
                    put("lockOnLaunch", p.lockOnLaunch)
                    put("createdAtMillis", p.createdAtMillis)
                }
            )
        }
        prefs.edit().putString("profiles_$userId", arr.toString()).apply()
    }

    fun createProfile(
        userId: String,
        existing: List<PlumbLocalProfile>,
        name: String,
        avatarColorHex: Long,
        persona: UserPersona,
        lockMode: ProfileLockMode,
        secret: String?,
        lockOnLaunch: Boolean
    ): Pair<List<PlumbLocalProfile>, PlumbLocalProfile> {
        val cleanName = name.trim().ifBlank { "Profile ${existing.size + 1}" }.take(32)
        val (salt, hash) = if (lockMode != ProfileLockMode.NONE && !secret.isNullOrBlank()) {
            ProfilePinHasher.hashSecret(secret)
        } else {
            null to null
        }
        val created = PlumbLocalProfile(
            id = "p_" + UUID.randomUUID().toString().replace("-", "").take(12),
            name = cleanName,
            avatarColorHex = avatarColorHex,
            persona = persona,
            lockMode = if (hash != null) lockMode else ProfileLockMode.NONE,
            lockSaltB64 = salt,
            lockHashB64 = hash,
            lockOnLaunch = if (hash != null) lockOnLaunch else false
        )
        val updated = existing + created
        saveProfiles(userId, updated)
        return updated to created
    }

    fun updateProfile(
        userId: String,
        existing: List<PlumbLocalProfile>,
        updatedProfile: PlumbLocalProfile
    ): List<PlumbLocalProfile> {
        val next = existing.map { if (it.id == updatedProfile.id) updatedProfile else it }
        saveProfiles(userId, next)
        return next
    }

    fun deleteProfile(
        userId: String,
        existing: List<PlumbLocalProfile>,
        profileId: String
    ): List<PlumbLocalProfile> {
        if (existing.size <= 1) return existing
        val next = existing.filterNot { it.id == profileId }
        saveProfiles(userId, next)
        if (getActiveProfileId(userId) == profileId) {
            setActiveProfileId(userId, next.first().id)
        }
        return next
    }

    fun verifyProfileSecret(profile: PlumbLocalProfile, attempt: String): Boolean {
        if (!profile.isLocked) return true
        return ProfilePinHasher.verifySecret(attempt, profile.lockSaltB64, profile.lockHashB64)
    }

    private fun parseList(raw: String): List<PlumbLocalProfile> {
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    val name = o.optString("name", "").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    add(
                        PlumbLocalProfile(
                            id = id,
                            name = name,
                            avatarColorHex = o.optLong("avatarColorHex", ProfileAvatarColors.Palette.first()),
                            persona = UserPersona.fromId(o.optString("persona", UserPersona.EVERYTHING.id)),
                            lockMode = ProfileLockMode.fromKey(o.optString("lockMode", "none")),
                            lockSaltB64 = o.optString("lockSaltB64", "").takeIf { it.isNotBlank() },
                            lockHashB64 = o.optString("lockHashB64", "").takeIf { it.isNotBlank() },
                            lockOnLaunch = o.optBoolean("lockOnLaunch", false),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val PREFS_NAME = "plumb_profiles_v3"
        const val DEFAULT_PROFILE_ID = "default"
    }
}
