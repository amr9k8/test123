package com.manageengine.adssp.server.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

public class TimeZoneUtil {
   public static SimpleDateFormat commonDateFormat = setFormatter();

   private static SimpleDateFormat setFormatter() {
      SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
      dateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
      return dateFormat;
   }

   public static JSONObject getCustomDateFormat(Long loggedOnUserId) {
      return getCustomDateFormat(loggedOnUserId, (Locale)null);
   }

   public static JSONObject getCustomDateFormat(JSONObject requestObject) {
      try {
         Locale locale = (Locale)requestObject.opt("LOCALE");
         Long loginId = requestObject.optLong("ADMP_SESSION_LOGIN_ID", 1L);
         return getCustomDateFormat(loginId, locale);
      } catch (Exception var3) {
         var3.printStackTrace();
         return null;
      }
   }

   public static JSONObject getCustomDateFormat(Long loggedOnUserId, JSONObject requestObject) {
      Locale locale = (Locale)requestObject.opt("LOCALE");
      return getCustomDateFormat(loggedOnUserId, locale);
   }

   public static JSONObject getCustomDateFormat(Long loggedOnUserId, Locale locale) {
      SimpleDateFormat simpleDateFormat = null;
      JSONObject customDateFormatMap = new JSONObject();

      try {
         String[] userPersonalProps = new String[]{"TIME_ZONE", "TIME_FORMAT", "DATE_FORMAT"};
         JSONObject hash = UserUtil.getUserPersonal(loggedOnUserId, userPersonalProps);
         Locale userLocale = locale != null ? locale : Locale.getDefault();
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
         customDateFormatMap.put("locale", locale);
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return customDateFormatMap;
   }

   public static String getTimeInCustomFormat(Long value, JSONObject requestObject) {
      JSONObject customDateFormatMap = getCustomDateFormat(requestObject);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      return getTimeInCustomFormat(value, customDateFormatMap, rb);
   }

   public static String getTimeInCustomFormat(Long value, Long loginId, Locale locale) {
      JSONObject customDateFormatMap = getCustomDateFormat(loginId, locale);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
      return getTimeInCustomFormat(value, customDateFormatMap, rb);
   }

   public static String getTimeInCustomFormat(Long value, Long loginId, Locale locale, Boolean isDateFormatMandatory) throws Exception {
      JSONObject customDateFormatMap = getCustomDateFormat(loginId, locale);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
      customDateFormatMap.put("IS_DATE_FORMAT_MANDATORY", isDateFormatMandatory);
      return getTimeInCustomFormat(value, customDateFormatMap, rb);
   }

   public static String getTimeInCustomFormat(Long value, JSONObject customDateFormatMap, ADSSPResourceBundle rb) {
      try {
         if (value == null) {
            return null;
         } else {
            SimpleDateFormat simpleDateFormat = (SimpleDateFormat)customDateFormatMap.get("simpleDateFormat");
            String timeFormat = (String)customDateFormatMap.get("timeFormat");
            long time = value;
            long currTime = System.currentTimeMillis();
            DateFormat df = SimpleDateFormat.getDateInstance();
            Date date = new Date(time);
            String formattedDate = df.format(date);
            Date currentdate = new Date(currTime);
            String formattedCurrentDate = df.format(currentdate);
            Locale currentLocale = customDateFormatMap.has("locale") && customDateFormatMap.get("locale") != null
               ? (Locale)customDateFormatMap.get("locale")
               : Locale.getDefault();
            SimpleDateFormat sdf = new SimpleDateFormat(timeFormat, currentLocale);
            sdf.setTimeZone(simpleDateFormat.getTimeZone());
            if (!customDateFormatMap.optBoolean("IS_DATE_FORMAT_MANDATORY")) {
               if (formattedDate.equals(formattedCurrentDate)) {
                  return rb.getString("adssp.reports.adreport.status.today") + " " + sdf.format(date);
               }

               currTime -= 86400000L;
               currentdate = new Date(currTime);
               formattedCurrentDate = df.format(currentdate);
               if (formattedDate.equals(formattedCurrentDate)) {
                  return rb.getString("adssp.reports.adreport.status.yesterday") + " " + sdf.format(date);
               }
            }

            return simpleDateFormat.format(date);
         }
      } catch (Exception var16) {
         var16.printStackTrace();
         return null;
      }
   }

   public static JSONObject getSystemTimeZone() {
      JSONObject hash = new JSONObject();

      try {
         hash.put("TIME_ZONE", TimeZone.getDefault().getID());
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return hash;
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

   public static Long getDateFromFileTime(Long fileTime) {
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

   public static String getPresentDateTime(JSONObject requestObject, Long loginId) {
      Long value = System.currentTimeMillis();
      new JSONObject();
      JSONObject customDateFormatMap;
      if (loginId == null) {
         customDateFormatMap = getCustomDateFormat(requestObject);
      } else {
         customDateFormatMap = getCustomDateFormat(loginId, requestObject);
      }

      return getPresentDateTime(value, customDateFormatMap);
   }

   public static String getPresentDateTime(Long value, JSONObject customDateFormatMap) {
      String formattedDate = "";

      try {
         SimpleDateFormat simpleDateFormat = (SimpleDateFormat)customDateFormatMap.get("simpleDateFormat");
         String timeFormat = (String)customDateFormatMap.get("timeFormat");
         long time = value;
         DateFormat df = SimpleDateFormat.getDateInstance();
         Date date = new Date(time);
         formattedDate = df.format(date);
         SimpleDateFormat sdf = new SimpleDateFormat(timeFormat);
         sdf.setTimeZone(simpleDateFormat.getTimeZone());
         formattedDate = simpleDateFormat.format(date);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return formattedDate;
   }

   public static Long getDateInMillis(Date date, int noDaysAfter) {
      Calendar cal = Calendar.getInstance();
      cal.setTime(date);
      cal.add(5, noDaysAfter);
      return cal.getTimeInMillis();
   }

   public static JSONArray getAvailableTimeZones(Locale locale) {
      JSONArray timeZoneArray = null;
      Date date = new Date();

      try {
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

            JSONObject timeZoneList = new JSONObject();
            timeZoneList.put("SERVER_VALUE", tz.getID());
            timeZoneList.put("CLIENT_VALUE", timeZoneValue);
            if (timeZoneArray == null) {
               timeZoneArray = new JSONArray();
            }

            timeZoneArray.put(timeZoneList);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return timeZoneArray;
   }

   public static String getDateInCustomFormat(Long value, JSONObject requestObject) {
      JSONObject customDateFormatMap = getCustomDateFormat(requestObject);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      return getDateInCustomFormat(value, customDateFormatMap, rb);
   }

   public static String getDateInCustomFormat(Long value, JSONObject customDateFormatMap, ADSSPResourceBundle rb) {
      try {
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
      } catch (Exception var15) {
         var15.printStackTrace();
         return null;
      }
   }

   public static Long getSystemTimeFromFileTime(Long fileTime) {
      Long systemTime = fileTime / 10000L;
      Calendar calendar = Calendar.getInstance();
      calendar.set(1600, 11, 31, 24, 0, 0);
      calendar.set(14, 0);
      calendar.setTimeZone(TimeZone.getTimeZone("GMT"));
      Long millis = calendar.getTimeInMillis();
      return systemTime + millis;
   }

   public static TimeZone getTimeZone(Long loginId) {
      Criteria c = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
      JSONObject columnsData = DBUtil.getColumnsValue("ADMPUsersPersonal", new String[]{"TIME_ZONE"}, c, PersistenceFactory.SSPPersistenceBean.Cached);
      String timeZone;
      if (columnsData != null && !StringUtil.isEmpty(columnsData.optString("TIME_ZONE"))) {
         timeZone = columnsData.optString("TIME_ZONE");
      } else {
         timeZone = TimeZone.getDefault().getID();
      }

      return TimeZone.getTimeZone(timeZone);
   }

   public static String getFormattedDate(Long loginId, Long time, String simpleDateTimeFmt) throws Exception {
      JSONObject personalizeSettings = PersonalizeHandler.getUserPersonalizedSettings(loginId);
      String dateFormat = personalizeSettings.optString("DATE_FORMAT", null);
      String timeFormat = personalizeSettings.optString("TIME_FORMAT", null);
      if (dateFormat != null && timeFormat != null) {
         simpleDateTimeFmt = dateFormat + " " + timeFormat;
      }

      SimpleDateFormat dateTimeFormat = new SimpleDateFormat(simpleDateTimeFmt);
      TimeZone timeZone = TimeZone.getTimeZone((String)personalizeSettings.get("TIME_ZONE"));
      dateTimeFormat.setTimeZone(timeZone);
      Date generatedOn = new Date(time);
      return dateTimeFormat.format(generatedOn);
   }

   public static JSONArray getWeeksBetweenTwoDates(LocalDate startDate, LocalDate endDate) {
      WeekFields weekFields = WeekFields.of(Locale.getDefault());
      int startWeekNumber = startDate.get(weekFields.weekOfWeekBasedYear());
      int endWeekNumber = endDate.get(weekFields.weekOfWeekBasedYear());
      int weekCount = endWeekNumber - startWeekNumber + 1;
      JSONArray weeksCountArray = new JSONArray();

      for (int i = 0; i < weekCount; i++) {
         weeksCountArray.put(startWeekNumber + i);
      }

      return weeksCountArray;
   }

   public static JSONArray getMonthsBetweenTwoDates(LocalDate startDate, LocalDate endDate) {
      Period period = Period.between(startDate, endDate);
      int monthsCount = period.getMonths();
      JSONArray monthsCountArray = new JSONArray();

      for (int i = 0; i <= monthsCount; i++) {
         LocalDate currentMonth = startDate.plusMonths(i);
         int month = currentMonth.getMonth().getValue() % 3;
         if (!monthsCountArray.toString().contains(String.valueOf(month))) {
            monthsCountArray.put(month);
         }
      }

      return monthsCountArray;
   }

   public static LocalDate convertDateToLocalDate(long date) {
      return new Date(date).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
   }

   public static long getDateLong(long dateLong) {
      try {
         return commonDateFormat.parse(getDate(dateLong)).getTime();
      } catch (Exception var3) {
         return 0L;
      }
   }

   public static long getTime(String fileDate) {
      long longDate = 0L;

      try {
         longDate = commonDateFormat.parse(fileDate).getTime();
      } catch (Exception var4) {
      }

      return longDate;
   }

   public static String getDate(long paramLong) {
      try {
         return commonDateFormat.format(new Date(paramLong));
      } catch (Exception var3) {
         return null;
      }
   }
}
