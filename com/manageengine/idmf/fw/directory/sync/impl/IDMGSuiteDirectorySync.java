package com.manageengine.idmf.fw.directory.sync.impl;

import com.manageengine.idmf.fw.directory.gsuite.IDMGSuiteHandler;
import com.manageengine.idmf.fw.directory.sync.IDMAbstractDirectorySync;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class IDMGSuiteDirectorySync extends IDMAbstractDirectorySync {
   private static Logger logger = Logger.getLogger(IDMGSuiteDirectorySync.class.getName());

   public IDMGSuiteDirectorySync() {
   }

   public IDMGSuiteDirectorySync(Long jobId) {
      super(jobId);
   }

   @Override
   public void onSync() {
      try {
         JSONObject authentication = IDMGSuiteHandler.getAuthentication(this.directoryParams.getString("GSUITE_AUTH_TOKEN_ID"));
         IDMGSuiteHandler.fetchAndUpdateDomains(this.directoryID, this.syncId, authentication);
         IDMGSuiteHandler.addOrUpdateOUDetails(this.directoryID, this.syncId, authentication);
         IDMGSuiteHandler.addOrUpdateUserData(this.directoryID, this.syncId, this.scheduleConfigID, authentication, this.isDeltaSync);
         IDMGSuiteHandler.populateUserOUDetails(this.directoryID);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Error occurred during gsuite directory sync :: " + var2.getMessage(), (Throwable)var2);
      }
   }
}
