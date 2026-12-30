package com.example.chifaa.data;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import com.example.chifaa.BuildConfig;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class SessionStore {
    private static final String SLOT = BuildConfig.CHIFAA_API_URL;
    private static final String ALIAS = "chifaa-session";
    private final SharedPreferences prefs;

    public static class Session {
        public final String area, token;
        public final long expires;

        public Session(String area, String token) throws Exception {
            this.area = area;
            this.token = token;
            byte[] data = Base64.decode(token.split("[.]")[1], Base64.URL_SAFE);
            expires = new JSONObject(new String(data, UTF_8)).getLong("exp") * 1000L;
        }
    }

    public SessionStore(Context context) {
        prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE);
    }

    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        SecretKey key = (SecretKey) store.getKey(ALIAS, null);
        if (key != null) return key;
        KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    public void clear() { prefs.edit().remove(SLOT).commit(); }

    public void save(Session session) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        cipher.updateAAD(SLOT.getBytes(UTF_8));
        byte[] data = cipher.doFinal((session.area + "|" + session.token).getBytes(UTF_8));
        byte[] bytes = new byte[12 + data.length];
        System.arraycopy(cipher.getIV(), 0, bytes, 0, 12);
        System.arraycopy(data, 0, bytes, 12, data.length);
        prefs.edit().putString(SLOT, Base64.encodeToString(bytes, Base64.NO_WRAP)).commit();
    }

    public Session read() {
        String saved = prefs.getString(SLOT, null);
        if (saved == null) return null;
        try {
            byte[] bytes = Base64.decode(saved, Base64.DEFAULT);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, bytes, 0, 12));
            cipher.updateAAD(SLOT.getBytes(UTF_8));
            String[] pair = new String(cipher.doFinal(bytes, 12, bytes.length - 12), UTF_8).split("[|]", 2);
            Session session = new Session(pair[0], pair[1]);
            if (session.expires > System.currentTimeMillis()) return session;
            clear();
        } catch (Exception invalid) {
            return null;
        }
        return null;
    }
}
