package com.manageengine.ads.fw.common.util;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.lang3.StringUtils;
import org.bouncycastle.crypto.BlockCipher;
import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.engines.AESEngine;
import org.bouncycastle.crypto.macs.HMac;
import org.bouncycastle.crypto.prng.SP800SecureRandomBuilder;
import org.json.JSONArray;
import org.json.JSONObject;

public class StringUtil {
   public static final Long JS_MAX_SAFE_INTEGER = 9007199254740991L;
   private static final Logger LOGGER = Logger.getLogger(StringUtil.class.getName());
   private static final String ALPHA_NUMERIC_WITH_SPECIAL_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789=[]{}()!@$&*";
   private static final String[] CRITERIA_ESCAPE_SEQUENCE = new String[]{"\\*", "\\[", "\\]", "\\+", "\\?", "\\(", "\\)", "\\$", "\\^", "\\{", "\\}"};

   public static String escapeString(String sequence, String[] escapeChars) {
      for (String escapeChar : escapeChars) {
         sequence = sequence.replace(escapeChar, String.format("\\%s", escapeChar));
      }

      return sequence;
   }

   public static String escapeESCriteria(String query) {
      String[] sequences = new String[]{"&&", "||", "!", "(", ")", "{", "}", "[", "]", "^", "\"", "~", "*", "?", ":", " "};
      return escapeString(query, sequences);
   }

   public static String decryptString(String parameter) {
      if (parameter != null && !parameter.isEmpty()) {
         try {
            JSONArray sArray = new JSONArray(parameter);
            byte[] barray = new byte[sArray.getInt(0)];

            try {
               int index = 1;

               for (int itr = 0; index < sArray.length(); index += ++itr) {
                  barray[itr] = (byte)sArray.getInt(index);
               }
            } catch (Exception var5) {
               LOGGER.log(Level.SEVERE, "Exception while decrypting string :", (Throwable)var5);
            }

            return new String(barray, "UTF-8");
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Exception while decrypting string :", (Throwable)var6);
         }
      }

      return parameter;
   }

   public static String escapeSqlLikeQuery(String query) {
      query = query.replaceAll("\\[", "[[]");
      query = query.replaceAll("%", "[%]");
      return query.replaceAll("_", "[_]");
   }

   public static boolean isNullOrEmpty(String str) {
      return str == null || str.trim().length() == 0;
   }

   public static boolean hasHTMLTags(String text) {
      String HTML_PATTERN = "<(\"[^\"]*\"|'[^']*'|[^'\">])*>";
      Pattern pattern = Pattern.compile("<(\"[^\"]*\"|'[^']*'|[^'\">])*>");
      Matcher matcher = pattern.matcher(text);
      return matcher.find();
   }

   public static boolean isValidEmail(String email, String... regex) {
      String EMAIL_REGEX = regex.length > 0
         ? regex[0]
         : "(?:[a-zA-Z0-9!#$%&'*+/=?^_`{|}~-]+(?:\\.[a-zA-Z0-9!#$%&'*+/=?^_`{|}~-]+)*|\"(?:[\\x01-\\x08\\x0b\\x0c\\x0e-\\x1f\\x21\\x23-\\x5b\\x5d-\\x7f]|\\\\[\\x01-\\x09\\x0b\\x0c\\x0e-\\x7f])*\")@(?:(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?\\.)+[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?|\\[(?:(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?|[a-zA-Z0-9-]*[a-zA-Z0-9]:(?:[\\x01-\\x08\\x0b\\x0c\\x0e-\\x1f\\x21-\\x5a\\x53-\\x7f]|\\\\[\\x01-\\x09\\x0b\\x0c\\x0e-\\x7f])+)\\])";
      return Pattern.matches(EMAIL_REGEX, email);
   }

   public static String htmlEscape(String str) {
      if (str != null) {
         String[] keys = new String[]{"&", ">", "<", "\""};
         String[] vals = new String[]{"&amp;", "&gt;", "&lt;", "&quot;"};

         for (int i = 0; i < keys.length; i++) {
            String s = keys[i];
            if (str.contains(s)) {
               str = str.replaceAll(s, vals[i]);
            }
         }
      }

      return str;
   }

   public static String formatCriteriaValue(String value) throws Exception {
      value = value.toLowerCase().trim();
      String[] escapeSequences = new String[]{"\\%", "\\*", "\\[", "\\]", "\\+", "\\?", "\\(", "\\)", "\\$", "\\^", "\\{", "\\}"};
      return escapeString(value, escapeSequences);
   }

