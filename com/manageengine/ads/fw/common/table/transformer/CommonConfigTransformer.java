package com.manageengine.ads.fw.common.table.transformer;

import com.adventnet.ds.query.Column;
import com.manageengine.ads.fw.common.exception.ADSException;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CommonConfigTransformer {
   private static final Logger LOGGER = Logger.getLogger(CommonConfigTransformer.class.getName());

   public String findExportFrequency(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");

      try {
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
         Integer exportType = (Integer)row.get(defaultArgs[0]);
         switch (exportType) {
            case 0:
               return resourceBundle.getString("ads.compliance.schedule_once");
            case 1:
               return resourceBundle.getString("ads.compliance.schedule_hourly");
            case 2:
               return resourceBundle.getString("ads.compliance.schedule_daily");
            case 3:
               return resourceBundle.getString("ads.compliance.schedule_weekly");
            case 4:
               return resourceBundle.getString("ads.compliance.schedule_monthly");
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while finding Export Frequency", (Throwable)var7);
      }

      return null;
   }

   public String convertScheduleTimeFormat(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      try {
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
         return obj == null ? resourceBundle.getString("ads.schedule.completed") : this.convertTimeFormat(obj, row, additionalArgs);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while converting Schedule Time Format", (Throwable)var5);
         return null;
      }
   }

   public String convertTimeFormat(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      if (obj == null) {
         return null;
      } else {
         try {
            SimpleDateFormat dateFormat = new SimpleDateFormat("HH:mm:ss yyyy-MM-dd");
            if (additionalArgs.containsKey("dateFormat")) {
               dateFormat = new SimpleDateFormat(additionalArgs.get("dateFormat").toString());
            }

            Object clientTimeZone = additionalArgs.get("clienttimezone");
            if (clientTimeZone != null && clientTimeZone instanceof TimeZone) {
               TimeZone tz = (TimeZone)clientTimeZone;
               dateFormat.setTimeZone(tz);
            }

            return dateFormat.format(obj);
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, "Exception occurred while converting Time Format", (Throwable)var7);
            return null;
         }
      }
   }

   public String findLocaleStringBasedOnCriteria(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");
      return row.containsKey(defaultArgs[1]) && row.get(defaultArgs[1]) ? this.findLocaleString(obj, row, additionalArgs) : (String)row.get(defaultArgs[0]);
   }

   public String findLocaleString(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");
      Locale locale = (Locale)additionalArgs.get("conversionLocale");

      try {
         return I18N.getInstance().getBundle(locale).getString(row.get(defaultArgs[0]).toString());
      } catch (Exception var7) {
         return row.get(defaultArgs[0]).toString();
      }
   }

   public String getNameFromDN(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      String distinguishedName = obj.toString();

      try {
         String ouName = distinguishedName.substring(distinguishedName.indexOf(",") + 1);
         return ouName.substring(ouName.indexOf("=") + 1, ouName.indexOf(","));
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting name from DN", (Throwable)var6);
         return distinguishedName;
      }
   }

   public String convertLongToString(Object object, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");

      try {
         Long value = (Long)row.get(defaultArgs[0]);
         if (value == null) {
            throw new ADSException("Value is null");
         } else {
            return value.toString();
         }
      } catch (Exception var6) {
         throw new ADSException("Error during converting long to string", var6);
      }
   }
}
