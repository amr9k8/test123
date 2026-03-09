package com.adventnet.sym.adsm.common.server.admin.authentication;

import java.security.Key;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import sun.misc.BASE64Decoder;
import sun.misc.BASE64Encoder;

public class EncryptDecrypt {
   private static String salt = "MLite";
   private static final String ALGORITHM = "AES";
   private static final int ITERATIONS = 2;
   private static final byte[] KEYVALUE = new byte[]{84, 104, 105, 115, 73, 115, 65, 83, 101, 99, 114, 101, 116, 75, 101, 121};

   public static String encrypt(String value) throws Exception {
      Key keyObj = null;
      keyObj = generateKey();
      Cipher c = Cipher.getInstance("AES");
      c.init(1, keyObj);
      String valueToEnc = null;
      valueToEnc = salt + value;
      byte[] encValue = c.doFinal(valueToEnc.getBytes());
      return new BASE64Encoder().encode(encValue);
   }

   public static String decrypt(String value) throws Exception {
      Key keyObj = generateKey();
      Cipher c = Cipher.getInstance("AES");
      c.init(2, keyObj);
      String dValue = null;
      byte[] decordedValue = new BASE64Decoder().decodeBuffer(value);
      byte[] decValue = c.doFinal(decordedValue);
      return new String(decValue).substring(salt.length());
   }

   private static Key generateKey() throws Exception {
      Key key = new SecretKeySpec(KEYVALUE, "AES");
      return key;
   }
}
