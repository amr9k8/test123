package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.license.alarm.LicenseExpiryAlarm;
import com.manageengine.ads.fw.license.alarm.LicenseUsageAlarm;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.adssp.server.license.LicenseManager;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ProductUsageMailer implements Task {
   private static Logger out = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         if (!LicenseManager.isEnterprise()) {
            out.log(Level.INFO, "ProductUsageMailer TaskEngine called");
            JSONObject serverProps = MailHandler.getMailSettings();
            Locale defLocale = ResourceBundleMgr.getInstance().getDefaultLocale();
            if (defLocale.getLanguage().equals("ja")) {
               CommonUtil.changeJapaneseKey();
            }

            if (serverProps.length() != 0 && !LicenseManager.getInstance().isFreeTool()) {
               out.log(Level.INFO, "ProductUsageMailer : Usage Mailer Task");
               if (LicenseUsageAlarm.constructMail()) {
                  taskContext.setAuditStatusMessage("LIC_LIMIT_SENT");
               } else {
                  out.log(Level.INFO, "ProductUsageMailer : Expiry Mailer Task");
                  Boolean isMailSent = LicenseExpiryAlarm.constructMail().getBoolean("IS_MAIL_SENT");
                  if (isMailSent) {
                     taskContext.setAuditStatusMessage("LIC_EXP_SENT");
                  }
               }
            } else {
               out.log(Level.INFO, "Mail setting is not configured");
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public void stopTask() {
   }

   public static boolean isNotifyAllowed(String param, int days) {
      Long currentTimeInMillis = System.currentTimeMillis();

      try {
         String lastNotifyTime = ADSMPersUtil.getSyMParameter(param);
         if (lastNotifyTime != null && !lastNotifyTime.equalsIgnoreCase("DENY")) {
            Long diffInMillis = currentTimeInMillis - Long.parseLong(lastNotifyTime);
            Long daysSent = diffInMillis / 86400000L;
            if (daysSent < days) {
               return false;
            }
         } else if (lastNotifyTime != null) {
            return false;
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return true;
   }
}
