package com.manageengine.ads.fw.onpremise.filetamperdetection;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.text.MessageFormat;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class FileTamperDetectionActionImpl implements FileTamperDetectionActionInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void fileTamperDetectionActions() {
      try {
         JSONObject fileTamperDetectionParamValues = FileTamperDetectionUtil.getFileTamperDetectionParamValue();
         JSONArray tamperedFiles = FileTamperDetectionHandler.getTamperedFiles();
         StringBuilder tamperFileNameList = new StringBuilder();

         for (int i = 0; i < tamperedFiles.length(); i++) {
            if (i != 0) {
               tamperFileNameList.append("</li><li>");
            }

            tamperFileNameList.append(tamperedFiles.getJSONObject(i).optString("FILE_NAME"));
         }

         if (fileTamperDetectionParamValues.optBoolean("ENABLE_NOTIFICATION")) {
            JSONArray notifyUserList = FileTamperDetectionHandler.getNotifyUserDetails();

            for (int i = 0; i < notifyUserList.length(); i++) {
               JSONObject userDetails = notifyUserList.getJSONObject(i);
               String displayName = userDetails.optString("SERVER_VALUE", null);
               boolean enableStatus = userDetails.optBoolean("IS_ENABLED");
               if (enableStatus) {
                  this.sendMail(displayName, tamperFileNameList.toString());
               }
            }
         }

         if (fileTamperDetectionParamValues.optBoolean("SCAN_SCHEDULE_RESTRICT_ACCESS")) {
            FileTamperDetectionUtil.restrictExternalAccess(true);
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }
   }

   public void sendMail(String notifyUserName, String tamperFileNameList) {
      try {
         String mailSubject = "ads.admin.product_settings.file_tamper_detection.mail.subject";
         String mailBody = null;
         String toAddress = null;
         String selfProductName = CommonUtil.getProductName();
         String seperatorText = null;
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject mailSettings = MailHandler.getMailSettings();
         if (mailSettings.has("ENABLE_HTML_FORMAT") && mailSettings.getBoolean("ENABLE_HTML_FORMAT")) {
            seperatorText = "<br>";
         }

         if (notifyUserName.equalsIgnoreCase("Admin")) {
            if (mailSettings.has("ADMIN_MAIL_ID")) {
               mailBody = "ads.admin.product_settings.file_tamper_detection.user.mail.body";
               toAddress = mailSettings.optString("ADMIN_MAIL_ID", null);
            }
         } else if (notifyUserName.equalsIgnoreCase("Support")) {
            mailBody = "ads.admin.product_settings.file_tamper_detection.support.mail.body";
            toAddress = rb.getString("ads.common.text.email");
         }

         if (toAddress != null) {
            JSONObject settings = new JSONObject();
            settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
            settings.put("TO_ADDRESSES", toAddress);
            settings.put("SUBJECT", MessageFormat.format(rb.getString(mailSubject), selfProductName));
            if (HAHandler.isHAEnabled()) {
               String serverType = null;
               if (HAHandler.isMasterServer()) {
                  serverType = "ads.admin.product_settings.ha.primary_server";
               } else {
                  serverType = "ads.admin.product_settings.ha.secondary_server";
               }

               settings.put("MESSAGE", MessageFormat.format(rb.getString(mailBody + ".ha"), selfProductName, rb.getString(serverType), tamperFileNameList));
            } else {
               settings.put("MESSAGE", MessageFormat.format(rb.getString(mailBody), selfProductName, tamperFileNameList));
            }

            MailAction.sendMail(settings);
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, " ", (Throwable)var12);
      }
   }
}
