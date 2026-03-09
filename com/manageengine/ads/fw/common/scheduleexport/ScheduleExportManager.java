package com.manageengine.ads.fw.common.scheduleexport;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.export.adapter.ExportPasswordAdapter;
import com.manageengine.ads.fw.common.scheduleexport.adapter.ScheduleExportModuleAdapter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Iterator;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ScheduleExportManager {
   private static final Logger LOGGER = Logger.getLogger(ScheduleExportManager.class.getName());
   private static volatile ScheduleExportManager instance = null;

   public static ScheduleExportManager getInstance() {
      if (instance == null) {
         synchronized (ScheduleExportManager.class) {
            if (instance == null) {
               instance = new ScheduleExportManager();
            }
         }
      }

      return instance;
   }

   public void execute(long jobId) throws Exception {
      long historyId = 0L;
      OutputStream outputStream = null;

      try {
         LOGGER.log(Level.INFO, "Schedule export job started for scheduleId: {0}", jobId);
         long runTime = System.currentTimeMillis();
         long exportId = ScheduleExportUtil.getExportId(jobId);
         SelectQuery sql = new SelectQueryImpl(Table.getTable("ExportScheduleParams"));
         sql.addSelectColumn(Column.getColumn("ExportScheduleParams", "*"));
         Criteria crit = new Criteria(Column.getColumn("ExportScheduleParams", "EXPORT_ID"), exportId, 0);
         sql.setCriteria(crit);
         DataObject dObj = DBHandler.getPersistence().get(sql);
         JSONObject configurationParams = new JSONObject(
            ScheduleExportUtil.getExportScheduleParamsValue(dObj, exportId, "SCHEDULE_CONFIGURATION_PARAMS").toString()
         );
         long userId = Long.parseLong(ScheduleExportUtil.getExportScheduleParamsValue(dObj, exportId, "userId").toString());
         JSONObject personalizeSetting = PersonalizeUtil.getPersonalizeSettings(userId);
         SimpleDateFormat dateFormat = new SimpleDateFormat(personalizeSetting.getString("DATE_TIME_FORMAT"));
         Iterator<?> rows = dObj.getRows("ExportScheduleParams");
         int exportTimeType = -1;

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            if (row.get("KEY").toString().equals("EXPORT_TIME_TYPE")) {
               exportTimeType = Integer.parseInt(row.get("VALUE").toString());
            }
         }

         JSONObject time = ScheduleExportUtil.getStartAndEndTime(exportTimeType);
         ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)ObjectFactory.getInstance()
            .getImpl(configurationParams.getString("MODULE") + "_" + "SCHEDULE_EXPORT_IMPL_CLASS");
         long idToWriteFile = scheduleExportModuleAdapter.getIdToReadAndWriteFile();
         long startTime = Long.parseLong(time.get("startDate").toString());
         long endTime = Long.parseLong(time.get("endDate").toString());
         historyId = ScheduleExportUtil.updateExportHistory(jobId, startTime, endTime, configurationParams.getString("MODULE"));
         String password = null;
         ExportPasswordAdapter passwordAdapter = (ExportPasswordAdapter)ObjectFactory.getInstance().getImpl("EXPORT_PASSWORD_IMPL_CLASS");
         if (passwordAdapter != null) {
            password = passwordAdapter.getPassword(userId);
         }

         JSONObject exportObj = scheduleExportModuleAdapter.getExportedFiles(jobId, historyId, dObj);
         JSONArray exportedFiles = exportObj.getJSONArray("exportedFiles");
         String zipFileName = configurationParams.getString("SCHEDULE_DISPLAY_NAME")
            + "_"
            + dateFormat.format(new Date(startTime))
            + "_!"
            + UUID.randomUUID()
            + ".zip";
         outputStream = ObjectFactory.getInstance().getFileAdapter().writeFile(idToWriteFile, zipFileName);
         ScheduleExportUtil.processExportResponse(exportedFiles, outputStream, password);
         ScheduleExportUtil.updateHistoryTable(historyId, "DOWNLOAD_PATH", zipFileName);
         exportObj.put("historyId", historyId);
         scheduleExportModuleAdapter.scheduleExportPostAction(jobId, zipFileName, dObj, exportObj);
         ScheduleExportUtil.updateHistoryTable(historyId, "EXPORT_STATUS", String.valueOf(ScheduleExportConstants.ExportStatus.COMPLETED.ordinal()));
         LOGGER.log(
            Level.INFO,
            "Schedule export job ends for scheduleId: {0} and took {1} ms to complete the job.",
            new Object[]{jobId, System.currentTimeMillis() - runTime}
         );
      } catch (Exception var33) {
         ScheduleExportUtil.updateHistoryTable(historyId, "EXPORT_STATUS", String.valueOf(ScheduleExportConstants.ExportStatus.FAILED.ordinal()));
         LOGGER.log(Level.SEVERE, "Exception occurred while executing scheduled job {0}", jobId);
         throw var33;
      }
   }
}
