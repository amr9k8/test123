package com.manageengine.ads.fw.onpremise.export;

import com.manageengine.ads.fw.common.export.ExportManager;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.lingala.zip4j.exception.ZipException;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.json.JSONObject;

public class ZipChildExportsHandler {
   private static final Logger LOGGER = Logger.getLogger(ZipChildExportsHandler.class.getName());
   private final Map<Long, List<ExportStatusUpdater>> exportStatusMap = new ConcurrentHashMap<>();

   private void addExportMapping(long parentExportID, long exportID) {
      ExportStatusUpdater statusUpdater = ExportHistory.getInstance().get(exportID);
      if (statusUpdater != null) {
         List<ExportStatusUpdater> exportStatusUpdaters = this.exportStatusMap.get(parentExportID);
         if (exportStatusUpdaters == null) {
            exportStatusUpdaters = new ArrayList<>();
         }

         exportStatusUpdaters.add(statusUpdater);
         this.exportStatusMap.put(parentExportID, exportStatusUpdaters);
      }
   }

   public void addScheduleExport(Long parentExportID, JSONObject exportDetails) throws Exception {
      long exportId = this.scheduleExport(UserHandler.getUserId(), exportDetails);
      this.addExportMapping(parentExportID, exportId);
      List<ExportStatusUpdater> reportStatusUpdaters = this.getExportStatusUpdaters(parentExportID);
      Long count = 0L;

      for (ExportStatusUpdater statusUpdater : reportStatusUpdaters) {
         this.getExportStatus(statusUpdater);
         count = count + 1L;
      }

      ObjectFactory.getInstance().getExportAdapter().updateExportedEntries(parentExportID, count);
   }

   private long scheduleExport(Long userId, JSONObject exportDetails) throws Exception {
      exportDetails.put("USER_ID", userId);
      ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
      long exportId = exportAdapter.addToHistory(userId, exportDetails);
      exportAdapter.setExportParams(exportId, exportDetails);
      exportAdapter.scheduleExport(userId, exportId, true);
      return exportId;
   }

   private List<ExportStatusUpdater> getExportStatusUpdaters(long parentExportId) {
      return this.exportStatusMap.get(parentExportId);
   }

   public ZipOutputStream zipChildExportFiles(Long exportId, OutputStream os, String password) throws Exception {
      ArrayList<File> filesList = new ArrayList<>();

      for (ExportStatusUpdater statusUpdater : this.getExportStatusUpdaters(exportId)) {
         filesList.add(new File(statusUpdater.getFilePath()));
      }

      ZipOutputStream zos = zipExportFiles(filesList, os, password);
      this.removeExportStatusUpdaters(exportId);
      return zos;
   }

   private static ZipOutputStream zipExportFiles(ArrayList<File> exportFileList, OutputStream os, String password) throws Exception {
      ZipOutputStream zos = null;

      try {
         byte[] buffer = new byte[8192];
         zos = new ZipOutputStream(new BufferedOutputStream(os), password != null ? password.toCharArray() : null) {
            public void close() throws IOException {
               try {
                  this.closeEntry();
               } catch (ZipException var2) {
                  ZipChildExportsHandler.LOGGER.log(Level.INFO, "Exception in closing compliance outputStream ", (Throwable)var2);
               }

               super.close();
            }
         };

         for (int i = 0; i < exportFileList.size(); i++) {
            File fileName = exportFileList.get(i);
            FileInputStream fis = new FileInputStream(fileName);
            zos.putNextEntry(ExportManager.getZipParams(fileName.getName(), password));

            try {
               int length;
               try {
                  while ((length = fis.read(buffer)) > 0) {
                     zos.write(buffer, 0, length);
                  }
               } catch (Exception var18) {
                  LOGGER.log(Level.INFO, "Exception in zipping exported entries", (Throwable)var18);
                  throw var18;
               }
            } finally {
               if (fis != null) {
                  try {
                     fis.close();
                  } catch (IOException var17) {
                     LOGGER.log(Level.INFO, "Exception in closing stream", (Throwable)var17);
                  }
               }
            }

            if (i + 1 != exportFileList.size()) {
               zos.closeEntry();
            }
         }

         return zos;
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception occurred during Incident Export", (Throwable)var20);
         throw var20;
      }
   }

   private void removeExportStatusUpdaters(Long exportId) {
      List<ExportStatusUpdater> statusUpdaters = this.exportStatusMap.remove(exportId);
      if (statusUpdaters != null) {
         long userId = UserHandler.getUserId();

         for (ExportStatusUpdater exportStatusUpdater : statusUpdaters) {
            ExportHistory.getInstance().remove(exportStatusUpdater.getExportId(), userId);
         }
      }
   }

   private boolean getExportStatus(ExportStatusUpdater statusUpdater) throws InterruptedException {
      Set<ExportStatusUpdater.EXPORT_STATUS> EXPORT_COMPLETE_STATUSES = EnumSet.of(
         ExportStatusUpdater.EXPORT_STATUS.COMPLETED, ExportStatusUpdater.EXPORT_STATUS.FAILED, ExportStatusUpdater.EXPORT_STATUS.STOPPED
      );
      long WAIT_INTERVAL = Long.parseLong(ObjectFactory.getServiceProperty("export.wait_interval", String.valueOf(3600000L)));
      long SLEEP_INTERVAL = Long.parseLong(ObjectFactory.getServiceProperty("export.sleep_interval", String.valueOf(5000L)));
      long startTime = System.currentTimeMillis();

      while (startTime + WAIT_INTERVAL > System.currentTimeMillis()) {
         if (EXPORT_COMPLETE_STATUSES.contains(statusUpdater.getExportStatus()) && !statusUpdater.isForceStop() && statusUpdater.getFilePath() != null) {
            return true;
         }

         Thread.sleep(SLEEP_INTERVAL);
      }

      return false;
   }
}
