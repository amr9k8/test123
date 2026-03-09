package com.zoho.waf.util;

import java.net.URLEncoder;

public class URLUtil {
   public static boolean isValid(String url) {
      return url != null && (url.startsWith("http://") || url.startsWith("https://"));
   }

   public static String getEncodedUrl(String url) {
      return URLEncoder.encode(url);
   }
}
