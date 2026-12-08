package local.pocketledger;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class Vault {
    private static final String ALIAS = "pocket-ledger-v1";
    private static AtomicFile file(Context c) {
        return new AtomicFile(new File(c.getNoBackupFilesDir(), "ledger.v1"));
    }
    private static Key key(boolean create) throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        Key key = ks.getKey(ALIAS, null);
        if (key != null) return key;
        if (!create) throw new KeyStoreException("Missing ledger key");
        KeyGenerator gen = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
        return gen.generateKey();
    }
    static synchronized JSONObject read(Context c) throws Exception {
        AtomicFile f = file(c);
        byte[] bytes;
        try { bytes = f.readFully(); } catch (FileNotFoundException e) {
            if (f.getBaseFile().exists()) throw e;
            return new JSONObject().put("rows", new JSONArray()).put("seen", new JSONArray());
        }
        if (bytes.length < 28) throw new IOException("Incomplete ledger");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(false), new GCMParameterSpec(128, bytes, 0, 12));
        return new JSONObject(new String(cipher.doFinal(bytes, 12, bytes.length - 12), StandardCharsets.UTF_8));
    }
    interface Change { void apply(JSONObject state) throws Exception; }
    static synchronized void change(Context c, Change update) throws Exception {
        JSONObject state = read(c);
        update.apply(state);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key(true));
        byte[] bytes = cipher.doFinal(state.toString().getBytes(StandardCharsets.UTF_8));
        AtomicFile f = file(c);
        FileOutputStream out = f.startWrite();
        try {
            out.write(cipher.getIV()); out.write(bytes); f.finishWrite(out);
        } catch (Exception e) { f.failWrite(out); throw e; }
    }
    static JSONObject row(long amount, String method, String purpose, String merchant, long date, String source, boolean pending) throws JSONException {
        return new JSONObject().put("id", UUID.randomUUID().toString()).put("amount", amount).put("method", method)
            .put("purpose", purpose).put("merchant", merchant).put("date", date).put("source", source).put("pending", pending);
    }
    static synchronized String capture(Context c, String text, String method, String source, String event, long date) {
        PaymentParser p = PaymentParser.parse(text, method);
        if (p == null) return "No outgoing INR payment recognized. Enter the expense manually.";
        return saveCapture(c,p,source,event,date);
    }
    static synchronized String saveCapture(Context c,PaymentParser p,String source,String event,long date) {
        try {
            String identity = p.reference.isEmpty() ? source + "|" + event + "|" + p.paise + "|" + p.merchant : "ref|" + p.reference + "|" + p.paise;
            String hash = android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8)), android.util.Base64.NO_WRAP);
            JSONArray seen = read(c).getJSONArray("seen");
            for (int i = 0; i < seen.length(); i++) if (hash.equals(seen.getString(i))) return "This receipt was already captured.";
            JSONObject draft = row(p.paise, p.method, "", p.merchant, date, source, true);
            change(c, state -> {
                JSONArray history = state.getJSONArray("seen");
                history.put(hash);
                if (history.length() > 4000) history.remove(0);
                state.getJSONArray("rows").put(draft);
            });
            ReviewNotifications.post(c, draft.getString("id"), p);
            c.sendBroadcast(new android.content.Intent("local.pocketledger.CHANGED").setPackage(c.getPackageName()));
            return null;
        } catch (Exception e) { android.util.Log.e("PocketLedger", "Could not store payment draft"); return "Could not store this draft."; }
    }
}
