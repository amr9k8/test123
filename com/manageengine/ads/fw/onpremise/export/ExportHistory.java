package com.manageengine.ads.fw.onpremise.export;

import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ExportHistory {
   private static final Logger LOGGER = Logger.getLogger(ExportHistory.class.getName());
   private static ExportHistory instance = null;
   private static final int MAXENTRIES = 1000;
   private final Map<Long, ExportStatusUpdater> exportDetails = Collections.synchronizedMap(new LinkedHashMap<Long, ExportStatusUpdater>() {
      @Override
      protected boolean removeEldestEntry(Entry<Long, ExportStatusUpdater> eldest) {
         return this.size() > 1000;
      }
   });
   private static AtomicLong directExportId = new AtomicLong(0L);

   private ExportHistory() {
   }

   public static synchronized ExportHistory getInstance() {
      if (instance == null) {
         instance = new ExportHistory();
      }

      return instance;
   }

   public void add(ExportStatusUpdater obj) {
      long exportId = directExportId.incrementAndGet();
      obj.setExportId(exportId);
      this.exportDetails.put(exportId, obj);
   }

   public ExportStatusUpdater get(Long exportId) {
      return this.exportDetails.get(exportId);
   }

   public boolean isEmpty() {
      return this.exportDetails.isEmpty();
   }

   public void remove(Long exportId, Long userId) {
      if (exportId != null && exportId != 0L) {
         ExportStatusUpdater exportStatusUpdater = this.exportDetails.get(exportId);
         if (this.checkForRemoval(exportStatusUpdater, userId)) {
            String fileName = exportStatusUpdater.getOutputFileName();
            if (fileName != null) {
               try {
                  File file = new File(exportStatusUpdater.getFilePath());
                  boolean deleteFile = Boolean.parseBoolean(ObjectFactory.getServiceProperty("ads.export.delete_file", "true"));
                  if (file.exists() && (!deleteFile || file.delete())) {
                     this.exportDetails.remove(exportId);
                  }
               } catch (Exception var7) {
                  LOGGER.log(Level.INFO, "Exception occurred while deleting {0}", new Object[]{fileName});
               }
            } else {
               this.exportDetails.remove(exportId);
            }
         }
      }
   }

   public boolean removeAll(Long userId) {
      boolean isAlldeleted = true;
      Iterator<Entry<Long, ExportStatusUpdater>> iterator = this.exportDetails.entrySet().iterator();
      boolean deleteFile = Boolean.parseBoolean(ObjectFactory.getServiceProperty("ads.export.delete_file", "true"));

      while (iterator.hasNext()) {
         Entry<Long, ExportStatusUpdater> entry = iterator.next();
         ExportStatusUpdater exportStatusUpdater = entry.getValue();
         if (this.checkForRemoval(exportStatusUpdater, userId)) {
            if (exportStatusUpdater.getExportStatus() == ExportStatusUpdater.EXPORT_STATUS.SCHEDULED
               || exportStatusUpdater.getExportStatus() == ExportStatusUpdater.EXPORT_STATUS.EXPORTING
               || exportStatusUpdater.getExportStatus() == ExportStatusUpdater.EXPORT_STATUS.CANCELLING) {
               exportStatusUpdater.getThread().stop();
            }

            String fileName = exportStatusUpdater.getOutputFileName();
            if (fileName != null) {
               try {
                  File file = new File(exportStatusUpdater.getFilePath());
                  if (file.exists() && deleteFile && !file.delete()) {
                     isAlldeleted = false;
                  }
               } catch (Exception var9) {
                  isAlldeleted = false;
                  LOGGER.log(Level.INFO, "Exception occurred while deleting {0}", new Object[]{fileName});
               }
            }

            iterator.remove();
         }
      }

      return isAlldeleted;
   }

   public Map<Long, ExportStatusUpdater> getExportsData(Long userId, long limit) {
      return this.getExportsData(userId, limit, true);
   }

   public Map<Long, ExportStatusUpdater> getExportsData(Long userId, long limit, boolean needChildExports) {
      boolean isAdmin = false;

      try {
         isAdmin = UserHandler.isAdmin(userId);
      } catch (Exception var12) {
         LOGGER.log(Level.INFO, "Exception in checking getting admin", (Throwable)var12);
      }

      LinkedHashMap<Long, ExportStatusUpdater> map = new LinkedHashMap<>();
      int count = 1;
      if (isAdmin) {
         List<Long> keyList = new ArrayList<>(this.exportDetails.keySet());
         Collections.reverse(keyList);

         for (Long exportId : keyList) {
            if (count > limit) {
               break;
            }

            ExportStatusUpdater exportStatusUpdater = this.exportDetails.get(exportId);
            if (needChildExports || !isChildExport(exportStatusUpdater)) {
               map.put(exportId, exportStatusUpdater);
               count++;
            }
         }

         return map;
      } else if (userId == null) {
         return map;
      } else {
         List<Long> keyList = new ArrayList<>(this.exportDetails.keySet());
         Collections.reverse(keyList);

         for (Long exportId : keyList) {
            if (count > limit) {
               break;
            }

            ExportStatusUpdater exportStatusUpdater = this.exportDetails.get(exportId);
            if ((needChildExports || !isChildExport(this.exportDetails.get(exportId)))
               && exportStatusUpdater.getUserId() != 0L
               && exportStatusUpdater.getUserId() == userId) {
               map.put(exportId, this.exportDetails.get(exportId));
               count++;
            }
         }

         return map;
      }
   }

   private static boolean isChildExport(ExportStatusUpdater exportStatusUpdater) {
      return exportStatusUpdater != null && exportStatusUpdater.getExportParams() != null
         ? exportStatusUpdater.getExportParams().optBoolean("IS_CHILD_EXPORT", false)
         : false;
   }

   private boolean checkForRemoval(ExportStatusUpdater value, Long userId) {
      boolean isAdmin = false;

      try {
         isAdmin = UserHandler.isAdmin(userId);
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "Exception in checking getting admin", (Throwable)var5);
      }

      return value == null ? false : value.getUserId() != 0L && userId != null && value.getUserId() == userId || isAdmin;
   }
}
