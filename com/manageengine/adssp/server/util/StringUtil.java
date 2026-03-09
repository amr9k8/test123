package com.manageengine.adssp.server.util;

import com.manageengine.ads.fw.common.util.StringUtil.SecureRandomDRBGType;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.zoho.security.api.wrapper.PatternMatcherWrapper;
import java.io.ByteArrayOutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import javax.naming.InvalidNameException;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import sun.misc.BASE64Decoder;

public class StringUtil {
   private static Logger strLogger = Logger.getLogger(StringUtil.class.getName());
   private static final String ALPHA_NUMERIC_WITH_SPECIAL_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789=[]{}()!@$&*";
   public static final String ALPHA_NUMERIC_CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
   public static HashMap<String, PatternMatcherWrapper> patternMap = new HashMap<>();

   public static String htmlUnescape(String str) {
      if (isEmpty(str)) {
         return str;
      } else {
         String[] keys = new String[]{"&amp;", "&gt;", "&lt;", "&quot;", "&#39;"};
         String[] vals = new String[]{"&", ">", "<", "\"", "'"};

         for (int i = 0; i < keys.length; i++) {
            str = str.replaceAll(keys[i], vals[i]);
         }

         return str;
      }
   }

   public static String queryEscape(String str) {
      if (isEmpty(str)) {
         return str;
      } else {
         String[] chars = new String[]{"'"};
         String[] vals = new String[]{"''"};
         String ret = str;

         for (int i = 0; i < chars.length; i++) {
            ret = ret.replaceAll(chars[i], vals[i]);
         }

         return ret;
      }
   }

   public static String getCanonicalName(String distinguishedName, int hierarchyLevel) {
      String canonicalName = null;

      try {
         LdapName dn = new LdapName(distinguishedName);
         List<Rdn> rdns = dn.getRdns();

         for (int i = 0; i < rdns.size() - hierarchyLevel; i++) {
            Rdn rdn = rdns.get(i);
            if (rdn.getType().equalsIgnoreCase("DC")) {
               canonicalName = rdn.getValue() + (canonicalName == null ? "" : "." + canonicalName);
            } else {
               canonicalName = canonicalName + "/" + rdn.getValue();
            }
         }
      } catch (InvalidNameException var7) {
         strLogger.log(Level.SEVERE, "Invalid LDAP name : " + distinguishedName);
      } catch (Exception var8) {
         strLogger.log(Level.SEVERE, var8.getMessage());
      }

      return canonicalName;
   }

   public static String getCanonicalName(String distinguishedName) {
      String canonicalName = getCanonicalName(distinguishedName, 0);
      return canonicalName == null ? distinguishedName : canonicalName;
   }

   public static boolean isValidEmailID(String mailId) {
      boolean matcher = false;
      if (mailId != null) {
         mailId = mailId.toLowerCase();
         if (mailId.indexOf(" ") == -1) {
            Pattern p = Pattern.compile(".+@.+\\.[a-zA-Z]+");
            Matcher m = p.matcher(mailId);
            matcher = m.matches();
         }
      }

      return matcher;
   }

   public static String ldapEscape(String unescapedString) {
      if (isEmpty(unescapedString)) {
         return unescapedString;
      } else {
         StringBuilder sb = new StringBuilder();

         for (int i = 0; i < unescapedString.length(); i++) {
            char curChar = unescapedString.charAt(i);
            switch (curChar) {
               case '\u0000':
                  sb.append("\\00");
                  break;
               case '#':
                  sb.append("\\23");
                  break;
               case '$':
                  sb.append("\\24");
                  break;
               case '&':
                  sb.append("\\26");
                  break;
               case '(':
                  sb.append("\\28");
                  break;
               case ')':
                  sb.append("\\29");
                  break;
               case '*':
                  sb.append("\\2a");
                  break;
               case '\\':
                  sb.append("\\5c");
                  break;
               default:
                  sb.append(curChar);
            }
         }

         return sb.toString();
      }
   }