   public static String formatCriteriaValue(String value, int queryCriteria) throws Exception {
      if (12 == queryCriteria || 13 == queryCriteria || 2 == queryCriteria || 3 == queryCriteria || 10 == queryCriteria || 11 == queryCriteria) {
         value = value.replaceAll("\\\\", "\\\\\\\\");

         for (String escapeChar : CRITERIA_ESCAPE_SEQUENCE) {
            value = value.replaceAll(escapeChar, Matcher.quoteReplacement(escapeChar));
         }
      }

      return value;
   }

   public static String joinString(String delimiter, String... elements) {
      Objects.requireNonNull(delimiter);
      Objects.requireNonNull(elements);
      StringBuilder resultString = new StringBuilder();
      if (!elements[0].isEmpty()) {
         resultString.append(elements[0]);
      }

      for (int i = 1; i < elements.length; i++) {
         resultString.append(delimiter);
         resultString.append(elements[i]);
      }

      return resultString.toString();
   }

   public static String generateRandomString() {
      return generateRandomString(32);
   }

   public static String generateRandomString(int blockSize) {
      return new String(Base64.encodeBase64(generateRandomByteArray(blockSize)));
   }

   private static byte[] generateRandomByteArray(int size) {
      byte[] randomByte = new byte[size];
      SecureRandom secureRandom = new SecureRandom();
      secureRandom.nextBytes(randomByte);
      return randomByte;
   }

   public static String truncate(String string, int length) {
      if (string.length() <= length) {
         return string;
      } else {
         try {
            return string.substring(0, length);
         } catch (Exception var3) {
            return string;
         }
      }
   }

   public static String maskString(String strText) throws Exception {
      return maskString(strText, 0, strText.length(), '*');
   }

   public static String maskString(String strText, int start, int end, char maskChar) throws Exception {
      if (strText != null && !strText.equals("")) {
         if (start < 0) {
            start = 0;
         }

         if (end > strText.length()) {
            end = strText.length();
         }

         if (start > end) {
            throw new Exception("End index cannot be greater than start index");
         } else {
            int maskLength = end - start;
            if (maskLength == 0) {
               return strText;
            } else {
               String strMaskString = StringUtils.repeat(maskChar, maskLength);
               return StringUtils.overlay(strText, strMaskString, start, end);
            }
         }
      } else {
         return "";
      }
   }

   public static String decodeURIComponent(String str) {
      str = str.replaceAll("&amp;", "&");
      str = str.replaceAll("&lt;", "<");
      str = str.replaceAll("&gt;", ">");
      str = str.replaceAll("&quot;", "\"");
      str = str.replaceAll("&#39;", "'");
      str = str.replaceAll("%3D", "=");
      str = str.replaceAll("%40", "@");
      str = str.replaceAll("%23", "#");
      str = str.replaceAll("%24", "$");
      str = str.replaceAll("%25", "%");
      str = str.replaceAll("%26", "&");
      str = str.replaceAll("%5E", "^");
      str = str.replaceAll("%2F", "/");
      str = str.replaceAll("%3F", "?");
      str = str.replaceAll("%2B", "+");
      str = str.replaceAll("%22", "\"");
      str = str.replaceAll("%5C", "\\");
      str = str.replaceAll("%2C", ",");
      return str.replaceAll("%20", " ");
   }

   public static JSONObject convertLongToString(JSONObject jsonObject) {
      for (String key : jsonObject.keySet()) {
         Object value = jsonObject.opt(key);
         if (value != null) {
            if (value instanceof Long) {
               if ((Long)value > JS_MAX_SAFE_INTEGER) {
                  jsonObject.put(key, Long.toString((Long)value));
               }
            } else if (value instanceof JSONObject) {
               convertLongToString((JSONObject)value);
            } else if (value instanceof JSONArray) {
               convertLongToString((JSONArray)value);
            } else if (value instanceof Map) {
               Map<?, ?> map = (Map<?, ?>)value;
               JSONObject mapJson = new JSONObject(map);
               jsonObject.put(key, convertLongToString(mapJson));
            } else if (value instanceof List) {
               List<?> list = (List<?>)value;
               JSONArray array = new JSONArray(list);
               jsonObject.put(key, convertLongToString(array));
            } else if (value instanceof Set) {
               Set<?> set = (Set<?>)value;
               JSONArray array = new JSONArray(set);
               jsonObject.put(key, convertLongToString(array));
            }
         }
      }

      return jsonObject;
   }

