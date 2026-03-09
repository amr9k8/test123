package com.adventnet.sym.adsm.common.server.reports.util;

import java.text.SimpleDateFormat;
import java.util.Date;

public class PasswordAgeUtil {
   public static String getNoOfDaysToExpire(Long expDateInMillis) {
      Long currentTimeInMillis = System.currentTimeMillis();
      Long millisToExpire = expDateInMillis - currentTimeInMillis;
      millisToExpire = millisToExpire / 1000L;
      String str = null;
      if (millisToExpire < 0L) {
         str = "adssp.reports.adreport.status.expired";
      } else {
         try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy/MM/dd");
            Date currentDate = sdf.parse(sdf.format(new Date(currentTimeInMillis)));
            Date expDate = sdf.parse(sdf.format(new Date(expDateInMillis)));
            if (currentDate.getYear() == expDate.getYear() && currentDate.getMonth() == expDate.getMonth() && currentDate.getDate() == expDate.getDate()) {
               str = "adssp.reports.adreport.status.expires_today";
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
}
