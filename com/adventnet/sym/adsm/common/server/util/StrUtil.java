package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StrUtil {
   private static Logger logger = Logger.getLogger(StrUtil.class.getName());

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

   @Deprecated
   public static boolean isValidEmailID(String mailId) {
      return StringUtil.isValidEmailID(mailId);
   }

   @Deprecated
   public static String scriptEscape(String str) {
      return StringUtil.scriptEscape(str);
   }

   @Deprecated
   public static String htmlUnescape(String str) {
      return StringUtil.htmlUnescape(str);
   }

   @Deprecated
   public static String queryEscape(String str) {
      return StringUtil.queryEscape(str);
   }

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

   public static String ginaPasswordEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String ret = str;
         String s = "\"";
         if (str.contains(s)) {
            ret = str.replaceAll(s, "\\\\" + s);
         }

         return ret;
      }
   }

   public static String jsonEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"\\", "\""};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s)) {
               if (s.equalsIgnoreCase("\\")) {
                  ret = ret.replaceAll("\\\\", "\\\\");
               } else {
                  ret = ret.replaceAll(s, "\\" + s);
               }
            }
         }

         return ret;
      }
   }

   public static String remcomEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"^", "&", "<", ">", "|", "\""};
         String ret = str.replaceAll("\r\n", " ").replaceAll("\n", " ");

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

   @Deprecated
   public static String decodeURIComponent(String str) {
      return StringUtil.decodeURIComponent(str);
   }

   public static String decodeURIComponentWithEscapeSequence(String str) {
      str = str.replaceAll("&lt;", "\\\\\\\\<");
      str = str.replaceAll("&gt;", "\\\\\\\\>");
      return str.replaceAll("&amp;", "&");
   }

   @Deprecated
   public static String encodeURIComponent(String str) {
      return StringUtil.encodeURIComponent(str);
   }

   @Deprecated
   public static String ldapEscape(String unescapedString) {
      return StringUtil.ldapEscape(unescapedString);
   }

   public static String constructLDAPQuery(String objectType, ArrayList attribList, String searchValue) {
      String objectLDAPcrit = "(objectCategory=person)(objectClass=user)";
      if (objectType.equalsIgnoreCase("group")) {
         objectLDAPcrit = "(objectCategory=group)(objectClass=group)";
      } else if (objectType.equalsIgnoreCase("contact")) {
         objectLDAPcrit = "(objectCategory=person)(objectClass=contact)";
      }

      StringBuilder query = new StringBuilder();
      query.append("(&" + objectLDAPcrit);
      query.append("(|");

      for (int index = 0; index < attribList.size(); index++) {
         String ldpStr = "(" + attribList.get(index) + "=" + searchValue + ")";
         query.append(ldpStr);
      }

      query.append("))");
      return query.toString();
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

   @Deprecated
   public static String escapeSplChars(String input) {
      return StringUtil.escapeSplChars(input);
   }

   @Deprecated
   public static String generateUniqueCode(int len, AdventNetResourceBundle rb) {
      String chars = rb.getString("adssp.common.unique.code");
      return generateUniqueCode(len, chars);
   }

   @Deprecated
   public static String generateUniqueCode(int len, String chars) {
      return StringUtil.generateUniqueCode(len, chars);
   }

   public static String truncate(String s, int len) {
      try {
         int temp = s.length();
         return temp > len ? s.substring(0, len - 1) : s;
      } catch (Exception var3) {
         return s;
      }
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

   @Deprecated
   public static int stringSplitCount(String message, int limit) {
      return StringUtil.stringSplitCount(message, limit);
   }

   @Deprecated
   public static String getPartialMailID(String email) {
      return StringUtil.getPartialMailID(email);
   }

   @Deprecated
   public static String getPartialMobNo(String mob) {
      return StringUtil.getPartialMobNo(mob);
   }

   @Deprecated
   public static String getCanonicalName(String distinguishedName, int hierarchyLevel) {
      return StringUtil.getCanonicalName(distinguishedName, hierarchyLevel);
   }

   @Deprecated
   public static String getCanonicalName(String distinguishedName) {
      return StringUtil.getCanonicalName(distinguishedName);
   }

   @Deprecated
   public static String getNameFromDN(String distinguishedName) {
      return StringUtil.getNameFromDN(distinguishedName);
   }

   public static String getFormatedNumber(String mobileNo, String provider) {
      if ("Clickatell".equals(provider)) {
         String prefix = ADSSPPersUtil.getSyMParameter("CLICKATELL_PREFIX");
         if (prefix != null && !prefix.equals("") && !mobileNo.startsWith(prefix)) {
            mobileNo = prefix + mobileNo;
         }

         return mobileNo.replaceAll("[^0-9]+", "");
      } else if ("GSMModem".equals(provider)) {
         return mobileNo.replaceAll("[^+0-9]+", "");
      } else if (!"SMTPCustomSMS".equals(provider) && !"HTTPCustomSMS".equals(provider) && !"SMPPCustomSMS".equals(provider)) {
         return mobileNo;
      } else {
         String customSMSFormat = ADSSPPersUtil.getSyMParameter(provider);
         if (customSMSFormat != null) {
            return mobileNo.replaceAll(customSMSFormat, "");
         } else {
            return "SMPPCustomSMS".equals(provider) ? mobileNo : mobileNo.replaceAll("[^0-9]+", "");
         }
      }
   }

   public static boolean isMultiByteString(String str) {
      boolean retVal = false;

      try {
         if (str.length() != str.getBytes("UTF-8").length) {
            retVal = true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return retVal;
   }

   @Deprecated
   public static String sshEscape(String str) {
      return StringUtil.sshEscape(str);
   }

   @Deprecated
   public static boolean isEmpty(String str) {
      return StringUtil.isEmpty(str);
   }

   public static String XSSEscape(String str) {
      return StringUtil.XSSEscape(str);
   }

   @Deprecated
   public static boolean isValidMobileNo(String mobile) {
      return StringUtil.isValidMobileNo(mobile);
   }

   @Deprecated
   public static ArrayList<String> getMacrosFromString(String str) {
      return StringUtil.getMacrosFromString(str);
   }

   @Deprecated
   public static String getCNFromDN(String distinguishedName) {
      return StringUtil.getCNFromDN(distinguishedName);
   }

   @Deprecated
   public static String htmlEscape(String str) {
      return StringUtil.htmlEscape(str);
   }

   public static String escapeSqlLikeQuery(String query) {
      query = query.replaceAll("\\[", "[[]");
      query = query.replaceAll("%", "[%]");
      return query.replaceAll("_", "[_]");
   }
}
