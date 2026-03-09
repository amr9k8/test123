package com.manageengine.ads.startup.util;

import com.adventnet.persistence.Row;
import com.adventnet.persistence.xml.XmlRowTransformer;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.xml.sax.Attributes;

@Deprecated
public class SCHARRowTransformer implements XmlRowTransformer {
   public static Logger out = Logger.getLogger(SCHARRowTransformer.class.getName());

   public Row createRow(String tableName, Attributes attrs) {
      out.log(Level.INFO, "Transforming row for {0}", tableName);
      Row row = null;

      try {
         String columns = attrs.getValue("secureColumn");
         if (columns == null) {
            return new Row(tableName);
         }

         String[] secureColumns = columns.split("\\s*,\\s*");
         row = new Row(tableName);

         for (String secureColumn : secureColumns) {
            String encryptedVal = attrs.getValue(secureColumn);
            String decryptedVal = decryptAES(encryptedVal);
            out.log(Level.FINE, "AES decrypted {0}", decryptedVal);
            row.set(secureColumn, decryptedVal);
         }

         out.log(Level.FINE, "Returning the row {0}", row);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return row;
   }

   public void setDisplayNames(String tableName, Map columnNameVsValues) {
   }

   public void setColumnNames(String tableName, Map nodeNameVsValue) {
   }

   private static byte[] BASE16_DECODE(String b16str) {
      int len = b16str.length();
      byte[] out = new byte[len / 2];
      int j = 0;

      for (int i = 0; i < len; i += 2) {
         int c1 = INT(b16str.charAt(i));
         int c2 = INT(b16str.charAt(i + 1));
         int bt = c1 << 4 | c2;
         out[j++] = (byte)bt;
      }

      return out;
   }

   private static int INT(char c) {
      return Integer.decode("0x" + c);
   }

   public static String decryptAES(String cipherText) throws Exception {
      String password = "abcdefghijklmnopqrstuvwxyz123456";
      String ivPassword = "0123456789abcdef";
      SecretKeySpec secretKey = new SecretKeySpec(password.getBytes(StandardCharsets.UTF_8), "AES");
      IvParameterSpec ivParamSpec = new IvParameterSpec(ivPassword.getBytes());
      Cipher decryptionCipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
      decryptionCipher.init(2, secretKey, ivParamSpec);
      byte[] dc = decryptionCipher.doFinal(BASE16_DECODE(cipherText));
      return B2S(dc);
   }

   private static String B2S(byte[] bytes) {
      return new String(bytes);
   }
}
