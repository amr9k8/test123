package com.manageengine.idmf.fw.directory.sync;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class IDMAbstractDirectorySync implements IDMDirectorySyncInterface, Runnable {
   private static Logger logger = Logger.getLogger(IDMAbstractDirectorySync.class.getName());
   protected Long directoryID = null;
   protected JSONObject directoryType = null;
   protected JSONObject directoryParams = null;
   protected Long syncStartTime = null;
   protected Long syncEndTime = null;
   protected Long scheduleConfigID = null;
   protected DataObject dirSchedulerDataObject = null;
   protected Row dirSchedulerRow = null;
   protected DataObject syncDataObject = null;
   protected Row syncDetailsRow = null;
   protected Long syncId = null;
   protected Boolean isDeltaSync = null;

   public IDMAbstractDirectorySync() {
      this.scheduleConfigID = null;
   }

   public IDMAbstractDirectorySync(Long jobId) {
      this.scheduleConfigID = jobId;
   }

   @Override
   public void onInit() throws Exception {
      this.syncStartTime = System.currentTimeMillis();
      this.dirSchedulerDataObject = IDMDirectoryHandler.getSchedulerDataObject(this.scheduleConfigID);
      this.dirSchedulerRow = this.dirSchedulerDataObject.getFirstRow("IDMFDirectoryScheduler");
      this.directoryID = (Long)this.dirSchedulerRow.get("DIRECTORY_ID");
      this.isDeltaSync = this.dirSchedulerRow.get("SYNC_TYPE").equals(IDMDirectoryHandler.SYNC_TYPE.DELTA_SYNC);
      if (!this.isDeltaSync) {
         JSONObject lastSyncDetails = IDMDirectoryHandler.getLastDirectorySyncInfo(this.directoryID);
         if (lastSyncDetails != null && lastSyncDetails.getLong("SYNC_STATUS") == IDMDirectoryHandler.SYNC_STATUS.RUNNING) {
            logger.log(Level.SEVERE, "Directory - {0} is already in running state for a job - {1}", new Object[]{this.directoryID, this.scheduleConfigID});
            IDMDirectoryHandler.deletePreviousDirectorySyncData(this.directoryID);
         }
      }

      this.syncDataObject = IDMDirectoryHandler.updateSyncDetails(this.dirSchedulerRow, IDMDirectoryHandler.SYNC_STATUS.RUNNING, this.syncStartTime);
      this.syncDetailsRow = this.syncDataObject.getFirstRow("IDMFDirectorySyncDetails");
      this.syncId = (Long)this.syncDetailsRow.get("SYNC_ID");
      this.directoryType = IDMDirectoryHandler.getDirectoryTypeForDirectory(this.directoryID);
      this.directoryParams = IDMDirectoryHandler.getDirectoryParams(this.directoryID);
   }

   @Override
   public void run() {
      try {
         this.executeSync();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Error occurred during execution of directory sync :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   @Override
   public final void executeSync() throws Exception {
      this.onInit();
      this.onSync();
      this.onComplete();
   }

   @Override
   public void onComplete() {
      try {
         IDMDirectoryUtils.unassignLicenseToDeletedUsers(this.directoryID);
         IDMDirectoryHandler.applyManageLicenseCriteria(this.directoryID, this.scheduleConfigID);
         this.syncEndTime = System.currentTimeMillis();
         IDMDirectoryHandler.updateSyncProps(this.syncDataObject, this.syncDetailsRow, this.syncEndTime);
         if (!this.isDeltaSync) {
            this.dirSchedulerRow.set("SYNC_TYPE", IDMDirectoryHandler.SYNC_TYPE.DELTA_SYNC);
            this.dirSchedulerDataObject.updateRow(this.dirSchedulerRow);
            CommonUtil.getPersistence(new boolean[0]).update(this.dirSchedulerDataObject);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, " Exception while updating DirectorySync Type :: ", (Throwable)var2);
      }
   }
}