   public static String scriptEscape(String str) {
      if (isEmpty(str)) {
         return str;
      } else {
         String[] chars = new String[]{"\n", "\r"};
         String[] escapedChars = new String[]{"\\\\n", "\\\\r"};
         String ret = str;

         for (int i = 0; i < chars.length; i++) {
            ret = ret.replaceAll(chars[i], escapedChars[i]);
         }

         return ret;
      }
   }

   public static String vbStringEscape(String valueToBeEscaped) {
      if (isEmpty(valueToBeEscaped)) {
         return valueToBeEscaped;
      } else {
         String[] chars = new String[]{"\n", "\r", "\"", "\\"};
         String[] escapedChars = new String[]{"\" & VbCrLf & \"", "\" & VbCr & \"", "\"\"\"\"", "\\\\"};
         String ret = valueToBeEscaped;

         for (int i = 0; i < chars.length; i++) {
            ret = ret.replace(chars[i], escapedChars[i]);
         }

         return ret;
      }
   }

   public static String escapeSplChars(String input) {
      return (input == null || input.indexOf("$") == -1) && input.indexOf("\\") == -1 && input.indexOf("/") == -1 && input.indexOf("%") == -1
         ? input
         : input.replaceAll("[\\\\]", "\\\\\\\\").replaceAll("[\\$]", "\\\\\\$").replaceAll("[\\/]", "\\\\\\/").replaceAll("[\\%]", "\\\\\\%");
   }

   public static String decodeURIComponent(String str) {
      if (isEmpty(str)) {
         return str;
      } else {
         str = str.replaceAll("&lt;", "<");
         str = str.replaceAll("&gt;", ">");
         str = str.replaceAll("&quot;", "\"");
         str = str.replaceAll("&#39;", "'");
         str = str.replaceAll("%3D", "=");
         str = str.replaceAll("%40", "@");
         str = str.replaceAll("%23", "#");
         str = str.replaceAll("%24", "\\$");
         str = str.replaceAll("%25", "%");
         str = str.replaceAll("%26", "&");
         str = str.replaceAll("%5E", "^");
         str = str.replaceAll("%2F", "/");
         str = str.replaceAll("%3F", "?");
         str = str.replaceAll("%2B", "+");
         str = str.replaceAll("%22", "\"");
         str = str.replaceAll("%5C", "\\\\");
         str = str.replaceAll("%2C", ",");
         str = str.replaceAll("%20", " ");
         str = str.replaceAll("%3B", ";");
         return str.replaceAll("&amp;", "&");
      }
   }

   public static String encodeURIComponent(String str) {
      if (isEmpty(str)) {
         return str;
      } else {
         str = str.replaceAll("&", "&amp;");
         str = str.replaceAll("<", "&lt;");
         str = str.replaceAll(">", "&gt;");
         str = str.replaceAll("\"", "&quot;");
         return str.replaceAll("'", "&#39;");
      }
   }

   public static String getStringFromArray(String[] ar) {
      StringBuilder str = new StringBuilder();

      for (int i = 0; ar != null && i < ar.length; i++) {
         if (str.length() > 0) {
            str.append(",");
         }

         str.append(ar[i]);
      }

      return str.toString();
   }

   public static boolean isEmpty(String str) {
      return str == null || str.isEmpty() || "".equals(str);
   }

   public static String XSSEscape(String str) {
      if (isEmpty(str)) {
         return str;
      } else {
         str = str.replaceAll("<", "&lt;");
         str = str.replaceAll(">", "&gt;");
         str = str.replaceAll("\"", "&quot;");
         String[] chars = new String[]{"\\", "\"", "'"};

         for (String s : chars) {
            if (str.contains(s)) {
               if (s.equalsIgnoreCase("\\")) {
                  str = str.replaceAll("\\\\", "\\\\\\\\");
               } else {
                  str = str.replaceAll(s, "\\\\" + s);
               }
            }
         }

         return str;
      }
   }

