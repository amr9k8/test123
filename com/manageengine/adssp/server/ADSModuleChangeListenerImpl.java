package com.manageengine.adssp.server;

import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.manageengine.ads.fw.util.module.ModuleChangeListener;
import com.manageengine.adssp.server.mail.MailServerHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ADSModuleChangeListenerImpl implements ModuleChangeListener {
   private static final Logger LOGGER = Logger.getLogger("ADSModuleChangeListenerImpl");

   public void preUpdate(String moduleName, Object data) {
   }

   public void postUpdate(String moduleName, Object data) {
      if (moduleName.equals("MAIL_SETTINGS_CONFIG")) {
         JSONObject cachedMailSettings = (JSONObject)data;
         this.handleOAuthMailSettingsPostSave(cachedMailSettings);
      }
   }

   private void handleOAuthMailSettingsPostSave(JSONObject cachedMailSettings) {
      try {
         if (cachedMailSettings.has("QUERY_PARAMS")) {
            SendMailAPI.getInstance().stopSMTPConnection();
            JSONObject queryParams = cachedMailSettings.getJSONObject("QUERY_PARAMS");
            JSONObject notificationSettings = queryParams.getJSONObject("NOTIFICATION_SETTINGS");
            MailServerHandler.setNotificationSettings(notificationSettings);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "Exception occurred in ADSPostProcessorImpl while saving Notification Settings ", (Throwable)var4);
      }
   }
}
