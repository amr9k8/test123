package com.manageengine.ads.fw.common.util;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class TimeUtil {
   private static final Logger LOGGER = Logger.getLogger(TimeUtil.class.getName());
   private static final String DATE_PATTERN = "yyyy-MM-dd HH:mm:ss";
   private static final String DATE_PATTERN_FROM_JSON = "yyyy-MM-dd HH:mm:ss.S";
   private static final SimpleDateFormat DATE_PATTERN_JSON_SDF = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.S");
   private static SimpleDateFormat sdf = null;
   private static String dateFormat = "MMM dd,yyyy hh:mm:ss a";
   private static String date = "MMM dd,yyyy";
   private static String time = "hh:mm:ss a";
   private static final Long DAY_IN_HUNDRED_NANO_SECONDS = 864000000000L;
   private static final Long HOUR_IN_HUNDRED_NANO_SECONDS = 36000000000L;
   private static final Long MINUTE_IN_HUNDRED_NANO_SECONDS = 600000000L;
   private static final Long HUNDRED_NANO_SECONDS = 10000000L;
   private static final Long DAY_IN_SECONDS = 86400L;
   private static final Long HOUR_IN_SECONDS = 3600L;
   private static final Long MINUTE_IN_SECONDS = 60L;
   public static String[] dateAndTimeKeys = new String[]{"day", "month", "year", "am_pm", "hour", "minute", "minute_with_space", "seconds", "milliseconds"};

   public static Long getSystemTime(Long fileTime) {
      Long systemTime = fileTime / 10000L;
      Calendar calendar = Calendar.getInstance();
      calendar.set(1601, 0, 1, 0, 0, 0);
      calendar.set(14, 0);
      calendar.setTimeZone(TimeZone.getTimeZone("GMT"));
      Long millis = calendar.getTimeInMillis();
      return systemTime + millis;
   }

   public static String getSimpleDateFormat(Date date) throws Exception {
      sdf = new SimpleDateFormat(dateFormat);
      return sdf.format(date);
   }

   public static Long convertDateAsMillisec(String date, String pattern) {
      Long millis = null;

      try {
         SimpleDateFormat sdf = new SimpleDateFormat(pattern);
         Date d = sdf.parse(date);
         millis = d.getTime();
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while converting date as milliseconds", (Throwable)var5);
      }

      return millis;
   }

   public static long getcurrentTimeInMilliSec() {
      Date date = new Date();
      return date.getTime();
   }

   public static boolean isGreaterThanLocalTime(Calendar calendar, int hour, int minute, int second) {
      return calendar.get(11) > hour
         || calendar.get(11) == hour && calendar.get(12) > minute
         || calendar.get(11) == hour && calendar.get(12) == minute && calendar.get(13) > second;
   }

   public static boolean isLesserThanLocalTime(Calendar calendar, int hour, int minute, int second) {
      return calendar.get(11) < hour
         || calendar.get(11) == hour && calendar.get(12) < minute
         || calendar.get(11) == hour && calendar.get(12) == minute && calendar.get(13) < second;
   }

   public static String getHour(Long minutes) throws Exception {
      sdf = new SimpleDateFormat(time);
      Date date = new Date();
      date.setHours(minutes.intValue() / 60);
      date.setMinutes(minutes.intValue() % 60);
      return sdf.format(date);
   }

   public static String getTimeZoneName(String timeZone, Locale locale) {
      String timeZoneName = "";

      try {
         TimeZone tz = TimeZone.getTimeZone(timeZone);
         timeZoneName = tz.getDisplayName(tz.inDaylightTime(new Date()), 1, locale);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting timezone name", (Throwable)var4);
      }

      return timeZoneName;
   }

   public static long generateParsedTime(Map<?, ?> map) {
      String timezone = (String)map.remove("timezone");
      timezone = timezone != null ? getTimeZoneString(timezone.trim()) : null;
      Calendar c = timezone != null ? Calendar.getInstance(TimeZone.getTimeZone(timezone)) : Calendar.getInstance();
      int size = dateAndTimeKeys.length;
      boolean ampmExists = false;

      for (int i = 0; i < size; i++) {
         String keyName = dateAndTimeKeys[i];
         String keyValue = (String)map.remove(keyName);
         if ("day".equals(keyName) && keyValue != null) {
            c.set(5, Integer.parseInt(keyValue));
         } else if ("month".equals(keyName) && keyValue != null) {
            c.set(2, getMonth(keyValue));
         } else if ("year".equals(keyName) && keyValue != null) {
            keyValue = keyValue.length() == 2 ? "20" + keyValue.trim() : keyValue.trim();
            c.set(1, Integer.parseInt(keyValue));
         } else if ("am_pm".equals(keyName) && keyValue != null) {
            ampmExists = true;
            c.set(9, "am".equalsIgnoreCase(keyValue.trim()) ? 0 : 1);
         } else if ("hour".equals(keyName) && keyValue != null) {
            keyValue = trimTrailingSemicolan(keyValue);
            int hour = Integer.parseInt(keyValue);
            hour = ampmExists && hour == 12 ? 0 : hour;
            c.set(ampmExists ? 10 : 11, hour);
         } else if (("minute".equals(keyName) || "minute_with_space".equals(keyName)) && keyValue != null) {
            c.set(12, Integer.parseInt(keyValue.trim()));
         } else if ("seconds".equals(keyName) && keyValue != null) {
            c.set(13, Integer.parseInt(keyValue.trim()));
         } else if ("milliseconds".equals(keyName) && keyValue != null) {
            c.set(14, Integer.parseInt(keyValue.trim()));
         }
      }

      return c.getTimeInMillis();
   }

   public static String trimTrailingSemicolan(String keyValue) {
      keyValue = keyValue.trim();
      LOGGER.log(Level.FINE, "TimeUtil.trimTrailingSemicolan() .... KeyValue is {0}", keyValue);
      int indexOfSemiColan = keyValue.indexOf(":");
      LOGGER.log(Level.FINE, "TimeUtil ... indexOfSemicolan is {0} length of keyValue is :::: {1} ", new Object[]{indexOfSemiColan, keyValue.length()});
      keyValue = indexOfSemiColan > 0 && keyValue.length() == indexOfSemiColan + 1 ? keyValue.substring(0, indexOfSemiColan) : keyValue;
      LOGGER.log(Level.FINE, "TimeUtil.trimTrailingSemicolan() .... KeyValue is {0}", keyValue);
      return keyValue;
   }

   public static int getMonth(String keyValue) {
      keyValue = keyValue.trim();
      int length = keyValue.length();
      if (Character.isDigit(keyValue.charAt(0))) {
         return Integer.parseInt(keyValue) - 1;
      } else {
         String monthPattern = length == 3 ? "MMM" : "MMMM";
         SimpleDateFormat simpleDateFormat = new SimpleDateFormat(monthPattern, Locale.ENGLISH);

         try {
            Date date = simpleDateFormat.parse(keyValue);
            Calendar calendar = Calendar.getInstance();
            calendar.setTime(date);
            return calendar.get(2);
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Exception while getting Month value", (Throwable)var6);
            return 0;
         }
      }
   }

   public static String getTimeZoneString(String timeZone) {
      char firstChar = timeZone.charAt(0);
      return !Character.isLetter(firstChar) ? "GMT" + timeZone : timeZone;
   }

   public static void handleDateTime(String datePattern, Hashtable attributeList) {
      long start = System.currentTimeMillis();
      String timezone = (String)attributeList.remove("timezone");
      timezone = timezone != null ? getTimeZoneString(timezone.trim()) : timezone;
      Calendar c = timezone != null ? Calendar.getInstance(TimeZone.getTimeZone(timezone)) : Calendar.getInstance();
      int size = dateAndTimeKeys.length;
      boolean ampmExists = false;

      for (int i = 0; i < size; i++) {
         String keyName = dateAndTimeKeys[i];
         String keyValue = (String)attributeList.remove(keyName);
         if ("day".equals(keyName) && keyValue != null) {
            c.set(5, Integer.parseInt(keyValue));
         } else if ("month".equals(keyName) && keyValue != null) {
            c.set(2, getMonth(keyValue));
         } else if ("year".equals(keyName) && keyValue != null) {
            keyValue = keyValue.length() == 2 ? "20" + keyValue.trim() : keyValue.trim();
            c.set(1, Integer.parseInt(keyValue));
         } else if ("am_pm".equals(keyName) && keyValue != null) {
            ampmExists = true;
            c.set(9, "am".equalsIgnoreCase(keyValue.trim()) ? 0 : 1);
         } else if ("hour".equals(keyName) && keyValue != null) {
            keyValue = trimTrailingSemicolan(keyValue);
            int hour = Integer.parseInt(keyValue);
            hour = ampmExists && hour == 12 ? 0 : hour;
            c.set(ampmExists ? 10 : 11, hour);
         } else if (("minute".equals(keyName) || "minute_with_space".equals(keyName)) && keyValue != null) {
            c.set(12, Integer.parseInt(keyValue.trim()));
         } else if ("seconds".equals(keyName) && keyValue != null) {
            c.set(13, Integer.parseInt(keyValue.trim()));
         } else if ("milliseconds".equals(keyName) && keyValue != null) {
            c.set(14, Integer.parseInt(keyValue.trim()));
         }
      }

      SimpleDateFormat sdf = new SimpleDateFormat(datePattern);
      String formattedTime = sdf.format(c.getTime());
      attributeList.put("TIME", formattedTime);
      LOGGER.log(Level.FINER, " Formatted Date Time is :::::::::::: {0}", formattedTime);
      long end = System.currentTimeMillis();
      attributeList.remove("date");
      attributeList.remove("time");
      LOGGER.log(Level.FINE, "TimeTaken to convert is ::::::::::: {0}", end - start);
   }

   static void formatDateTime(Hashtable data) {
      try {
         String dateTimeString = (String)data.get("TIME");
         String pattern = (String)data.remove("DATE_TIME_PATTERN");
         SimpleDateFormat df = new SimpleDateFormat(pattern);
         Date d = df.parse(dateTimeString);
         df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
         String formattedTime = df.format(d);
         data.put("TIME", formattedTime);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while formatting date & time", (Throwable)var6);
      }
   }

   private static int getWeekDay(String keyValue) {
      if (Character.isDigit(keyValue.charAt(0))) {
         return Integer.parseInt(keyValue);
      } else {
         int dayOfWeek = -1;
         String dayPattern = keyValue.length() == 3 ? "EEE" : "EEEE";
         SimpleDateFormat simpleDateFormat = new SimpleDateFormat(dayPattern, Locale.ENGLISH);

         try {
            Date date = simpleDateFormat.parse(keyValue);
            Calendar calendar = Calendar.getInstance();
            calendar.setTime(date);
            dayOfWeek = calendar.get(2);
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Exception while getting weekDay value", (Throwable)var6);
         }

         return dayOfWeek;
      }
   }

   public static JSONArray getDateTimeFormats() throws Exception {
      JSONArray dateTimeSettings = new JSONArray();

      try {
         DataObject dO = CommonUtil.getCachedPersistence().get("ADSDateTimeFormat", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSDateTimeFormat");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               JSONObject formatList = new JSONObject();
               formatList.put("UNIQUE_ID", row.get("UNIQUE_ID"));
               formatList.put("SERVER_VALUE", row.get("SERVER_VALUE"));
               formatList.put("CLIENT_VALUE", row.get("SERVER_VALUE"));
               dateTimeSettings.put(formatList);
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting Date and Time formats", (Throwable)var5);
      }

      return dateTimeSettings;
   }

   public static JSONArray getAvailableTimeZones(Locale locale) {
      JSONArray timeZoneArray = new JSONArray();
      Date date = new Date();
      String[] TimeZoneIds = TimeZone.getAvailableIDs();

      try {
         for (int i = 0; i < TimeZoneIds.length; i++) {
            JSONObject timeZoneList = new JSONObject();
            TimeZone tz = TimeZone.getTimeZone(TimeZoneIds[i]);
            String tzName = tz.getDisplayName(tz.inDaylightTime(date), 1, locale);
            int rawOffset = tz.getRawOffset();
            int hour = rawOffset / 3600000;
            int minute = Math.abs(rawOffset / 60000) % 60;
            timeZoneList.put("SERVER_VALUE", TimeZoneIds[i]);
            timeZoneList.put("CLIENT_VALUE", "(GMT" + hour + ":" + minute + ") " + tzName + "(" + TimeZoneIds[i] + ")");
            timeZoneArray.put(timeZoneList);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception while getting available timezones", (Throwable)var11);
      }

      return timeZoneArray;
   }

   public static String convertToTimeZone(String timeZoneID, Date date) {
      DateFormat sdf = new SimpleDateFormat(dateFormat);
      sdf.setTimeZone(TimeZone.getTimeZone(timeZoneID));
      return sdf.format(date);
   }

   public static String convertToTimeZone(String timeZoneID, Date date, JSONObject dateTimeFormat) {
      try {
         DateFormat sdf = new SimpleDateFormat(dateTimeFormat.optString("TIME_FORMAT", null), I18NUtil.getDefaultLocale());
         sdf.setTimeZone(TimeZone.getTimeZone(timeZoneID));
         return sdf.format(date);
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "Exception while converting timezone from zoneid and date time ", (Throwable)var4);
         return convertToTimeZone(timeZoneID, date);
      }
   }

   public static String convertToTimeZone(Date date) {
      return convertToTimeZone(date, null);
   }

   public static String convertToTimeZone(Date date, Locale locale) {
      try {
         JSONObject configuredSettings = getConfiguredSettings();
         String dateFormat = configuredSettings.optString("DATE_TIME_FORMAT", null);
         String timeZoneID = configuredSettings.optString("TIME_ZONE", null);
         if (locale != null) {
            dateFormat = getLocaleBasedDateFormat(dateFormat, locale);
         }

         DateFormat sdf = new SimpleDateFormat(dateFormat, I18NUtil.getDefaultLocale());
         sdf.setTimeZone(TimeZone.getTimeZone(timeZoneID));
         return sdf.format(date);
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "Unable to convert to timezone. ", (Throwable)var6);
         return null;
      }
   }

   public static String convertToTimeZone(String timeZoneID, Date date, Locale locale) {
      DateFormat sdf = new SimpleDateFormat(dateFormat, locale);
      sdf.setTimeZone(TimeZone.getTimeZone(timeZoneID));
      return sdf.format(date);
   }

   public static String getConfiguredTimeZone() {
      Credential cred = AuthUtil.getUserCredential();
      Long loggedOnUserId = cred != null ? cred.getLoginId() : 1L;
      JSONObject settings = PersonalizeUtil.getPersonalizeSettings(loggedOnUserId);
      String timeZoneID = TimeZone.getDefault().getID();

      try {
         if (settings != null) {
            timeZoneID = settings.optString("TIME_ZONE", null);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "Exception while getting configured timezone", (Throwable)var5);
      }

      return timeZoneID;
   }

   public static int dateCompare(Long date1, Long date2) {
      try {
         Calendar calendar1 = Calendar.getInstance();
         calendar1.setTimeInMillis(date1);
         Calendar calendar2 = Calendar.getInstance();
         calendar2.setTimeInMillis(date2);
         return calendar1.compareTo(calendar2);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred during date comparison", (Throwable)var4);
         return -1;
      }
   }

   public static Long getFileTimeFromSystemTime(Long systemTime) {
      Calendar calendar = Calendar.getInstance();
      calendar.set(1600, 11, 31, 0, 0, 0);
      calendar.set(14, 0);
      calendar.setTimeZone(TimeZone.getTimeZone("GMT"));
      Long millis = calendar.getTimeInMillis();
      return (systemTime - millis) * 10000L;
   }

   public static Long getTimeForPwdProp(Long fileTime) {
      Long systemTime = fileTime / 10000L;
      Calendar calendar = Calendar.getInstance();
      calendar.set(1601, 0, 1, 0, 0, 0);
      calendar.set(14, 0);
      calendar.setTimeZone(TimeZone.getTimeZone("GMT"));
      Long millis = calendar.getTimeInMillis();
      return systemTime + millis;
   }

   public static Date formatDate(Long value) {
      long time = value;
      Date date = new Date(value);
      String formattedDate = DATE_PATTERN_JSON_SDF.format(date);
      return date;
   }

   public static JSONObject getConfiguredSettings() {
      Credential cred = AuthUtil.getUserCredential();
      Long loggedOnUserId = cred != null ? cred.getLoginId() : 1L;
      return PersonalizeUtil.getPersonalizeSettings(loggedOnUserId);
   }

   public static Date atEndOfDay(Date date) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTime(date);
      calendar.set(11, 23);
      calendar.set(12, 59);
      calendar.set(13, 59);
      calendar.set(14, 999);
      return calendar.getTime();
   }

   public static Date atStartOfDay(Date date) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTime(date);
      calendar.set(11, 0);
      calendar.set(12, 0);
      calendar.set(13, 0);
      calendar.set(14, 0);
      return calendar.getTime();
   }

   public static long getTodayEpoch() {
      Calendar c = new GregorianCalendar();
      c.set(11, 0);
      c.set(12, 0);
      c.set(13, 0);
      c.set(14, 0);
      c.setTimeZone(TimeZone.getDefault());
      return c.getTime().getTime();
   }

   public static long getDaysDifference(Long startDate) {
      return getDaysDifference(startDate, System.currentTimeMillis());
   }

   public static long getDaysDifference(Long startDate, Long endDate) {
      return (endDate - startDate) / 86400000L;
   }

   public static String getMillisAsDateString(long millis, String datePattern, TimeZone timeZoneObj) {
      Date dt = new Date(millis);
      DateFormat df = new SimpleDateFormat(datePattern);
      if (timeZoneObj != null) {
         df.setTimeZone(timeZoneObj);
      }

      return df.format(dt);
   }

   public static String getMillisAsDateString(long millis, String datePattern, String... timeZoneArgs) {
      String timeZone = timeZoneArgs.length > 0 ? timeZoneArgs[0] : TimeZone.getDefault().getID();
      Date dt = new Date(millis);
      DateFormat df = new SimpleDateFormat(datePattern);
      df.setTimeZone(TimeZone.getTimeZone(timeZone));
      return df.format(dt);
   }

   public static String getLocaleBasedDateFormat(String dateFormat, Locale locale) {
      return locale.getLanguage().contains("ja") && dateFormat.contains("MMM") && !dateFormat.contains("MMMM") ? dateFormat.replace("MMM", "MMMM") : dateFormat;
   }

   public static SimpleDateFormat getLocaleDateFormatter(String dateFormat, Locale locale) {
      return new SimpleDateFormat(getLocaleBasedDateFormat(dateFormat, locale), locale);
   }

   public static SimpleDateFormat getUserLocaleDateFormatter(String dateFormat) {
      return getLocaleDateFormatter(dateFormat, I18NUtil.getDefaultLocale());
   }

   public static String getMillisAsUserLocaleDateString(long ms, String dateFormat, String timeZone) {
      return getMillisAsUserLocaleDateString(ms, dateFormat, TimeZone.getTimeZone(timeZone));
   }

   public static String getMillisAsUserLocaleDateString(long ms, String dateFormat, TimeZone timeZone) {
      Date date = new Date(ms);
      DateFormat formatter = getUserLocaleDateFormatter(dateFormat);
      formatter.setTimeZone(timeZone);
      return formatter.format(date);
   }

   public static String convertEpochToDate(String format, Long time) {
      return new SimpleDateFormat(format).format(new Date(time));
   }

   public static String getRFC2822FormattedDateTimeString() throws Exception {
      Date date = new Date();
      SimpleDateFormat rfc2822DateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH);
      rfc2822DateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
      return rfc2822DateFormat.format(date);
   }

   public static String getFormattedDateStringForCurrentUser(Long timeInMillis, String defaultFormat) {
      long userId = UserHandler.getUserId();
      JSONObject userDateTimeFormat = PersonalizeUtil.getDateTimeFormat(userId);
      SimpleDateFormat dateFormat = getUserLocaleDateFormatter(userDateTimeFormat.optString("TIME_FORMAT", defaultFormat));
      if (userDateTimeFormat.has("TIMEZONE")) {
         dateFormat.setTimeZone(TimeZone.getTimeZone(userDateTimeFormat.getString("TIMEZONE")));
      }

      return dateFormat.format(new Date(timeInMillis));
   }
}
