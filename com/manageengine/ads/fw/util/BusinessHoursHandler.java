package com.manageengine.ads.fw.util;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class BusinessHoursHandler {
   private static final String ADS_BUSINESS_HOURS = "ADSBusinessHours";
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject getUIComponents() throws Exception {
      return getUIComponents(I18NUtil.getDefaultLocale());
   }

   public static JSONObject getUIComponents(Locale locale) throws Exception {
      JSONObject uiComponents = null;

      try {
         JSONObject scheduleTime = com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil.getScheduleTimePeriods(locale);
         uiComponents = new JSONObject();
         uiComponents.put("FROM_TIMES", scheduleTime.getJSONArray("TIME"));
         uiComponents.put("TO_TIMES", scheduleTime.getJSONArray("HOURS"));
         uiComponents.put("AVAIL_DAYS", scheduleTime.getJSONArray("DAYS"));
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occured in BusinessHoursHandler.getUIComponents" + var3.getMessage());
      }

      return uiComponents;
   }

   public static JSONObject getBusinessHours(Long userId) throws Exception {
      JSONObject businessHours = null;

      try {
         Criteria cr = new Criteria(Column.getColumn("ADSBusinessHours", "USER_ID"), userId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSBusinessHours", cr);
         Boolean isUserConfigured = true;
         if (dO.isEmpty()) {
            Long adminId = AuthUtil.getUserId("admin", CommonUtil.getApplicationDomainName());
            cr = new Criteria(Column.getColumn("ADSBusinessHours", "USER_ID"), adminId, 0);
            dO = CommonUtil.getPersistence(new boolean[0]).get("ADSBusinessHours", cr);
            isUserConfigured = false;
         }

         if (!dO.isEmpty()) {
            businessHours = new JSONObject();
            Row row = dO.getFirstRow("ADSBusinessHours");

            for (String col : row.getColumns()) {
               if (row.get(col) != null) {
                  businessHours.put(col, row.get(col));
               }
            }
         }

         if (businessHours != null) {
            businessHours.put("DAYS", getDaysAsJSONArray(Integer.parseInt(businessHours.get("SELECTED_DAYS").toString())));
            businessHours.put("IS_USER_CONFIGURED", isUserConfigured);
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception occured in BusinessHoursHandler.getBusinessHours " + var9.getMessage());
      }

      return businessHours;
   }

   public static void setBusinessHours(JSONObject settings) throws Exception {
      try {
         Long userId = settings.getLong("USER_ID");
         long days = getDaysAsLong(settings.getJSONArray("DAYS"));
         settings.put("SELECTED_DAYS", days);
         Criteria cr = new Criteria(Column.getColumn("ADSBusinessHours", "USER_ID"), userId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSBusinessHours", cr);
         Row row = dO.getRow("ADSBusinessHours");
         if (dO.isEmpty()) {
            row = new Row("ADSBusinessHours");
            row.set("USER_ID", userId);
         }

         for (String col : row.getColumns()) {
            if (settings.has(col)) {
               row.set(col, MetaDataUtil.convert(settings.optString(col, null), row.getColumnType(col)));
            }
         }

         if (dO.isEmpty()) {
            dO.addRow(row);
         } else {
            dO.updateRow(row);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dO);
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception occured in BusinessHoursHandler.setBusinessHours" + var10.getMessage());
      }
   }

   public static void deleteBusinessHours(Long userId) throws Exception {
      try {
         CommonUtil.getPersistence(new boolean[0]).delete(new Criteria(Column.getColumn("ADSBusinessHours", "USER_ID"), userId, 0));
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occured in BusinessHoursHandler.deleteBusinessHours" + var2.getMessage());
      }
   }

   private static long getDaysAsLong(JSONArray arr) throws Exception {
      long val = 0L;

      for (int i = 0; i < arr.length(); i++) {
         val |= (long)Math.pow(2.0, arr.getInt(i) - 1);
      }

      return val;
   }

   private static JSONArray getDaysAsJSONArray(long days) {
      JSONArray daysArray = null;

      try {
         daysArray = new JSONArray();

         for (int i = 0; i < 7; i++) {
            long value = (long)Math.pow(2.0, i);
            if ((days & value) == value) {
               daysArray.put(i + 1);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception occured in BusinessHoursHandler.getDaysAsJSONArray" + var6.getMessage());
      }

      return daysArray;
   }
}