   public static JSONArray convertLongToString(JSONArray jsonArray) {
      for (int i = 0; i < jsonArray.length(); i++) {
         Object value = jsonArray.opt(i);
         if (value != null) {
            if (value instanceof Long) {
               if ((Long)value > JS_MAX_SAFE_INTEGER) {
                  jsonArray.put(i, Long.toString((Long)value));
               }
            } else if (value instanceof JSONObject) {
               convertLongToString((JSONObject)value);
            } else if (value instanceof JSONArray) {
               convertLongToString((JSONArray)value);
            } else if (value instanceof Map) {
               Map<?, ?> map = (Map<?, ?>)value;
               JSONObject mapJson = new JSONObject(map);
               jsonArray.put(convertLongToString(mapJson));
            } else if (value instanceof List) {
               List<?> list = (List<?>)value;
               JSONArray array = new JSONArray(list);
               jsonArray.put(convertLongToString(array));
            } else if (value instanceof Set) {
               Set<?> set = (Set<?>)value;
               JSONArray array = new JSONArray(set);
               jsonArray.put(convertLongToString(array));
            }
         }
      }

      return jsonArray;
   }

   @Deprecated
   public static String generateUniqueCode(int len, String chars) {
      SecureRandom r = new SecureRandom();
      char[] buf = new char[len];

      for (int i = 0; i < buf.length; i++) {
         buf[i] = chars.charAt(r.nextInt(chars.length()));
      }

      return new String(buf);
   }

   public static String generateUniqueCode(int len, String chars, StringUtil.SecureRandomDRBGType drbgType) {
      SecureRandom secureRandom = getDRBGSecureRandom(drbgType);
      char[] buf = new char[len];

      for (int i = 0; i < buf.length; i++) {
         buf[i] = chars.charAt(secureRandom.nextInt(chars.length()));
      }

      return new String(buf);
   }

   private static SecureRandom getDRBGSecureRandom(StringUtil.SecureRandomDRBGType drbgType) {
      SecureRandom defaultRandom = new SecureRandom();
      SP800SecureRandomBuilder builder = new SP800SecureRandomBuilder(defaultRandom, true).setEntropyBitsRequired(256);
      byte[] nonce = defaultRandom.generateSeed(32);
      switch (drbgType) {
         case HASH_DRBG:
            return builder.buildHash(new SHA256Digest(), nonce, true);
         case HMAC_DRBG:
            return builder.buildHMAC(new HMac(new SHA256Digest()), nonce, true);
         default:
            BlockCipher cipher = new AESEngine();
            return builder.buildCTR(cipher, 256, nonce, false);
      }
   }

   public static String queryEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"'"};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s)) {
               ret = ret.replaceAll("'", "''");
            }
         }

         return ret;
      }
   }

   public static String maskExceptFirstAndLast(String strText) {
      if (strText != null && strText.length() >= 3) {
         char firstChar = strText.charAt(0);
         char lastChar = strText.charAt(strText.length() - 1);
         StringBuilder maskBuilder = new StringBuilder();

         for (int i = 1; i < strText.length() - 1; i++) {
            maskBuilder.append('*');
         }

         String mask = maskBuilder.toString();
         return firstChar + mask + lastChar;
      } else {
         return strText;
      }
   }

   public static String[] convertToUppercase(String[] array) {
      if (array == null) {
         return null;
      } else {
         String[] resultArray = new String[array.length];

         for (int i = 0; i < array.length; i++) {
            if (array[i] != null) {
               resultArray[i] = array[i].toUpperCase();
            }
         }

         return resultArray;
      }
   }

   public static String encodeString(String rawVal) {
      if (rawVal == null) {
         return null;
      } else {
         byte[] rawBytes = Base64.encodeBase64(rawVal.toString().getBytes(StandardCharsets.UTF_8));
         return new String(rawBytes);
      }
   }

   public static String decodeString(String encodedVal) {
      if (encodedVal == null) {
         return null;
      } else {
         byte[] rawBytes = Base64.decodeBase64(encodedVal);
         return new String(rawBytes);
      }
   }

   public static enum SecureRandomDRBGType {
      HASH_DRBG,
      HMAC_DRBG,
      CTR_DRBG;
   }
}