   public static String htmlEscape(String str) {
      if (isEmpty(str)) {
         return str;
      } else {
         String[] keys = new String[]{"&", ">", "<", "\""};
         String[] vals = new String[]{"&amp;", "&gt;", "&lt;", "&quot;"};

         for (int i = 0; i < keys.length; i++) {
            str = str.replaceAll(keys[i], vals[i]);
         }

         return str;
      }
   }

   public static String escapeDN(String string) {
      String[] DN_ESCAPE_CHARECTERS = new String[]{"/"};
      return escapeString(string, DN_ESCAPE_CHARECTERS);
   }

   public static String escapeString(String string, String[] escapeChars) {
      if (isEmpty(string)) {
         return string;
      } else {
         for (String s : escapeChars) {
            if (string.contains(s)) {
               if (s.equals("\\")) {
                  string = string.replaceAll("\\\\", "\\\\\\\\");
               } else {
                  string = string.replaceAll(s, "\\\\" + s);
               }
            }
         }

         return string;
      }
   }

   public static String generateUniqueCode(int len, ADSSPResourceBundle rb) {
      String chars = rb.getString("adssp.common.unique.code");
      return StrUtil.generateUniqueCode(len, chars, SecureRandomDRBGType.CTR_DRBG);
   }

   public static String generateUniqueCode(int len, String chars) {
      if (isEmpty(chars)) {
         return null;
      } else {
         if (len < 1) {
            len = 8;
         }

         SecureRandom r = new SecureRandom();
         chars = chars.trim();
         char[] buf = new char[len];

         for (int i = 0; i < buf.length; i++) {
            buf[i] = chars.charAt(r.nextInt(chars.length()));
         }

         return new String(buf);
      }
   }

   public static int stringSplitCount(String message, int limit) {
      double msgLength = message.length();
      int count = (int)Math.ceil(msgLength / limit);
      strLogger.log(Level.INFO, "Splited Count : " + count);
      return count;
   }

   public static String getPartialMailID(String email) {
      if (isEmpty(email)) {
         return email;
      } else {
         int atIndex = email.indexOf("@");
         int dotLastIndex = email.lastIndexOf(46);
         char[] charMail = email.toCharArray();
         if (atIndex > 2) {
            Arrays.fill(charMail, 2, atIndex, '*');
         }

         if (dotLastIndex != -1 && email.substring(atIndex + 1, dotLastIndex).length() > 2) {
            Arrays.fill(charMail, atIndex + 3, dotLastIndex, '*');
         }

         return new String(charMail);
      }
   }

   public static String getPartialMobNo(String mob) {
      if (isEmpty(mob)) {
         return mob;
      } else {
         char[] charMob = mob.toCharArray();
         if (charMob.length > 4) {
            Arrays.fill(charMob, 2, charMob.length - 2, '*');
         }

         return new String(charMob);
      }
   }

   public static String maskValue(String value) {
      char[] charValue = value.toCharArray();
      Arrays.fill(charValue, charValue.length / 2, charValue.length, '*');
      return new String(charValue);
   }

   public static boolean isValidMobileNo(String mobile) {
      boolean matcher = false;
      if (mobile != null && mobile.length() >= 6 && !mobile.contains(" ")) {
         Pattern p = Pattern.compile("^[0-9+\\(\\)\\-]+");
         Matcher m = p.matcher(mobile);
         matcher = m.matches();
      }

      return matcher;
   }

   public static ArrayList<String> getMacrosFromString(String str) {
      if (str == null) {
         return null;
      } else {
         ArrayList<String> macroList = new ArrayList<>();

         try {
            String PERCENT = "%";
            int firstIndex = str.indexOf(PERCENT);

            while (firstIndex != -1) {
               int secondIndex = str.indexOf(PERCENT, firstIndex + 1);
               if (secondIndex == -1) {
                  break;
               }

               if (firstIndex + 1 != secondIndex) {
                  macroList.add(str.substring(firstIndex + 1, secondIndex));
               }

               firstIndex = str.indexOf(PERCENT, secondIndex + 1);
            }
         } catch (Exception var5) {
            var5.printStackTrace();
         }

         return macroList;
      }
   }

