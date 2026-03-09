package com.zoho.waf.util;

import com.google.common.hash.Funnels;
import com.google.common.hash.Hasher;
import com.google.common.hash.Hashing;
import com.google.common.io.ByteStreams;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.openhft.hashing.LongTupleHashFunction;

public class HashUtil {
   private static final Logger LOGGER = Logger.getLogger(HashUtil.class.getName());
   public static final char[] HEX = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};
   private static final Charset DEFAULT_CHARSET = StandardCharsets.UTF_8;

   public static byte[] getXXHashAsByteArray(String identifier) {
      if (identifier == null) {
         return null;
      } else {
         long[] hashOutputs = LongTupleHashFunction.xx128().hashBytes(identifier.getBytes());
         long msb = hashOutputs[1];
         long lsb = hashOutputs[0];
         ByteBuffer byteBuffer = ByteBuffer.allocate(16);
         byteBuffer.putLong(msb);
         byteBuffer.putLong(lsb);
         return byteBuffer.array();
      }
   }

   public static String getXXHash(String identifier) {
      if (identifier == null) {
         return null;
      } else {
         byte[] hashValue = getXXHashAsByteArray(identifier);
         return base16Encode(hashValue);
      }
   }

   private static String getHash(String plainText, String salt, String algorithm) {
      try {
         byte[] hash = getHash(plainText.getBytes(DEFAULT_CHARSET), salt, algorithm);
         return base16Encode(hash);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception Occured while calculating Hash Value. Message : {0}", new Object[]{var4.getMessage()});
         return null;
      }
   }

   private static byte[] getHash(byte[] plainText, String salt, String algorithm) {
      try {
         MessageDigest digest = MessageDigest.getInstance(algorithm);
         if (salt != null) {
            digest.update(salt.getBytes(DEFAULT_CHARSET));
         }

         return digest.digest(plainText);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception Occured while calculating Hash Value. Message : {0}", new Object[]{var6.getMessage()});
         return null;
      }
   }

   private static String getHash(String plainText, String algorithm) {
      return getHash(plainText, null, algorithm);
   }

   public static byte[] getHash(byte[] plainText, HashUtil.HashType hashType) {
      return getHashAsBytes(plainText, null, hashType);
   }

   public static byte[] getHashAsBytes(byte[] plainText, String salt, HashUtil.HashType hashType) {
      return getHash(plainText, salt, hashType.getAlgorithmName());
   }

   public static byte[] getHashAsBytes(String plainText, String salt, HashUtil.HashType hashType) {
      return getHashAsBytes(plainText.getBytes(DEFAULT_CHARSET), salt, hashType);
   }

   public static String getHash(String plainText, HashUtil.HashType hashType) {
      return getHash(plainText, hashType.getAlgorithmName());
   }

   public static String getHash(String plainText, String salt, HashUtil.HashType hashType) {
      return getHash(plainText, salt, hashType.getAlgorithmName());
   }

   public static String base16Encode(byte[] input) {
      char[] b16 = new char[input.length * 2];
      int i = 0;

      for (byte c : input) {
         int low = c & 15;
         int high = (c & 240) >> 4;
         b16[i++] = HEX[high];
         b16[i++] = HEX[low];
      }

      return new String(b16);
   }

   public static byte[] base16Decode(String b16str) {
      int len = b16str.length();
      byte[] out = new byte[len / 2];
      int j = 0;

      for (int i = 0; i < len; i += 2) {
         int c1 = intFromHex(b16str.charAt(i));
         int c2 = intFromHex(b16str.charAt(i + 1));
         int bt = c1 << 4 | c2;
         out[j++] = (byte)bt;
      }

      return out;
   }

   private static int intFromHex(char c) {
      return Integer.decode("0x" + c);
   }

   private static String getHash(InputStream inputStream, String algorithm) throws IOException {
      return getHash(inputStream, HashUtil.HashType.getHashType(algorithm));
   }

   public static String getHash(InputStream inputStream, HashUtil.HashType hashType) throws IOException {
      String var3;
      try {
         Hasher hasher = hashType.hasherSupplier.get();
         ByteStreams.copy(inputStream, Funnels.asOutputStream(hasher));
         var3 = base16Encode(hasher.hash().asBytes());
      } finally {
         IOUtil.close(inputStream);
      }

      return var3;
   }

   private static String getHash(File file, String algorithm) throws IOException {
      return getHash(new FileInputStream(file), HashUtil.HashType.getHashType(algorithm));
   }

   public static String getHash(File file, HashUtil.HashType hashType) throws IOException {
      return getHash(new FileInputStream(file), hashType);
   }

   public static enum HashType {
      MD5("MD5", Hashing.md5()::newHasher),
      SHA1("SHA-1", Hashing.sha1()::newHasher),
      SHA256("SHA-256", Hashing.sha256()::newHasher),
      SHA512("SHA-512", Hashing.sha512()::newHasher);

      private final String algorithmName;
      final Supplier<Hasher> hasherSupplier;

      private HashType(String algorithmName, Supplier<Hasher> hasherSupplier) {
         this.algorithmName = algorithmName;
         this.hasherSupplier = hasherSupplier;
      }

      public String getAlgorithmName() {
         return this.algorithmName;
      }

      public static HashUtil.HashType getHashType(String algorithmName) {
         for (HashUtil.HashType hashType : values()) {
            if (algorithmName.equals(hashType.getAlgorithmName())) {
               return hashType;
            }
         }

         return null;
      }

      public static boolean isValid(String algorithmName) {
         return getHashType(algorithmName) != null;
      }

      // $VF: synthetic method
      private static HashUtil.HashType[] $values() {
         return new HashUtil.HashType[]{MD5, SHA1, SHA256, SHA512};
      }
   }
}
