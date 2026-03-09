package com.manageengine.ads.fw.common.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.table.request.handler.data.RequestDataHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.Locale;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class PersonalizeUtil {
   public static final String DEFAULT_DATE_TIME_FORMAT = "yyyy/MM/dd HH:mm:ss";
   public static final String DEFAULT_TIME_FORMAT = "HH:mm:ss";
   public static final String DEFAULT_DATE_FORMAT = "yyyy/MM/dd";
   public static final String DEFAULT_TIME_ZONE = TimeZone.getDefault().getID();
   private static final Logger LOGGER = Logger.getLogger(PersonalizeUtil.class.getName());

   public static JSONObject getDefaultSettings() {
      JSONObject personalizeSettings = new JSONObject();

      try {
         DataObject dO = DBHandler.getPersistenceObject().get("ADSSystemDefaults", (Criteria)null);
         if (dO.isEmpty()) {
            personalizeSettings.put("TIME_ZONE", DEFAULT_TIME_ZONE);
            personalizeSettings.put("DATE_TIME_FORMAT", "yyyy/MM/dd HH:mm:ss");
         } else {
            Row row = dO.getFirstRow("ADSSystemDefaults");

            for (String col : row.getColumns()) {
               if (row.get(col) != null) {
                  personalizeSettings.put(col, row.get(col));
               }
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting default settings", (Throwable)var6);
      }

      return personalizeSettings;
   }

   public static JSONObject getPersonalizeSettings(Long userId) {
      JSONObject personalizeSettings = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSPersonalizeSettings", "USER_ID"), userId, 0);
         DataObject dO = DBHandler.getPersistenceObject().get("ADSPersonalizeSettings", c);
         if (!dO.isEmpty()) {
            Row row = dO.getFirstRow("ADSPersonalizeSettings");

            for (String col : row.getColumns()) {
               if (row.get(col) != null) {
                  personalizeSettings.put(col, row.get(col));
               }
            }
         } else {
            personalizeSettings = getDefaultSettings();
         }

         if (!personalizeSettings.has("TIME_ZONE")) {
            personalizeSettings.put("TIME_ZONE", DEFAULT_TIME_ZONE);
            personalizeSettings.put("TIME_ZONE_OFFSET", TimeZone.getTimeZone(DEFAULT_TIME_ZONE).getRawOffset());
         }

         if (!personalizeSettings.has("DATE_TIME_FORMAT")) {
            personalizeSettings.put("DATE_TIME_FORMAT", "yyyy/MM/dd HH:mm:ss");
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting personalized settings", (Throwable)var8);
      }

      return personalizeSettings;
   }

   public static void addOrUpdatePersonalizeSettings(JSONObject attributes) {
      try {
         if (!attributes.isEmpty()) {
            long userId = UserHandler.getUserId();
            DataObject dataObject = DBUtil.getDataObject("ADSPersonalizeSettings", "USER_ID", userId);
            Row row = dataObject.isEmpty() ? new Row("ADSPersonalizeSettings") : dataObject.getFirstRow("ADSPersonalizeSettings");
            JSONObject adsJSON = JSONUtil.rowToJSON(row);
            if (!attributes.has("DATE_TIME_FORMAT")) {
               String dateFormat = attributes.optString("DATE_FORMAT", adsJSON.optString("DATE_FORMAT", "yyyy/MM/dd"));
               String timeFormat = attributes.optString("TIME_FORMAT", adsJSON.optString("TIME_FORMAT", "HH:mm:ss"));
               String dateTimeFormat = dateFormat + " " + timeFormat;
               attributes.put("DATE_TIME_FORMAT", dateTimeFormat);
            }

            Iterator<String> keys = attributes.keys();

            while (keys.hasNext()) {
               String key = keys.next();
               row.set(key, attributes.optString(key, null));
            }

            row.set("USER_ID", userId);
            if (dataObject.isEmpty()) {
               DBUtil.addRow("ADSPersonalizeSettings", JSONUtil.rowToJSON(row));
            } else {
               DBUtil.updateRow(
                  "ADSPersonalizeSettings", new Criteria(Column.getColumn("ADSPersonalizeSettings", "USER_ID"), userId, 0), JSONUtil.rowToJSON(row)
               );
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Error while adding/updating Personalize Settings:: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static JSONObject getDateTimeFormat(HttpServletRequest request) {
      if (UserHandler.getUserId().toString() != null) {
         long userID = UserHandler.getUserId();
         return getDateTimeFormat(userID, request);
      } else {
         return null;
      }
   }

   public static JSONObject getDateTimeFormat(Long userId, HttpServletRequest request, String defaultTimeZone) {
      return getDateTimeFormat(userId, request.getLocale(), defaultTimeZone);
   }

   public static JSONObject getDateTimeFormat(Long userId, HttpServletRequest request) {
      return getDateTimeFormat(userId, request.getLocale(), null);
   }

   public static JSONObject getDateTimeFormat(Long userId, Locale locale) {
      return getDateTimeFormat(userId, locale, null);
   }

   public static JSONObject getDateTimeFormat(Long userId, Locale locale, String defaultTimeZone) {
      JSONObject dateFormat = new JSONObject();
      String timeZone = TimeZone.getDefault().getID();

      try {
         Criteria criUser = new Criteria(Column.getColumn("ADSPersonalizeSettings", "USER_ID"), userId, 0);
         DataObject dObj = DBHandler.getPersistenceObject().get("ADSPersonalizeSettings", criUser);
         if (!dObj.isEmpty() && dObj.getFirstRow("ADSPersonalizeSettings").get("DATE_TIME_FORMAT") != null) {
            dateFormat.put("TIME_FORMAT", dObj.getFirstRow("ADSPersonalizeSettings").get("DATE_TIME_FORMAT").toString());
            if (dObj.getFirstRow("ADSPersonalizeSettings").get("TIME_ZONE") != null) {
               timeZone = dObj.getFirstRow("ADSPersonalizeSettings").get("TIME_ZONE").toString();
            }
         } else {
            String timeFormat = "yyyy/MM/dd HH:mm:ss";
            JSONObject defaultSettings = getDefaultSettings();
            if (defaultSettings.has("DATE_TIME_FORMAT")) {
               timeFormat = defaultSettings.optString("DATE_TIME_FORMAT", null);
            }

            if (defaultTimeZone != null) {
               timeZone = defaultTimeZone;
            } else if (defaultSettings.has("TIME_ZONE")) {
               timeZone = defaultSettings.optString("TIME_ZONE", null);
            }

            dateFormat.put("TIME_FORMAT", timeFormat);
         }

         Long localeId = I18NUtil.getLocaleId(userId);
         dateFormat.put("TIME_ZONE", getTimeZoneName(timeZone, I18NUtil.getLocale(localeId, locale)));
         dateFormat.put("TIME_ZONE_VALUE", TimeZone.getTimeZone(timeZone));
         dateFormat.put("TIME_ZONE_STRING", timeZone);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while getting date time format", (Throwable)var9);
      }

      return dateFormat;
   }

   public static JSONObject getDateTimeFormat(Long userId) {
      JSONObject dateFormat = new JSONObject();
      String timeZone = TimeZone.getDefault().getID();

      try {
         Criteria criUser = new Criteria(Column.getColumn("ADSPersonalizeSettings", "USER_ID"), userId, 0);
         DataObject dObj = DBHandler.getPersistenceObject().get("ADSPersonalizeSettings", criUser);
         if (!dObj.isEmpty() && dObj.getFirstRow("ADSPersonalizeSettings").get("DATE_TIME_FORMAT") != null) {
            dateFormat.put("TIME_FORMAT", dObj.getFirstRow("ADSPersonalizeSettings").get("DATE_TIME_FORMAT").toString());
            if (dObj.getFirstRow("ADSPersonalizeSettings").get("TIME_ZONE") != null) {
               timeZone = dObj.getFirstRow("ADSPersonalizeSettings").get("TIME_ZONE").toString();
            }
         } else {
            String timeFormat = "yyyy/MM/dd HH:mm:ss";
            JSONObject defaultSettings = getDefaultSettings();
            if (defaultSettings.has("DATE_TIME_FORMAT")) {
               timeFormat = defaultSettings.optString("DATE_TIME_FORMAT", null);
            }

            if (defaultSettings.has("TIME_ZONE")) {
               timeZone = defaultSettings.optString("TIME_ZONE", null);
            }

            dateFormat.put("TIME_FORMAT", timeFormat);
         }

         RequestDataHandler.getDateTimeFormat(userId, null, dateFormat, timeZone);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting date time format", (Throwable)var7);
      }

      return dateFormat;
   }

   private static String getTimeZoneName(String timeZone, Locale locale) {
      String timeZoneName = "";

      try {
         TimeZone tz = TimeZone.getTimeZone(timeZone);
         timeZoneName = tz.getDisplayName(tz.inDaylightTime(new Date()), 1, locale);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting timezone name", (Throwable)var4);
      }

      return timeZoneName;
   }

   public static String getTimeZone() {
      JSONObject jsonObject = getPersonalizeSettings(UserHandler.getUserId());
      return jsonObject.getString("TIME_ZONE");
   }

   public static String convertDateToTimeZone(long timestamp) {
      return convertDateToTimeZone(timestamp, "DATE_TIME_FORMAT");
   }

   public static String convertDateToTimeZone(long timestamp, String type) {
      Date date = new Date(timestamp);
      String format = getDateTimeFormat(type);
      String timeZone = getTimeZone();
      SimpleDateFormat sdf = new SimpleDateFormat(format);
      sdf.setTimeZone(TimeZone.getTimeZone(timeZone));
      return sdf.format(date);
   }

   public static String convertDateToTimeZone(long timestamp, String format, String timeZone) {
      Date date = new Date(timestamp);
      SimpleDateFormat sdf = new SimpleDateFormat(format);
      sdf.setTimeZone(TimeZone.getTimeZone(timeZone));
      return sdf.format(date);
   }

   public static Object convertTimeStamp(Object value) {
      String timeZone = getTimeZone();
      JSONArray jsonArray = (JSONArray)value;

      for (int i = 0; i < jsonArray.length(); i++) {
         long timestamp = jsonArray.getLong(i);
         Timestamp ts = new Timestamp(timestamp);
         Date date = new Date(ts.getTime());
         Calendar calendar = Calendar.getInstance();
         calendar.set(date.getYear() + 1900, date.getMonth(), date.getDate(), date.getHours(), date.getMinutes(), date.getSeconds());
         calendar.setTimeZone(TimeZone.getTimeZone(timeZone));
         long millis = calendar.getTimeInMillis();
         jsonArray.put(i, millis);
      }

      return jsonArray;
   }

   public static String getDateFormat() {
      return getDateTimeFormat("DATE");
   }

   public static String getTimeFormat() {
      return getDateTimeFormat("TIME");
   }

   public static String getDateTimeFormat() {
      return getDateTimeFormat("DATE_TIME_FORMAT");
   }

   public static String getDateTimeFormat(String type) {
      JSONObject formatJson = getPersonalizeSettings(UserHandler.getUserId());
      String format = formatJson.getString("DATE_TIME_FORMAT");
      switch (type) {
         case "DATE":
            format = format.contains("H") ? format.substring(0, format.indexOf("H") - 1) : format.substring(0, format.indexOf("h") - 1);
            break;
         case "TIME":
            format = format.contains("H") ? format.substring(format.indexOf("H")) : format.substring(format.indexOf("h"));
      }

      return format;
   }
}