   public static String getCNFromDN(String distinguishedName) {
      StringBuilder cn = new StringBuilder();

      try {
         LdapName dn = new LdapName(distinguishedName);
         List<Rdn> rdns = dn.getRdns();
         int l = rdns.size();
         Rdn rdn = rdns.get(l - 1);
         cn.append(rdn.getValue());
      } catch (InvalidNameException var6) {
         strLogger.log(Level.SEVERE, "Invalid LDAP name : " + distinguishedName);
      } catch (Exception var7) {
         strLogger.log(Level.SEVERE, var7.getMessage());
      }

      return cn.toString();
   }

   public static String getNameFromDN(String distinguishedName) {
      String name = null;

      try {
         LdapName dn = new LdapName(distinguishedName);
         List<Rdn> rdns = dn.getRdns();
         if (rdns.size() > 0) {
            Rdn rdn = rdns.get(rdns.size() - 1);
            name = (String)rdn.getValue();
         }
      } catch (InvalidNameException var5) {
         strLogger.log(Level.SEVERE, "Invalid LDAP name : " + distinguishedName);
      } catch (Exception var6) {
         strLogger.log(Level.SEVERE, var6.getMessage());
      }

      return name;
   }

   public static String sshEscape(String str) {
      if (isEmpty(str)) {
         return str;
      } else {
         str = str.replaceAll("\\\\", "\\\\\\\\");
         str = str.replaceAll("\"", "\\\\\\\\\\\\\"");
         str = str.replaceAll("\\(", "\\\\(");
         str = str.replaceAll("\\)", "\\\\)");
         str = str.replaceAll("'", "\\\\'");
         return str.replaceAll("\\$", "\\\\\\$");
      }
   }

   public static String escapeSingleQuotedShellString(String str) {
      return isEmpty(str) ? str : str.replaceAll("'", "'\\\\''");
   }

   public static String getOUName(String distinguishedName) {
      String OUName = "";

      try {
         LdapName dn = new LdapName(distinguishedName);
         List<Rdn> rdns = dn.getRdns();

         for (int i = 0; i < rdns.size(); i++) {
            Rdn rdn = rdns.get(i);
            if (!rdn.getType().equalsIgnoreCase("DC")) {
               OUName = OUName + (OUName.equals("") ? rdn.getValue() : "/" + rdn.getValue());
            }
         }
      } catch (InvalidNameException var6) {
         strLogger.log(Level.SEVERE, "Invalid LDAP name : " + distinguishedName);
      } catch (Exception var7) {
         strLogger.log(Level.SEVERE, var7.getMessage());
      }

      return OUName.equals("") ? distinguishedName : OUName;
   }

