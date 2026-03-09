package com.manageengine.idmf.fw.directory.sync.impl;

import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.directory.slack.IDMSlackHandler;
import com.manageengine.idmf.fw.directory.sync.IDMAbstractDirectorySync;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class IDMSlackDirectorySync extends IDMAbstractDirectorySync {
   private static Logger logger = Logger.getLogger(IDMSlackDirectorySync.class.getName());

   public IDMSlackDirectorySync() {
   }

   public IDMSlackDirectorySync(Long jobId) {
      super(jobId);
   }

   @Override
   public void onSync() {
      try {
         JSONObject authentication = IDMSlackHandler.getAuthentication(this.directoryParams.getLong("SLACK_AUTH_TOKEN_ID"));
         JSONObject apiTestObject = IDMSlackHandler.getApiTestObject(authentication.getString("access_token"));
         if (!apiTestObject.getBoolean("ok")) {
            String error = apiTestObject.optString("error");
            if (error.equals("token_revoked")) {
               this.syncDetailsRow.set("SYNC_STATUS", IDMDirectoryHandler.SYNC_STATUS.INVALID_GRANT);
            } else {
               this.syncDetailsRow.set("SYNC_STATUS", IDMDirectoryHandler.SYNC_STATUS.FAILURE);
            }
         } else {
            IDMSlackHandler.addOrUpdateUserData(this.directoryID, this.syncId, this.scheduleConfigID, authentication, this.isDeltaSync);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Error occurred during slack directory sync :: " + var4.getMessage(), (Throwable)var4);
      }
   }
}
