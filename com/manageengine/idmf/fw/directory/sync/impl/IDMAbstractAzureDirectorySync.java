package com.manageengine.idmf.fw.directory.sync.impl;

import com.manageengine.idmf.fw.directory.azure.IDMAzureHandler;
import com.manageengine.idmf.fw.directory.sync.IDMAbstractDirectorySync;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class IDMAbstractAzureDirectorySync extends IDMAbstractDirectorySync {
   private static Logger logger = Logger.getLogger(IDMAbstractAzureDirectorySync.class.getName());

   public IDMAbstractAzureDirectorySync() {
   }

   public IDMAbstractAzureDirectorySync(Long scheduleConfigID) {
      super(scheduleConfigID);
   }

   @Override
   public void onSync() {
      try {
         String refreshTokenId = this.directoryParams.getString("AZURE_AUTH_TOKEN_ID");
         JSONObject authentication = IDMAzureHandler.getAuthentication(refreshTokenId);
         IDMAzureHandler.fetchAndUpdateDomains(this.directoryID, this.syncDetailsRow, authentication);
         IDMAzureHandler.addOrUpdateUserData(this.directoryID, this.syncDetailsRow, this.scheduleConfigID, authentication, this.isDeltaSync, refreshTokenId);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error occurred during azure directory sync :: " + var3.getMessage(), (Throwable)var3);
      }
   }
}
