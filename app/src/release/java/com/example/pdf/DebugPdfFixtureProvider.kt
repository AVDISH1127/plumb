package com.example.pdf

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope

/**
 * Release no-op stub: synthetic debug statement fixture, password constant, caption, and pre-fill
 * do not exist in release builds.
 */
object DebugPdfFixtureProvider {

    data class DebugStatementFixture(
        val meta: PdfFileMetadata,
        val bytes: ByteArray,
        val hintPassword: String
    )

    @Suppress("UNUSED_PARAMETER")
    @Composable
    fun SampleLoaderButton(
        enabled: Boolean,
        coroutineScope: CoroutineScope,
        onStartLoading: () -> Unit,
        onLoaded: (DebugStatementFixture) -> Unit,
        onError: (String) -> Unit,
        modifier: Modifier = Modifier
    ) = Unit

    @Suppress("UNUSED_PARAMETER")
    @Composable
    fun SamplePasswordCaption(
        visible: Boolean,
        modifier: Modifier = Modifier
    ) = Unit

    @Suppress("UNUSED_PARAMETER")
    fun copySamplePasswordCharsIfEnabled(isSampleLoaded: Boolean): CharArray = CharArray(0)

    @Suppress("UNUSED_PARAMETER")
    fun createSampleUnionBankStatement(
        context: Context? = null,
        password: String? = null
    ): DebugStatementFixture? = null
}
