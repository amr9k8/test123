package com.manageengine.idmf.fw.license.manage;

import com.adventnet.persistence.Row;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.scheduler.impl.IDMAbstractScheduleOperationsImpl;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IDMManageLicenseSchedule extends IDMAbstractScheduleOperationsImpl {
   private static Logger logger = Logger.getLogger(IDMManageLicenseSchedule.class.getName());

   public IDMManageLicenseSchedule(Long jobID) {
      super(jobID, "IDMFLicenseSchedulerConfig", "SCHEDULE_ID");
   }

   @Override
   public void onSchedule() {
      try {
         Row licenseScheduleRow = this.jobDataObject.getFirstRow("IDMFLicenseSchedulerConfig");
         IDMDirectoryHandler.applyManageLicenseCriteria((Long)licenseScheduleRow.get("DIRECTORY_ID"), (Long)licenseScheduleRow.get("SCHEDULE_ID"));
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Error occured in job : " + var2.getMessage(), (Throwable)var2);
      }
   }
}
