package cn.shutong.tvreader;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.KeyPairGeneratorSpec;
import android.util.Base64;
import java.math.BigInteger;
import java.security.*;
import java.util.Calendar;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.security.auth.x500.X500Principal;
import org.json.JSONObject;

/** API 22-compatible envelope encryption; no API key in plain preferences. */
final class SpeechSecret {
    private static final String ALIAS="shutong.speech.key.v1";
    private static KeyStore keys(Context context) throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(!store.containsAlias(ALIAS)){
            Calendar start=Calendar.getInstance(),end=Calendar.getInstance();end.add(Calendar.YEAR,30);
            KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA","AndroidKeyStore");
            generator.initialize(new KeyPairGeneratorSpec.Builder(context).setAlias(ALIAS).setSubject(new X500Principal("CN=ShuTongSpeech")).setSerialNumber(BigInteger.ONE).setStartDate(start.getTime()).setEndDate(end.getTime()).setKeySize(2048).build());generator.generateKeyPair();
        }return store;
    }
    private static String encode(byte[] bytes){return Base64.encodeToString(bytes,Base64.NO_WRAP);}
    private static byte[] decode(String value){return Base64.decode(value,Base64.NO_WRAP);}
    static void save(Context context,SharedPreferences prefs,String endpoint,String key) throws Exception {
        KeyStore store=keys(context);byte[] secret=new byte[16],iv=new byte[12];SecureRandom random=new SecureRandom();random.nextBytes(secret);random.nextBytes(iv);
        Cipher aes=Cipher.getInstance("AES/GCM/NoPadding");aes.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(secret,"AES"),new GCMParameterSpec(128,iv));aes.updateAAD(endpoint.getBytes("UTF-8"));
        byte[] data=aes.doFinal(key.getBytes("UTF-8"));Cipher rsa=Cipher.getInstance("RSA/ECB/PKCS1Padding");rsa.init(Cipher.ENCRYPT_MODE,store.getCertificate(ALIAS).getPublicKey());
        String envelope=new JSONObject().put("wrapped",encode(rsa.doFinal(secret))).put("iv",encode(iv)).put("data",encode(data)).toString();
        if(!prefs.edit().putString("speech_secret",envelope).commit())throw new java.io.IOException("key persistence failed");
    }
    static String load(Context context,SharedPreferences prefs,String endpoint) throws Exception {
        String value=prefs.getString("speech_secret","");if(value.isEmpty())return "";
        JSONObject envelope=new JSONObject(value);KeyStore store=keys(context);
        Cipher rsa=Cipher.getInstance("RSA/ECB/PKCS1Padding");rsa.init(Cipher.DECRYPT_MODE,store.getKey(ALIAS,null));byte[] secret=rsa.doFinal(decode(envelope.getString("wrapped")));
        Cipher aes=Cipher.getInstance("AES/GCM/NoPadding");aes.init(Cipher.DECRYPT_MODE,new SecretKeySpec(secret,"AES"),new GCMParameterSpec(128,decode(envelope.getString("iv"))));aes.updateAAD(endpoint.getBytes("UTF-8"));
        return new String(aes.doFinal(decode(envelope.getString("data"))),"UTF-8");
    }
}
