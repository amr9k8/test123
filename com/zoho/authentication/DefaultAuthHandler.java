package com.zoho.authentication;

import com.adventnet.authentication.saml.DefaultSamlAuthHandler;
import com.adventnet.persistence.PersistenceInitializer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.KeySpec;
import java.util.Base64;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import javax.servlet.http.HttpServletRequest;
import lombok.NonNull;
import org.mindrot.jbcrypt.BCrypt;

public class DefaultAuthHandler extends DefaultSamlAuthHandler implements AuthHandler {
   private static final Logger LOGGER = Logger.getLogger(DefaultAuthHandler.class.getName());
   private static byte[] encoding = new byte[]{
      65,
      66,
      67,
      68,
      69,
      70,
      71,
      72,
      73,
      74,
      75,
      76,
      77,
      78,
      79,
      80,
      81,
      82,
      83,
      84,
      85,
      86,
      87,
      88,
      89,
      90,
      97,
      98,
      99,
      100,
      101,
      102,
      103,
      104,
      105,
      106,
      107,
      108,
      109,
      110,
      111,
      112,
      113,
      114,
      115,
      116,
      117,
      118,
      119,
      120,
      121,
      122,
      48,
      49,
      50,
      51,
      52,
      53,
      54,
      55,
      56,
      57,
      43,
      47,
      61
   };

   @Override
   public List getDynamicRoles(HttpServletRequest request) {
      return null;
   }

   @Override
   public String encryptPassword(String password) {
      return RSAUtil.encrypt(password);
   }

   @Override
   public String decryptPassword(String password) {
      return RSAUtil.decrypt(password);
   }

   @Override
   public String getHashedPassword(@NonNull String password, @NonNull String salt, @NonNull String algorithm) {
      if (password == null) {
         throw new NullPointerException("password is marked non-null but is null");
      } else if (salt == null) {
         throw new NullPointerException("salt is marked non-null but is null");
      } else if (algorithm == null) {
         throw new NullPointerException("algorithm is marked non-null but is null");
      } else if (algorithm.equalsIgnoreCase("bcrypt")) {
         String hashedPassword = null;
         if (salt.matches("\\$2a\\$.*\\$.*")) {
            return BCrypt.hashpw(password, salt);
         } else {
            throw new IllegalArgumentException(
               "Invalid Salt value.. To use Bcrypt hashing, salt should be generated through 'Bcrypt.genSalt(workload)' or in the form '$2a$(workload)$(22char)' "
            );
         }
      } else if (algorithm.equalsIgnoreCase("MD5") || algorithm.equalsIgnoreCase("SHA-256")) {
         byte[] password_ba = convertToByteArray(password);
         byte[] salt_ba = convertToByteArray(salt);

         try {
            MessageDigest md = MessageDigest.getInstance(algorithm);
            md.update(password_ba);
            md.update(salt_ba);
            byte[] cipher = md.digest();
            return convertToString(cipher);
         } catch (NoSuchAlgorithmException var10) {
            throw new IllegalArgumentException("Invalid algorithm :: " + algorithm, var10);
         }
      } else if (algorithm.equalsIgnoreCase("PBKDF2WithHmacSHA512")) {
         byte[] salt_pb = convertToByteArray(salt);

         try {
            Mac hmac = Mac.getInstance("HmacSHA512", "BCFIPS");
            hmac.init(new SecretKeySpec(PersistenceInitializer.getConfigurationValue("CryptTag").getBytes(), "HmacSHA512"));
            char[] passBytes = convertByteArrayTocharArray(hmac.doFinal(password.getBytes()));
            KeySpec keySpec = new PBEKeySpec(passBytes, salt_pb, 250000, 512);
            byte[] hashedPassword = SecretKeyFactory.getInstance(algorithm, "BCFIPS").generateSecret(keySpec).getEncoded();
            return Base64.getEncoder().encodeToString(hashedPassword);
         } catch (InvalidKeySpecException | NoSuchProviderException | InvalidKeyException | NoSuchAlgorithmException var9) {
            throw new IllegalArgumentException("Invalid algorithm :: " + algorithm, var9);
         }
      } else {
         throw new IllegalArgumentException(
            "MD5,SHA-256, PBKDF2WithHmacSHA512 and BCRYPT are the supported algorithms but provided :: " + algorithm + " :: algorithm"
         );
      }
   }

   private static char[] convertByteArrayTocharArray(byte[] data) {
      char[] charArray = new char[data.length];

      for (int i = 0; i < data.length; i++) {
         charArray[i] = (char)data[i];
      }

      return charArray;
   }

