package com.adventnet.iam.security;

import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpServletResponseWrapper;

public class SecurityLogResponseWrapper extends HttpServletResponseWrapper {
   private static final Logger LOGGER = Logger.getLogger(SecurityLogResponseWrapper.class.getName());
   private static final List<String> SET_COOKIE_HEADERS = new ArrayList<>(Arrays.asList("Set-Cookie", "Set-Cookie2"));
   private static final String MASKED_VALUE = "*****";
   List<Map<String, Object>> cookiesList;
   private List<String> secretHeaderNames;

   public SecurityLogResponseWrapper(HttpServletResponse response) {
      super(response);
      this.parseSetCookieHeader();
   }

   public String getHeader(String name) {
      return this.isSecretHeader(name) ? "*****" : super.getHeader(name);
   }

   public Collection<String> getHeaders(String name) {
      return (Collection<String>)(this.isSecretHeader(name) ? Arrays.asList("*****") : super.getHeaders(name));
   }

   private boolean isSecretHeader(String name) {
      return SET_COOKIE_HEADERS.contains(name) || this.secretHeaderNames != null && this.secretHeaderNames.contains(name);
   }

   void addSecretHeader(String name) {
      if (this.secretHeaderNames == null) {
         this.secretHeaderNames = new ArrayList<>();
      }

      this.secretHeaderNames.add(name);
   }

   private void parseSetCookieHeader() {
      for (String cookieHeaderName : SET_COOKIE_HEADERS) {
         Collection<String> cookies = super.getHeaders(cookieHeaderName);
         if (cookies.size() > 0) {
            this.cookiesList = (List<Map<String, Object>>)(this.cookiesList == null ? new ArrayList<>() : this.cookiesList);

            for (String cookie : cookies) {
               this.cookiesList.add(parse(cookie));
            }
         }
      }
   }

   private static Map<String, Object> parse(String cookie) {
      Map<String, Object> attributesMap = new HashMap<>();
      String[] values = cookie.split(";");
      String cookieNameValuePair = values[0];
      int index = cookieNameValuePair.indexOf("=");
      if (index == -1) {
         LOGGER.log(Level.SEVERE, "Invalid cookie name-value pair, so ignore logging of cookie name");
      } else {
         String cookieName = cookieNameValuePair.substring(0, index).trim();
         if ("".equals(cookieName)) {
            LOGGER.log(Level.SEVERE, "Cookie name is empty, so ignore logging of cookie name");
         } else {
            attributesMap.put("name", cookieName);
         }
      }

      for (int i = 1; i < values.length; i++) {
         String attrNameValuePair = values[i];
         int attrIndex = attrNameValuePair.indexOf("=");
         String attrValue = null;
         String attrName;
         if (attrIndex != -1) {
            attrName = StringUtil.toLowerCase(attrNameValuePair.substring(0, attrIndex).trim());
            attrValue = attrNameValuePair.substring(attrIndex + 1).trim();
         } else {
            attrName = StringUtil.toLowerCase(attrNameValuePair.trim());
         }

         if ("path".equals(attrName)) {
            attrValue = attrValue != null && attrValue.length() > 5 ? attrValue.substring(0, 5) + "***" : attrValue;
            attributesMap.put(attrName, attrValue);
         } else if ("expires".equals(attrName)
            || "domain".equals(attrName)
            || "max-age".equals(attrName)
            || "priority".equals(attrName)
            || "version".equals(attrName)
            || "samesite".equals(attrName)) {
            attributesMap.put(attrName, attrValue);
         } else if ("secure".equals(attrName) || "httponly".equals(attrName)) {
            attributesMap.put(attrName, true);
         }
      }

      return attributesMap;
   }
}
