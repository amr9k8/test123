package com.adventnet.sym.adsm.common.webclient.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import javax.servlet.http.HttpServletRequest;

public class AuditTimeUtil {
   private static void setStartTimeOfDay(Calendar calInstance) {
      calInstance.set(11, calInstance.getMinimum(11));
      calInstance.set(12, calInstance.getMinimum(12));
      calInstance.set(13, calInstance.getMinimum(13));
      calInstance.set(14, calInstance.getMinimum(14));
   }

   private static void setEndTimeOfDay(Calendar calInstance) {
      calInstance.set(11, calInstance.getMaximum(11));
      calInstance.set(12, calInstance.getMaximum(12));
      calInstance.set(13, calInstance.getMaximum(13));
      calInstance.set(14, calInstance.getMaximum(14));
   }

   public static HashMap getAuditPeriod(HttpServletRequest request) {
      String period = request.getParameter("period");
      Calendar cal = Calendar.getInstance();
      long frmTime = 0L;
      long toTime = cal.getTime().getTime();
      String fromTimeStr = null;
      String toTimeStr = null;
      if (period == null) {
         period = "THIS_MONTH";
      }

      if (period.equals("TODAY")) {
         setStartTimeOfDay(cal);
         frmTime = cal.getTime().getTime();
      } else if (period.equals("YESTERDAY")) {
         cal.add(5, -1);
         setStartTimeOfDay(cal);
         frmTime = cal.getTime().getTime();
         setEndTimeOfDay(cal);
         toTime = cal.getTime().getTime();
      } else if (period.equals("LAST_MONTH")) {
         cal.add(2, -1);
         cal.set(5, 1);
         setStartTimeOfDay(cal);
         frmTime = cal.getTime().getTime();
         cal.set(5, cal.getMaximum(5));
         setEndTimeOfDay(cal);
         toTime = cal.getTime().getTime();
      } else if (period.equals("THIS_MONTH")) {
         cal.set(5, 1);
         setStartTimeOfDay(cal);
         frmTime = cal.getTime().getTime();
      } else if (period.equals("7_DAYS")) {
         cal.add(5, -7);
         setStartTimeOfDay(cal);
         frmTime = cal.getTime().getTime();
      } else if (period.equals("30_DAYS")) {
         cal.add(5, -30);
         setStartTimeOfDay(cal);
         frmTime = cal.getTime().getTime();
      } else {
         fromTimeStr = request.getParameter("fromTime");
         toTimeStr = request.getParameter("toTime");
         if (toTimeStr != null) {
            cal.setTimeInMillis(getLong(toTimeStr));
            setEndTimeOfDay(cal);
         }

         toTime = cal.getTime().getTime();
         if (fromTimeStr == null) {
            cal.set(5, 1);
            setStartTimeOfDay(cal);
            frmTime = cal.getTime().getTime();
         } else {
            frmTime = getLong(fromTimeStr);
         }
      }

      request.setAttribute("fromTime", fromTimeStr == null ? getDateString(frmTime) : fromTimeStr);
      request.setAttribute("toTime", toTimeStr == null ? getDateString(toTime) : toTimeStr);
      HashMap periodMap = new HashMap();
      periodMap.put("FROM_TIME", frmTime);
      periodMap.put("TO_TIME", toTime);
      return periodMap;
   }

   public static long getLong(String s) {
      try {
         SimpleDateFormat sdf = new SimpleDateFormat("dd MM yyyy");
         return sdf.parse(s).getTime();
      } catch (Exception var2) {
         var2.printStackTrace();
         return System.currentTimeMillis();
      }
   }

   public static String getDateString(long time) {
      try {
         SimpleDateFormat sdf = new SimpleDateFormat("dd MM yyyy");
         return sdf.format(new Date(time));
      } catch (Exception var3) {
         var3.printStackTrace();
         return null;
      }
   }
}
