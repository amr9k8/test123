package com.manageengine.ads.fw.onpremise.export.schedule;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.onpremise.export.ExportHistory;
import com.manageengine.ads.fw.onpremise.export.ExportStatusUpdater;
import com.manageengine.ads.fw.onpremise.scheduler.config.BaseScheduleImpl;
import com.manageengine.ads.fw.onpremise.scheduler.config.CalendarScheduleImpl;
import com.manageengine.ads.fw.onpremise.scheduler.config.PeriodicScheduleImpl;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.io.File;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.Map.Entry;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ExportScheduleUtil {
   public static ArrayList<String> enableDisableSchedules(JSONArray exportIDs, Boolean isEnable) throws BaseStatusCode {
      ArrayList<String> scheduleName = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"), JSONUtil.toLongArray(exportIDs), 8);
         DataObject dobj = CommonUtil.getPersistence().get("ExportScheduleConfigurations", criteria);
         Iterator iter = dobj.getRows("ExportScheduleConfigurations");
         if (iter.hasNext()) {
            JSONArray scheduleIDs = new JSONArray();

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               scheduleIDs.put(row.get("SCHEDULE_ID"));
               scheduleName.add((String)row.get("SCHEDULE_DISPLAY_NAME"));
            }

            SchedulerUtil.enableDisableSchedule(scheduleIDs, isEnable);
         }

         return scheduleName;
      } catch (DataAccessException var8) {
         var8.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (JSONException var9) {
         var9.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7432);
      }
   }

   public static DataObject getNewScheduleDO(JSONObject request, Long userID, Locale locale) throws BaseStatusCode {
      try {
         if (isScheduleExists(request.optString("SCHEDULE_DISPLAY_NAME", null))) {
            throw BaseStatusCode.getBaseStatusCode(2000);
         } else if (request.getInt("FREQUENCY") == 0 && request.getJSONObject("TIME").getLong("SCHEDULE_AT") < System.currentTimeMillis()) {
            throw BaseStatusCode.getBaseStatusCode(2001);
         } else {
            JSONObject time = request.getJSONObject("TIME");
            BaseScheduleImpl schedule = null;
            Integer frequency = request.getInt("FREQUENCY");
            if (frequency < SchedulerUtil.Frequency.WEEKLY.ordinal()) {
               schedule = SchedulerUtil.getPeriodicSchedule(frequency, request);
            } else {
               if (frequency > SchedulerUtil.Frequency.MONTHLY.ordinal()) {
                  throw BaseStatusCode.getBaseStatusCode(7427);
               }

               schedule = SchedulerUtil.getCalendarSchedule(frequency, request);
            }

            DataObject dobj = schedule.getDataObject();
            Row row = new Row("ExportScheduleConfigurations");
            row.set("SCHEDULE_ID", schedule.getScheduleId());
            row.set("SCHEDULE_DISPLAY_NAME", request.optString("SCHEDULE_DISPLAY_NAME", null));
            row.set("USER_ID", userID);
            row.set("EMAIL_ADDRESS", request.optString("EMAIL_ADDRESS", null));
            if (request.has("EMAIL_SUBJECT")) {
               row.set("EMAIL_SUBJECT", request.optString("EMAIL_SUBJECT", null));
            } else {
               row.set("EMAIL_SUBJECT", I18N.getInstance().getBundle(locale).getString("ads.schedule.defaultMailSubject"));
            }

            if (request.has("ADDITIONAL_PARAMS")) {
               JSONObject additionalParamsJSON = request.getJSONObject("ADDITIONAL_PARAMS");
               if (additionalParamsJSON.has("RUN_ON_WEEKDAYS")) {
                  frequency = SchedulerUtil.Frequency.DAILY.ordinal();
               }
            }

            row.set("EXPORT_FREQUENCY", frequency);
            row.set("EXPORT_TIME_TYPE", time.getInt("TYPE"));
            row.set("HOURS", time.optInt("HOURS", -1));
            row.set("MINUTES", time.optInt("MINUTES", -1));
            row.set("TABLE_NAME", request.optString("TABLE_NAME", null));
            row.set("REQ_UNIQUE_ID", request.optString("REQ_UNIQUE_ID", null));
            row.set("EXPORT_FORMAT", request.optString("FORMAT", null));
            if (request.has("ADDITIONAL_PARAMS")) {
               row.set("ADDITIONAL_PARAMS", request.get("ADDITIONAL_PARAMS").toString());
            }

            DataAccess.generateValues(row);
            dobj.addRow(row);
            return dobj;
         }
      } catch (BaseStatusCode var9) {
         throw var9;
      } catch (Exception var10) {
         var10.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7431);
      }
   }

   public static DataObject getUpdatedScheduleDO(JSONObject request) throws BaseStatusCode {
      try {
         JSONObject time = request.getJSONObject("TIME");
         Integer frequency = request.getInt("FREQUENCY");
         if (frequency == 0 && time.getLong("SCHEDULE_AT") < System.currentTimeMillis()) {
            throw BaseStatusCode.getBaseStatusCode(2001);
         } else {
            SelectQuery selectQuery = getScheduleQuery(request.getLong("EXPORT_ID"));
            selectQuery.addSelectColumn(Column.getColumn("Periodic", "*"));
            selectQuery.addSelectColumn(Column.getColumn("Calendar", "*"));
            selectQuery.addSelectColumn(Column.getColumn("Task_Input", "*"));
            selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "ADDITIONAL_PARAMS"));
            DataObject dobj = CommonUtil.getPersistence().get(selectQuery);
            Row exportConfigRow = dobj.getRow("ExportScheduleConfigurations");
            if (frequency < SchedulerUtil.Frequency.WEEKLY.ordinal()
               && (Integer)exportConfigRow.get("EXPORT_FREQUENCY") < SchedulerUtil.Frequency.WEEKLY.ordinal()
               && !new JSONObject((String)exportConfigRow.get("ADDITIONAL_PARAMS")).has("RUN_ON_WEEKDAYS")) {
               PeriodicScheduleImpl periodicSchedule = SchedulerUtil.getPeriodicSchedule(frequency, request);
               Row periodicRow = dobj.getRow("Periodic");
               periodicRow.set("TIME_PERIOD", periodicSchedule.getTimePeriod());
               periodicRow.set("UNIT_OF_TIME", periodicSchedule.getUnitsOfTime().getCondnString());
               periodicRow.set(
                  "START_DATE", periodicSchedule.getStartDate() != null ? BaseScheduleImpl.DATEFORMAT.format(periodicSchedule.getStartDate()) : null
               );
               periodicRow.set("END_DATE", periodicSchedule.getEndDate() != null ? BaseScheduleImpl.DATEFORMAT.format(periodicSchedule.getEndDate()) : null);
               periodicRow.set("EXECUTE_IMMEDIATELY", periodicSchedule.isExecuteImediately());
               Row taskInput = dobj.getRow("Task_Input");
               taskInput.set("SCHEDULE_TIME", BaseScheduleImpl.DATEFORMAT.format(periodicSchedule.getInitialScheduleTime()));
               dobj.updateRow(periodicRow);
               dobj.updateRow(taskInput);
            } else if ((
                  frequency < SchedulerUtil.Frequency.WEEKLY.ordinal()
                     || (Integer)exportConfigRow.get("EXPORT_FREQUENCY") < SchedulerUtil.Frequency.WEEKLY.ordinal()
               )
               && (
                  frequency < SchedulerUtil.Frequency.WEEKLY.ordinal()
                     || !new JSONObject((String)exportConfigRow.get("ADDITIONAL_PARAMS")).has("RUN_ON_WEEKDAYS")
               )) {
               if (frequency >= SchedulerUtil.Frequency.WEEKLY.ordinal()) {
                  Row periodicRow = dobj.getRow("Periodic");
                  Row calendarRow = SchedulerUtil.getCalendarSchedule(frequency, request).getConfigRow();
                  calendarRow.set("SCHEDULE_ID", periodicRow.get("SCHEDULE_ID"));
                  dobj.deleteRow(periodicRow);
                  dobj.addRow(calendarRow);
                  CalendarScheduleImpl calScheduleImpl = SchedulerUtil.getCalendarSchedule(frequency, request);
                  Row taskInput = dobj.getRow("Task_Input");
                  taskInput.set("SCHEDULE_TIME", BaseScheduleImpl.DATEFORMAT.format(calScheduleImpl.getInitialScheduleTime()));
                  dobj.updateRow(taskInput);
               } else {
                  Row calendarRow = dobj.getRow("Calendar");
                  Row periodicRow = SchedulerUtil.getPeriodicSchedule(frequency, request).getConfigRow();
                  periodicRow.set("SCHEDULE_ID", calendarRow.get("SCHEDULE_ID"));
                  dobj.deleteRow(calendarRow);
                  dobj.addRow(periodicRow);
                  PeriodicScheduleImpl periodicSchedule = SchedulerUtil.getPeriodicSchedule(frequency, request);
                  Row taskInput = dobj.getRow("Task_Input");
                  taskInput.set("SCHEDULE_TIME", BaseScheduleImpl.DATEFORMAT.format(periodicSchedule.getInitialScheduleTime()));
                  dobj.updateRow(taskInput);
               }
            } else {
               Row calendarRow = dobj.getRow("Calendar");
               CalendarScheduleImpl calScheduleImpl = SchedulerUtil.getCalendarSchedule(frequency, request);
               calendarRow.set("REPEAT_FREQUENCY", calScheduleImpl.getRepeatFrequency().getFrequency());
               calendarRow.set("TIME_OF_DAY", calScheduleImpl.getTimeOfDay());
               calendarRow.set("UNIT_OF_TIME", calScheduleImpl.getUnitsOfTime().getCondnString());
               calendarRow.set("DAY_OF_WEEK", calScheduleImpl.getDayOfWeek());
               calendarRow.set("WEEK", calScheduleImpl.getWeek());
               calendarRow.set("DATE_OF_MONTH", calScheduleImpl.getDateOfMonth());
               calendarRow.set("MONTH_OF_YEAR", calScheduleImpl.getMonthOfYear());
               calendarRow.set("YEAR_OF_DECADE", calScheduleImpl.getYearOfDecade());
               calendarRow.set("USE_DATE_IN_REVERSE", calScheduleImpl.useDateInReverse());
               dobj.updateRow(calendarRow);
               Row taskInput = dobj.getRow("Task_Input");
               taskInput.set("SCHEDULE_TIME", BaseScheduleImpl.DATEFORMAT.format(calScheduleImpl.getInitialScheduleTime()));
               dobj.updateRow(taskInput);
            }

            if (request.has("ADDITIONAL_PARAMS")) {
               JSONObject additionalParamsJSON = request.getJSONObject("ADDITIONAL_PARAMS");
               if (additionalParamsJSON.has("RUN_ON_WEEKDAYS")) {
                  frequency = SchedulerUtil.Frequency.DAILY.ordinal();
               }

               exportConfigRow.set("ADDITIONAL_PARAMS", request.optString("ADDITIONAL_PARAMS", null));
            }

            exportConfigRow.set("EMAIL_ADDRESS", request.optString("EMAIL_ADDRESS", null));
            if (request.has("EMAIL_SUBJECT")) {
               exportConfigRow.set("EMAIL_SUBJECT", request.optString("EMAIL_SUBJECT", null));
            }

            exportConfigRow.set("EXPORT_FREQUENCY", frequency);
            exportConfigRow.set("EXPORT_TIME_TYPE", time.getInt("TYPE"));
            exportConfigRow.set("HOURS", time.optInt("HOURS", -1));
            exportConfigRow.set("MINUTES", time.optInt("MINUTES", -1));
            exportConfigRow.set("SCHEDULE_DISPLAY_NAME", request.optString("SCHEDULE_DISPLAY_NAME", null));
            Row scheduleRow = dobj.getRow("Schedule");
            if (scheduleRow != null) {
               scheduleRow.set("SCHEDULE_NAME", request.optString("SCHEDULE_DISPLAY_NAME", null));
               dobj.updateRow(scheduleRow);
            }

            if (request.has("REQ_UNIQUE_ID")) {
               exportConfigRow.set("REQ_UNIQUE_ID", request.optString("REQ_UNIQUE_ID", null));
            }

            exportConfigRow.set("EXPORT_FORMAT", request.optString("FORMAT", null));
            dobj.updateRow(exportConfigRow);
            return dobj;
         }
      } catch (BaseStatusCode var10) {
         throw var10;
      } catch (Exception var11) {
         var11.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7432);
      }
   }

   public static JSONObject getScheduleInfo(DataObject dobj) throws BaseStatusCode {
      JSONObject schedule = new JSONObject();

      try {
         Row row = dobj.getRow("ExportScheduleConfigurations");
         schedule.put("SCHEDULE_ID", row.get("SCHEDULE_ID"));
         schedule.put("SCHEDULE_DISPLAY_NAME", row.get("SCHEDULE_DISPLAY_NAME"));
         schedule.put("FREQUENCY", row.get("EXPORT_FREQUENCY"));
         schedule.put("EXPORT_TIME_TYPE", row.get("EXPORT_TIME_TYPE"));
         schedule.put("HOURS", row.get("HOURS"));
         schedule.put("MINUTES", row.get("MINUTES"));
         schedule.put("EMAIL_ADDRESS", row.get("EMAIL_ADDRESS"));
         schedule.put("EMAIL_SUBJECT", row.get("EMAIL_SUBJECT"));
         schedule.put("FORMAT", row.get("EXPORT_FORMAT"));
         schedule.put("ADDITIONAL_PARAMS", row.get("ADDITIONAL_PARAMS"));
         Long userId = (Long)row.get("USER_ID");
         row = dobj.getRow("Periodic");
         if (row != null) {
            SimpleDateFormat dateFormat = new SimpleDateFormat(PersonalizeUtil.getDateTimeFormat(userId).getString("TIME_FORMAT"));
            schedule.put("SCHEDULE_AT", dateFormat.format(row.get("START_DATE")));
            schedule.put("EVERY_MINUTES", row.get("TIME_PERIOD"));
         }

         row = dobj.getRow("Calendar");
         if (row != null) {
            schedule.put("DAY_OF_WEEK", row.get("DAY_OF_WEEK"));
            boolean useInReverse = (Boolean)row.get("USE_DATE_IN_REVERSE");
            if (useInReverse) {
               schedule.put("DATE_OF_MONTH", 31 - (Integer)row.get("DATE_OF_MONTH"));
            } else {
               schedule.put("DATE_OF_MONTH", row.get("DATE_OF_MONTH"));
            }
         }

         row = dobj.getRow("Task_Input");
         if (row != null) {
            schedule.put("SCHEDULE_TIME", row.get("SCHEDULE_TIME"));
         }

         return schedule;
      } catch (Exception var5) {
         var5.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   public static JSONObject getScheduleInfo(Long exportID) throws BaseStatusCode {
      try {
         SelectQuery selectQuery = getScheduleQuery(exportID);
         DataObject dobj = CommonUtil.getPersistence().get(selectQuery);
         return getScheduleInfo(dobj);
      } catch (Exception var3) {
         var3.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   public static SelectQuery getScheduleQuery(Long exportID) {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      selectQuery.addJoin(
         new Join(Table.getTable("ExportScheduleConfigurations"), Table.getTable("Schedule"), new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2)
      );
      selectQuery.addJoin(new Join(Table.getTable("Schedule"), Table.getTable("Calendar"), new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1));
      selectQuery.addJoin(new Join(Table.getTable("Schedule"), Table.getTable("Periodic"), new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1));
      selectQuery.addJoin(new Join(Table.getTable("Schedule"), Table.getTable("Task_Input"), new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID", "EXPORT_SCHEDULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_DISPLAY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_FREQUENCY"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_TIME_TYPE"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "HOURS"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "MINUTES"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EMAIL_ADDRESS"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EMAIL_SUBJECT"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_FORMAT"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "ADDITIONAL_PARAMS"));
      selectQuery.addSelectColumn(Column.getColumn("Schedule", "SCHEDULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("Schedule", "SCHEDULE_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("Calendar", "SCHEDULE_ID", "CAL_SCH_ID"));
      selectQuery.addSelectColumn(Column.getColumn("Calendar", "DAY_OF_WEEK"));
      selectQuery.addSelectColumn(Column.getColumn("Calendar", "DATE_OF_MONTH"));
      selectQuery.addSelectColumn(Column.getColumn("Calendar", "USE_DATE_IN_REVERSE"));
      selectQuery.addSelectColumn(Column.getColumn("Periodic", "SCHEDULE_ID", "PER_SCH_ID"));
      selectQuery.addSelectColumn(Column.getColumn("Periodic", "START_DATE"));
      selectQuery.addSelectColumn(Column.getColumn("Periodic", "TIME_PERIOD"));
      selectQuery.addSelectColumn(Column.getColumn("Task_Input", "INSTANCE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("Task_Input", "SCHEDULE_TIME"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"), exportID, 0));
      return selectQuery;
   }

   private static boolean isScheduleExists(String name) {
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_DISPLAY_NAME"), name, 0);
      return DBUtil.getCount("ExportScheduleConfigurations", criteria) > 0L;
   }

   public static boolean updateTaskInputTime(DataObject scheduleData) {
      try {
         Row scheduleRow = scheduleData.getRow("ExportScheduleConfigurations");
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("Task_Input"));
         selectQuery.addSelectColumn(Column.getColumn("Task_Input", "INSTANCE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("Task_Input", "SCHEDULE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("Task_Input", "SCHEDULE_TIME"));
         Criteria criteria = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleRow.get("SCHEDULE_ID"), 0);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         Row taskInput = dataObject.getRow("Task_Input", criteria);
         Timestamp updatedVal = (Timestamp)scheduleData.getFirstValue("Task_Input", "SCHEDULE_TIME");
         if (taskInput.get("SCHEDULE_TIME") == null || updatedVal.compareTo((Timestamp)taskInput.get("SCHEDULE_TIME")) != 0) {
            taskInput.set("SCHEDULE_TIME", updatedVal);
            dataObject.updateRow(taskInput);
            CommonUtil.getPersistence().update(dataObject);
            return true;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return false;
   }

   public static ArrayList<String> deleteExportSchedule(JSONArray exportIDarray) throws BaseStatusCode {
      ArrayList<String> scheduleNames = new ArrayList<>();
      if (exportIDarray.length() != 0) {
         try {
            Long[] exportIDs = JSONUtil.toLongArray(exportIDarray);
            SelectQuery query = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
            query.addJoin(new Join("ExportScheduleConfigurations", "ExportScheduleHistory", new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 1));
            query.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"));
            query.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"));
            query.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_DISPLAY_NAME"));
            query.addSelectColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_ID", "HISTORY_EXPORT_ID"));
            query.addSelectColumn(Column.getColumn("ExportScheduleHistory", "DOWNLOAD_PATH"));
            query.addSelectColumn(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"));
            query.setCriteria(new Criteria(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"), exportIDs, 8));
            JSONArray scheduleIDs = new JSONArray();
            DataObject dobj = CommonUtil.getPersistence().get(query);
            Set<String> deletedFiles = new HashSet<>();
            Iterator iter = dobj.getRows("ExportScheduleHistory");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               String filePath = (String)row.get("DOWNLOAD_PATH");
               FileUtil.deleteFile(filePath);
               deletedFiles.add(filePath);
               File zipArchive = new File(FilenameUtils.removeExtension(filePath) + ".zip");
               if (zipArchive.exists()) {
                  FileUtil.deleteFile(zipArchive);
               }
            }

            for (Entry<Long, ExportStatusUpdater> exportHistoryData : ExportHistory.getInstance().getExportsData(null, 2147483647L).entrySet()) {
               ExportStatusUpdater updater = exportHistoryData.getValue();
               Long exportId = exportHistoryData.getKey();
               if (deletedFiles.contains(updater.getFilePath())) {
                  ExportHistory.getInstance().remove(exportId, null);
               }
            }

            iter = dobj.getRows("ExportScheduleConfigurations");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               scheduleNames.add((String)row.get("SCHEDULE_DISPLAY_NAME"));
               scheduleIDs.put(row.get("SCHEDULE_ID"));
            }

            SchedulerUtil.deleteSchedule(scheduleIDs);
         } catch (JSONException | DataAccessException var12) {
            var12.printStackTrace();
            throw BaseStatusCode.getBaseStatusCode(7433);
         }
      }

      return scheduleNames;
   }

   public static boolean isActionAllowed(long reportID, long userID) {
      boolean isAdmin = false;

      try {
         isAdmin = UserHandler.isAdmin(userID);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      if (isAdmin) {
         return true;
      } else {
         Criteria crit = new Criteria(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"), reportID, 0);
         crit = crit.and(new Criteria(Column.getColumn("ExportScheduleConfigurations", "USER_ID"), userID, 0));
         return DBUtil.getCount("ExportScheduleConfigurations", crit) > 0L;
      }
   }

   public static boolean isActionAllowed(JSONArray exportIdArray, long userID) {
      boolean isAdmin = false;

      try {
         isAdmin = UserHandler.isAdmin(userID);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      if (isAdmin) {
         return true;
      } else {
         try {
            Long[] exportIdLongArray = JSONUtil.toLongArray(exportIdArray);
            Criteria crit = new Criteria(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"), exportIdLongArray, 8);
            crit = crit.and(new Criteria(Column.getColumn("ExportScheduleConfigurations", "USER_ID"), userID, 0));
            return DBUtil.getCount("ExportScheduleConfigurations", crit) == exportIdLongArray.length;
         } catch (Exception var6) {
            return false;
         }
      }
   }

   public static String getFileNameFromExportHistoryTable(Long historyID) throws DataAccessException {
      SelectQueryImpl query = new SelectQueryImpl(Table.getTable("ExportScheduleHistory"));
      query.addSelectColumn(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"));
      query.addSelectColumn(Column.getColumn("ExportScheduleHistory", "DOWNLOAD_PATH"));
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"), historyID, 0);
      query.setCriteria(criteria);
      DataObject dObj = com.manageengine.ads.fw.common.util.CommonUtil.getPersistence().get(query);
      return dObj.getFirstValue("ExportScheduleHistory", "DOWNLOAD_PATH").toString();
   }

   public static ArrayList<String> getScheduleNameForExportID(JSONArray exportIdArray) throws DataAccessException, JSONException {
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"), JSONUtil.toLongArray(exportIdArray), 8);
      DataObject dobj = CommonUtil.getPersistence().get("ExportScheduleConfigurations", criteria);
      ArrayList<String> scheduleName = new ArrayList<>();
      Iterator iter = dobj.getRows("ExportScheduleConfigurations");

      while (iter.hasNext()) {
         Row row = (Row)iter.next();
         scheduleName.add((String)row.get("SCHEDULE_DISPLAY_NAME"));
      }

      return scheduleName;
   }
}
