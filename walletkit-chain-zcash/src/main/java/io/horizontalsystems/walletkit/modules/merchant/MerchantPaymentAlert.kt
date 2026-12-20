package io.horizontalsystems.walletkit.modules.merchant

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.merchant.ui.formatFiat
import io.horizontalsystems.walletkit.modules.merchant.ui.formatZec
import timber.log.Timber

/**
 * Lets the cashier know without looking at the screen that a sale is paid, or not in full: a
 * sound and a vibration while the app is open, a system notification while it is in the background.
 *
 * It works only while the app's process is alive and the wallet syncs: nothing runs once the
 * system has closed the app, and in battery saving the notification can come late.
 */
class MerchantPaymentAlert(private val context: Context) {

    /** @param isAppOpen whether the app is on screen, where a notification would only repeat it. */
    fun announce(invoice: MerchantInvoice, isAppOpen: Boolean) {
        val missing = (invoice.status as? InvoiceStatus.Underpaid)?.missingZatoshi ?: 0
        val overpaid = (invoice.status as? InvoiceStatus.Paid)?.overpaidZatoshi ?: 0
        if (isAppOpen) {
            // The chime means paid, so an underpayment does not get it.
            if (missing == 0L) chime()
            vibrate(if (missing > 0 || overpaid > 0) ATTENTION_VIBRATION else VIBRATION)
        }
        // These ask the cashier to do something, so they are written out even on screen.
        if (!isAppOpen || missing > 0 || overpaid > 0) notify(invoice, message(invoice, missing, overpaid))
    }

    private fun message(invoice: MerchantInvoice, missingZatoshi: Long, overpaidZatoshi: Long): Message {
        val record = invoice.record
        return when {
            missingZatoshi > 0 -> Message(
                context.getString(R.string.Merchant_UnderpaymentReceived),
                context.getString(
                    R.string.Merchant_UnderpaymentReceivedText,
                    formatFiat(missingZatoshi, record),
                    formatZec(missingZatoshi),
                    record.reference,
                ),
            )
            overpaidZatoshi > 0 -> Message(
                context.getString(R.string.Merchant_OverpaymentReceived),
                context.getString(
                    R.string.Merchant_OverpaymentReceivedText,
                    formatFiat(overpaidZatoshi, record),
                    formatZec(overpaidZatoshi),
                    record.reference,
                ),
            )
            else -> Message(
                context.getString(R.string.Merchant_PaymentReceived),
                context.getString(
                    R.string.Merchant_PaymentReceivedText,
                    formatFiat(record.totalFiat, record.fiatCode),
                    record.reference,
                ),
            )
        }
    }

    private fun chime() {
        try {
            RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play()
        } catch (expected: SecurityException) {
            Timber.w(expected, "Payment sound was not played")
        }
    }

    private fun vibrate(pattern: LongArray) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    private fun notify(invoice: MerchantInvoice, message: Message) {
        if (!canNotify(context)) return
        createChannel()
        // On the lock screen only that a payment came, not how much or for what.
        val public = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.shopbag_24)
            .setContentTitle(message.title)
            .build()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.shopbag_24)
            .setContentTitle(message.title)
            .setContentText(message.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.text))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(invoice.record.id.hashCode(), notification)
        } catch (expected: SecurityException) {
            Timber.w(expected, "Payment notification was not shown")
        }
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.Merchant_PaymentsChannel),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { enableVibration(true) }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun openApp(): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private class Message(val title: String, val text: String)

    companion object {
        private const val CHANNEL_ID = "merchant_payments"
        private val VIBRATION = longArrayOf(0, 150, 100, 150)
        private val ATTENTION_VIBRATION = longArrayOf(0, 150, 100, 150, 100, 400)

        /** Whether the system lets the app post notifications; from Android 13 the user decides. */
        fun canNotify(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
    }
}
