package com.manageengine.ads.fw.onpremise.export;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.onpremise.export.schedule.ExportScheduleUtil;
import com.manageengine.ads.fw.onpremise.file.OnPremFileImpl;
import java.util.Map;
import java.util.Map.Entry;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

public class OnPremExportImpl implements ExportAdapter {
   @Override
   public long addToHistory(long userId, JSONObject exportDetails) throws Exception {
      DefaultExportStatusUpdater exportStatusUpdater = new DefaultExportStatusUpdater(exportDetails);
      Credential credential = AuthUtil.getUserCredential();
      if (credential == null || !credential.getUserId().equals(userId)) {
         credential = getUserCredential(userId);
      }

      exportStatusUpdater.setCredential(credential);
      ExportHistory.getInstance().add(exportStatusUpdater);
      return exportStatusUpdater.getExportId();
   }

   @Override
   public void updateExportHistory(long exportId, JSONObject historyParams) throws Exception {
   }

   @Override
   public boolean scheduleExport(long userId, long exportId, boolean isChildExport) throws Exception {
      boolean scheduled = false;
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);

      try {
         ExportProcessManager.getInstance().addNewExport(exportStatusUpdater);
         exportStatusUpdater.setExportStatus(ExportStatusUpdater.EXPORT_STATUS.SCHEDULED);
         scheduled = true;
      } catch (Exception var9) {
         exportStatusUpdater.setExportStatus(ExportStatusUpdater.EXPORT_STATUS.FAILED);
      }

