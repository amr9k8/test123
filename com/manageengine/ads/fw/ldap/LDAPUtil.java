package com.manageengine.ads.fw.ldap;

import java.util.Hashtable;
import java.util.Properties;
import javax.naming.NamingEnumeration;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import javax.naming.directory.SearchControls;
import javax.naming.directory.SearchResult;
import org.json.JSONArray;
import org.json.JSONObject;

public class LDAPUtil {
   public static JSONArray getLDAPValues(
      String url, int port, Properties credentials, String base, String filterCondition, String[] requiredValues, boolean isAttributeSearch, int scope
   ) throws Exception {
      JSONArray result = new JSONArray();
      Hashtable env = new Hashtable();
      String sp = "com.sun.jndi.ldap.LdapCtxFactory";
      String ldapUrl = "LDAP://" + url;
      if (port != 0) {
         ldapUrl = ldapUrl + ":" + port;
      }

      env.put("java.naming.factory.initial", sp);
      env.put("java.naming.provider.url", ldapUrl);
      if (credentials != null) {
         env.put("java.naming.security.authentication", credentials.getProperty("SECURITY_AUTHENTICATION"));
         env.put("java.naming.security.principal", credentials.getProperty("PRINCIPAL"));
         env.put("java.naming.security.credentials", credentials.getProperty("PASSWORD"));
      }

      DirContext dctx = new InitialDirContext(env);
      if (isAttributeSearch) {
         JSONObject jsonData = null;
         Attributes attributes = dctx.getAttributes("", requiredValues);

         for (String requiredValue : requiredValues) {
            if (jsonData == null) {
               jsonData = new JSONObject();
            }

            String data = (String)attributes.get(requiredValue).get();
            jsonData.put(requiredValue, data);
         }

         if (jsonData != null) {
            result.put(jsonData);
         }
      } else {
         SearchControls sc = new SearchControls();
         sc.setReturningAttributes(requiredValues);
         sc.setSearchScope(scope);
         NamingEnumeration results = dctx.search(base, filterCondition, sc);
         result = new JSONArray();

         while (results.hasMore()) {
            JSONObject jsonData = new JSONObject();
            SearchResult sr = (SearchResult)results.next();
            Attributes attrs = sr.getAttributes();

            for (String field : requiredValues) {
               Attribute attr = attrs.get(field);
               jsonData.put(field, attr.get());
            }

            result.put(jsonData);
         }
      }

      dctx.close();
      return result;
   }

   public static String escapeDN(String string) {
      String[] DN_ESCAPE_CHARECTERS = new String[]{"/"};
      return string == null ? null : escapeString(string, DN_ESCAPE_CHARECTERS);
   }

   public static String escapeUserName(String username) {
      String[] usernameEscapeCharacter = new String[]{"\\", "<", ">", "=", ",", ";", "#", "\"", "+"};
      return username == null ? null : escapeString(username, usernameEscapeCharacter);
   }

   public static String escapeString(String string, String[] escapeChars) {
      String escapedString = string;
      String toBeEscapedChars = "|*?+[";

      for (String s : escapeChars) {
         if (escapedString.contains(s)) {
            if (s.equalsIgnoreCase("\\")) {
               escapedString = escapedString.replaceAll("\\\\", "\\\\\\\\");
            } else {
               if (toBeEscapedChars.contains(s)) {
                  s = "\\" + s;
               }

               escapedString = escapedString.replaceAll(s, "\\\\" + s);
            }
         }
      }

      return escapedString;
   }

   public static String ldapEscape(String unescapedString) throws Exception {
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
