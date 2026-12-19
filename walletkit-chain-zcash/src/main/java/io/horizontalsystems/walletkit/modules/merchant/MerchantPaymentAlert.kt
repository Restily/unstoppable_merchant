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
import timber.log.Timber

/**
 * Lets the cashier know that a sale is paid without looking at the screen: a sound and a
 * vibration while the app is open, a system notification while it is in the background.
 *
 * It works only while the app's process is alive and the wallet syncs: nothing runs once the
 * system has closed the app, and in battery saving the notification can come late.
 */
class MerchantPaymentAlert(private val context: Context) {

    /** @param isAppOpen whether the app is on screen, where a notification would only repeat it. */
    fun announce(invoice: MerchantInvoice, isAppOpen: Boolean) {
        if (isAppOpen) {
            chime()
            vibrate()
        } else {
            notify(invoice)
        }
    }

    private fun chime() {
        try {
            RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play()
        } catch (expected: SecurityException) {
            Timber.w(expected, "Payment sound was not played")
        }
    }

    private fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(VIBRATION, -1))
    }

    private fun notify(invoice: MerchantInvoice) {
        if (!canNotify(context)) return
        createChannel()
        val record = invoice.record
        val title = context.getString(R.string.Merchant_PaymentReceived)
        val text = context.getString(
            R.string.Merchant_PaymentReceivedText,
            formatFiat(record.totalFiat, record.fiatCode),
            record.reference,
        )
        // On the lock screen only that a payment came, not how much or for what.
        val public = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.shopbag_24)
            .setContentTitle(title)
            .build()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.shopbag_24)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(record.id.hashCode(), notification)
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

    companion object {
        private const val CHANNEL_ID = "merchant_payments"
        private val VIBRATION = longArrayOf(0, 150, 100, 150)

        /** Whether the system lets the app post notifications; from Android 13 the user decides. */
        fun canNotify(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
    }
}
