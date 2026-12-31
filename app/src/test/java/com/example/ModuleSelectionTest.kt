package com.example

import com.example.data.DISABLED_MODULE_MESSAGE
import com.example.data.FeatureKey
import com.example.data.FeatureToggles
import com.example.data.FeatureTogglesStore
import com.example.data.ModuleAccessResult
import com.example.data.UserPersona
import com.example.data.isEnabled
import com.example.data.resolveModuleAccess
import com.example.data.resolvePersonaToggles
import com.example.data.withToggle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleSelectionTest {

    @Test
    fun `feature catalog has exactly 16 modules and AllEnabled enables all 16`() {
        assertEquals(16, FeatureKey.entries.size)
        assertEquals(FeatureToggles.TOTAL_FEATURES, FeatureKey.entries.size)
        assertEquals(16, FeatureToggles.AllEnabled.enabledCount)
        assertTrue(FeatureToggles.AllEnabled.smsCapture)
        FeatureKey.entries.forEach { key ->
            assertTrue("Expected ${key.name} enabled in AllEnabled", FeatureToggles.AllEnabled.isEnabled(key))
        }
    }

    @Test
    fun `presets prefill their canonical toggles`() {
        val customBase = FeatureToggles.Minimal
        assertEquals(UserPersona.EVERYTHING.defaultToggles, resolvePersonaToggles(UserPersona.EVERYTHING, customBase))
        assertEquals(16, resolvePersonaToggles(UserPersona.EVERYTHING, customBase).enabledCount)

        val homemaker = resolvePersonaToggles(UserPersona.HOMEMAKER, customBase)
        assertFalse(homemaker.splitsAndQr)
        assertFalse(homemaker.taxAndCalculators)
        assertFalse(homemaker.reimbursementClaims)
        assertTrue(homemaker.subscriptionRadar)

        val student = resolvePersonaToggles(UserPersona.STUDENT, customBase)
        assertTrue(student.splitsAndQr)
        assertFalse(student.taxAndCalculators)
        assertFalse(student.pdfAndBackup)

        val salaried = resolvePersonaToggles(UserPersona.SALARIED, customBase)
        assertTrue(salaried.taxAndCalculators)
        assertTrue(salaried.reimbursementClaims)
        assertFalse(salaried.splitsAndQr)

        val freelancer = resolvePersonaToggles(UserPersona.FREELANCER, customBase)
        assertTrue(freelancer.batchSelect)
        assertTrue(freelancer.pdfAndBackup)
    }

    @Test
    fun `custom persona preserves explicit switch selection and updates active count`() {
        var custom = FeatureToggles.AllEnabled
            .withToggle(FeatureKey.SPLITS_AND_QR, false)
            .withToggle(FeatureKey.TAX_AND_CALCULATORS, false)
            .withToggle(FeatureKey.THEME_STUDIO, false)

        val resolved = resolvePersonaToggles(UserPersona.CUSTOM, custom)
        assertEquals(13, resolved.enabledCount)
        assertFalse(resolved.splitsAndQr)
        assertFalse(resolved.taxAndCalculators)
        assertFalse(resolved.themeStudio)
        assertTrue(resolved.accountsNetWorth)

        // Switching a module back on updates count back to 14
        custom = resolved.withToggle(FeatureKey.SPLITS_AND_QR, true)
        assertEquals(14, custom.enabledCount)
        assertTrue(custom.splitsAndQr)
    }

    @Test
    fun `toggling every single feature off and back on works cleanly`() {
        var toggles = FeatureToggles.AllEnabled
        FeatureKey.entries.forEach { key ->
            toggles = toggles.withToggle(key, false)
            assertFalse(toggles.isEnabled(key))
        }
        assertEquals(0, toggles.enabledCount)

        FeatureKey.entries.forEach { key ->
            toggles = toggles.withToggle(key, true)
            assertTrue(toggles.isEnabled(key))
        }
        assertEquals(16, toggles.enabledCount)
    }

    @Test
    fun `disabled module guard returns friendly message and never throws`() {
        val toggles = FeatureToggles.AllEnabled.withToggle(FeatureKey.SUBSCRIPTION_RADAR, false)

        val disabled = toggles.resolveModuleAccess(FeatureKey.SUBSCRIPTION_RADAR)
        assertTrue(disabled is ModuleAccessResult.Disabled)
        val disabledResult = disabled as ModuleAccessResult.Disabled
        assertEquals(FeatureKey.SUBSCRIPTION_RADAR, disabledResult.key)
        assertEquals(
            "This module is off. Turn it on in Settings > Features & Modules.",
            disabledResult.message
        )
        assertEquals(DISABLED_MODULE_MESSAGE, disabledResult.message)

        val allowed = toggles.resolveModuleAccess(FeatureKey.ACCOUNTS_NET_WORTH)
        assertEquals(ModuleAccessResult.Allowed, allowed)
    }

    @Test
    fun `FeatureTogglesStore persists Custom Needs per profile scope`() {
        val store = FeatureTogglesStore(InMemorySharedPreferences())

        val customSelection = FeatureToggles.AllEnabled
            .withToggle(FeatureKey.PDF_AND_BACKUP, false)
            .withToggle(FeatureKey.HEALTH_SCORE, false)

        store.save("user_alpha_main", UserPersona.CUSTOM, customSelection, markSetupComplete = true)
        store.save("user_alpha_work", UserPersona.SALARIED, UserPersona.SALARIED.defaultToggles, markSetupComplete = true)

        assertEquals(UserPersona.CUSTOM, store.loadPersona("user_alpha_main"))
        val loadedMain = store.load("user_alpha_main")
        assertEquals(14, loadedMain.enabledCount)
        assertFalse(loadedMain.pdfAndBackup)
        assertFalse(loadedMain.healthScore)
        assertTrue(loadedMain.splitsAndQr)

        assertEquals(UserPersona.SALARIED, store.loadPersona("user_alpha_work"))
        val loadedWork = store.load("user_alpha_work")
        assertTrue(loadedWork.pdfAndBackup)
        assertFalse(loadedWork.splitsAndQr)
    }
}