   @Override
   public String generateSalt(@NonNull String algorithm) {
      if (algorithm == null) {
         throw new NullPointerException("algorithm is marked non-null but is null");
      } else if (!algorithm.equalsIgnoreCase("MD5")
         && !algorithm.equalsIgnoreCase("bcrypt")
         && !algorithm.equalsIgnoreCase("SHA-256")
         && !algorithm.equalsIgnoreCase("PBKDF2WithHmacSHA512")) {
         throw new IllegalArgumentException(
            "MD5,SHA-256, PBKDF2WithHmacSHA512 and BCRYPT alone are the supported algorithms but provided :: " + algorithm + " :: algorithm"
         );
      } else if (!"SHA-256".equals(algorithm) && !"PBKDF2WithHmacSHA512".equalsIgnoreCase(algorithm)) {
         return BCrypt.gensalt();
      } else {
         SecureRandom sr = new SecureRandom();
         byte[] salt = new byte[16];
         sr.nextBytes(salt);
         return convertToString(salt);
      }
   }

   private static int byte1(byte[] buf, int offset) {
      return (buf[offset] & 252) >> 2;
   }

   private static int byte2(byte[] buf, int offset) {
      return (buf[offset] & 3) << 4 | (buf[offset + 1] & 240) >>> 4;
   }

   private static int byte3(byte[] buf, int offset) {
      return (buf[offset + 1] & 15) << 2 | (buf[offset + 2] & 192) >>> 6;
   }

   private static int byte4(byte[] buf, int offset) {
      return buf[offset + 2] & 63;
   }

   private static void process(InputStream in, OutputStream out) throws IOException {
      byte[] buffer = new byte[1024];
      int read = -1;
      int offset = 0;
      int count = 0;

      while ((read = in.read(buffer, offset, 1024 - offset)) > 0) {
         if (read >= 3) {
            read += offset;

            for (var12 = 0; var12 + 3 <= read; var12 += 3) {
               int c1 = byte1(buffer, var12);
               int c2 = byte2(buffer, var12);
               int c3 = byte3(buffer, var12);
               int c4 = byte4(buffer, var12);
               switch (count) {
                  case 73:
                     out.write(encoding[c1]);
                     out.write(encoding[c2]);
                     out.write(encoding[c3]);
                     out.write(10);
                     out.write(encoding[c4]);
                     count = 1;
                     break;
                  case 74:
                     out.write(encoding[c1]);
                     out.write(encoding[c2]);
                     out.write(10);
                     out.write(encoding[c3]);
                     out.write(encoding[c4]);
                     count = 2;
                     break;
                  case 75:
                     out.write(encoding[c1]);
                     out.write(10);
                     out.write(encoding[c2]);
                     out.write(encoding[c3]);
                     out.write(encoding[c4]);
                     count = 3;
                     break;
                  case 76:
                     out.write(10);
                     out.write(encoding[c1]);
                     out.write(encoding[c2]);
                     out.write(encoding[c3]);
                     out.write(encoding[c4]);
                     count = 4;
                     break;
                  default:
                     out.write(encoding[c1]);
                     out.write(encoding[c2]);
                     out.write(encoding[c3]);
                     out.write(encoding[c4]);
                     count += 4;
               }
            }

            for (int i = 0; i < 3; i++) {
               buffer[i] = i < read - var12 ? buffer[var12 + i] : 0;
            }

            offset = read - var12;
         } else {
            offset += read;
         }
      }

      switch (offset) {
         case 1:
            out.write(encoding[byte1(buffer, 0)]);
            out.write(encoding[byte2(buffer, 0)]);
            out.write(61);
            out.write(61);
            break;
         case 2:
            out.write(encoding[byte1(buffer, 0)]);
            out.write(encoding[byte2(buffer, 0)]);
            out.write(encoding[byte3(buffer, 0)]);
            out.write(61);
      }
   }

   public static byte[] convertToByteArray(String str) {
      byte[] pass = null;

      try {
         pass = str.getBytes("ISO-8859-1");
      } catch (Exception var3) {
         pass = str.getBytes();
      }

      return pass;
   }

   public static String convertToString(byte[] input) {
      String str = null;

      try (
         ByteArrayInputStream inputStream = new ByteArrayInputStream(input);
         ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
      ) {
         process(inputStream, outputStream);
         str = outputStream.toString("ISO-8859-1");
      } catch (Exception var34) {
         LOGGER.log(Level.SEVERE, "Exception occured while converting byte [] to string : ", (Throwable)var34);
      }

      return str;
   }

   @Override
   public String decryptPassword(String password, HttpServletRequest request) {
      return RSAUtil.decrypt(password);
   }
}
