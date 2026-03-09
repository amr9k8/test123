package com.manageengine.adssp.server.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.CommonUtil;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class SchedulerUtil {
   public static final int ADMIN_STATUS_ENABLE = 3;
   public static final int ADMIN_STATUS_DISABLE = 4;
   private static Logger logger = Logger.getLogger(SchedulerUtil.class.getName());

   public static String getScheduledTimeFormat(HttpServletRequest request, JSONObject prop) {
      JSONObject requestObj = new JSONObject();
      CommonUtil.parseRequest(request, requestObj);
      return getScheduledTimeFormat(requestObj, prop);
   }

   public static String getScheduledTimeFormat(JSONObject requestObj, JSONObject prop) {
      String scheduledAt = "";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObj);

      try {
         Long timeOfDay = prop.optLong("TIME_OF_DAY");
         Integer dayOfWeek = prop.optInt("DAY_OF_WEEK");
         Integer dateOfMonth = prop.optInt("DATE_OF_MONTH");
         String repeatFreq = prop.optString("SCHEDULE_TYPE");
         String unitOfTimeP = prop.optString("P_UNIT_OF_TIME");
         String unitOfTimeC = prop.optString("C_UNIT_OF_TIME");
         Long timePeriod = prop.has("TIME_PERIOD") ? prop.optLong("TIME_PERIOD") : null;
         Long minutes = prop.optLong("MINS_OF_HOUR", 0L);
         if (timePeriod == null) {
            timePeriod = timeOfDay;
         }

         if ("Hourly".equalsIgnoreCase(repeatFreq)) {
            if ("Minutes".equalsIgnoreCase(unitOfTimeP)) {
               minutes = timePeriod % 60L;
               timePeriod = timePeriod / 60L;
            }
         } else if ("Minutes".equalsIgnoreCase(unitOfTimeC)) {
            minutes = timeOfDay % 60L;
            timeOfDay = timeOfDay / 60L;
         }

         if ("Hourly".equalsIgnoreCase(repeatFreq)) {
            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.hourly_status.txt"), timePeriod, minutes);
         }

         if ("Daily".equalsIgnoreCase(repeatFreq)) {
            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.daily_status.txt"), timeOfDay, minutes);
         }

         if ("Weekly".equalsIgnoreCase(repeatFreq)) {
            String dayOfWeekVal = "";
            switch (dayOfWeek) {
               case 1:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.sunday");
                  break;
               case 2:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.monday");
                  break;
               case 3:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.tuesday");
                  break;
               case 4:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.wednesday");
                  break;
               case 5:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.thursday");
                  break;
               case 6:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.friday");
                  break;
               case 7:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.saturday");
            }

            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.weekly_status.txt"), dayOfWeekVal, timeOfDay, minutes);
         }

         if ("Monthly".equalsIgnoreCase(repeatFreq)) {
            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.monthly_status.txt"), dateOfMonth.toString(), timeOfDay, minutes);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return scheduledAt;
   }

   public static JSONObject getReportNames(JSONArray reportIds) {
      JSONObject names = new JSONObject();

      try {
         ArrayList reportIdList = new ArrayList();

         for (int i = 0; i < reportIds.length(); i++) {
            reportIdList.add((Integer)reportIds.get(i));
         }

         Integer[] ids = reportIdList.toArray(new Integer[reportIdList.size()]);
         Criteria criteria = new Criteria(Column.getColumn("ADSMReports", "REPORT_ID"), ids, 8);
         DataObject obj = CommonUtil.getPersistence().get("ADSMReports", criteria);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("ADSMReports");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               names.put(String.valueOf(r.get("REPORT_ID")), (String)r.get("REPORT_NAME"));
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return names;
   }

   public static int getTaskInputAdminStatus(String schedulerName) {
      int status = -1;

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("Schedule");
         tableList.add("Scheduled_Task");
         tableList.add("Task_Input");
         Criteria c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulerName, 0);
         DataObject tasks = CommonUtil.getPersistence().get(tableList, c);
         if (!tasks.isEmpty() && tasks.size("Task_Input") == 1) {
            Row r = tasks.getRow("Task_Input");
            status = (Integer)r.get("ADMIN_STATUS");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return status;
   }

   public static void setTaskInputAdminStatus(String schedulerName, int status) {
      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("Schedule");
         tableList.add("Scheduled_Task");
         tableList.add("Task_Input");
         Criteria c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulerName, 0);
         DataObject tasks = CommonUtil.getPersistence().get(tableList, c);
         if (!tasks.isEmpty() && tasks.size("Task_Input") == 1) {
            Row r = tasks.getRow("Task_Input");
            r.set("ADMIN_STATUS", status);
            tasks.updateRow(r);
            CommonUtil.getPersistence().update(tasks);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static JSONObject getDurationPeriod(String customDays) {
      JSONObject props = new JSONObject();

      try {
         long fromTime = 0L;
         long toTime = 0L;
         Calendar cal = Calendar.getInstance();
         cal.set(11, 0);
         cal.set(12, 0);
         cal.set(13, 0);
         cal.set(14, 0);
         if (customDays.equalsIgnoreCase("today")) {
            fromTime = cal.getTimeInMillis();
            setActualMaximum(cal);
            toTime = cal.getTimeInMillis();
         } else if (customDays.equalsIgnoreCase("yesterday")) {
            cal.add(5, -1);
            fromTime = cal.getTimeInMillis();
            setActualMaximum(cal);
            toTime = cal.getTimeInMillis();
         } else if (customDays.equalsIgnoreCase("Last_7_Days")) {
            cal.add(5, -7);
            fromTime = cal.getTimeInMillis();
            setActualMaximum(cal);
            cal.add(5, 6);
            toTime = cal.getTimeInMillis();
         } else if (customDays.equalsIgnoreCase("Last_30_Days")) {
            cal.add(5, -30);
            fromTime = cal.getTimeInMillis();
            setActualMaximum(cal);
            cal.add(5, 29);
            toTime = cal.getTimeInMillis();
         } else if (customDays.equalsIgnoreCase("thisWeek")) {
            cal.set(7, 1);
            fromTime = cal.getTimeInMillis();
            setActualMaximum(cal);
            cal.set(7, cal.getActualMaximum(7));
            toTime = cal.getTimeInMillis();
         } else if (customDays.equalsIgnoreCase("lastWeek")) {
            cal.set(7, 1);
            cal.set(4, cal.get(4) - 1);
            fromTime = cal.getTimeInMillis();
            setActualMaximum(cal);
            cal.set(7, 7);
            toTime = cal.getTimeInMillis();
         } else if (customDays.equalsIgnoreCase("lastMonth")) {
            cal.set(5, 1);
            cal.set(2, cal.get(2) - 1);
            fromTime = cal.getTimeInMillis();
            setActualMaximum(cal);
            cal.set(5, cal.getActualMaximum(5));
            toTime = cal.getTimeInMillis();
         } else {
            cal.set(5, 1);
            fromTime = cal.getTimeInMillis();
            setActualMaximum(cal);
            cal.set(5, cal.getActualMaximum(5));
            toTime = cal.getTimeInMillis();
         }

         logger.log(Level.INFO, "fromTime ::: " + new SimpleDateFormat("yyyy/MM/dd HH:mm:ss").format(fromTime));
         logger.log(Level.INFO, "toTime ::: " + new SimpleDateFormat("yyyy/MM/dd HH:mm:ss").format(toTime));
         props.put("FROM_TIME", fromTime);
         props.put("TO_TIME", toTime);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return props;
   }

   private static void setActualMaximum(Calendar cal) {
      cal.set(11, cal.getActualMaximum(11));
      cal.set(12, cal.getActualMaximum(12));
      cal.set(13, cal.getActualMaximum(13));
      cal.set(14, cal.getActualMaximum(14));
   }

   public static DataObject getScheduleElements(Long categoryId, String tableName) {
      DataObject obj = null;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(tableName));
         Criteria c = new Criteria(Column.getColumn(tableName, "CATEGORY_ID"), categoryId, 0);
         sq.setCriteria(c);
         sq.addJoin(
            new Join(Table.getTable(tableName), Table.getTable("ScheduleElement"), new String[]{"SCHEDULE_ELEMENT_ID"}, new String[]{"SCHEDULE_ELEMENT_ID"}, 1)
         );
         sq.addJoin(
            new Join(
               Table.getTable(tableName), Table.getTable("ScheduleElementAttr"), new String[]{"SCHEDULE_ELEMENT_ID"}, new String[]{"SCHEDULE_ELEMENT_ID"}, 1
            )
         );
         sq.addJoin(
            new Join(
               Table.getTable(tableName),
               Table.getTable("ScheduleSelectElementAttr"),
               new String[]{"SCHEDULE_ELEMENT_ID"},
               new String[]{"SCHEDULE_ELEMENT_ID"},
               1
            )
         );
         sq.addSelectColumn(Column.getColumn(tableName, "*"));
         sq.addSelectColumn(Column.getColumn("ScheduleElement", "*"));
         sq.addSelectColumn(Column.getColumn("ScheduleElementAttr", "*"));
         sq.addSelectColumn(Column.getColumn("ScheduleSelectElementAttr", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("ScheduleSelectElementAttr", "PRIORITY_ID"), true));
         obj = CommonUtil.getPersistence().get(sq);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return obj;
   }
}