      return scheduled;
   }

   @Override
   public void remove(Long exportId, Long userId) throws Exception {
      ExportHistory.getInstance().remove(exportId, userId);
   }

   @Override
   public boolean removeAll(Long userId) throws Exception {
      return ExportHistory.getInstance().removeAll(userId);
   }

   @Override
   public JSONArray getHistory(Long userId, Long limit) throws Exception {
      JSONArray returnArray = new JSONArray();
      Map<Long, ExportStatusUpdater> exportStatusUpdaterMap = ExportHistory.getInstance().getExportsData(userId, limit, false);

      for (Entry<Long, ExportStatusUpdater> exportStatusUpdaterEntry : exportStatusUpdaterMap.entrySet()) {
         JSONObject exportObject = new JSONObject();
         Long exportId = exportStatusUpdaterEntry.getKey();
         ExportStatusUpdater exportStatusUpdater = exportStatusUpdaterEntry.getValue();
         Long exportedEntries = exportStatusUpdater.getExportedEntries();
         Long totalEntries = exportStatusUpdater.getTotalEntries();
         Long startedTime = exportStatusUpdater.getStartedTime();
         long timeTaken = startedTime != 0L ? System.currentTimeMillis() - startedTime : 0L;
         long timeRemaining;
         if (exportedEntries == 0L) {
            timeRemaining = timeTaken * (totalEntries - exportedEntries);
         } else {
            timeRemaining = timeTaken * (totalEntries - exportedEntries) / exportedEntries;
         }

         long percentageCompleted = exportedEntries != 0L && totalEntries != 0L ? exportedEntries * 100L / totalEntries : 0L;
         exportObject.put("EXPORT_ID", exportId);
         ExportStatusUpdater.EXPORT_STATUS exportStatus = exportStatusUpdater.getExportStatus();
         if (exportStatus == ExportStatusUpdater.EXPORT_STATUS.COMPLETED) {
            exportObject.put("IS_COMPLETED", true);
            exportObject.put("IS_STARTED", true);
            exportObject.put("IS_ERROR_OCCURRED", false);
         } else if (exportStatus == ExportStatusUpdater.EXPORT_STATUS.EXPORTING) {
            exportObject.put("IS_COMPLETED", false);
            exportObject.put("IS_STARTED", true);
            exportObject.put("IS_ERROR_OCCURRED", false);
         } else if (exportStatus == ExportStatusUpdater.EXPORT_STATUS.INITIALIZING) {
            exportObject.put("IS_COMPLETED", false);
            exportObject.put("IS_STARTED", false);
            exportObject.put("IS_ERROR_OCCURRED", false);
            exportObject.put("INITIALIZING", true);
         } else if (exportStatus == ExportStatusUpdater.EXPORT_STATUS.SCHEDULED) {
            exportObject.put("IS_COMPLETED", false);
            exportObject.put("IS_STARTED", false);
            exportObject.put("IS_ERROR_OCCURRED", false);
         } else if (exportStatus == ExportStatusUpdater.EXPORT_STATUS.FAILED) {
            exportObject.put("IS_COMPLETED", true);
            exportObject.put("IS_STARTED", true);
            exportObject.put("IS_ERROR_OCCURRED", true);
         } else if (exportStatus == ExportStatusUpdater.EXPORT_STATUS.CANCELLING) {
            exportObject.put("CANCELLING", true);
            exportObject.put("IS_COMPLETED", false);
            exportObject.put("IS_STARTED", true);
            exportObject.put("IS_ERROR_OCCURRED", false);
         } else if (exportStatus == ExportStatusUpdater.EXPORT_STATUS.STOPPED) {
            exportObject.put("FORCE_STOPPED", true);
            exportObject.put("IS_COMPLETED", true);
            exportObject.put("IS_STARTED", true);
            exportObject.put("IS_ERROR_OCCURRED", false);
         }

         exportObject.put("COMPLETED_ENTRIES", exportedEntries);
         exportObject.put("CUSTOM_STATUS_MESSAGE", exportStatusUpdater.getCustomStatusMessage());
         exportObject.put("LOADING_MESSAGE", exportStatusUpdater.getLoadingMessage());
         exportObject.put("TIME_REMAINING", timeRemaining);
         exportObject.put("TOTAL_ENTRIES", totalEntries);
         exportObject.put("PERCENTAGE_COMPLETED", percentageCompleted);
         exportObject.put("EXPORT_NAME", exportStatusUpdater.getExportName());
         exportObject.put("EXPORT_TYPE", exportStatusUpdater.getType());
         exportObject.put("STARTED_TIME", startedTime);
         returnArray.put(exportObject);
      }

      return (JSONArray)this.convertTimeStampValues(returnArray);
   }

   public Object convertTimeStampValues(Object object) {
      String format = PersonalizeUtil.getDateTimeFormat("DATE_TIME_FORMAT");
      String timeZone = PersonalizeUtil.getTimeZone();
      if (object instanceof JSONArray) {
         JSONArray jsonArray = (JSONArray)object;

         for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject jsonObject = jsonArray.getJSONObject(i);
            if (jsonObject.has("STARTED_TIME")) {
               long startedTime = jsonObject.getLong("STARTED_TIME");
               jsonObject.put("STARTED_TIME", PersonalizeUtil.convertDateToTimeZone(startedTime, format, timeZone));
            }
         }

         return jsonArray;
      } else if (object instanceof JSONObject) {
         JSONObject jsonObject = (JSONObject)object;
         if (jsonObject.has("STARTED_TIME")) {
            long startedTime = jsonObject.getLong("STARTED_TIME");
            jsonObject.put("STARTED_TIME", PersonalizeUtil.convertDateToTimeZone(startedTime, format, timeZone));
         }

         return jsonObject;
      } else {
         return null;
      }
   }

   @Override
   public JSONObject getHistory(Long userId, Long limit, String exportStatus, Long offset) throws Exception {
      return null;
   }

   @Override
   public JSONObject getHistory(Long exportId) throws Exception {
      return null;
   }

   @Override
   public void updateExportStatus(Long exportId, String status) throws Exception {
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
      exportStatusUpdater.setExportStatus(ExportStatusUpdater.EXPORT_STATUS.valueOf(status));
   }

   @Override
   public JSONObject getExportParams(Long exportId) throws Exception {
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
      return exportStatusUpdater.getExportParams();
   }

   @Override
   public void updateExportStatus(Long exportId, String status, String fileName, long startedTime) throws Exception {
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
      switch (status) {
         case "COMPLETED":
            String currentStatus = exportStatusUpdater.getExportStatus().getValue();
            if ("CANCELLING".equals(currentStatus)) {
               status = "STOPPED";
               exportStatusUpdater.setForceStop(true);
            }

            exportStatusUpdater.setCreatedTime(System.currentTimeMillis());
            break;
         case "EXPORTING":
            exportStatusUpdater.setStartedTime(startedTime);
      }

      if (fileName != null) {
         exportStatusUpdater.setOutputFileName(fileName);
         exportStatusUpdater.setFilePath(OnPremFileImpl.buildFilePath(exportStatusUpdater.getUserId(), fileName));
      }

      exportStatusUpdater.setExportStatus(ExportStatusUpdater.EXPORT_STATUS.valueOf(status));
   }

   @Override
   public void setExportParams(Long exportId, JSONObject exportParams) throws Exception {
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
      exportStatusUpdater.setExportParams(exportParams);
   }

   @Override
   public void updateTotalEntries(long exportId, long totalEntries) throws Exception {
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
      exportStatusUpdater.setTotalEntries(totalEntries);
   }

   @Override
   public boolean updateExportedEntries(long exportId, long exportedEntries) throws Exception {
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
      exportStatusUpdater.setExportedEntries(exportedEntries);
      return exportStatusUpdater.getExportStatus() == ExportStatusUpdater.EXPORT_STATUS.CANCELLING;
   }

   @Override
   public long getTotalEntries(long exportId) throws Exception {
      long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
      return exportStatusUpdater.getTotalEntries();
   }

   @Override
   public long getCompletedCount(long exportId) throws Exception {
      long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
      return exportStatusUpdater.getExportedEntries();
   }

   @Override
   public void setExportName(Long exportId, String exportName) throws Exception {
      long userId = AuthUtil.getUserCredential().getUserId();
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
      exportStatusUpdater.setExportName(exportName);
   }

   @Override
   public String getFileName(Long exportId, boolean isSchedule) throws Exception {
      if (isSchedule) {
         return ExportScheduleUtil.getFileNameFromExportHistoryTable(exportId);
      } else {
         ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
         return exportStatusUpdater.getOutputFileName();
      }
   }

   @Override
   public String getExportStatus(long exportId) throws Exception {
      ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
      return exportStatusUpdater.getExportStatus().getValue();
   }

   @Override
   public JSONObject getExportSetting(long exportEntityID, long userID) throws Exception {
      return null;
   }

   @Override
   public void addUpdateExportSetting(JSONObject exportSettings, long userID) throws Exception {
   }

   @Override
   public String getDefaultDescription(Long exportEntityID) throws Exception {
      return null;
   }

   @Override
   public Boolean getDefaultLogoInHeadersSetting(Long exportEntityID) throws Exception {
      return null;
   }

   @Override
   public String formReadableFileName(String exportName) throws Exception {
      return null;
   }

   @Override
   public JSONObject getFileInfo(Long exportId, boolean isSchedule) throws Exception {
      JSONObject fileInfo = new JSONObject();
      Long exportUserId;
      String fileName;
      if (isSchedule) {
         SelectQueryImpl query = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
         query.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"));
         query.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "USER_ID"));
         query.addSelectColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_ID"));
         query.addSelectColumn(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"));
         query.addSelectColumn(Column.getColumn("ExportScheduleHistory", "DOWNLOAD_PATH"));
         query.addJoin(
            new Join(
               Table.getTable("ExportScheduleConfigurations"), Table.getTable("ExportScheduleHistory"), new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 2
            )
         );
         query.setCriteria(new Criteria(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"), exportId, 0));
         DataObject dObj = CommonUtil.getPersistence().get(query);
         fileName = (String)dObj.getFirstValue("ExportScheduleHistory", "DOWNLOAD_PATH");
         exportUserId = (Long)dObj.getFirstValue("ExportScheduleConfigurations", "USER_ID");
      } else {
         ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
         exportUserId = exportStatusUpdater.getUserId();
         fileName = exportStatusUpdater.getOutputFileName();
      }

      fileInfo.put("FILE_NAME", fileName);
      fileInfo.put("USER_ID", exportUserId);
      return fileInfo;
   }

   @Override
   public boolean isExportDownloadAllowed(JSONObject fileInfo) throws Exception {
      Long currentUserId = UserHandler.getUserId();
      return currentUserId.equals(fileInfo.optLong("USER_ID")) || UserHandler.isAdmin(currentUserId);
   }

   public static Credential getUserCredential(long userId) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("AaaLogin"));
      query.addSelectColumn(Column.getColumn((String)null, "*"));
      query.addJoin(new Join("AaaLogin", "AaaUser", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      query.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
      query.addJoin(new Join("AaaAccount", "AaaService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2));
      Criteria criteria = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userId, 0);
      query.setCriteria(criteria);
      DataObject accountDO = DataAccess.get(query);
      WritableCredential wcr = AuthDBUtil.constructCredential(accountDO);
      return AuthUtil.transform(wcr);
   }

   @Override
   public boolean shouldStopExport(long exportStartTime) throws Exception {
      return false;
   }

   @Override
   public ZipOutputStream getZipChildExportHandler(Long userID, Long exportID, JSONArray childExportData, String outputFileName, String password) throws Exception {
      ZipChildExportsHandler zipChildExportsHandler = new ZipChildExportsHandler();

      for (int i = 0; i < childExportData.length(); i++) {
         zipChildExportsHandler.addScheduleExport(exportID, childExportData.getJSONObject(i));
      }

      return zipChildExportsHandler.zipChildExportFiles(exportID, ObjectFactory.getInstance().getFileAdapter().writeFile(userID, outputFileName), password);
   }
}
