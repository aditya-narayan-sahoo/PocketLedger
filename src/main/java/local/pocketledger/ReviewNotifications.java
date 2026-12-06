package local.pocketledger;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

final class ReviewNotifications {
    private static final String CHANNEL = "payment_review";
    static final String OPEN = "local.pocketledger.REVIEW";
    private static final int ALERT = 1;

    static void createChannel(Context c) {
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Payments to review", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("New captured payments awaiting your confirmation");
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        c.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    static boolean needsPermission(Context c) {
        return Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;
    }

    static boolean enabled(Context c) {
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        return manager.areNotificationsEnabled() && channel != null && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static Intent settings(Context c) {
        if (!c.getSystemService(NotificationManager.class).areNotificationsEnabled())
            return new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,c.getPackageName());
        return new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,c.getPackageName())
            .putExtra(Settings.EXTRA_CHANNEL_ID,CHANNEL);
    }

    static void post(Context c, String id, PaymentParser p) {
        try {
            createChannel(c);
            if (needsPermission(c) || !enabled(c)) return;
            Uri uri = new Uri.Builder().scheme("ledger").authority("review").appendPath(id).build();
            Intent review = new Intent(c, LedgerActivity.class).setAction(OPEN).setData(uri)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent open = PendingIntent.getActivity(c, 0, review, PendingIntent.FLAG_IMMUTABLE);
            String amount = NumberFormat.getCurrencyInstance(new Locale("en","IN")).format(BigDecimal.valueOf(p.paise,2));
            Notification publicVersion = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_review)
                .setContentTitle("Payment ready to review").build();
            Notification notification = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_review)
                .setContentTitle(amount + (p.merchant.isEmpty() ? " payment" : " to " + p.merchant))
                .setContentText("Tap to check the details and add a purpose.")
                .setLocalOnly(true).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(publicVersion)
                .setContentIntent(open).setAutoCancel(true)
                .addAction(new Notification.Action.Builder(null,"Review payment",open).build()).build();
            c.getSystemService(NotificationManager.class).notify(id, ALERT, notification);
        } catch (RuntimeException e) {
            android.util.Log.w("PocketLedger","Review notification unavailable");
        }
    }

    static void clear(Context c, String id) {
        c.getSystemService(NotificationManager.class).cancel(id, ALERT);
    }
}
