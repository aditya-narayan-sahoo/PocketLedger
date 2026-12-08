package local.pocketledger;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.*;
import java.util.*;

public final class PaymentAlerts extends NotificationListenerService {
    static final Map<String,String> APPS = new LinkedHashMap<>();
    static {
        APPS.put("com.google.android.apps.nbu.paisa.user", "Google Pay");
        APPS.put("com.phonepe.app", "PhonePe");
        APPS.put("net.one97.paytm", "Paytm");
        APPS.put("in.org.npci.upiapp", "BHIM");
        APPS.put("com.dreamplug.androidapp", "CRED");
        APPS.put("in.amazon.mShop.android.shopping", "Amazon Pay");
    }
    @Override public void onNotificationPosted(StatusBarNotification n) {
        String app = APPS.get(n.getPackageName());
        if (app == null || (n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Bundle e = n.getNotification().extras;
        if (e == null) return;
        CharSequence body = e.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (body == null || body.length() == 0) body = e.getCharSequence(Notification.EXTRA_TEXT, "");
        if(body.length()==0){
            CharSequence[] lines=e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if(lines!=null)body=android.text.TextUtils.join("\n",lines);
        }
        String text = e.getCharSequence(Notification.EXTRA_TITLE, "") + "\n" + body;
        long eventTime = n.getNotification().when > 0 ? n.getNotification().when : n.getPostTime();
        Vault.capture(this, text, "UPI", app, n.getKey() + "|" + eventTime + "|" + text, n.getPostTime());
    }
}
