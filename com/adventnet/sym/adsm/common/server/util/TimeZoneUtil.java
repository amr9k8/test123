package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

public class TimeZoneUtil {
   public static HashMap getCustomDateFormat(Long loggedOnUserId) {
      return getCustomDateFormat(loggedOnUserId, null, null);
   }

   public static HashMap getCustomDateFormat(Long loggedOnUserId, HttpServletRequest request) {
      return getCustomDateFormat(loggedOnUserId, request, null);
   }

   public static HashMap getCustomDateFormat(Long loggedOnUserId, HttpServletRequest request, Locale locale) {
      SimpleDateFormat simpleDateFormat = null;
      HashMap customDateFormatMap = new HashMap();

      try {
         String[] userPersonalProps = new String[]{"TIME_ZONE", "TIME_FORMAT", "DATE_FORMAT"};
         Hashtable hash = UserUtil.getUserPersonal(loggedOnUserId, userPersonalProps);
         Locale userLocale = locale != null ? locale : (request != null ? ResourceBundleMgr.getInstance().getClientLocale(request) : Locale.getDefault());
         String dateFormat = (String)hash.get("DATE_FORMAT");
         String timeFormat = (String)hash.get("TIME_FORMAT");
         TimeZone timeZone = TimeZone.getTimeZone((String)hash.get("TIME_ZONE"));
         if (dateFormat != null && timeFormat != null) {
            String simpleDateTimeFmt = dateFormat + " " + timeFormat;
            simpleDateFormat = new SimpleDateFormat(simpleDateTimeFmt, userLocale);
         } else {
            simpleDateFormat = new SimpleDateFormat();
         }

         simpleDateFormat.setTimeZone(timeZone);
         customDateFormatMap.put("simpleDateFormat", simpleDateFormat);
         customDateFormatMap.put("timeFormat", timeFormat);
         customDateFormatMap.put("dateFormat", dateFormat);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return customDateFormatMap;
   }

   public static HashMap getCustomDateFormat(HttpServletRequest request) {
      SimpleDateFormat tzDateFmt = null;
      HashMap customDateFormatMap = null;
      if (request != null) {
         HttpSession session = request.getSession();
         customDateFormatMap = (HashMap)session.getAttribute("CUSTOM_DATE_FORMAT");
         if (customDateFormatMap != null) {
            tzDateFmt = (SimpleDateFormat)customDateFormatMap.get("simpleDateFormat");
         }
      }

      if (tzDateFmt == null) {
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnUserId = cred != null ? cred.getLoginId() : 1L;
         return getCustomDateFormat(loggedOnUserId);
      } else {
         return customDateFormatMap;
      }
   }

   public static Hashtable getSystemTimeZone() {
      Hashtable hash = new Hashtable();
      hash.put("TIME_ZONE", TimeZone.getDefault().getID());
      return hash;
   }

   public static Properties getAvailableTimeZones(HttpServletRequest request) {
      Properties timeZoneProps = new Properties();
      ArrayList timeZoneList = new ArrayList();
      ArrayList timeZoneDisplayNameList = new ArrayList();
      Date date = new Date();
      List<TimeZone> timeZoneIDsList = new ArrayList<>();
      String[] TimeZoneIds = TimeZone.getAvailableIDs();

      for (String timeZone : TimeZoneIds) {
         timeZoneIDsList.add(TimeZone.getTimeZone(timeZone));
      }

      Collections.sort(timeZoneIDsList, new Comparator<TimeZone>() {
         public int compare(TimeZone s1, TimeZone s2) {
            return s1.getRawOffset() - s2.getRawOffset();
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         public int compare(Object var1, Object var2) {
            return this.compare((TimeZone)var1, (TimeZone)var2);
         }
      });
      Locale locale = ResourceBundleMgr.getInstance().getClientLocale(request);

      for (TimeZone tz : timeZoneIDsList) {
         long hours = TimeUnit.MILLISECONDS.toHours(tz.getRawOffset());
         long minutes = TimeUnit.MILLISECONDS.toMinutes(tz.getRawOffset()) - TimeUnit.HOURS.toMinutes(hours);
         minutes = Math.abs(minutes);
         String timeZoneValue = "";
         String tzName = tz.getDisplayName(tz.inDaylightTime(date), 1, locale);
         if (hours > 0L) {
            timeZoneValue = String.format("(GMT +%d:%02d) %s", hours, minutes, tzName + "(" + tz.getID() + ")");
         } else if (hours < 0L) {
            timeZoneValue = String.format("(GMT %d:%02d) %s", hours, minutes, tzName + "(" + tz.getID() + ")");
         } else {
            timeZoneValue = String.format("(GMT 00:00) %s", tz.getID() + "(" + tz.getID() + ")");
         }

         timeZoneDisplayNameList.add(timeZoneValue);
         timeZoneList.add(tz.getID());
      }

      timeZoneProps.put("TIME_ZONE_ID_LIST", timeZoneList);
      timeZoneProps.put("TIMe_ZONE_DISP_LIST", timeZoneDisplayNameList);
      return timeZoneProps;
   }

   public static String getTimeInCustomFormat(Long value, HttpServletRequest request) {
      HashMap customDateFormatMap = getCustomDateFormat(request);
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      return getTimeInCustomFormat(value, customDateFormatMap, rb);
   }

   public static String getTimeInCustomFormat(Long value, HashMap customDateFormatMap, AdventNetResourceBundle rb) {
      SimpleDateFormat simpleDateFormat = (SimpleDateFormat)customDateFormatMap.get("simpleDateFormat");
      String timeFormat = (String)customDateFormatMap.get("timeFormat");
      long time = value;
      long currTime = System.currentTimeMillis();
      DateFormat df = SimpleDateFormat.getDateInstance();
      Date date = new Date(time);
      String formattedDate = df.format(date);
      Date currentdate = new Date(currTime);
      String formattedCurrentDate = df.format(currentdate);
      SimpleDateFormat sdf = new SimpleDateFormat(timeFormat);
      sdf.setTimeZone(simpleDateFormat.getTimeZone());
      if (formattedDate.equals(formattedCurrentDate)) {
         return rb.getString("adssp.reports.adreport.status.today") + " " + sdf.format(date);
      } else {
         currTime -= 86400000L;
         currentdate = new Date(currTime);
         formattedCurrentDate = df.format(currentdate);
         return formattedDate.equals(formattedCurrentDate)
            ? rb.getString("adssp.reports.adreport.status.yesterday") + " " + sdf.format(date)
            : simpleDateFormat.format(date);
      }
   }

   public static Date getCurrentDate() {
      return new Date();
   }

   public static String getDate(String format, Date date, int noDaysAfter) {
      DateFormat formatter = new SimpleDateFormat(format);
      Calendar cal = Calendar.getInstance();
      cal.setTime(date);
      cal.add(5, noDaysAfter);
      return formatter.format(cal.getTime());
   }

   public static Date getDate(Date date, int noDaysAfter) {
      Calendar cal = Calendar.getInstance();
      cal.setTime(date);
      cal.add(5, noDaysAfter);
      return cal.getTime();
   }

   public static Long getDateInMillis(Date date, int noDaysAfter) {
      Calendar cal = Calendar.getInstance();
      cal.setTime(date);
      cal.add(5, noDaysAfter);
      return cal.getTimeInMillis();
   }

   public static Long getDateInMillis(Long dateInMillis, int noDaysAfter) {
      Calendar cal = Calendar.getInstance();
      cal.setTimeInMillis(dateInMillis);
      cal.add(5, noDaysAfter);
      return cal.getTimeInMillis();
   }

   public static int dateCompare(String date1, String date2, String format) {
      try {
         DateFormat formatter = new SimpleDateFormat(format);
         Date dateObj1 = formatter.parse(date1);
         Date dateObj2 = formatter.parse(date2);
         return dateObj1.compareTo(dateObj2);
      } catch (Exception var6) {
         var6.printStackTrace();
         return 0;
      }
   }

   public static int dateCompare(Long date1, Long date2) {
      try {
         Calendar calendar1 = Calendar.getInstance();
         calendar1.setTimeInMillis(date1);
         Calendar calendar2 = Calendar.getInstance();
         calendar2.setTimeInMillis(date2);
         return calendar1.compareTo(calendar2);
      } catch (Exception var4) {
         var4.printStackTrace();
         return -1;
      }
   }

   public static String getPresentDateTime(HttpServletRequest request, Long loginId) {
      Long value = System.currentTimeMillis();
      new HashMap();
      HashMap customDateFormatMap;
      if (loginId == null) {
         customDateFormatMap = getCustomDateFormat(request);
      } else {
         customDateFormatMap = getCustomDateFormat(loginId, request, ResourceBundleMgr.getInstance().getClientLocale(loginId, request));
      }

      return getPresentDateTime(value, customDateFormatMap);
   }

   public static Long getRemainingTimeToday() {
      Long time = 0L;

      try {
         Calendar c = Calendar.getInstance();
         c.add(5, 1);
         c.set(11, 0);
         c.set(12, 0);
         c.set(13, 0);
         c.set(14, 0);
         time = c.getTimeInMillis() - System.currentTimeMillis();
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return time;
   }

   public static String getPresentDateTime(Long value, HashMap customDateFormatMap) {
      SimpleDateFormat simpleDateFormat = (SimpleDateFormat)customDateFormatMap.get("simpleDateFormat");
      String timeFormat = (String)customDateFormatMap.get("timeFormat");
      long time = value;
      DateFormat df = SimpleDateFormat.getDateInstance();
      Date date = new Date(time);
      String formattedDate = df.format(date);
      SimpleDateFormat sdf = new SimpleDateFormat(timeFormat);
      sdf.setTimeZone(simpleDateFormat.getTimeZone());
      return simpleDateFormat.format(date);
   }

   public static String getDateInCustomFormat(Long value, HttpServletRequest request) {
      HashMap customDateFormatMap = getCustomDateFormat(request);
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      return getDateInCustomFormat(value, customDateFormatMap, rb);
   }

   public static String getDateInCustomFormat(Long value, HashMap customDateFormatMap, AdventNetResourceBundle rb) {
      SimpleDateFormat simpleDateFormat = (SimpleDateFormat)customDateFormatMap.get("simpleDateFormat");
      String dateFormat = (String)customDateFormatMap.get("dateFormat");
      long time = value;
      long currTime = System.currentTimeMillis();
      DateFormat df = SimpleDateFormat.getDateInstance();
      Date date = new Date(time);
      String formattedDate = df.format(date);
      Date currentdate = new Date(currTime);
      String formattedCurrentDate = df.format(currentdate);
      SimpleDateFormat sdf = new SimpleDateFormat(dateFormat);
      sdf.setTimeZone(simpleDateFormat.getTimeZone());
      if (formattedDate.equals(formattedCurrentDate)) {
         return rb.getString("adssp.reports.adreport.status.today");
      } else {
         currTime -= 86400000L;
         currentdate = new Date(currTime);
         formattedCurrentDate = df.format(currentdate);
         return formattedDate.equals(formattedCurrentDate) ? rb.getString("adssp.reports.adreport.status.yesterday") : sdf.format(date);
      }
   }
}
