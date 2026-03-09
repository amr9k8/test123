package com.manageengine.idmf.fw.directory.sync.impl;

import com.manageengine.idmf.fw.directory.sync.IDMAbstractDirectorySync;
import com.manageengine.idmf.fw.directory.zendesk.IDMZendeskHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class IDMZendeskDirectorySync extends IDMAbstractDirectorySync {
   private static Logger logger = Logger.getLogger(IDMZendeskDirectorySync.class.getName());

   public IDMZendeskDirectorySync() {
   }

   public IDMZendeskDirectorySync(Long jobId) {
      super(jobId);
   }

   @Override
   public void onSync() {
      try {
         JSONObject authentication = IDMZendeskHandler.getAuthentication(this.directoryParams.getLong("ZENDESK_AUTH_TOKEN_ID"));
         IDMZendeskHandler.fetchAndUpdateOrganizations(this.directoryID, this.syncId, authentication);
         IDMZendeskHandler.addOrUpdateUserData(this.directoryID, this.syncDetailsRow, this.scheduleConfigID, authentication, this.isDeltaSync);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Error occurred during zendesk directory sync :: " + var2.getMessage(), (Throwable)var2);
      }
   }
}
