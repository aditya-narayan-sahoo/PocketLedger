package local.pocketledger;

import android.content.*;
import android.provider.Telephony;
import android.telephony.SmsMessage;

public final class SmsCapture extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;
        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null || parts.length == 0 || parts[0] == null) return;
        StringBuilder body = new StringBuilder();
        for (SmsMessage part : parts) if (part != null && part.getMessageBody() != null) body.append(part.getMessageBody());
        long date = parts[0].getTimestampMillis();
        Vault.capture(c, body.toString(), "Bank", "SMS", parts[0].getOriginatingAddress() + "|" + date, date);
    }
}
