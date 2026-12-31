package com.example.pdf

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Remembers column-mapping profiles per bank key (e.g. IFSC prefix or bank name)
 * so recurring statements from the same bank parse in one tap.
 *
 * Security rule: NEVER stores passwords, raw PDF bytes, or decrypted statement text.
 */
class BankProfileStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun loadMapping(bankKey: String): BankColumnMapping? {
        val cleanKey = normalizeBankKey(bankKey)
        if (cleanKey.isBlank()) return null
        val raw = prefs.getString("$KEY_PREFIX$cleanKey", null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val profileId = runCatching {
                BankProfileId.valueOf(obj.optString("profileId", BankProfileId.GENERIC.name))
            }.getOrDefault(BankProfileId.GENERIC)
            val count = obj.optInt("columnCount", 0)
            val hasHeader = obj.optBoolean("hasHeaderRow", true)
            val arr = obj.optJSONArray("roles") ?: return null
            val roles = buildList {
                for (i in 0 until arr.length()) {
                    val name = arr.optString(i, StatementColumnRole.IGNORE.name)
                    add(
                        runCatching { StatementColumnRole.valueOf(name) }
                            .getOrDefault(StatementColumnRole.IGNORE)
                    )
                }
            }
            if (roles.isEmpty() || count <= 0) null
            else BankColumnMapping(
                bankKey = cleanKey,
                profileId = profileId,
                columnCount = count,
                rolesByIndex = roles,
                hasHeaderRow = hasHeader
            )
        }.getOrNull()
    }

    fun saveMapping(mapping: BankColumnMapping) {
        val cleanKey = normalizeBankKey(mapping.bankKey)
        if (cleanKey.isBlank() || mapping.rolesByIndex.isEmpty()) return
        val obj = JSONObject().apply {
            put("profileId", mapping.profileId.name)
            put("columnCount", mapping.columnCount)
            put("hasHeaderRow", mapping.hasHeaderRow)
            put(
                "roles",
                JSONArray().apply {
                    mapping.rolesByIndex.forEach { put(it.name) }
                }
            )
        }
        prefs.edit().putString("$KEY_PREFIX$cleanKey", obj.toString()).apply()
    }

    fun clearMapping(bankKey: String) {
        val cleanKey = normalizeBankKey(bankKey)
        if (cleanKey.isBlank()) return
        prefs.edit().remove("$KEY_PREFIX$cleanKey").apply()
    }

    companion object {
        private const val PREFS_NAME = "plumb_pdf_bank_profiles_v1"
        private const val KEY_PREFIX = "mapping_"

        fun normalizeBankKey(raw: String): String =
            raw.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(48)
    }
}
