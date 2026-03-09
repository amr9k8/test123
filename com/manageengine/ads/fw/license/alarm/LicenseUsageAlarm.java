package com.manageengine.ads.fw.license.alarm;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.license.LicenseAdapter;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.HtmlUtil;
import java.text.MessageFormat;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LicenseUsageAlarm {
   static Logger out = Logger.getLogger("ADSLogger");

   public static Boolean constructMail() {
      Boolean isMailSent = false;

      try {
         if (CommonUtil.getProductParamValue("LICENSE_UTIL_IMPL") != null) {
            ADSResourceBundle rb = I18N.getInstance().getBundle();
            String PRODUCT_NAME = CommonUtil.getProductName();
            Long templateId = 0L;
            JSONObject paramJSON = LicenseUsageHandler.getLicenseParamMessage();
            if (!paramJSON.has("PARAM_TABLE")) {
               out.log(Level.INFO, "Param Table not constructed");
               return false;
            }

            String paramMessage = paramJSON.optString("PARAM_TABLE", null);
            String licenseUsageKey = paramJSON.optString("PROP_STATUS", null);
            templateId = paramJSON.getLong("TEMPLATE_ID");
            if (!licenseUsageKey.equals("stats") && paramMessage != null && templateId != 0L) {
               JSONObject jsonLicenseUsage = LicenseUsageHandler.getLicenseUsageRow();
               Boolean isAttemptAvailable = LicenseUsageHandler.getAttemptStatus();
               Boolean isMailerEnabled = jsonLicenseUsage.has("IS_ENABLED") ? jsonLicenseUsage.getBoolean("IS_ENABLED") : false;
               if (isAttemptAvailable && isMailerEnabled) {
                  String subject = MessageFormat.format(rb.getString("ads.mail.license_usage.subject." + licenseUsageKey), PRODUCT_NAME);
                  out.log(Level.INFO, "Configuring Usage Mailer");
                  JSONObject mailSettings = MailHandler.getMailSettings();
                  String toAddress = null;
                  if (jsonLicenseUsage.has("ADMIN_MAIL_ID")) {
                     toAddress = jsonLicenseUsage.optString("ADMIN_MAIL_ID", null);
                  } else {
                     toAddress = LicenseManager.getLicenseDetails().optString("LICENSE_MAIL_ID", null);
                     if (mailSettings.has("ADMIN_MAIL_ID") && !mailSettings.optString("ADMIN_MAIL_ID").equals(toAddress)) {
                        toAddress = toAddress == null
                           ? mailSettings.optString("ADMIN_MAIL_ID", null)
                           : toAddress + "," + mailSettings.optString("ADMIN_MAIL_ID", null);
                     }
                  }

                  String licenseAdmin = CommonUtil.getProductParamValue("LICENSE_ADMIN_MAIL");
                  if (licenseAdmin != null) {
                     toAddress = licenseAdmin;
                  }

                  JSONObject templateParams = new JSONObject();
                  JSONObject settings = new JSONObject();
                  JSONObject serverDetails = CommonUtil.getServerDetails();
                  templateParams.put("PRODUCT", PRODUCT_NAME);
                  templateParams.put("PARAM_MESSAGE", paramMessage);
                  templateParams.put("PRODUCT_URL", serverDetails.optString("PRODUCT_URL"));
                  String customTemplateCriteria = null;
                  LicenseAdapter licenseAdapter = (LicenseAdapter)ObjectFactory.getInstance().getImpl("LICENSE_ADAPTER");
                  if (licenseAdapter != null) {
                     customTemplateCriteria = licenseAdapter.getCustomTemplateCriteria();
                  }

                  String template = HtmlUtil.constructTemplate(templateParams, templateId, customTemplateCriteria);
                  out.log(Level.FINE, "Mail Template:", template);
                  settings.put("MESSAGE", template);
                  settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
                  settings.put("TO_ADDRESSES", toAddress);
                  settings.put("SUBJECT", subject);
                  settings.put("ENABLE_HTML_FORMAT", true);
                  MailAction.sendMail(settings);
                  LicenseUsageHandler.updateSchedule();
                  isMailSent = true;
               }
            }
         }
      } catch (Exception var20) {
         out.log(Level.INFO, " ", (Throwable)var20);
      }

      return isMailSent;
   }
}