   public static boolean isValidJSON(String jsonString) {
      try {
         new JSONObject(jsonString);
      } catch (JSONException var4) {
         try {
            new JSONArray(jsonString);
         } catch (JSONException var3) {
            return false;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
         return false;
      }

      return true;
   }

   public static String join(JSONArray stringArray, String separator) {
      StringBuilder joinedString = new StringBuilder();
      if (stringArray != null) {
         for (int i = 0; i < stringArray.length(); i++) {
            if (i > 0) {
               joinedString.append(separator);
            }

            joinedString.append(stringArray.optString(i));
         }
      }

      return joinedString.toString();
   }

   public static String generateRandomString(int blockSize) {
      return new String(generateRandomByteArray(blockSize));
   }

   private static byte[] generateRandomByteArray(int size) {
      byte[] randomByte = new byte[size];
      SecureRandom random = new SecureRandom();
      int charsetLength = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789=[]{}()!@$&*".length();

      for (int i = 0; i < size; i++) {
         randomByte[i] = (byte)"ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789=[]{}()!@$&*".charAt(random.nextInt(charsetLength));
      }

      return randomByte;
   }

   public static String escapeFormulaInjection(String value) {
      String[] symbols = new String[]{"=", "+", "-", "@"};
      boolean flg = false;

      for (String symbol : symbols) {
         if (value.startsWith(symbol)) {
            flg = true;
            break;
         }
      }

      return flg ? "'" + value : value;
   }

   public static HashMap<String, String> processQueryString(String queryString) {
      HashMap<String, String> queryParam = new HashMap<>();

      try {
         if (isEmpty(queryString)) {
            return queryParam;
         }

         String[] params = queryString.split("&");

         for (String param : params) {
            queryParam.put(param.substring(0, param.indexOf("=")), URLDecoder.decode(param.substring(param.indexOf("=") + 1), "UTF-8"));
         }
      } catch (Exception var7) {
         strLogger.log(Level.SEVERE, "Exception in processQueryString" + var7.getMessage());
      }

      return queryParam;
   }

   public static String getURI(String url) {
      if (isEmpty(url)) {
         return url;
      } else {
         int index = url.indexOf(63);
         return index != -1 ? url.substring(0, index) : url;
      }
   }

   public static String getQueryParams(String url) {
      if (isEmpty(url)) {
         return url;
      } else {
         int index = url.indexOf(63);
         return index != -1 ? url.substring(index + 1) : url;
      }
   }

   public static String getMaskedString(String text, int prefixLen, int suffixLen) {
      char[] charText = text.toCharArray();
      if (charText.length > 4) {
         Arrays.fill(charText, prefixLen, suffixLen, '*');
      }

      return new String(charText);
   }

   public static boolean isFilePath(String str) {
      return !isEmpty(str) && (str.contains("\\") || str.contains("/"));
   }

   public static boolean isValidHostName(String hostName) {
      return !isEmpty(hostName) && hostName.matches("^[a-zA-Z0-9-\\.]{0,255}$");
   }

   public static String base64Decode(String value) {
      String decodedString = null;

      try {
         byte[] decodedValue = new BASE64Decoder().decodeBuffer(value);
         decodedString = new String(decodedValue);
      } catch (Exception var3) {
         strLogger.log(Level.SEVERE, "StringUtil :: base64Decode :: exception - ", (Throwable)var3);
      }

      return decodedString;
   }

   public static String getPartialUserName(String userName) {
      if (isEmpty(userName)) {
         return userName;
      } else {
         char[] charName = userName.toCharArray();
         if (charName.length > 2) {
            Arrays.fill(charName, 2, charName.length - 1, '*');
         }

         return new String(charName);
      }
   }

   public static String getUniqueToken() {
      try {
         String uniqueToken = UUID.randomUUID().toString();
         return uniqueToken.replaceAll("-", "");
      } catch (Exception var1) {
         strLogger.severe("Exception while getting unique token. Error:" + var1.getMessage());
         return null;
      }
   }

   public static Long[] stringSetToLongArray(Set<String> stringSet) {
      Long[] longArray = new Long[stringSet.size()];
      int i = 0;

      for (String value : stringSet) {
         longArray[i++] = Long.parseLong(value);
      }

      return longArray;
   }

   public static boolean isValidAlpha(String s) {
      String alphaRegex = "^[a-zA-Z]*$";
      return s.matches(alphaRegex);
   }

   public static boolean isValidNumber(String number) {
      String numberRegex = "^[0-9]+$";
      return number.matches(numberRegex);
   }

   public static boolean isValidMobileFormat(String mobileNumber, String[] formats) {
      boolean isValidMobileFormat = false;
      if (formats != null && formats.length > 0) {
         for (int i = 0; i < formats.length; i++) {
            String formatRegex = formats[i].replace("x", "\\d").replace("X", "\\d").replace("+", "\\+").replace("(", "\\(").replace(")", "\\)");
            formatRegex = formatRegex.trim().replaceAll("  +", " ");
            Pattern pattern = Pattern.compile(formatRegex);
            Matcher matcher = pattern.matcher(mobileNumber);
            mobileNumber = mobileNumber.trim().replaceAll("  +", " ");
            if (mobileNumber != "" && formats[i].trim().replaceAll("  +", " ").length() == mobileNumber.length() && matcher.find()) {
               isValidMobileFormat = true;
               break;
            }
         }
      }

      return isValidMobileFormat;
   }

   public static String powerShellEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"`", "$", "\"", "\r", "\n", "#", "}", "{", "'"};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s) && s.equalsIgnoreCase("\r")) {
               ret = ret.replace(s, "\\r");
            } else if (ret.contains(s) && s.equalsIgnoreCase("\n")) {
               ret = ret.replace(s, "\\n");
            } else if (ret.contains(s)) {
               ret = ret.replace(s, "`" + s);
            }
         }

         return ret;
      }
   }

   public static String encodePSCommand(String powerShellCommand) {
      return "([System.Text.Encoding]::Utf8.GetString([System.Convert]::FromBase64String('" + Base64.encodeBase64String(powerShellCommand.getBytes()) + "')))";
   }

   public static String encodePSParam(String paramValue) {
      return "([System.Text.Encoding]::Utf8.GetString([System.Convert]::FromBase64String(\"" + Base64.encodeBase64String(paramValue.getBytes()) + "\")))";
   }

   public static String compress(String data) {
      Deflater deflater = null;
      String compressedString = null;

      try (ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream()) {
         byte[] input = data.getBytes(StandardCharsets.UTF_8);
         deflater = new Deflater(1);
         deflater.setInput(input);
         deflater.finish();
         byte[] buffer = new byte[1024];

         while (!deflater.finished()) {
            int count = deflater.deflate(buffer);
            byteArrayOutputStream.write(buffer, 0, count);
         }

         compressedString = java.util.Base64.getEncoder().encodeToString(byteArrayOutputStream.toByteArray());
      } catch (Exception var26) {
         strLogger.log(Level.SEVERE, "StringUtil:: compress : Exception - ", (Throwable)var26);
      } finally {
         if (deflater != null) {
            deflater.end();
         }
      }

      return compressedString;
   }

   public static String decompress(String compressedString) {
      Inflater inflater = null;
      String decompressedString = null;

      try (ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream()) {
         byte[] compressedData = java.util.Base64.getDecoder().decode(compressedString);
         inflater = new Inflater();
         inflater.setInput(compressedData);
         byte[] buffer = new byte[1024];

         while (!inflater.finished()) {
            int count = inflater.inflate(buffer);
            byteArrayOutputStream.write(buffer, 0, count);
         }

         decompressedString = byteArrayOutputStream.toString(StandardCharsets.UTF_8.name());
      } catch (Exception var26) {
         strLogger.log(Level.SEVERE, "StringUtil:: decompress : Exception - ", (Throwable)var26);
      } finally {
         if (inflater != null) {
            inflater.end();
         }
      }

      return decompressedString;
   }

   public static boolean validateStringOnRegex(String input, String regex) {
      PatternMatcherWrapper pattern = null;
      if (patternMap.containsKey(regex)) {
         pattern = patternMap.get(regex);
      } else {
         pattern = new PatternMatcherWrapper(regex);
         pattern.sensitiveValue(true);
         patternMap.put(regex, pattern);
      }

      return pattern.matches(input);
   }

   public static boolean isValidRegexPattern(String regex) {
      try {
         Pattern.compile(regex);
         return true;
      } catch (Exception var2) {
         strLogger.log(Level.SEVERE, "::Invalid regex pattern isValidRegexPattern::" + regex, (Throwable)var2);
         return false;
      }
   }
}
