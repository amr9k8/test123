package com.manageengine.idmf.fw.export;

import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.idmf.fw.scheduler.impl.IDMAbstractScheduleOperationsImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class IDMAbstractExportSchedule extends IDMAbstractScheduleOperationsImpl {
   private static Logger logger = Logger.getLogger(IDMAbstractExportSchedule.class.getName());
   protected Long exportScheduleJobID;
   protected String exportType;
   protected Long userID;
   protected String uniqueFileName;
   protected JSONObject outputStreamParams;
   protected ExportAdapter adsExportAdapter;

   public IDMAbstractExportSchedule(Long jobID) {
      super(jobID, "ADSExportHistory", "EXPORT_ID");
   }

   @Override
   public void onSchedule() {
      try {
         this.preSchedule();
         this.schedule();
         this.postSchedule();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Error occurred while exporting export for id :: " + this.scheduleConfigID, (Throwable)var4);

         try {
            this.adsExportAdapter.updateExportStatus(this.scheduleConfigID, "FAILED");
         } catch (Exception var3) {
            logger.log(Level.SEVERE, "Error occurred while updating status", (Throwable)var3);
         }
      }
   }

   public void preSchedule() throws Exception {
      this.adsExportAdapter = ObjectFactory.getInstance().getExportAdapter();
      Row row = this.jobDataObject.getRow("ADSExportHistory");
      this.exportScheduleJobID = this.scheduleConfigID;
      this.userID = (Long)row.get("USER_ID");
      this.exportType = (String)row.get("EXPORT_TYPE");
      IDMExportHandler.setCurrentUserID(this.userID);
   }

   public abstract void schedule() throws Exception;

   public void postSchedule() throws Exception {
   }
}
