package com.manageengine.ads.fw.onpremise.securityhardening;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.text.MessageFormat;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class SecurityHardeningHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject getSecuritySettings() {
      return getSecuritySettings(null);
   }

   public static JSONObject getSecuritySettings(HttpServletRequest request) {
      JSONObject securitySettings = new JSONObject();

      try {
         double configuredScore = 0.0;
         boolean isMandatorySecuritySettingsConfigured = true;
         String productDisplayName = CommonUtil.getProductDisplayName();
         JSONArray settings = new JSONArray();
         ADSResourceBundle rb;
         if (request != null) {
            rb = I18N.getInstance().getBundle(request);
         } else {
            rb = I18N.getInstance().getBundle();
         }

         double skippedScores = 0.0;
         Iterator it = DBUtil.getRows("ADSSecurityHardening", "PRIORITY", true);

         while (it.hasNext()) {
            Row row = (Row)it.next();
            JSONObject securitySetting = new JSONObject();
            String settingName = row.get("SETTING_NAME").toString();
            securitySetting.put("SETTING_NAME", settingName);
            securitySetting.put(
               "TITLE",
               MessageFormat.format(rb.getString("ads.admin.product_settings.securityhardening.title." + settingName.toLowerCase()), productDisplayName)
            );
            securitySetting.put(
               "INFO", MessageFormat.format(rb.getString("ads.admin.product_settings.securityhardening.info." + settingName.toLowerCase()), productDisplayName)
            );
            securitySetting.put("REDIRECT_ROUTE", row.get("REDIRECT_ROUTE"));
            boolean hasPopup = (Boolean)row.get("HAS_POPUP");
            securitySetting.put("HAS_POPUP", hasPopup);
            boolean isMandatory = (Boolean)row.get("IS_MANDATORY");
            securitySetting.put("IS_MANDATORY", isMandatory);
            String className = (String)row.get("CLASS_NAME");
            JSONObject settingParams = new JSONObject();
            double weightage = ((Long)row.get("WEIGHTAGE")).doubleValue();
            settingParams.put("WEIGHTAGE", weightage);
            settingParams.put("SETTING_NAME", settingName);
            if (className != null && !className.isEmpty()) {
               Class securityHardeningClass = Class.forName(className);
               SecurityHardeningInterface securityHardeningImpl = (SecurityHardeningInterface)securityHardeningClass.newInstance();
               settingParams = securityHardeningImpl.getSettings(settingParams);
            } else {
               SecurityHardeningInterface securityHardeningImpl = ADSObjectBuilder.getInstance().getSecurityHardeningImpl();
               settingParams = securityHardeningImpl.getSettings(settingParams);
            }

            if (settingParams.optBoolean("IS_SKIPPED")) {
               skippedScores += settingParams.optDouble("WEIGHTAGE");
            } else {
               boolean isConfigured = settingParams.optBoolean("IS_CONFIGURED");
               securitySetting.put("IS_CONFIGURED", isConfigured);
               if (isConfigured) {
                  securitySetting.put("ACTION_TEXT", rb.getString("ads.admin.product_settings.securityhardening.button.enabled." + settingName.toLowerCase()));
                  configuredScore += settingParams.optDouble("WEIGHTAGE");
               } else {
                  securitySetting.put("ACTION_TEXT", rb.getString("ads.admin.product_settings.securityhardening.button." + settingName.toLowerCase()));
                  securitySetting.put("IS_DISABLED", settingParams.optBoolean("IS_DISABLED"));
                  securitySetting.put("DISABLED_TOOLTIP", settingParams.optString("DISABLED_TOOLTIP"));
               }

               if (hasPopup) {
                  securitySetting.put("POPUP_PARAMS", settingParams.optJSONObject("POPUP_PARAMS"));
               }

               if (settingParams.optBoolean("IS_RECOMMENDED")) {
                  securitySetting.put("IS_RECOMMENDED", Boolean.TRUE);
               }

               if (settingParams.optBoolean("SHOW_ADVANCED_OPTION")) {
                  securitySetting.put("SHOW_ADVANCED_OPTION", Boolean.TRUE);
                  securitySetting.put("ADVANCED_TEXT", rb.getString("ads.admin.product_settings.securityhardening.advance.option." + settingName.toLowerCase()));
                  securitySetting.put("ADVANCED_OPTION_CSS", settingParams.optString("ADVANCED_OPTION_CSS"));
               }

               if (settingParams.has("IS_PENDING")) {
                  securitySetting.put("IS_PENDING", settingParams.getBoolean("IS_PENDING"));
               }

               if (settingParams.has("ALLOW_RECONFIGURE")) {
                  securitySetting.put("ALLOW_RECONFIGURE", settingParams.getBoolean("ALLOW_RECONFIGURE"));
               }

               settings.put(securitySetting);
               if (isMandatory && !isConfigured) {
                  isMandatorySecuritySettingsConfigured = false;
               }
            }
         }

         if (skippedScores != 0.0) {
            configuredScore = Math.round(configuredScore / (100.0 - skippedScores) * 100.0);
         }

         securitySettings.put("SETTINGS", settings);
         securitySettings.put("SECURE_PERCENTAGE", configuredScore);
         securitySettings.put("IS_MANDATORY_SECURITY_SETTINGS_CONFIGURED", isMandatorySecuritySettingsConfigured);
         securitySettings.put("SHOW_SECURITY_HARDENING_ALERTS", isShowSecurityHardeningAlert());
      } catch (Exception var22) {
         logger.log(Level.INFO, " ", (Throwable)var22);
      }

      return securitySettings;
   }

   public static void sendSecurityAlertMail() {
      try {
         JSONObject mailSettings = MailHandler.getMailSettings();
         if (!mailSettings.optString("ADMIN_MAIL_ID").equals("")) {
            JSONObject securityHardeningParams = getSecurityHardeningParams();
            boolean isMailAlertEnabled = securityHardeningParams.optBoolean("IS_MAIL_ALERT_ENABLED");
            JSONObject securitySettings = getSecuritySettings();
            if (isMailAlertEnabled && securitySettings.optBoolean("SHOW_SECURITY_HARDENING_ALERTS")) {
               ADSResourceBundle rb = I18N.getInstance().getBundle();
               String productName = CommonUtil.getProductName();
               String productDisplayName = CommonUtil.getProductDisplayName();
               int securityPercentage = securitySettings.optInt("SECURE_PERCENTAGE");
               String subject = "";
               String message = "";
               if (securityPercentage < securityHardeningParams.optInt("SECURE_PERCENTAGE_THRESHOLD_VALUE")) {
                  subject = securityHardeningParams.optString("CRITICAL_SECURITY_ALERT_MAIL_SUBJECT");
                  message = securityHardeningParams.optString("CRITICAL_SECURITY_ALERT_MAIL_BODY");
               } else {
                  subject = securityHardeningParams.optString("SECURITY_ALERT_MAIL_SUBJECT");
                  message = securityHardeningParams.optString("SECURITY_ALERT_MAIL_BODY");
               }

               String helpLink = securityHardeningParams.optString("SECURITY_HELP_LINK");
               mailSettings.put("SUBJECT", MessageFormat.format(rb.getString(subject), productDisplayName));
               mailSettings.put(
                  "MESSAGE", MessageFormat.format(rb.getString(message), securityPercentage, productDisplayName, rb.getString(helpLink), productName)
               );
               mailSettings.put("ENABLE_HTML_FORMAT", true);
               MailAction.sendMail(mailSettings);
            }
         } else {
            logger.log(Level.INFO, " Mail settings not configured ");
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, " ", (Throwable)var11);
      }
   }

   public static JSONObject getSecurityHardeningParams() {
      JSONObject securityHardeningParams = new JSONObject();

      try {
         Iterator it = DBUtil.getRows("ADSSecurityHardeningParams", (Criteria)null);

         while (it.hasNext()) {
            Row row = (Row)it.next();
            securityHardeningParams.put((String)row.get("PARAM_NAME"), row.get("PARAM_VALUE"));
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return securityHardeningParams;
   }

   public static String getSecurityAlertBanner(boolean isHtmlFormat) {
      String securityAlertBanner = "";

      try {
         JSONObject mailBannerDetails = getSecurityHardeningParams();
         if (mailBannerDetails.optBoolean("IS_MAIL_BANNER_ENABLED")) {
            JSONObject securitySettings = getSecuritySettings();
            if (!securitySettings.optBoolean("IS_MANDATORY_SECURITY_SETTINGS_CONFIGURED") && securitySettings.optBoolean("SHOW_SECURITY_HARDENING_ALERTS")) {
               ADSResourceBundle rb = I18N.getInstance().getBundle();
               int securityScore = securitySettings.optInt("SECURE_PERCENTAGE");
               String mailBanner = mailBannerDetails.optString("SECURITY_ALERT_MAIL_BANNER");
               if (!isHtmlFormat) {
                  mailBanner = mailBanner + "_plain_text";
               }

               securityAlertBanner = MessageFormat.format(
                  rb.getString(mailBanner),
                  String.valueOf(securityScore),
                  rb.getString(mailBannerDetails.optString("SECURITY_HELP_LINK")),
                  CommonUtil.getProductDisplayName()
               );
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
      }

      return securityAlertBanner;
   }

   public static String getMETrackAudit() {
      String auditData = "NA";

      try {
         if (FeatureUtil.isFeatureEnabled("SECURITY_HARDENING")) {
            JSONObject data = new JSONObject();
            JSONObject securitySettings = getSecuritySettings();
            data.put("SECURITY_SCORE", securitySettings.optInt("SECURE_PERCENTAGE"));
            JSONArray settings = securitySettings.optJSONArray("SETTINGS");

            for (int i = 0; i < settings.length(); i++) {
               String key = "IS_" + settings.optJSONObject(i).optString("SETTING_NAME") + "_CONFIGURED";
               data.put(key, settings.optJSONObject(i).optBoolean("IS_CONFIGURED"));
            }

            JSONArray defaultAccounts = ADSObjectBuilder.getInstance().getProductDataProviderImpl().getAllDefaultAccounts();

            for (int i = 0; i < defaultAccounts.length(); i++) {
               JSONObject defaultAccount = defaultAccounts.optJSONObject(i);
               String key = "IS_" + defaultAccount.optString("USER_NAME").toUpperCase() + "_PASSWORD_CHANGED";
               Boolean isPasswordChanged = ForcePasswordResetHandler.isDefaultPasswordChanged(defaultAccount);
               data.put(key, isPasswordChanged);
            }

            auditData = data.toString();
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }

      return auditData;
   }

   public static Boolean isShowSecurityHardeningAlert() {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSSecurityHardeningParams", "PARAM_NAME"), "SHOW_SECURITY_HARDENING_ALERTS", 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSSecurityHardeningParams", "PARAM_VALUE"), "false", 0));
         Row row = DBUtil.getRowFromTable("ADSSecurityHardeningParams", criteria);
         if (row != null) {
            return Boolean.FALSE;
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception while get is ShowSecurity Alert: ", (Throwable)var2);
      }

      return Boolean.TRUE;
   }

   public static JSONObject updateSecurityHardeningParam(String paramName, String paramValue) {
      JSONObject status = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSSecurityHardeningParams", "PARAM_NAME"), paramName, 0);
         DBUtil.updateColumn("ADSSecurityHardeningParams", criteria, "PARAM_VALUE", paramValue);
         status.put("sSTATUS", "ads.admin.logon_settings.saved_succesfully");
      } catch (Exception var4) {
         status.put("eSTATUS", "ads.admin.logon_settings.save_failed");
         logger.log(Level.INFO, "Exception while updating SecurityHardening Option: ", (Throwable)var4);
      }

      return status;
   }
}
