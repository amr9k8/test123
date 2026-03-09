package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.dynamicscrm;

import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.office365.Office365Handler;
import java.util.logging.Logger;
import org.json.JSONObject;

public class DynamicCRMHandler extends IDMBasePasswordSyncAppImpl {
   DynamicCRMAuthentication dynCRMAuth = new DynamicCRMAuthentication();
   private static Logger logger = Logger.getLogger("IDMFLogger");
   Office365Handler office365Handler = new Office365Handler("dynamicsCRM");

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      return this.dynCRMAuth.authenticate(details);
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      this.office365Handler.resetPassword(details);
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.office365Handler.changePassword(details);
   }

   @Deprecated
   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      return this.office365Handler.connectAccount(details);
   }

   public JSONObject getStatus() {
      return this.office365Handler.getStatus();
   }

   @Override
   public void unlockUser(JSONObject details) throws Exception {
      this.office365Handler.unlockUser(details);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
