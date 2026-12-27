package ceui.pixiv.lite21;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.KeyPairGeneratorSpec;
import android.util.Base64;
import java.math.BigInteger;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Calendar;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.security.auth.x500.X500Principal;

/** API 21-compatible encrypted, app-private session storage. Never stores plain tokens. */
final class Vault {
    private static final String ALIAS = "lite21-session-rsa-v1";
    private static final int B64 = Base64.NO_WRAP;
    private final Context context;
    private final SharedPreferences prefs;
    private byte[] key;
    Vault(Context c) {
        context = c.getApplicationContext();
        prefs = context.getSharedPreferences("session_v1", Context.MODE_PRIVATE);
    }
    private synchronized byte[] key() throws Exception {
        if (key != null) return key;
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(ALIAS)) {
            Calendar start = Calendar.getInstance(), end = Calendar.getInstance();
            end.add(Calendar.YEAR, 25);
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA", "AndroidKeyStore");
            generator.initialize(new KeyPairGeneratorSpec.Builder(context)
                    .setAlias(ALIAS).setSubject(new X500Principal("CN=PixShaft Lite Session"))
                    .setSerialNumber(BigInteger.ONE).setStartDate(start.getTime())
                    .setEndDate(end.getTime()).setKeySize(2048).build());
            generator.generateKeyPair();
            prefs.edit().clear().commit();
        }
        Cipher rsa = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        String wrapped = prefs.getString("wrapped", null);
        if (wrapped == null) {
            byte[] fresh = new byte[64];
            new SecureRandom().nextBytes(fresh);
            rsa.init(Cipher.ENCRYPT_MODE, ks.getCertificate(ALIAS).getPublicKey());
            if (!prefs.edit().putString("wrapped", Base64.encodeToString(rsa.doFinal(fresh), B64)).commit())
                throw new IllegalStateException("Cannot save encrypted key");
            key = fresh;
        } else {
            rsa.init(Cipher.DECRYPT_MODE, ks.getKey(ALIAS, null));
            byte[] fresh = rsa.doFinal(Base64.decode(wrapped, B64));
            if (fresh.length != 64) throw new IllegalStateException("Invalid key");
            key = fresh;
        }
        return key;
    }
    private byte[] tag(byte[] k, String name, byte[] encrypted) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(Arrays.copyOfRange(k, 32, 64), "HmacSHA256"));
        mac.update(name.getBytes("UTF-8")); mac.update((byte)0);
        return mac.doFinal(encrypted);
    }
    synchronized void put(String name, String value) throws Exception {
        byte[] k = key(), iv = new byte[16];
        new SecureRandom().nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(Arrays.copyOf(k, 32), "AES"), new IvParameterSpec(iv));
        byte[] enc = c.doFinal(value.getBytes("UTF-8"));
        byte[] data = new byte[16 + enc.length];
        System.arraycopy(iv, 0, data, 0, 16);
        System.arraycopy(enc, 0, data, 16, enc.length);
        byte[] mac = tag(k, name, data);
        byte[] all = Arrays.copyOf(data, data.length + mac.length);
        System.arraycopy(mac, 0, all, data.length, mac.length);
        if (!prefs.edit().putString(name, Base64.encodeToString(all, B64)).commit())
            throw new IllegalStateException("Cannot save encrypted session");
    }
    synchronized String get(String name) throws Exception {
        String encoded = prefs.getString(name, null);
        if (encoded == null) return null;
        byte[] k = key(), all = Base64.decode(encoded, B64);
        if (all.length < 64) throw new SecurityException("Invalid session");
        byte[] data = Arrays.copyOf(all, all.length - 32);
        if (!MessageDigest.isEqual(tag(k, name, data), Arrays.copyOfRange(all, data.length, all.length)))
            throw new SecurityException("Invalid session integrity");
        Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(Arrays.copyOf(k, 32), "AES"),
                new IvParameterSpec(Arrays.copyOf(data, 16)));
        return new String(c.doFinal(Arrays.copyOfRange(data, 16, data.length)), "UTF-8");
    }
    synchronized void remove(String name) { prefs.edit().remove(name).commit(); }
}
