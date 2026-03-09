package com.manageengine.adssp.server.reports.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;
import org.json.JSONObject;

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

   public static void getAuditPeriod(JSONObject requestObject, JSONObject queryInputParamsJSON) throws Exception {
      Calendar cal = Calendar.getInstance();
      long frmTime = 0L;
      long toTime = cal.getTime().getTime();
      String fromTimeStr = requestObject.optString("FROM_TIME", null);
      String toTimeStr = requestObject.optString("TO_TIME", null);
      if (fromTimeStr != null && !"".equals(fromTimeStr) && toTimeStr != null && !"".equals(toTimeStr)) {
         Long toTimeLong = convertUTCToLocal(toTimeStr);
         Long fromTimeLong = convertUTCToLocal(fromTimeStr);
         if (toTimeLong == null) {
            cal.set(5, cal.getMaximum(5));
            setEndTimeOfDay(cal);
            toTime = cal.getTime().getTime();
         } else {
            toTime = toTimeLong;
         }

         if (fromTimeStr == null) {
            cal.set(5, 1);
            setStartTimeOfDay(cal);
            frmTime = cal.getTime().getTime();
         } else {
            frmTime = fromTimeLong;
         }
      } else {
         setEndTimeOfDay(cal);
         toTime = cal.getTime().getTime();
         cal.set(5, 1);
         setStartTimeOfDay(cal);
         frmTime = cal.getTime().getTime();
      }

      requestObject.put("FROM_TIME", getDateString(frmTime));
      requestObject.put("TO_TIME", getDateString(toTime));
      queryInputParamsJSON.put("FROM_TIME", frmTime);
      queryInputParamsJSON.put("TO_TIME", toTime);
   }

   public static long getLong(String s) {
      return getLong(s, "dd MM yyyy");
   }

   public static long getLong(String s, String format) {
      try {
         SimpleDateFormat sdf = new SimpleDateFormat(format);
         return sdf.parse(s).getTime();
      } catch (Exception var3) {
         var3.printStackTrace();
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

   public static Long convertUTCToLocal(String time) {
      SimpleDateFormat sdfmad = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
      Long longVal = null;

      try {
         SimpleDateFormat sdfgmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
         sdfgmt.setTimeZone(TimeZone.getTimeZone("UTC"));
         String inpt = sdfgmt.format(new Date(Long.parseLong(time)));
         String localZone = TimeZone.getDefault().getID();
         sdfmad.setTimeZone(TimeZone.getTimeZone(localZone));
         longVal = getLong(inpt, "yyyy-MM-dd HH:mm:ss");
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return longVal;
   }
}
