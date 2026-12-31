package com.example

import com.example.domain.PlumbBackupCodec
import com.example.domain.SupabaseSyncClient
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class SupabaseShareSecurityTest {

    @Test
    fun `share lookup uses exact-code SECURITY DEFINER RPC endpoint and normalizes code`() {
        assertEquals("/rest/v1/rpc/get_plumb_share_by_code", SupabaseSyncClient.SHARE_LOOKUP_RPC_PATH)
        assertEquals("AB12CD34", SupabaseSyncClient.extractShareCode("  ab12cd34  "))
        assertEquals(
            "ZX98CV76",
            SupabaseSyncClient.extractShareCode("https://example.invalid/?shareCode=ZX98CV76")
        )

        val body = JSONObject(SupabaseSyncClient.buildShareLookupRpcBody(" ab12cd34 "))
        assertEquals("AB12CD34", body.getString("p_code"))
        assertEquals(1, body.length())
    }

    @Test
    fun `share lookup rejects blank, short, oversized, wildcard, and injection inputs`() {
        val invalid = listOf("", "   ", "AB12", "ABCDEFGHIJKLMN", "AB12*", "%", "AB12' OR 1=1", "share:AB12CD34")
        invalid.forEach { bad ->
            assertNull("Expected null for '$bad'", SupabaseSyncClient.extractShareCode(bad))
            try {
                SupabaseSyncClient.buildShareLookupRpcBody(bad)
                fail("Expected IllegalArgumentException for '$bad'")
            } catch (_: IllegalArgumentException) {
                // Expected
            }
        }
    }

    @Test
    fun `share lookup parser rejects empty and expired rows and accepts valid unexpired envelope`() {
        val nowMs = 1_800_000_000_000L
        val pastIso = PlumbBackupCodec.isoUtcFromMillis(nowMs - 60_000L)
        val futureIso = PlumbBackupCodec.isoUtcFromMillis(nowMs + 3_600_000L)

        // Empty array (not found / expired server-side)
        try {
            SupabaseSyncClient.parseShareLookupEnvelope(JSONArray(), nowMs)
            fail("Expected error on empty RPC response")
        } catch (_: IllegalStateException) {
            // Expected
        }

        // Expired row defense-in-depth rejection
        val expiredArr = JSONArray().put(
            JSONObject()
                .put("code", "AB12CD34")
                .put("payload", JSONObject().put("e2ee", 1).toString())
                .put("expires_at", pastIso)
        )
        try {
            SupabaseSyncClient.parseShareLookupEnvelope(expiredArr, nowMs)
            fail("Expected error on expired share row")
        } catch (_: IllegalStateException) {
            // Expected
        }

        // Valid unexpired row (string JSON payload from text column)
        val validArr = JSONArray().put(
            JSONObject()
                .put("code", "AB12CD34")
                .put("payload", JSONObject().put("e2ee", 1).put("salt", "AA==").put("iv", "BB==").put("ct", "CC==").toString())
                .put("expires_at", futureIso)
        )
        val env = SupabaseSyncClient.parseShareLookupEnvelope(validArr, nowMs)
        assertNotNull(env)
        assertEquals(1, env.getInt("e2ee"))
    }

    @Test
    fun `supabase setup SQL enforces least privilege exact-code RPC and removes blanket SELECT`() {
        val candidates = listOf(
            File("../supabase/setup.sql"),
            File("supabase/setup.sql")
        )
        val sqlFile = candidates.firstOrNull { it.exists() }
        assertNotNull("Expected supabase/setup.sql to exist", sqlFile)
        val sql = sqlFile!!.readText().lowercase()

        assertTrue(sql.contains("alter table public.plumb_vault enable row level security"))
        assertTrue(sql.contains("alter table public.plumb_shares enable row level security"))
        assertTrue(sql.contains("security definer"))
        assertTrue(sql.contains("set search_path = public, pg_temp"))
        assertTrue(sql.contains("auth.uid() is null"))
        assertTrue(sql.contains("s.expires_at > now()"))
        assertTrue(sql.contains("revoke all on function public.get_plumb_share_by_code(text) from public, anon"))
        assertTrue(sql.contains("grant execute on function public.get_plumb_share_by_code(text) to authenticated"))
        assertTrue(sql.contains("auth.uid() = user_id"))
        assertTrue(sql.contains("auth.uid() = owner_id"))
        // Must NOT contain a blanket SELECT policy on plumb_shares
        assertFalse(sql.contains("create policy \"authenticated users read unexpired shares by code\""))
        assertFalse(sql.contains("for select\n  to authenticated\n  using (expires_at > now())"))
        // Must NOT leak real Supabase project URLs or personal worker domains
        assertFalse(Regex("https://[a-z0-9]{20}\\.supabase\\.co").containsMatchIn(sql))
        assertFalse(sql.contains(".workers.dev"))
    }
}
