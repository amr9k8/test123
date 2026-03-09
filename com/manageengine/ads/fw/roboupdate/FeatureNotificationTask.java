package com.manageengine.ads.fw.roboupdate;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class FeatureNotificationTask implements Task {
   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      Logger logger = Logger.getLogger("ADSLogger");
      JSONObject proxySettings = ProxyHandler.getProxySettings();
      String productName = CommonUtil.getProductName();

      try {
         logger.log(Level.INFO, "Feature Notification task started");
         ADSResourceBundle rb = I18N.getInstance().getBundle(Locale.getDefault());
         CheckPatchVersion checkPatchVersion = new CheckPatchVersion();
         checkPatchVersion.setProxy(proxySettings);
         boolean patchAvailableForDownload = checkPatchVersion.isPatchAvailableForDownload(productName);
         if (patchAvailableForDownload) {
            Properties patchDetails = checkPatchVersion.getLatestPatchDetailsForDownload();
            String statusMessage = RoboUpdateUtil.getNotifyAdminMessage(patchDetails, rb);
            sendMail(rb.getString("ads.support.roboupdate.title"), statusMessage);
         }

         logger.log(Level.INFO, "Feature Notification task ended");
      } catch (Exception var10) {
         logger.log(Level.INFO, " ", (Throwable)var10);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   public static void sendMail(String title, String message) {
      JSONObject mailSettings = MailHandler.getMailSettings();
      Logger logger = Logger.getLogger("ADSLogger");

      try {
         if (mailSettings != null && mailSettings.has("ADMIN_MAIL_ID")) {
            JSONObject settings = new JSONObject();
            settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
            settings.put("TO_ADDRESSES", mailSettings.optString("ADMIN_MAIL_ID", null));
            settings.put("SUBJECT", title);
            settings.put("MESSAGE", message);
            settings.put("ENABLE_HTML_FORMAT", true);
            MailAction.sendMail(settings);
            logger.log(Level.INFO, "Feature Notification mail sent to " + mailSettings.optString("ADMIN_MAIL_ID", null).toString());
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }
   }
}
