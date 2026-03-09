package com.manageengine.ads.fw.common.threat.data;

import com.manageengine.ads.fw.common.threat.util.Function;
import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;

public class ThreatAnalyticsURI {
   private static String dirname(String input) {
      return new File(input).getParent().replace('\\', '/');
   }

   public static <T> T getValueForURL(String uriValue, Function<String, T> getValue) {
      URI uri;
      try {
         uri = new URI(uriValue);
      } catch (URISyntaxException var9) {
         return null;
      }

      String host = uri.getHost();
      String path = uri.getPath();
      String query = uri.getQuery();
      if (query != null) {
         T value = getValue.apply(host == null ? path + query : host + path + query);
         if (value != null) {
            return value;
         }
      }

      T value = getValue.apply(host == null ? path : host + path);
      if (value != null) {
         return value;
      } else {
         int i = 6;

         while (i > 0) {
            i--;

            try {
               path = dirname(path);
               T value1 = getValue.apply(host == null ? path : host + path);
               if (value1 != null) {
                  return value1;
               }
            } catch (NullPointerException var10) {
               break;
            }
         }

         return host == null ? null : getValue.apply(host);
      }
   }

   public static boolean isMalicious(String uriValue, Function<String, Boolean> isURLMalicious) {
      URI uri;
      try {
         uri = new URI(uriValue);
      } catch (URISyntaxException var8) {
         return false;
      }

      String host = uri.getHost();
      String path = uri.getPath();
      String query = uri.getQuery();
      if (query != null && isURLMalicious.apply(host == null ? path + query : host + path + query)) {
         return true;
      } else if (isURLMalicious.apply(host == null ? path : host + path)) {
         return true;
      } else {
         int i = 6;

         while (i > 0) {
            i--;

            try {
               path = dirname(path);
               if (isURLMalicious.apply(host == null ? path : host + path)) {
                  return true;
               }
            } catch (NullPointerException var9) {
               break;
            }
         }

         return host != null && isURLMalicious.apply(host);
      }
   }
}
