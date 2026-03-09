package com.manageengine.idmf.fw.directory.sync.impl;

import com.manageengine.idmf.fw.directory.salesforce.IDMSalesforceHandler;
import com.manageengine.idmf.fw.directory.sync.IDMAbstractDirectorySync;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class IDMSalesforceDirectorySync extends IDMAbstractDirectorySync {
   private static Logger logger = Logger.getLogger(IDMSalesforceDirectorySync.class.getName());

   public IDMSalesforceDirectorySync() {
   }

   public IDMSalesforceDirectorySync(Long jobId) {
      super(jobId);
   }

   @Override
   public void onSync() {
      try {
         JSONObject authentication = IDMSalesforceHandler.getAuthentication(this.directoryParams.getString("SALESFORCE_AUTH_TOKEN_ID"));
         IDMSalesforceHandler.addOrUpdateUserData(this.directoryID, this.syncId, this.scheduleConfigID, authentication, this.isDeltaSync);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Error occurred during salesforce directory sync :: " + var2.getMessage(), (Throwable)var2);
      }
   }
}
