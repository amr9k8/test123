package com.zoho.waf.util;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Map;
import java.util.logging.Logger;

public final class HttpUtil {
   private static final Logger LOGGER = Logger.getLogger(HttpUtil.class.getName());
   public static final String ISC_SIGNATURE = "iscsignature";
   public static final String AUTHORIZATION = "Authorization";
   public static final String SYSTEM_AUTH = "SystemAuth ";
   public static final String HTTPS_PROTOCOL = "https://";
   public static final String HTTP_PROTOCOL = "http://";
   public static final String HTTPS_SCHEMA = "https";
   public static final String HTTP_SCHEMA = "http";

   public static String constructParams(Map<String, String> paramMap) throws UnsupportedEncodingException {
      if (paramMap != null && !paramMap.isEmpty()) {
         StringBuilder params = new StringBuilder();

         for (String name : paramMap.keySet()) {
            String value = paramMap.get(name);
            params.append(name).append("=").append(encode(value)).append("&");
         }

         return params.toString();
      } else {
         return null;
      }
   }

   private static Object encode(String value) throws UnsupportedEncodingException {
      return encode(value, "UTF-8");
   }

   public static String encode(String input, String characterEncoding) throws UnsupportedEncodingException {
      return input == null ? "null" : URLEncoder.encode(input, characterEncoding);
   }

   public static String constructParamsFromMap(Map<String, String[]> paramMap) throws UnsupportedEncodingException {
      if (paramMap != null && !paramMap.isEmpty()) {
         StringBuilder params = new StringBuilder();

         for (String name : paramMap.keySet()) {
            for (String value : paramMap.get(name)) {
               params.append(name).append("=").append(encode(value)).append("&");
            }
         }

         params.setLength(params.length() - 1);
         return params.toString();
      } else {
         return null;
      }
   }
}
