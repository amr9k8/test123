package com.manageengine.idmf.fw.iamapps.server.passwordSync;

import com.manageengine.idmf.fw.api.IDMAPIFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMBasePasswordSyncAppImpl implements PasswordSynchronizer {
   private static Logger logger = Logger.getLogger(IDMBasePasswordSyncAppImpl.class.getName());

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      return false;
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
   }

   @Override
   public void unlockUser(JSONObject details) throws Exception {
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      return false;
   }

   @Override
   public JSONObject getUserDetails(JSONObject details) throws Exception {
      return null;
   }

   @Override
   public void setProxySettings() throws Exception {
      try {
         IDMAPIFactory.getInstance();
         JSONObject proxySettings = IDMAPIFactory.getIdmApplicationsImpl().getProxySettings();
         if (proxySettings.length() > 0) {
            System.getProperties().put("https.proxyHost", proxySettings.optString("SERVER_NAME", null));
            System.getProperties().put("https.proxyPort", proxySettings.optString("PORT", null));
            System.getProperties().put("https.proxyUser", proxySettings.optString("USER_NAME", null));
            System.getProperties().put("https.proxyPassword", proxySettings.optString("PASSWORD", null));
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Error in proxy setting ::", var2.getMessage());
         throw new Exception("INVALID_PROXY_SETTINGS");
      }
   }

   @Override
   public Object getStatus() {
      return null;
   }
}
