package com.manageengine.ads.fw.common.scheduleexport;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.export.ExportHandler;
import com.manageengine.ads.fw.common.feature.FeatureAdapter;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.scheduleexport.adapter.ScheduleExportModuleAdapter;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.InputStream;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class ScheduleExportImpl implements ScheduleExportModuleAdapter {
   private static final Logger LOGGER = Logger.getLogger(ScheduleExportImpl.class.getName());

   @Override
   public long createSchedule(JSONObject scheduleParams) throws Exception {
      FeatureAdapter featureAdapter = ObjectFactory.getInstance().getFeatureAdapter();
      JSONObject configurationParams = scheduleParams.getJSONObject("SCHEDULE_CONFIGURATION_PARAMS");
      String scheduleDisplayName = configurationParams.getString("SCHEDULE_DISPLAY_NAME");
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_DISPLAY_NAME"), scheduleDisplayName, 0);
      DataObject dataObject = DBHandler.getPersistenceObject().get("ExportScheduleConfigurations", criteria);
      if (dataObject.size("ExportScheduleConfigurations") == -1) {
         featureAdapter.validateFeatureLimitAndPersist(
            "SCHEDULE_EXPORT", true, 1L, ScheduleExportUtil.class.getMethod("addSchedule", JSONObject.class), null, scheduleParams
         );
         dataObject = DBHandler.getPersistenceObject().get("ExportScheduleConfigurations", criteria);
         return Long.parseLong(dataObject.getRow("ExportScheduleConfigurations").get("SCHEDULE_ID").toString());
      } else {
         throw BaseStatusCode.getBaseStatusCode(10003);
      }
   }

   @Override
   public long updateSchedule(JSONObject scheduleParams) throws Exception {
      long scheduleId = scheduleParams.getLong("SCHEDULE_ID");
      if (!ScheduleExportUtil.canPerformOperation(UserHandler.getUserId(), new JSONArray().put(scheduleId))) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         FeatureAdapter featureAdapter = ObjectFactory.getInstance().getFeatureAdapter();
         boolean isFrequencyModified = scheduleParams.getBoolean("IS_FREQUENCY_MODIFIED");
         long exportId = ScheduleExportUtil.getExportId(scheduleId);
         DataObject dataObject = ScheduleExportUtil.getScheduleExportAndHistoryDO(exportId);
         SelectQuery sql = new SelectQueryImpl(Table.getTable("ExportScheduleParams"));
         sql.addSelectColumn(Column.getColumn("ExportScheduleParams", "EXPORT_ID"));
         sql.addSelectColumn(Column.getColumn("ExportScheduleParams", "PARAM_ID"));
         sql.addSelectColumn(Column.getColumn("ExportScheduleParams", "KEY"));
         sql.addSelectColumn(Column.getColumn("ExportScheduleParams", "VALUE"));
         Criteria crit = new Criteria(Column.getColumn("ExportScheduleParams", "EXPORT_ID"), exportId, 0);
         sql.setCriteria(crit);
         DataObject dObj = DBHandler.getPersistence().get(sql);
         boolean status = Boolean.parseBoolean(ScheduleExportUtil.getExportScheduleParamsValue(dObj, exportId, "STATUS").toString());
         long userId = Long.parseLong(ScheduleExportUtil.getExportScheduleParamsValue(dObj, exportId, "userId").toString());
         scheduleParams.put("userId", userId);
         if (isFrequencyModified) {
            scheduleId = this.createScheduleFromUpdate(scheduleId, scheduleParams, dataObject);
            if (!status) {
               this.enableOrDisableSchedules(new JSONArray().put(scheduleId), false);
            }

            return scheduleId;
         } else {
            try {
               JSONObject configurationParams = scheduleParams.getJSONObject("SCHEDULE_CONFIGURATION_PARAMS");
               ScheduleExportUtil.updateTriggeredSchedule(configurationParams, scheduleId);
            } catch (Exception var16) {
               if (var16 instanceof NullPointerException || var16.getMessage().contains("No job with job id [ " + scheduleId + " ] is present")) {
                  scheduleId = this.createScheduleFromUpdate(scheduleId, scheduleParams, dataObject);
                  if (!status) {
                     this.enableOrDisableSchedules(new JSONArray().put(scheduleId), false);
                  }
               }
            }

            scheduleParams.put("scheduleId", scheduleId);
            scheduleParams.put("exportId", exportId);
            scheduleParams.put("exportHistoryDO", dataObject);
            featureAdapter.validateFeatureLimitAndPersist(
               "SCHEDULE_EXPORT", true, 0L, ScheduleExportUtil.class.getMethod("updateSchedule", JSONObject.class), null, scheduleParams
            );
            LOGGER.log(Level.INFO, "Schedule updated successfully for ID: {0}", scheduleId);
            return scheduleId;
         }
      }
   }

   public long createScheduleFromUpdate(long scheduleId, JSONObject scheduleParams, DataObject dataObject) throws Exception {
      JSONObject delObj = new JSONObject().put("scheduleIds", new JSONArray().put(scheduleId)).put("deleteHistoryFiles", false);
      FeatureAdapter featureAdapter = ObjectFactory.getInstance().getFeatureAdapter();
      featureAdapter.validateFeatureLimitAndPersist(
         "SCHEDULE_EXPORT", false, 1L, ScheduleExportUtil.class.getMethod("deleteSchedules", JSONObject.class), null, delObj
      );
      long newScheduleId = this.createSchedule(scheduleParams);
      JSONObject configurationParams = scheduleParams.getJSONObject("SCHEDULE_CONFIGURATION_PARAMS");
      long frequency = Long.parseLong(configurationParams.get("EXPORT_FREQUENCY").toString());
      ScheduleExportUtil.reloadExportHistory(newScheduleId, dataObject, frequency);
      LOGGER.log(Level.INFO, "Schedule updated successfully for ID: {0}", scheduleId);
      return newScheduleId;
   }

   @Override
   public long getIdToReadAndWriteFile() {
      return UserHandler.getUserId();
   }

   @Override
   public void enableOrDisableSchedules(JSONArray scheduleIds, boolean status) throws Exception {
      if (!ScheduleExportUtil.canPerformOperation(UserHandler.getUserId(), scheduleIds)) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         FeatureAdapter featureAdapter = ObjectFactory.getInstance().getFeatureAdapter();
         JSONObject enableDisableObj = new JSONObject();
         enableDisableObj.put("scheduleIds", scheduleIds);
         enableDisableObj.put("status", status);
         long count = scheduleIds.length();
         if (status) {
            count -= ScheduleExportUtil.getEnabledCount(scheduleIds);
         }

         featureAdapter.validateFeatureLimitAndPersist(
            "SCHEDULE_EXPORT", status, count, ScheduleExportUtil.class.getMethod("enableDisableSchedule", JSONObject.class), null, enableDisableObj
         );
         LOGGER.log(Level.INFO, "Schedules " + (status ? "enabled" : "disabled") + " successfully for Ids: " + scheduleIds);
      }
   }

   @Override
   public void deleteSchedules(JSONArray scheduleIds) throws Exception {
      if (!ScheduleExportUtil.canPerformOperation(UserHandler.getUserId(), new JSONArray().put(scheduleIds))) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         FeatureAdapter featureAdapter = ObjectFactory.getInstance().getFeatureAdapter();
         JSONObject delObj = new JSONObject().put("scheduleIds", scheduleIds).put("deleteHistoryFiles", true);
         if (scheduleIds.length() != 0) {
            featureAdapter.validateFeatureLimitAndPersist(
               "SCHEDULE_EXPORT",
               false,
               ScheduleExportUtil.getEnabledCount(scheduleIds),
               ScheduleExportUtil.class.getMethod("deleteSchedules", JSONObject.class),
               null,
               delObj
            );
         }
      }
   }

   @Override
   public void deleteUserCreatedSchedules(JSONArray userids) throws Exception {
      Long[] userIds = JSONUtil.toLongArray(userids);
      SelectQuery sql = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      sql.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "*"));
      Criteria crit = new Criteria(Column.getColumn("ExportScheduleConfigurations", "USER_ID"), userIds, 8);
      sql.setCriteria(crit);
      DataObject dObj = DBHandler.getPersistence().get(sql);
      Iterator<?> rows = dObj.getRows("ExportScheduleConfigurations");
      JSONArray scheduleIds = new JSONArray();

      while (rows.hasNext()) {
         Row row = (Row)rows.next();
         scheduleIds.put(row.get("SCHEDULE_ID"));
      }

      this.deleteSchedules(scheduleIds);
   }

   @Override
   public void downloadExport(JSONObject downloadParams) throws Exception {
      ClientRequestHandler requestHandler = (ClientRequestHandler)downloadParams.get("requestHandler");
      HttpServletResponse response = (HttpServletResponse)downloadParams.get("response");
      ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)downloadParams.get("scheduleAdapter");
      long idToReadFile = scheduleExportModuleAdapter.getIdToReadAndWriteFile();
      long historyId = Long.parseLong(requestHandler.getRequestParameter("HISTORY_ID"));
      String outputFileName = ScheduleExportUtil.getDownloadFile(historyId);
      if (outputFileName != null) {
         String contentType = requestHandler.getRequestParameter("CONTENT_TYPE");
         String exportMode = requestHandler.getRequestParameter("EXPORT_MODE");
         if (exportMode == null) {
            exportMode = "attachment";
         }

         InputStream inputStream = null;

         try {
            int splitLength = outputFileName.split("[.]").length;
            String format = outputFileName.split("[.]")[splitLength - 1];
            contentType = contentType == null ? "application/" + format : "text/html";
            response.addHeader("Content-Disposition", exportMode + "; filename=" + ExportHandler.formReadableFileName(outputFileName));
            response.addHeader("DOWNLOADED_FILE_NAME", outputFileName);
            inputStream = ObjectFactory.getInstance().getFileAdapter().readFile(idToReadFile, outputFileName);
            ScheduleExportUtil.fillResponse(contentType, response, inputStream);
         } catch (Exception var18) {
            throw BaseStatusCode.getBaseStatusCode(5000);
         } finally {
            IOUtils.closeQuietly(inputStream);
         }
      }
   }

   @Override
   public void removeScheduleHistoryFiles(JSONArray scheduleids, boolean exportLimitReached) throws Exception {
      String module = ScheduleExportUtil.getModuleName(Long.parseLong(scheduleids.get(0).toString()));
      ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)ObjectFactory.getInstance()
         .getImpl(module + "_" + "SCHEDULE_EXPORT_IMPL_CLASS");
      long idToDeleteFile = scheduleExportModuleAdapter.getIdToReadAndWriteFile();
      Long[] scheduleIds = JSONUtil.toLongArray(scheduleids);
      SelectQuery query = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      query.addJoin(new Join("ExportScheduleConfigurations", "ExportScheduleHistory", new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 2));
      query.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "*"));
      query.addSelectColumn(Column.getColumn("ExportScheduleHistory", "*"));
      query.setCriteria(new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"), scheduleIds, 8));
      DataObject dobj = DBHandler.getPersistence().get(query);
      Iterator<?> iter = dobj.getRows("ExportScheduleHistory");

      while (iter.hasNext()) {
         Row row = (Row)iter.next();
         String fileName = (String)row.get("DOWNLOAD_PATH");

         try {
            ObjectFactory.getInstance().getFileAdapter().deleteFile(idToDeleteFile, fileName);
         } catch (Exception var14) {
            LOGGER.log(Level.SEVERE, "Exception occured while deleting file {0} from DFS : {1}", new Object[]{fileName, var14});
         }

         if (exportLimitReached) {
            break;
         }
      }
   }
}
