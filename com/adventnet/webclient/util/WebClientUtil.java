package com.adventnet.webclient.util;

import com.adventnet.webclient.ClientException;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;

public class WebClientUtil {
   private static WebClientUtil clientUtil;

   public static WebClientUtil getInstance() {
      if (clientUtil == null) {
         clientUtil = new WebClientUtil();
      }

      return clientUtil;
   }

   public boolean isAuthenticated(HttpServletRequest request) throws ClientException {
      return false;
   }

   public String getContentType(String language, String country) {
      String contentType = "ISO-8859-1";
      if (language == null) {
         return contentType;
      } else {
         language = language.trim();
         Properties charsetTable = loadProperties();
         if (language.equals("zh")) {
            return country.equals("CN") ? "GB2312" : "Big5";
         } else {
            contentType = charsetTable.getProperty(language);
            if (contentType == null) {
               contentType = "ISO-8859-1";
            }

            return contentType;
         }
      }
   }

   private static Properties loadProperties() {
      Properties table = new Properties();
      table.put("sq", "ISO-8859-2");
      table.put("ar", "ISO-8859-6");
      table.put("bg", "ISO-8859-5");
      table.put("be", "ISO-8859-5");
      table.put("ca", "ISO-8859-1");
      table.put("hr", "ISO-8859-2");
      table.put("cs", "ISO-8859-2");
      table.put("da", "ISO-8859-1");
      table.put("nl", "ISO-8859-1");
      table.put("en", "ISO-8859-1");
      table.put("et", "ISO-8859-1");
      table.put("fi", "ISO-8859-1");
      table.put("fr", "ISO-8859-1");
      table.put("de", "ISO-8859-1");
      table.put("el", "ISO-8859-7");
      table.put("he", "ISO-8859-8");
      table.put("hu", "ISO-8859-2");
      table.put("is", "ISO-8859-1");
      table.put("it", "ISO-8859-1");
      table.put("ja", "Shift_JIS,ISO-2022-JP,EUC-JP");
      table.put("ko", "EUC-KR");
      table.put("lv", "ISO-8859-2");
      table.put("lt", "ISO-8859-2");
      table.put("mk", "ISO-8859-5");
      table.put("no", "ISO-8859-1");
      table.put("pl", "ISO-8859-2");
      table.put("pt", "ISO-8859-1");
      table.put("ro", "ISO-8859-2");
      table.put("ru", "ISO-8859-5,KOI8-R");
      table.put("sr", "ISO-8859-KOI8-R");
      table.put("sh", "ISO-8859-5,ISO-8859-2,KOI8-R");
      table.put("sk", "ISO-8859-2");
      table.put("sl", "ISO-8859-2");
      table.put("es", "ISO-8859-1");
      table.put("sv", "ISO-8859-1");
      table.put("tr", "ISO-8859-9");
      table.put("uk", "ISO-8859-5,KOI8-R");
      return table;
   }
}
