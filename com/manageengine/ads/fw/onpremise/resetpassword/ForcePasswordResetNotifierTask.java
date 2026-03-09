package com.manageengine.ads.fw.onpremise.resetpassword;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ForcePasswordResetNotifierTask implements Task {
   Logger out = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      this.out.log(Level.INFO, "Inside ForcePasswordResetNotifierTask");

      try {
         if (ForcePasswordResetHandler.isDefaultAdminPasswordChanged()) {
            this.out.log(Level.INFO, "Default password already changed, so schedule is disabled");
            CommonUtil.enableDisableScheduler(taskContext.getScheduleID(), false);
            return;
         }

         ForcePasswordResetUtil.refreshDataSet();
         Long productId = CommonUtil.getProductId();
         Long currentTime = System.currentTimeMillis();
         String forcePasswordResetStartDate = ForcePasswordResetUtil.getResetPasswordParamValue("FORCE_PASSWORD_RESET_START_DATE", null);
         String lastMailSent = ForcePasswordResetUtil.getResetPasswordParamValue("LAST_MAIL_SENT_TIME", null);
         String mailNotificationStartDay = ForcePasswordResetUtil.getResetPasswordParamValue("MAIL_NOTIFICATION_START_DAY", "15");
         String mailNotificationInterval = ForcePasswordResetUtil.getResetPasswordParamValue("MAIL_NOTIFICATION_INTERVAL", "7");
         Long currentTimeMillisDiff = 86400000L;
         JSONObject licenseObject = LicenseManager.getLicenseDetails();
         String licensecode = licenseObject.optString("LICENSE_TYPE_CODE", null);
         if (forcePasswordResetStartDate == null) {
            if (licensecode.equals("T")) {
               Long productDefaultExpiryDays = Long.parseLong(ForcePasswordResetUtil.getResetPasswordParamValue("PRODUCT_DEFAULT_EXPIRY_DAYS", "60"));
               Long daysToExpire = (Long)licenseObject.get("DAYS_TO_EXPIRE");
               if (daysToExpire < productDefaultExpiryDays - 1L) {
                  Long daysDifference = productDefaultExpiryDays - daysToExpire - 1L;
                  Long productInstalledDate = currentTime - daysDifference * currentTimeMillisDiff;
                  ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "FORCE_PASSWORD_RESET_START_DATE", productInstalledDate.toString());
               } else {
                  ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "FORCE_PASSWORD_RESET_START_DATE", currentTime.toString());
               }
            } else {
               ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "FORCE_PASSWORD_RESET_START_DATE", currentTime.toString());
            }

            if (ForcePasswordResetHandler.isAlertAvailable() && this.sendMail(productId, currentTime)) {
               ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "IS_NOTIFICATION_MAIL_SENT", "true");
            }
         } else {
            boolean isNotifyMailSent = Boolean.parseBoolean(ForcePasswordResetUtil.getResetPasswordParamValue("IS_NOTIFICATION_MAIL_SENT", "false"));
            Long passwordResetSavedTime = Long.parseLong(forcePasswordResetStartDate);
            if (isNotifyMailSent && lastMailSent != null) {
               Long lastMailSentTime = Long.parseLong(lastMailSent);
               Long timeInterval = Long.parseLong(mailNotificationInterval) * currentTimeMillisDiff;
               if (currentTime - lastMailSentTime >= timeInterval) {
                  this.sendMail(productId, currentTime);
               }
            } else if (!isNotifyMailSent) {
               Long timeInterval = Long.parseLong(mailNotificationStartDay) * currentTimeMillisDiff;
               if (currentTime - passwordResetSavedTime >= timeInterval && this.sendMail(productId, currentTime)) {
                  ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "IS_NOTIFICATION_MAIL_SENT", "true");
               }
            }
         }
      } catch (Exception var15) {
         this.out.log(Level.INFO, "Exception in ForcePasswordResetNotifierTask : ", (Throwable)var15);
      }
   }

   public boolean sendMail(Long productId, Long currentTime) {
      String mailSubject = ForcePasswordResetUtil.getResetPasswordParamValue("PASSWORD_RESET_ALERT_MAIL_SUBJECT");
      String mailContent = ForcePasswordResetUtil.getResetPasswordParamValue("PASSWORD_RESET_ALERT_MAIL_CONTENT");
      if (ForcePasswordResetHandler.sendAlertMail(mailSubject, mailContent)) {
         ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "LAST_MAIL_SENT_TIME", currentTime.toString());
         this.out.log(Level.INFO, "Notification Mail Sent Successfully to change admin's default password");
         return true;
      } else {
         this.out.log(Level.INFO, "Failed to send Password changed notification Mail");
         return false;
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
