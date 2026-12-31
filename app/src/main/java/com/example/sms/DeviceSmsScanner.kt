package com.example.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.example.data.AutoRule
import com.example.data.Transaction

sealed interface DeviceSmsScanOutcome {
    data class Success(
        val scannedCount: Int,
        val parsedDrafts: List<SmsParsedDraft>
    ) : DeviceSmsScanOutcome

    data object PermissionMissing : DeviceSmsScanOutcome
    data class Unavailable(val reason: String) : DeviceSmsScanOutcome
}

/**
 * Optional on-device SMS inbox scanner.
 * Only called after the user taps "Scan my messages" and grants READ_SMS.
 * Raw SMS text is parsed in memory and immediately discarded — never stored or logged.
 */
object DeviceSmsScanner {

    private const val LOOKBACK_DAYS = 30L
    private const val MAX_MESSAGES = 250

    fun hasReadSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun scanRecentInbox(
        context: Context,
        autoRules: List<AutoRule>,
        existingTransactions: List<Transaction>,
        nowMillis: Long = System.currentTimeMillis()
    ): DeviceSmsScanOutcome {
        if (!hasReadSmsPermission(context)) return DeviceSmsScanOutcome.PermissionMissing

        val cutoffMillis = nowMillis - LOOKBACK_DAYS * 24L * 60L * 60L * 1000L
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )

        return try {
            val drafts = mutableListOf<SmsParsedDraft>()
            val seenFingerprints = HashSet<String>()
            var scanned = 0

            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                "${Telephony.Sms.DATE} >= ?",
                arrayOf(cutoffMillis.toString()),
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)

                while (cursor.moveToNext() && scanned < MAX_MESSAGES) {
                    scanned++
                    val sender = if (addrIdx >= 0) cursor.getString(addrIdx) else null
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx) else null
                    val dateMs = if (dateIdx >= 0) cursor.getLong(dateIdx) else nowMillis
                    if (body.isNullOrBlank()) continue

                    val parsed = SmsCaptureParser.parse(
                        rawSms = body,
                        senderHeader = sender,
                        receivedAtMillis = dateMs,
                        autoRules = autoRules,
                        existingTransactions = existingTransactions
                    )
                    if (parsed != null && seenFingerprints.add(parsed.fingerprint)) {
                        drafts.add(parsed)
                    }
                }
            } ?: return DeviceSmsScanOutcome.Unavailable("SMS inbox isn't available on this device.")

            DeviceSmsScanOutcome.Success(scannedCount = scanned, parsedDrafts = drafts)
        } catch (_: SecurityException) {
            DeviceSmsScanOutcome.PermissionMissing
        } catch (_: Exception) {
            DeviceSmsScanOutcome.Unavailable("Could not read messages on this device. You can still paste an SMS above.")
        }
    }
}
