package com.manageengine.ads.fw.util;

import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.StringUtil.SecureRandomDRBGType;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.naming.InvalidNameException;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

public class StrUtil extends StringUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static String customScriptEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"\\", "\"", "'"};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s)) {
               if (s.equalsIgnoreCase("\\")) {
                  ret = ret.replaceAll("\\\\", "\\\\\\\\");
               } else {
                  ret = ret.replaceAll(s, "\\\\" + s);
               }
            }
         }

         return ret;
      }
   }

   /** @deprecated */
   public static String decodeURIComponent(String str) {
      return StringUtil.decodeURIComponent(str);
   }

   public static String decodeURIComponentWithEscapeSequence(String str) {
      str = str.replaceAll("&amp;", "&");
      str = str.replaceAll("&lt;", "\\\\\\\\<");
      return str.replaceAll("&gt;", "\\\\\\\\>");
   }

   public static String encodeURIComponent(String str) {
      if (str != null) {
         str = str.replaceAll("&", "&amp;");
         str = str.replaceAll("<", "&lt;");
         str = str.replaceAll(">", "&gt;");
         str = str.replaceAll("\"", "&quot;");
         str = str.replaceAll("'", "&#39;");
         str = str.replaceAll(" ", "%20");
      }

      return str;
   }

   public static String escapeSplChars(String input) {
      return (input == null || input.indexOf("$") == -1) && input.indexOf("\\") == -1 && input.indexOf("/") == -1 && input.indexOf("%") == -1
         ? input
         : input.replaceAll("[\\\\]", "\\\\\\\\").replaceAll("[\\$]", "\\\\\\$").replaceAll("[\\/]", "\\\\\\/").replaceAll("[\\%]", "\\\\\\%");
   }

   public static String generateUniqueCode(int len, String chars) {
      return StringUtil.generateUniqueCode(len, chars);
   }

   public static String generateUniqueCode(int len) {
      String chars = UUID.randomUUID().toString();
      return StringUtil.generateUniqueCode(len, chars);
   }

   public static String generateUniqueCode(int len, SecureRandomDRBGType drbgType) {
      String chars = UUID.randomUUID().toString();
      return StringUtil.generateUniqueCode(len, chars, drbgType);
   }

   public static String generateHash() {
      String hash = Base64.encodeBase64URLSafeString(UUID.randomUUID().toString().getBytes());
      return hash.toLowerCase();
   }

   public static String generateUniqueNumber() {
      byte[] seed = new byte[16];
      SecureRandom r = new SecureRandom(seed);
      Integer ranNumber = r.nextInt();
      return ranNumber.toString();
   }

   public static String getCanonicalName(String distinguishedName) {
      String canonicalName = "";

      try {
         LdapName dn = new LdapName(distinguishedName);

         for (Rdn rdn : dn.getRdns()) {
            if (rdn.getType().equalsIgnoreCase("DC")) {
               canonicalName = rdn.getValue() + (canonicalName.equals("") ? "" : "." + canonicalName);
            } else {
               canonicalName = canonicalName + "/" + rdn.getValue();
            }
         }
      } catch (InvalidNameException var5) {
         logger.log(Level.INFO, "Invalid LDAP name : " + distinguishedName);
      } catch (Exception var6) {
         logger.log(Level.INFO, var6.getMessage());
      }

      return canonicalName.equals("") ? distinguishedName : canonicalName;
   }

   public static String getJSONString(ArrayList list) {
      StringBuffer sbuf = new StringBuffer();

      try {
         for (int i = 0; i < list.size(); i++) {
            Hashtable hash = (Hashtable)list.get(i);
            Enumeration e = hash.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               String val = (String)hash.get(key);
               if (sbuf.length() != 0) {
                  sbuf.append(", ");
               }

               sbuf.append("\"" + key + "\":\"" + val + "\"");
            }
         }

         if (sbuf.length() != 0) {
            sbuf.insert(0, "{");
            sbuf.append("}");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      logger.log(Level.INFO, "Error Message in JSON Form : " + sbuf.toString());
      return sbuf.toString();
   }

   public static String getPartialMailID(String email) {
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

   public static String getPartialMobNo(String mob) {
      char[] charMob = mob.toCharArray();
      if (charMob.length > 4) {
         Arrays.fill(charMob, 2, charMob.length - 2, '*');
      }

      return new String(charMob);
   }

   public static String getString(Properties p, String key) {
      String str = "";
      if (key == null || p == null) {
         return str;
      } else if (p.get(key) == null) {
         return str;
      } else {
         ArrayList l = (ArrayList)p.get(key);
         return l != null && l.size() != 0 ? (String)l.get(l.size() - 1) : str;
      }
   }

   public static boolean isValidEmailID(String mailId) {
      boolean matcher = false;
      mailId = mailId.toLowerCase();
      if (mailId.indexOf(" ") == -1) {
         Pattern p = Pattern.compile(".+@.+\\.[a-z]+");
         Matcher m = p.matcher(mailId);
         matcher = m.matches();
      }

      return matcher;
   }

   public static String ldapEscape(String unescapedString) {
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

   public static JSONObject parseUserCredential(String domainName, String loginName) {
      JSONObject loginDetails = new JSONObject();

      try {
         int backSlashindex = loginName.indexOf("\\");
         int atIndex = loginName.indexOf("@");
         String domainType = "";
         if (backSlashindex != -1) {
            domainType = "sam";
            domainName = loginName.substring(0, backSlashindex);
            loginName = loginName.substring(backSlashindex + 1);
         } else if (atIndex != -1) {
            domainType = "upn";
            domainName = loginName.substring(atIndex + 1);
            loginName = loginName.substring(0, atIndex);
         }

         loginDetails.put("domainName", domainName);
         loginDetails.put("loginName", loginName);
         loginDetails.put("domainType", domainType);
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return loginDetails;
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

   public static String[] getStringArray(ArrayList list) {
      if (list != null && list.size() != 0) {
         String[] ret = new String[list.size()];

         for (int i = 0; i < list.size(); i++) {
            ret[i] = list.get(i).toString();
         }

         return ret;
      } else {
         return null;
      }
   }

   public static String remcomEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"^", "&", "<", ">", "|", "\""};
         String ret = str;

         for (String s : chars) {
            if (s.equalsIgnoreCase("\"")) {
               ret = ret.replaceAll("\"", "\\\\\"\\\\\"");
            } else if (ret.contains(s)) {
               ret = ret.replaceAll(Pattern.quote(s), Matcher.quoteReplacement("^" + s));
            }
         }

         return ret;
      }
   }

   public static String scriptEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"\n"};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s)) {
               ret = ret.replaceAll("\n", "\\\\n");
            }
         }

         return ret;
      }
   }

   public static String scriptEscapeUtil(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"\\", "\"", "'"};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s)) {
               if (s.equalsIgnoreCase("\\")) {
                  ret = ret.replaceAll("\\\\", "\\\\\\\\");
               } else {
                  ret = ret.replaceAll(s, "\\\\" + s);
               }
            }
         }

         return ret;
      }
   }

   public static int stringSplitCount(String message, int limit) {
      double msgLength = message.length();
      int count = (int)Math.ceil(msgLength / limit);
      logger.log(Level.INFO, "Splited Count : " + count);
      return count;
   }

   public static String stringToHex(String str) {
      StringBuffer uniString = new StringBuffer();

      try {
         byte[] bytesData = str.getBytes("UTF-16BE");
         uniString = new StringBuffer(bytesData.length * 2);

         for (int i = 0; i < bytesData.length; i++) {
            String hexByteStr = Integer.toHexString(bytesData[i] & 255).toUpperCase();
            if (hexByteStr.length() == 1) {
               uniString.append("0");
            }

            uniString.append(hexByteStr);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return uniString.toString();
   }

   public static String truncate(String s, int len) {
      try {
         int temp = s.length();
         return temp > len ? s.substring(0, len - 1) : s;
      } catch (Exception var3) {
         return s;
      }
   }

   public static String getSubString(String str, String beginsWith) {
      if (str.indexOf(beginsWith) != -1) {
         String returnStr = str.substring(str.indexOf(beginsWith) + beginsWith.length());
         return returnStr.substring(0, returnStr.indexOf(",") == -1 ? returnStr.length() : returnStr.indexOf(","));
      } else {
         return null;
      }
   }

   public static String getFormatedNumber(String mobileNo, String provider) {
      if ("Clickatell".equals(provider)) {
         return mobileNo.replaceAll("[^0-9]+", "");
      } else {
         return "GSMModem".equals(provider) ? mobileNo.replaceAll("[^+0-9]+", "") : mobileNo;
      }
   }

   public static String[] delimitedListToStringArray(String str, String delimiter) {
      return delimitedListToStringArray(str, delimiter, (String)null);
   }

   public static String[] delimitedListToStringArray(String str, String delimiter, String charsToDelete) {
      if (str == null) {
         return new String[0];
      } else if (delimiter == null) {
         return new String[]{str};
      } else {
         List<String> result = new ArrayList<>();
         if ("".equals(delimiter)) {
            for (int pos = 0; pos < str.length(); pos++) {
               result.add(deleteAny(str.substring(pos, pos + 1), charsToDelete));
            }
         } else {
            int pos = 0;

            int delPos;
            while ((delPos = str.indexOf(delimiter, pos)) != -1) {
               result.add(deleteAny(str.substring(pos, delPos), charsToDelete));
               pos = delPos + delimiter.length();
            }

            if (str.length() > 0 && pos <= str.length()) {
               result.add(deleteAny(str.substring(pos), charsToDelete));
            }
         }

         return toStringArray(result);
      }
   }

   public static String[] toStringArray(Collection<String> collection) {
      return collection == null ? null : collection.toArray(new String[collection.size()]);
   }

   public static String[] commaDelimitedListToStringArray(String str) {
      return delimitedListToStringArray(str, ",");
   }

   public static Set<String> commaDelimitedListToSet(String str) {
      Set<String> set = new TreeSet<>();
      String[] tokens = commaDelimitedListToStringArray(str);
      set.addAll(Arrays.asList(tokens));
      return set;
   }

   public static String deleteAny(String inString, String charsToDelete) {
      if (hasLength(inString) && hasLength(charsToDelete)) {
         StringBuilder sb = new StringBuilder();

         for (int i = 0; i < inString.length(); i++) {
            char c = inString.charAt(i);
            if (charsToDelete.indexOf(c) == -1) {
               sb.append(c);
            }
         }

         return sb.toString();
      } else {
         return inString;
      }
   }

   public static boolean hasLength(CharSequence str) {
      return str != null && str.length() > 0;
   }

   public static String keyToolEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"\"", ",", ";"};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s)) {
               ret = ret.replaceAll(s, "\\\\" + s);
            }
         }

         return ret;
      }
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
               var5.printStackTrace();
            }

            return new String(barray, "UTF-8");
         } catch (Exception var6) {
            logger.log(Level.INFO, "Exception while decrypting string : " + var6.getMessage());
         }
      }

      return parameter;
   }

   public static String escapeString(String query) {
      String[] sequences = new String[]{"&&", "||", "!", "(", ")", "{", "}", "[", "]", "^", "\"", "~", "*", "?", ":"};

      for (String sequence : sequences) {
         if (query.contains(sequence)) {
            query = query.replaceAll(sequence, String.format("\\%s", sequence));
         }
      }

      return query;
   }

   public static boolean isEmpty(String strInput) {
      return strInput == null || strInput.isEmpty() || "".equals(strInput);
   }

   public static Long[] getLongArray(ArrayList list) {
      if (list != null && list.size() != 0) {
         Long[] ret = new Long[list.size()];

         for (int i = 0; i < list.size(); i++) {
            ret[i] = (Long)list.get(i);
         }

         return ret;
      } else {
         return null;
      }
   }
}
