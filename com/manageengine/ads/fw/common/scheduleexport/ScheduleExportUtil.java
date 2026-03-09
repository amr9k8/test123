package com.manageengine.ads.fw.common.scheduleexport;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.export.ExportManager;
import com.manageengine.ads.fw.common.scheduleexport.adapter.ScheduleExportModuleAdapter;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletResponse;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ScheduleExportUtil {
   private static final Logger LOGGER = Logger.getLogger(ScheduleExportUtil.class.getName());
   private static final String DEFAULT_DATE_FORMAT = "yyyy-M-d H:m:s";

   public static void deleteExportHistory(JSONArray exportids) throws Exception {
      Long[] exportIds = JSONUtil.toLongArray(exportids);
      Persistence persistence = ObjectFactory.getInstance().getDBAdapter().getCachedWritePersistence();
      DeleteQueryImpl deleteQuery = new DeleteQueryImpl("ADSExportHistory");
      Criteria crit = new Criteria(Column.getColumn("ADSExportHistory", "EXPORT_ID"), exportIds, 8);
      deleteQuery.setCriteria(crit);
      persistence.delete(deleteQuery);
   }

   public static void deleteExportFiles(JSONArray fileNames) throws Exception {
      for (Object fileName : fileNames) {
         ObjectFactory.getInstance().getFileAdapter().deleteUserFile(fileName.toString());
      }
   }

   static long updateExportHistory(long scheduleId, long startTime, long endTime, String module) throws Exception {
      long exportId = getExportId(scheduleId);
      LOGGER.log(Level.INFO, "Going to update history table with schedule id : {0} and export id: {1}", new Object[]{scheduleId, exportId});
      handleExportHistoryLimits(exportId, module);
      DataObject dataObject = new WritableDataObject();
      Row rowExp = new Row("ExportScheduleHistory");
      rowExp.set("EXPORT_ID", exportId);
      rowExp.set("EXPORT_START_TIME", startTime);
      rowExp.set("EXPORT_END_TIME", endTime);
      rowExp.set("EXPORT_STATUS", String.valueOf(ScheduleExportConstants.ExportStatus.INPROGRESS.ordinal()));
      rowExp.set("NOTIFICATION_STATUS", "-");
      dataObject.addRow(rowExp);
      ObjectFactory.getInstance().getDBAdapter().getPersistence().add(dataObject);
      return Long.parseLong(rowExp.get("HISTORY_ID").toString());
   }

   public static void updateHistoryTable(long historyId, String... columnVsValue) throws DataAccessException {
      UpdateQueryImpl updateQuery = new UpdateQueryImpl("ExportScheduleHistory");

      for (int i = 0; i < columnVsValue.length; i += 2) {
         updateQuery.setUpdateColumn(columnVsValue[i], columnVsValue[i + 1]);
      }

      updateQuery.setCriteria(new Criteria(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"), historyId, 0));
      DBHandler.getPersistence().update(updateQuery);
   }

   public static void handleExportHistoryLimits(long exportId, String module) throws Exception {
      DataObject dObj = getScheduleExportAndHistoryDO(exportId);
      long frequency = Long.parseLong(dObj.getFirstRow("ExportScheduleConfigurations").get("EXPORT_FREQUENCY").toString());
      boolean isHourly = frequency == ScheduleExportConstants.ExportFrequency.HOURLY.ordinal();
      int totalCount = dObj.size("ExportScheduleHistory");
      int exportHistoryMaxCount = isHourly
         ? ScheduleExportConstants.MAX_SCHEDULE_EXPORT_HISTORY_LIMIT_PER_FREQUENCY
         : ScheduleExportConstants.MAX_SCHEDULE_EXPORT_HISTORY_LIMIT;
      if (totalCount >= exportHistoryMaxCount) {
         long scheduleId = getScheduleId(exportId);
         int limit = totalCount - exportHistoryMaxCount + 1;
         ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)ObjectFactory.getInstance()
            .getImpl(module + "_" + "SCHEDULE_EXPORT_IMPL_CLASS");
         scheduleExportModuleAdapter.removeScheduleHistoryFiles(new JSONArray().put(scheduleId), true);
         DeleteQueryImpl deleteQuery = new DeleteQueryImpl("ExportScheduleHistory");
         deleteQuery.addSortColumn(new SortColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_START_TIME"), true));
         deleteQuery.setCriteria(new Criteria(Column.getColumn("ExportScheduleHistory", "EXPORT_ID"), exportId, 0));
         deleteQuery.setLimit(limit);
         ObjectFactory.getInstance().getDBAdapter().getPersistence().delete(deleteQuery);
      }
   }

   public static long getScheduleId(long exportId) throws Exception {
      SelectQuery sql = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      sql.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"));
      sql.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"));
      Criteria crit = new Criteria(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"), exportId, 0);
      sql.setCriteria(crit);
      DataObject dObj = DBHandler.getPersistence().get(sql);
      return (Long)dObj.getFirstRow("ExportScheduleConfigurations").get("SCHEDULE_ID");
   }

   public static void updateExportNotification(long historyId, Object status, String mode) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"), historyId, 0);
      DataObject dataObject = DBHandler.getPersistence().get("ExportScheduleHistory", criteria);
      JSONObject statusObj = new JSONObject();
      JSONObject mailObj = new JSONObject();
      JSONObject smsObj = new JSONObject();
      if (!dataObject.getFirstRow("ExportScheduleHistory").get("NOTIFICATION_STATUS").equals("-")) {
         statusObj = new JSONObject(dataObject.getFirstRow("ExportScheduleHistory").get("NOTIFICATION_STATUS").toString());
      }

      boolean failCheck = status.toString().toLowerCase().contains("fail") || status.toString().toLowerCase().contains("false");
      if (mode.equalsIgnoreCase("mail")) {
         if (failCheck) {
            mailObj.put("status", "failed");
            mailObj.put("statusMsg", "ads.notification_template.mail_not_sent");
         } else {
            mailObj.put("status", "success");
            mailObj.put("statusMsg", "ads.notification_template.mail_sent");
         }

         statusObj.put("mail", mailObj);
      } else {
         if (failCheck) {
            smsObj.put("status", "failed");
            smsObj.put("statusMsg", "ads.notification_template.sms_not_sent");
         } else {
            smsObj.put("status", "success");
            smsObj.put("statusMsg", "ads.notification_template.sms_sent");
         }

         statusObj.put("sms", smsObj);
      }

      Row row = dataObject.getFirstRow("ExportScheduleHistory");
      row.set("NOTIFICATION_STATUS", statusObj.toString());
      dataObject.updateRow(row);
      DBHandler.getPersistence().update(dataObject);
   }

   public static DataObject getScheduleExportAndHistoryDO(long exportId) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      selectQuery.addJoin(new Join("ExportScheduleConfigurations", "ExportScheduleHistory", new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleHistory", "*"));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_START_TIME"), false));
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"), exportId, 0);
      selectQuery.setCriteria(criteria);
      return DBHandler.getPersistence().get(selectQuery);
   }

   public static void processExportResponse(JSONArray exportFileList, OutputStream os, String password) throws Exception {
      ZipOutputStream zos = null;

      try {
         if (password != null && !password.isEmpty()) {
            zos = new ZipOutputStream(new BufferedOutputStream(os), password.toCharArray());
         } else {
            zos = new ZipOutputStream(new BufferedOutputStream(os));
         }

         int counter = 0;

         for (Object fileName : exportFileList) {
            BufferedInputStream bin = new BufferedInputStream(ObjectFactory.getInstance().getFileAdapter().readUserFile(fileName.toString()));
            zos.putNextEntry(ExportManager.getZipParams(fileName.toString(), password));
            byte[] buff = new byte[8192];

            int len;
            try {
               while ((len = bin.read(buff)) > 0) {
                  zos.write(buff, 0, len);
                  if (++counter % 5000 == 0) {
                     zos.flush();
                  }
               }
            } finally {
               zos.closeEntry();
               IOUtils.closeQuietly(bin);
            }
         }
      } finally {
         IOUtils.closeQuietly(zos);
      }
   }

   public static void addToSchedule(JSONObject configurationParams, long userId, long scheduleId, int export_type) throws DataAccessException {
      DataObject dataObject = new WritableDataObject();
      Row rowExp = new Row("ExportScheduleConfigurations");
      rowExp.set("SCHEDULE_ID", scheduleId);
      rowExp.set("SCHEDULE_DISPLAY_NAME", configurationParams.get("SCHEDULE_DISPLAY_NAME"));
      rowExp.set("EXPORT_FREQUENCY", configurationParams.get("EXPORT_FREQUENCY"));
      rowExp.set("EXPORT_FORMAT", configurationParams.getInt("EXPORT_FORMAT") == 1 ? "PDF" : "CSV");
      rowExp.set("USER_ID", userId);
      rowExp.set("ADDITIONAL_PARAMS", "{}");
      rowExp.set("EXPORT_TIME_TYPE", export_type);
      rowExp.set("TABLE_NAME", configurationParams.getString("MODULE"));
      rowExp.set("REQ_UNIQUE_ID", "-1");
      dataObject.addRow(rowExp);
      DBHandler.getPersistence().add(dataObject);
   }

   public static void mappingScheduleVsTemplate(long templateId, long exportId) throws DataAccessException {
      DataObject dataObject = new WritableDataObject();
      Row row = new Row("ExportScheduleVsNotificationTemplates");
      row.set("EXPORT_ID", exportId);
      row.set("NOTIFICATION_TEMPLATE_ID", templateId);
      dataObject.addRow(row);
      DBHandler.getPersistence().add(dataObject);
   }

   public static void addToParams(JSONObject exportParams, JSONObject configurationParams, long exportId) throws DataAccessException {
      DataObject dataObject = new WritableDataObject();
      exportParams.put("EXPORT_FORMAT", configurationParams.get("EXPORT_FORMAT"));
      exportParams.put("SCHEDULE_DISPLAY_NAME", configurationParams.get("SCHEDULE_DISPLAY_NAME"));
      Iterator<?> itr = exportParams.keys();

      while (itr.hasNext()) {
         String key = (String)itr.next();
         Object value = exportParams.opt(key);
         if (value != null) {
            Row row = new Row("ExportScheduleParams");
            row.set("EXPORT_ID", exportId);
            row.set("KEY", key);
            row.set("VALUE", value);
            dataObject.addRow(row);
         }
      }

      Row addConfigurationParamsRow = new Row("ExportScheduleParams");
      addConfigurationParamsRow.set("EXPORT_ID", exportId);
      addConfigurationParamsRow.set("KEY", "SCHEDULE_CONFIGURATION_PARAMS");
      addConfigurationParamsRow.set("VALUE", configurationParams);
      dataObject.addRow(addConfigurationParamsRow);
      Row addExportParamsRow = new Row("ExportScheduleParams");
      addExportParamsRow.set("EXPORT_ID", exportId);
      addExportParamsRow.set("KEY", "SCHEDULE_EXPORT_PARAMS");
      addExportParamsRow.set("VALUE", exportParams);
      dataObject.addRow(addExportParamsRow);
      Row addScheduleStatusRow = new Row("ExportScheduleParams");
      addScheduleStatusRow.set("EXPORT_ID", exportId);
      addScheduleStatusRow.set("KEY", "STATUS");
      addScheduleStatusRow.set("VALUE", true);
      dataObject.addRow(addScheduleStatusRow);
      DBHandler.getPersistence().add(dataObject);
   }

   public static JSONObject getJobParams(String module, String scheduleName, long scheduleTime) {
      JSONObject jobParams = new JSONObject();
      jobParams.put("SCHEDULE_NAME", scheduleName);
      jobParams.put("SCHEDULE_CLASS", ObjectFactory.getServiceProperty("ads.schedule_export.job_class"));
      jobParams.put("MODULE", module);
      jobParams.put("THREAD_POOL", ObjectFactory.getServiceProperty("ads.schedule_export.threadpool"));
      JSONObject retryRepititionTime = new JSONObject();
      retryRepititionTime.put("MINUTES", 5);
      jobParams.put("RETRY_TIME", retryRepititionTime);
      jobParams.put("FAIL_MAX_COUNT", 3);
      if (scheduleTime != -1L) {
         jobParams.put("SCHEDULE_TIME", scheduleTime);
      }

      return jobParams;
   }

   public static long triggerSchedule(JSONObject params) throws Exception {
      int scheduleFrequency = params.getInt("EXPORT_FREQUENCY");
      String module = params.getString("MODULE");
      long scheduleId;
      if (scheduleFrequency == ScheduleExportConstants.ExportFrequency.ONLY_ONCE.ordinal()) {
         JSONObject jobParams = getJobParams(params, module);
         scheduleId = (Long)ObjectFactory.getInstance().getScheduler().addOneTimeSchedule(jobParams, null).get("ScheduleId");
      } else if (scheduleFrequency == ScheduleExportConstants.ExportFrequency.HOURLY.ordinal()) {
         JSONObject jobParams = getJobParams(params, module);
         scheduleId = (Long)ObjectFactory.getInstance().getScheduler().addPeriodicRepetitiveSchedule(jobParams, null).get("ScheduleId");
      } else {
         JSONObject jobParams = getJobParams(params, module);
         scheduleId = (Long)ObjectFactory.getInstance().getScheduler().addCalenderRepetitiveSchedule(jobParams, null).get("ScheduleId");
      }

      return scheduleId;
   }

   public static void updateTriggeredSchedule(JSONObject params, long scheduleId) throws Exception {
      int scheduleFrequency = params.getInt("EXPORT_FREQUENCY");
      String module = params.getString("MODULE");
      if (scheduleFrequency == ScheduleExportConstants.ExportFrequency.ONLY_ONCE.ordinal()) {
         JSONObject jobParams = getJobParams(params, module);
         ObjectFactory.getInstance().getScheduler().updateOneTimeJob(scheduleId, jobParams);
      } else if (scheduleFrequency == ScheduleExportConstants.ExportFrequency.HOURLY.ordinal()) {
         JSONObject jobParams = getJobParams(params, module);
         ObjectFactory.getInstance().getScheduler().updatePeriodicRepetitiveSchedule(scheduleId, jobParams);
      } else {
         JSONObject jobParams = getJobParams(params, module);
         ObjectFactory.getInstance().getScheduler().updateCalenderRepetitiveSchedule(scheduleId, jobParams);
      }
   }

   public static JSONObject getJobParams(JSONObject params, String module) {
      int scheduleFrequency = params.getInt("EXPORT_FREQUENCY");
      JSONObject jobParams;
      if (scheduleFrequency == ScheduleExportConstants.ExportFrequency.ONLY_ONCE.ordinal()) {
         JSONObject time = params.getJSONObject("TIME");
         long scheduleAt = time.getLong("SCHEDULE_AT");
         jobParams = getJobParams(module, params.getString("SCHEDULE_DISPLAY_NAME"), scheduleAt);
      } else if (scheduleFrequency == ScheduleExportConstants.ExportFrequency.HOURLY.ordinal()) {
         JSONObject configurationParams = new JSONObject();
         configurationParams.put("TIME", params.getJSONObject("TIME"));
         configurationParams.put("EXPORT_FREQUENCY", 1);
         long scheduleAt = getNextSchedule(configurationParams);
         jobParams = getJobParams(module, params.getString("SCHEDULE_DISPLAY_NAME"), scheduleAt);
         JSONObject reqtime = new JSONObject();
         reqtime.put("DAY", 0);
         reqtime.put("HOUR", 0);
         reqtime.put("MINUTES", 60);
         reqtime.put("SECONDS", 0);
         jobParams.put("TIME", reqtime);
         Date start_date = new Date(scheduleAt);
         jobParams.put("START_DATE", start_date);
      } else {
         JSONObject configurationParams = new JSONObject();
         configurationParams.put("TIME", params.getJSONObject("TIME"));
         configurationParams.put("EXPORT_FREQUENCY", params.getLong("EXPORT_FREQUENCY"));
         long scheduleAt = getNextSchedule(configurationParams);
         jobParams = getJobParams(module, params.getString("SCHEDULE_DISPLAY_NAME"), scheduleAt);
         jobParams.put("TIME", params.getJSONObject("TIME"));
         String repititionType = "MONTHLY";
         if (scheduleFrequency == 2) {
            repititionType = "DAILY";
         } else if (scheduleFrequency == 3) {
            repititionType = "WEEKLY";
         }

         jobParams.put("REPETITION_TYPE", repititionType);
      }

      return jobParams;
   }

   public static void updateScheduleVsTemplateMapping(long exportId, long templateId) throws Exception {
      UpdateQueryImpl updateQuery = new UpdateQueryImpl("ExportScheduleVsNotificationTemplates");
      updateQuery.setUpdateColumn("NOTIFICATION_TEMPLATE_ID", templateId);
      updateQuery.setCriteria(new Criteria(Column.getColumn("ExportScheduleVsNotificationTemplates", "EXPORT_ID"), exportId, 0));
      DBHandler.getPersistence().update(updateQuery);
   }

   public static void updateParams(JSONObject exportParams, JSONObject configurationParams, long exportId) throws Exception {
      SelectQuery sql = new SelectQueryImpl(Table.getTable("ExportScheduleParams"));
      sql.addSelectColumn(Column.getColumn("ExportScheduleParams", "*"));
      Criteria crit = new Criteria(Column.getColumn("ExportScheduleParams", "EXPORT_ID"), exportId, 0);
      sql.setCriteria(crit);
      DataObject dObj = DBHandler.getPersistence().get(sql);
      exportParams.put("EXPORT_FORMAT", configurationParams.get("EXPORT_FORMAT"));
      if (!dObj.isEmpty()) {
         Iterator<?> rows = dObj.getRows("ExportScheduleParams");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            String key = row.get("KEY").toString();
            if (!key.equals("SCHEDULE_CONFIGURATION_PARAMS") && !key.equals("SCHEDULE_EXPORT_PARAMS")) {
               if (exportParams.has(key)) {
                  row.set("VALUE", exportParams.opt(key));
                  dObj.updateRow(row);
               }
            } else if (key.equals("SCHEDULE_CONFIGURATION_PARAMS")) {
               row.set("VALUE", configurationParams.toString());
               dObj.updateRow(row);
            } else {
               row.set("VALUE", exportParams.toString());
               dObj.updateRow(row);
            }
         }
      }

      DBHandler.getPersistence().update(dObj);
   }

   public static long getExportId(long scheduleId) throws Exception {
      SelectQuery sql = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      sql.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "*"));
      Criteria crit = new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"), scheduleId, 0);
      sql.setCriteria(crit);
      DataObject dObj = DBHandler.getPersistence().get(sql);
      return (Long)dObj.getFirstRow("ExportScheduleConfigurations").get("EXPORT_ID");
   }

   public static JSONArray getExportIds(JSONArray scheduleids) throws Exception {
      Long[] scheduleIds = JSONUtil.toLongArray(scheduleids);
      SelectQuery sql = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      sql.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "*"));
      Criteria crit = new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"), scheduleIds, 8);
      sql.setCriteria(crit);
      DataObject dataObject = DBHandler.getPersistence().get(sql);
      Iterator<?> itr = dataObject.getRows("ExportScheduleConfigurations");
      JSONArray exportIds = new JSONArray();

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         exportIds.put(row.get("EXPORT_ID"));
      }

      return exportIds;
   }

   public static void reloadExportHistory(long newScheduleId, DataObject dataObject, long frequency) throws Exception {
      Iterator<?> itr = dataObject.getRows("ExportScheduleHistory");
      boolean isHourly = frequency == ScheduleExportConstants.ExportFrequency.HOURLY.ordinal();
      int exportHistoryMaxCount = isHourly
         ? ScheduleExportConstants.MAX_SCHEDULE_EXPORT_HISTORY_LIMIT_PER_FREQUENCY
         : ScheduleExportConstants.MAX_SCHEDULE_EXPORT_HISTORY_LIMIT;
      long newExportId = getExportId(newScheduleId);

      DataObject dObj;
      for (dObj = new WritableDataObject(); itr.hasNext() && exportHistoryMaxCount > 0; exportHistoryMaxCount--) {
         Row row = (Row)itr.next();
         Row rowExp = new Row("ExportScheduleHistory");
         rowExp.set("EXPORT_ID", newExportId);
         rowExp.set("EXPORT_START_TIME", row.get("EXPORT_START_TIME"));
         rowExp.set("EXPORT_END_TIME", row.get("EXPORT_END_TIME"));
         rowExp.set("DOWNLOAD_PATH", row.get("DOWNLOAD_PATH"));
         rowExp.set("EXPORT_STATUS", row.get("EXPORT_STATUS"));
         rowExp.set("NOTIFICATION_STATUS", row.get("NOTIFICATION_STATUS"));
         rowExp.set("EXPORT_DETAILS", row.get("EXPORT_DETAILS"));
         dObj.addRow(rowExp);
      }

      DBHandler.getPersistence().add(dObj);
   }

   public static Long getNextSchedule(JSONObject configurationParams) {
      Calendar calendar = Calendar.getInstance();
      JSONObject time = configurationParams.getJSONObject("TIME");
      TimeZone timeZone = TimeZone.getTimeZone(time.getString("TIME_ZONE"));
      calendar.setTimeZone(timeZone);
      long currentTime = calendar.getTimeInMillis();
      int frequency = configurationParams.getInt("EXPORT_FREQUENCY");
      if (frequency == ScheduleExportConstants.ExportFrequency.ONLY_ONCE.ordinal()) {
         long scheduleAt = time.getLong("SCHEDULE_AT");
         calendar.setTimeInMillis(scheduleAt);
      } else {
         if (frequency == ScheduleExportConstants.ExportFrequency.HOURLY.ordinal()) {
            int minute = time.getInt("MINUTES");
            return getHourlyNextSchedule(timeZone, minute);
         }

         if (frequency == ScheduleExportConstants.ExportFrequency.DAILY.ordinal()) {
            calendar.set(5, calendar.get(5));
            int hour = time.getInt("HOUR");
            int minute = time.getInt("MINUTES");
            calendar.set(13, 0);
            calendar.set(12, minute);
            calendar.set(11, hour);
            if (currentTime > calendar.getTimeInMillis()) {
               calendar.add(5, 1);
            }
         } else if (frequency == ScheduleExportConstants.ExportFrequency.WEEKLY.ordinal()) {
            int day = time.getInt("DAY_OF_WEEK");
            int hour = time.getInt("HOUR");
            int minute = time.getInt("MINUTES");
            calendar.set(13, 0);
            calendar.set(12, minute);
            calendar.set(11, hour);
            calendar.set(7, day);
            if (currentTime > calendar.getTimeInMillis()) {
               calendar.set(7, day);
               calendar.add(5, 7);
            }
         } else if (frequency == ScheduleExportConstants.ExportFrequency.MONTHLY.ordinal()) {
            int date = time.getInt("DATE_OF_MONTH");
            int hour = time.getInt("HOUR");
            int minute = time.getInt("MINUTES");
            calendar.set(5, date);
            calendar.set(13, 0);
            calendar.set(12, minute);
            calendar.set(11, hour);
            if (currentTime > calendar.getTimeInMillis()) {
               calendar.add(2, 1);
            }
         }
      }

      return calendar.getTimeInMillis();
   }

   public static void addSchedule(JSONObject scheduleParams) throws Exception {
      JSONObject configurationParams = scheduleParams.getJSONObject("SCHEDULE_CONFIGURATION_PARAMS");
      JSONObject exportParams = scheduleParams.getJSONObject("SCHEDULE_EXPORT_PARAMS");
      long userId = (Long)scheduleParams.get("userId");
      int export_type = exportParams.getInt("EXPORT_TIME_TYPE");
      long scheduleId = triggerSchedule(configurationParams);
      addToSchedule(configurationParams, userId, scheduleId, export_type);
      long exportId = getExportId(scheduleId);
      mappingScheduleVsTemplate(configurationParams.getLong("NOTIFICATION_TEMPLATE_ID"), exportId);
      addToParams(exportParams, configurationParams, exportId);
   }

   public static void enableDisableSchedule(JSONObject enableDisableObj) throws Exception {
      JSONArray scheduleIds = enableDisableObj.getJSONArray("scheduleIds");
      boolean status = enableDisableObj.getBoolean("status");
      ObjectFactory.getInstance().getScheduler().enableOrDisableSchedule(scheduleIds, status);
      JSONArray exportIds = getExportIds(scheduleIds);
      enableOrDisableSchedule(exportIds, status);
   }

   public static void updateSchedule(JSONObject scheduleParams) throws Exception {
      long exportId = scheduleParams.getLong("exportId");
      DataObject dataObject = (DataObject)scheduleParams.get("exportHistoryDO");
      JSONObject configurationParams = scheduleParams.getJSONObject("SCHEDULE_CONFIGURATION_PARAMS");
      JSONObject exportParams = scheduleParams.getJSONObject("SCHEDULE_EXPORT_PARAMS");
      long scheduleAt = getNextSchedule(configurationParams);
      exportParams.put("NEXT_SCHEDULE", scheduleAt);
      long notificationId = configurationParams.getLong("NOTIFICATION_TEMPLATE_ID");
      if (!dataObject.isEmpty()) {
         Row rowExp = dataObject.getFirstRow("ExportScheduleConfigurations");
         rowExp.set("SCHEDULE_DISPLAY_NAME", configurationParams.get("SCHEDULE_DISPLAY_NAME"));
         rowExp.set("EXPORT_FREQUENCY", configurationParams.get("EXPORT_FREQUENCY"));
         rowExp.set("EXPORT_FORMAT", configurationParams.getInt("EXPORT_FORMAT") == 1 ? "PDF" : "CSV");
         rowExp.set("EXPORT_TIME_TYPE", exportParams.get("EXPORT_TIME_TYPE"));
         dataObject.updateRow(rowExp);
         DBHandler.getPersistence().update(dataObject);
      }

      updateScheduleVsTemplateMapping(exportId, notificationId);
      updateParams(exportParams, configurationParams, exportId);
   }

   public static String getModuleName(long scheduleId) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"), scheduleId, 0);
      DataObject dataObject = DBHandler.getPersistence().get("ExportScheduleConfigurations", criteria);
      return dataObject.getRow("ExportScheduleConfigurations").get("TABLE_NAME").toString();
   }

   public static ArrayList<String> getExportFiles(JSONArray exportids) throws Exception {
      Long[] exportIds = JSONUtil.toLongArray(exportids);
      SelectQuery sQuery = new SelectQueryImpl(Table.getTable("ADSExportHistory"));
      sQuery.addSelectColumn(Column.getColumn("ADSExportHistory", "*"));
      Criteria crit = new Criteria(Column.getColumn("ADSExportHistory", "EXPORT_ID"), exportIds, 8);
      sQuery.setCriteria(crit);
      DataObject dObject = DBHandler.getCachedReadPersistence().get(sQuery);
      Iterator<?> iter = dObject.getRows("ADSExportHistory");
      ArrayList<String> filesName = new ArrayList<>();

      while (iter.hasNext()) {
         Row row = (Row)iter.next();
         filesName.add(row.get("FILE_NAME").toString());
      }

      return filesName;
   }

   public static void enableOrDisableSchedule(JSONArray exportIds, boolean status) throws Exception {
      for (int i = 0; i < exportIds.length(); i++) {
         long exportId = exportIds.getLong(i);
         SelectQuery sql = new SelectQueryImpl(Table.getTable("ExportScheduleParams"));
         sql.addSelectColumn(Column.getColumn("ExportScheduleParams", "*"));
         Criteria crit = new Criteria(Column.getColumn("ExportScheduleParams", "EXPORT_ID"), exportId, 0);
         sql.setCriteria(crit);
         DataObject dObj = DBHandler.getPersistence().get(sql);
         if (!dObj.isEmpty()) {
            Iterator<?> rows = dObj.getRows("ExportScheduleParams");

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               String key = row.get("KEY").toString();
               if (key.equals("STATUS")) {
                  row.set("VALUE", status);
                  dObj.updateRow(row);
               }
            }
         }

         DBHandler.getPersistence().update(dObj);
      }
   }

   public static JSONObject getStartAndEndTime(int exportTimeType) throws JSONException {
      JSONObject date = new JSONObject();
      Calendar calendar = Calendar.getInstance();
      JSONObject dateTimeObj = PersonalizeUtil.getDateTimeFormat(UserHandler.getUserId());
      TimeZone timeZone = TimeZone.getTimeZone(dateTimeObj.getString("TIME_ZONE_STRING"));
      calendar.setTimeZone(timeZone);
      if (exportTimeType == ScheduleExportConstants.ExportTimeRange.PREVIOUS_HOUR.ordinal()) {
         calendar.add(10, -1);
         calendar.set(13, 0);
         calendar.set(12, 0);
         date.put("startDate", calendar.getTimeInMillis());
         calendar.set(13, 59);
         calendar.set(12, 59);
         date.put("endDate", calendar.getTimeInMillis());
      } else if (exportTimeType == ScheduleExportConstants.ExportTimeRange.LAST_1_HOUR.ordinal()) {
         calendar.add(12, -60);
         calendar.add(13, -1);
         date.put("startDate", calendar.getTimeInMillis());
         calendar = Calendar.getInstance();
         date.put("endDate", calendar.getTimeInMillis());
      } else if (exportTimeType == ScheduleExportConstants.ExportTimeRange.PREVIOUS_DAY.ordinal()) {
         calendar.add(5, -1);
         calendar.set(13, 0);
         calendar.set(12, 0);
         calendar.set(11, 0);
         date.put("startDate", calendar.getTimeInMillis());
         calendar.set(13, 59);
         calendar.set(12, 59);
         calendar.set(11, 23);
         date.put("endDate", calendar.getTimeInMillis());
      } else if (exportTimeType == ScheduleExportConstants.ExportTimeRange.LAST_24_HOURS.ordinal()) {
         calendar.add(10, -24);
         calendar.add(13, -1);
         date.put("startDate", calendar.getTimeInMillis());
         calendar = Calendar.getInstance();
         date.put("endDate", calendar.getTimeInMillis());
      } else if (exportTimeType == ScheduleExportConstants.ExportTimeRange.PREVIOUS_WEEK.ordinal()) {
         int i = calendar.get(7) - calendar.getFirstDayOfWeek();
         calendar.add(5, -i - 7);
         calendar.set(11, 0);
         calendar.set(12, 0);
         calendar.set(13, 0);
         date.put("startDate", calendar.getTimeInMillis());
         calendar.add(5, 6);
         calendar.set(11, 23);
         calendar.set(12, 59);
         calendar.set(13, 59);
         date.put("endDate", calendar.getTimeInMillis());
      } else if (exportTimeType == ScheduleExportConstants.ExportTimeRange.LAST_7_DAYS.ordinal()) {
         calendar.add(5, -6);
         calendar.set(11, 0);
         calendar.set(12, 0);
         calendar.set(13, 0);
         date.put("startDate", calendar.getTimeInMillis());
         calendar = Calendar.getInstance();
         calendar.set(11, 23);
         calendar.set(12, 59);
         calendar.set(13, 59);
         date.put("endDate", calendar.getTimeInMillis());
      } else if (exportTimeType == ScheduleExportConstants.ExportTimeRange.PREVIOUS_MONTH.ordinal()) {
         calendar.set(5, 1);
         calendar.add(5, -1);
         calendar.set(13, 59);
         calendar.set(12, 59);
         calendar.set(11, 23);
         date.put("endDate", calendar.getTimeInMillis());
         calendar.set(5, 1);
         calendar.set(13, 0);
         calendar.set(12, 0);
         calendar.set(11, 0);
         date.put("startDate", calendar.getTimeInMillis());
      } else if (exportTimeType == ScheduleExportConstants.ExportTimeRange.LAST_30_DAYS.ordinal()) {
         calendar.add(5, -29);
         calendar.set(11, 0);
         calendar.set(12, 0);
         calendar.set(13, 0);
         date.put("startDate", calendar.getTimeInMillis());
         calendar = Calendar.getInstance();
         calendar.set(11, 23);
         calendar.set(12, 59);
         calendar.set(13, 59);
         date.put("endDate", calendar.getTimeInMillis());
      }

      date.put("dateTimeFilter", 0);
      return date;
   }

   public static void deleteCacheHandlings(long scheduleId) {
      CacheHandler.removeCache(String.valueOf(scheduleId));
      CacheHandler.removeCache(scheduleId + "_failed");
   }

   public static void deleteSchedules(JSONObject scheduleObj) throws Exception {
      boolean deleteHistoryFiles = scheduleObj.optBoolean("deleteHistoryFiles");
      JSONArray scheduleIds = scheduleObj.getJSONArray("scheduleIds");
      long scheduleId = scheduleIds.getLong(0);
      String module = getModuleName(scheduleId);
      if (deleteHistoryFiles) {
         ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)ObjectFactory.getInstance()
            .getImpl(module + "_" + "SCHEDULE_EXPORT_IMPL_CLASS");
         scheduleExportModuleAdapter.removeScheduleHistoryFiles(scheduleIds, false);
      }

      ObjectFactory.getInstance().getScheduler().deleteSchedule(scheduleIds);
      Long[] scheduleids = JSONUtil.toLongArray(scheduleIds);
      DeleteQueryImpl deleteQuery = new DeleteQueryImpl("ExportScheduleConfigurations");
      Criteria crit = new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"), scheduleids, 8);
      deleteQuery.setCriteria(crit);
      DBHandler.getPersistence().delete(deleteQuery);
      LOGGER.log(Level.INFO, "Schedules deleted successfully for Ids: {0}", scheduleIds);
   }

   public static Object getExportScheduleParamsValue(DataObject dataObject, long exportId, String paramName) throws DataAccessException {
      Criteria scheduleIdCriteria = new Criteria(Column.getColumn("ExportScheduleParams", "EXPORT_ID"), exportId, 0);
      Criteria paramCriteria = new Criteria(Column.getColumn("ExportScheduleParams", "KEY"), paramName, 0);
      if (!dataObject.isEmpty()) {
         Row row = dataObject.getRow("ExportScheduleParams", scheduleIdCriteria.and(paramCriteria));
         if (row != null) {
            return row.get("VALUE");
         }
      }

      return null;
   }

   public static DataObject getExportScheduleParamsDO(Long[] exportIds) throws DataAccessException {
      SelectQuery sql = new SelectQueryImpl(Table.getTable("ExportScheduleParams"));
      sql.addSelectColumn(Column.getColumn("ExportScheduleParams", "*"));
      Criteria crit = new Criteria(Column.getColumn("ExportScheduleParams", "EXPORT_ID"), exportIds, 8);
      sql.setCriteria(crit);
      return DBHandler.getPersistence().get(sql);
   }

   public static String getDownloadFile(long historyId) throws Exception {
      Criteria crit = new Criteria(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"), historyId, 0);
      DataObject dobj = DBHandler.getPersistence().get("ExportScheduleHistory", crit);
      return dobj.getRow("ExportScheduleHistory") != null ? dobj.getRow("ExportScheduleHistory").get("DOWNLOAD_PATH").toString() : null;
   }

   protected static void fillResponse(String contentType, HttpServletResponse response, InputStream inputStream) throws IOException {
      response.setContentType(contentType);

      try (
         BufferedInputStream bin = new BufferedInputStream(inputStream);
         BufferedOutputStream bout = new BufferedOutputStream(response.getOutputStream());
      ) {
         byte[] buff = new byte[32768];

         int len;
         while ((len = bin.read(buff)) > 0) {
            bout.write(buff, 0, len);
         }
      }
   }

   public static void remapDefaultToDeletedTemplates(long templateId) throws DataAccessException {
      SelectQueryImpl selQuery = new SelectQueryImpl(new Table("ADSNotificationTemplates"));
      selQuery.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "MODULE_ID"));
      selQuery.setCriteria(new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0));
      Column moduleColumn = new DerivedColumn("MODULE_ID", selQuery);
      SelectQueryImpl subSelQuery = new SelectQueryImpl(new Table("ADSNotificationTemplates"));
      subSelQuery.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"));
      subSelQuery.setCriteria(new Criteria(Column.getColumn("ADSNotificationTemplates", "MODULE_ID"), moduleColumn, 0));
      subSelQuery.setRange(new Range(0, 1));
      Column defaultTemplateIdColumn = new DerivedColumn("NOTIFICATION_TEMPLATE_ID", subSelQuery);
      updateTemplateParam(defaultTemplateIdColumn, templateId);
      UpdateQueryImpl updateQuery = new UpdateQueryImpl("ExportScheduleVsNotificationTemplates");
      updateQuery.setUpdateColumn("NOTIFICATION_TEMPLATE_ID", defaultTemplateIdColumn);
      updateQuery.setCriteria(new Criteria(Column.getColumn("ExportScheduleVsNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0));
      DBHandler.getPersistence().update(updateQuery);
   }

   public static void updateTemplateParam(Column defaultTemplateIdColumn, long templateId) throws DataAccessException {
      SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("ExportScheduleParams"));
      selectQuery.addJoin(new Join("ExportScheduleParams", "ExportScheduleVsNotificationTemplates", new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleParams", "PARAM_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleParams", "EXPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleParams", "KEY"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleParams", "VALUE"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleVsNotificationTemplates", "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleVsNotificationTemplates", "EXPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleVsNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"));
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleVsNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), templateId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ExportScheduleParams", "KEY"), "SCHEDULE_CONFIGURATION_PARAMS", 0));
      selectQuery.setCriteria(criteria);
      DataObject dataObject = DBHandler.getPersistence().get(selectQuery);
      if (dataObject.size("ExportScheduleParams") != -1) {
         Iterator<?> itr = dataObject.getRows("ExportScheduleParams");
         Criteria crit = new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), defaultTemplateIdColumn, 0);
         Object defaultTemplateId = DBHandler.getPersistence()
            .get("ADSNotificationTemplates", crit)
            .getFirstRow("ADSNotificationTemplates")
            .get("NOTIFICATION_TEMPLATE_ID");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            JSONObject confParams = new JSONObject(row.get("VALUE").toString());
            confParams.put("NOTIFICATION_TEMPLATE_ID", defaultTemplateId);
            row.set("VALUE", confParams);
            dataObject.updateRow(row);
         }

         DBHandler.getPersistence().update(dataObject);
      }
   }

   public static long getEnabledCount(JSONArray scheduleIds) throws Exception {
      Long[] exportIds = JSONUtil.toLongArray(getExportIds(scheduleIds));
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleParams"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleParams", "EXPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleParams", "PARAM_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleParams", "KEY"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleParams", "VALUE"));
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleParams", "KEY"), "STATUS", 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ExportScheduleParams", "VALUE"), true, 0));
      criteria = criteria.and(new Criteria(Column.getColumn("ExportScheduleParams", "EXPORT_ID"), exportIds, 8));
      selectQuery.setCriteria(criteria);
      long count = DBHandler.getPersistence().get(selectQuery).size("ExportScheduleParams");
      return count == -1L ? 0L : count;
   }

   public static Row getExortHistoryDO(long historyId) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"), historyId, 0);
      DataObject dataObject = DBHandler.getPersistence().get("ExportScheduleHistory", criteria);
      return dataObject.isEmpty() ? null : dataObject.getFirstRow("ExportScheduleHistory");
   }

   public static boolean canPerformOperation(long userId, JSONArray scheduleIds) throws Exception {
      if (UserHandler.isAdmin(userId)) {
         return true;
      } else {
         Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"), JSONUtil.toLongArray(scheduleIds), 8);
         criteria = criteria.and(new Criteria(Column.getColumn("ExportScheduleConfigurations", "USER_ID"), userId, 0));
         DataObject dataObject = DBHandler.getPersistence().get("ExportScheduleConfigurations", criteria);
         return dataObject.size("ExportScheduleConfigurations") == scheduleIds.length();
      }
   }

   public static long getHourlyNextSchedule(TimeZone timeZone, int minute) {
      Calendar calendar = Calendar.getInstance(timeZone);
      int year = calendar.get(1);
      int month = calendar.get(2) + 1;
      int day = calendar.get(5);
      int hour = calendar.get(11);
      int min = calendar.get(12);
      if (min > minute) {
         hour++;
      }

      String dateString = year + "-" + month + "-" + day + " " + hour + ":" + minute + ":" + 0;
      DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-M-d H:m:s");
      ZonedDateTime zonedDateTime = ZonedDateTime.of(LocalDateTime.parse(dateString, formatter), ZoneId.of(timeZone.getID()));
      return zonedDateTime.toInstant().toEpochMilli();
   }
}
