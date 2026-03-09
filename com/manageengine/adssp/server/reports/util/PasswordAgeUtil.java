package com.manageengine.adssp.server.reports.util;

import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.TimeZone;

public class PasswordAgeUtil {
   public static final String EXPIRED = "-1";
   public static final String EXPIRES_TODAY = "0";
   public static final String EXPIRES_TODAY_TEXT = "adssp.reports.adreport.status.expires_today";
   public static final String EXPIRED_TEXT = "adssp.reports.adreport.status.expired";

   public static String getNoOfDaysToExpire(Long expDateInMillis) {
      Long currentTimeInMillis = System.currentTimeMillis();
      Long millisToExpire = expDateInMillis - currentTimeInMillis;
      millisToExpire = millisToExpire / 1000L;
      String str = null;
      if (millisToExpire < 0L) {
         str = "-1";
      } else {
         try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy/MM/dd");
            Date currentDate = sdf.parse(sdf.format(new Date(currentTimeInMillis)));
            Date expDate = sdf.parse(sdf.format(new Date(expDateInMillis)));
            if (currentDate.getYear() == expDate.getYear() && currentDate.getMonth() == expDate.getMonth() && currentDate.getDate() == expDate.getDate()) {
               str = "0";
            } else {
               long diffInMillis = expDate.getTime() - currentDate.getTime();
               long daysToExpire = diffInMillis / 86400000L;
               str = String.valueOf(daysToExpire);
            }
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }

      return str;
   }

   public static Long getTimeForPwdProp(Long fileTime) {
      Long systemTime = fileTime / 10000L;
      Calendar calendar = Calendar.getInstance();
      if (ADSSPPersUtil.isThaiCalendarEnabled()) {
         calendar.set(2144, 0, 1, 0, 0, 0);
      } else {
         calendar.set(1601, 0, 1, 0, 0, 0);
      }

      calendar.set(14, 0);
      calendar.setTimeZone(TimeZone.getTimeZone("GMT"));
      Long millis = calendar.getTimeInMillis();
      return systemTime + millis;
   }

   public static long getNoOfDays(Long longObj) {
      longObj = getTimeForPwdProp(longObj);
      Calendar currDate = Calendar.getInstance();
      currDate.setTimeInMillis(System.currentTimeMillis());
      Calendar laterDate = new GregorianCalendar();
      laterDate.set(currDate.get(1), currDate.get(2), currDate.get(5), 0, 0, 0);
      Calendar setDate = Calendar.getInstance();
      setDate.setTimeInMillis(longObj);
      Calendar earlierDate = new GregorianCalendar();
      earlierDate.set(setDate.get(1), setDate.get(2), setDate.get(5), 0, 0, 0);
      long duration = laterDate.getTimeInMillis() - earlierDate.getTimeInMillis();
      return (duration + 3600000L) / 86400000L;
   }
}
