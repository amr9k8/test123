package com.adventnet.rss.utils;

import java.net.MalformedURLException;
import java.net.URL;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jdom.Element;
import org.jdom.Namespace;

public final class ParserUtils {
   private static Log logger = LogFactory.getLog(
      ParserUtils.class$com$adventnet$rss$utils$ParserUtils == null
         ? (ParserUtils.class$com$adventnet$rss$utils$ParserUtils = class$("com.adventnet.rss.utils.ParserUtils"))
         : ParserUtils.class$com$adventnet$rss$utils$ParserUtils
   );
   private static SimpleDateFormat[] dateFormats = null;
   private static SimpleDateFormat dfA;
   private static SimpleDateFormat dfB;
   private static SimpleDateFormat dfC;
   private static SimpleDateFormat dfD;
   // $VF: synthetic field
   static Class class$com$adventnet$rss$utils$ParserUtils;

   private ParserUtils() {
   }

   public static URL getURL(String toURL) {
      URL result = null;

      try {
         if (toURL != null && toURL.trim().length() > 0) {
            result = new URL(toURL);
         }
      } catch (MalformedURLException var3) {
         logger.warn("Invalid URL " + toURL + " given.");
      }

      return result;
   }

   public static Namespace getDefaultNS(Element element) {
      return getNamespace(element, "");
   }

   public static Namespace getNamespace(Element element, String prefix) {
      return prefix == null ? element.getNamespace("") : element.getNamespace(prefix);
   }

   public static Date getDate(String strdate) {
      Date result = null;
      strdate = strdate.trim();
      if (strdate.length() > 10) {
         if ((strdate.substring(strdate.length() - 5).indexOf("+") == 0 || strdate.substring(strdate.length() - 5).indexOf("-") == 0)
            && strdate.substring(strdate.length() - 5).indexOf(":") == 2) {
            String sign = strdate.substring(strdate.length() - 5, strdate.length() - 4);
            strdate = strdate.substring(0, strdate.length() - 5) + sign + "0" + strdate.substring(strdate.length() - 4);
         }

         String dateEnd = strdate.substring(strdate.length() - 6);
         if ((dateEnd.indexOf("-") == 0 || dateEnd.indexOf("+") == 0) && dateEnd.indexOf(":") == 3) {
            if ("GMT".equals(strdate.substring(strdate.length() - 9, strdate.length() - 6))) {
               logger.debug("General time zone with offset, no change ");
            } else {
               String newEnd = dateEnd.substring(0, 3) + dateEnd.substring(4);
               strdate = strdate.substring(0, strdate.length() - 6) + newEnd;
            }
         }
      }

      for (int i = 0; i < dateFormats.length; i++) {
         try {
            result = dateFormats[i].parse(strdate);
            break;
         } catch (ParseException var5) {
            logger.debug("parsing " + strdate + " [" + dateFormats[i].toPattern() + "] without success, trying again.");
         }
      }

      return result;
   }

   public static Date getDateOLD(String strdate) {
      Date result = null;

      try {
         result = dfA.parse(strdate);
      } catch (ParseException var9) {
         logger.warn("Error parsing date (A): " + var9.getMessage());

         try {
            result = dfB.parse(strdate);
         } catch (ParseException var8) {
            logger.warn("Error parsing date (B): " + var8.getMessage());

            try {
               result = dfC.parse(strdate);
               result = extractTimeZone(strdate, result);
            } catch (ParseException var7) {
               logger.warn("Error parsing date (C): " + var7.getMessage());

               try {
                  result = dfD.parse(strdate);
               } catch (ParseException var6) {
                  logger.warn("Error parsing date (D): " + var6.getMessage());
                  var6.printStackTrace();
               }
            }
         }
      }

      if (logger.isDebugEnabled()) {
         logger.debug("Parsing date '" + strdate + "' resulted in: " + result);
      }

      if (result == null) {
         logger.warn("No appropiate date could be extracted from " + strdate);
      }

      return result;
   }

   private static Date extractTimeZone(String strdate, Date thedate) {
      String tzSign = strdate.substring(strdate.length() - 6, strdate.length() - 5);
      String tzHour = strdate.substring(strdate.length() - 5, strdate.length() - 3);
      String tzMin = strdate.substring(strdate.length() - 2);
      if (tzSign.equals("-") || tzSign.equals("+")) {
         int h = Integer.parseInt(tzHour);
         int m = Integer.parseInt(tzMin);
         if (tzSign.equals("+")) {
            h = -1 * h;
            m = -1 * m;
         }

         Calendar cal = Calendar.getInstance();
         cal.setTime(thedate);
         cal.add(11, h);
         cal.add(12, m);
         cal.add(14, localTimeDiff(cal.getTimeZone(), thedate));
         thedate = cal.getTime();
      }

      return thedate;
   }

   private static int localTimeDiff(TimeZone tz, Date date) {
      if (tz.inDaylightTime(date)) {
         int dstSavings = 0;
         if (tz.useDaylightTime()) {
            dstSavings = 3600000;
         }

         return tz.getRawOffset() + dstSavings;
      } else {
         return tz.getRawOffset();
      }
   }

   public static String formatDate(Date aDate) {
      return dfA.format(aDate);
   }

   public static String unEscape(String s) {
      String value = s.replaceAll("&lt;", "<");
      value = value.replaceAll("&gt;", ">");
      value = value.replaceAll("&amp;", "&");
      value = value.replaceAll("&quot;", "\"");
      return value.replaceAll("&apos;", "'");
   }

   // $VF: synthetic method
   static Class class$(String x0) {
      try {
         return Class.forName(x0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }

   static {
      String[] possibleDateFormats = new String[]{
         "EEE, dd MMM yyyy HH:mm:ss z",
         "yyyy-MM-dd'T'HH:mm:ssZ",
         "yyyy-MM-dd'T'HH:mm:sszzzz",
         "yyyy-MM-dd'T'HH:mm:ss z",
         "yyyy-MM-dd'T'HH:mm:ssz",
         "yyyy-MM-dd'T'HH:mm:ss",
         "yyyy-MM-dd'T'HHmmss.SSSz",
         "yyyy-MM-dd'T'HH:mm:ss",
         "yyyy-MM-dd"
      };
      dateFormats = new SimpleDateFormat[possibleDateFormats.length];
      TimeZone gmtTZ = TimeZone.getTimeZone("GMT");

      for (int i = 0; i < possibleDateFormats.length; i++) {
         dateFormats[i] = new SimpleDateFormat(possibleDateFormats[i], Locale.ENGLISH);
         dateFormats[i].setTimeZone(gmtTZ);
      }

      dfA = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.ENGLISH);
      dfB = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ");
      dfC = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");
      dfD = new SimpleDateFormat("yyyy-MM-dd");
   }
}
