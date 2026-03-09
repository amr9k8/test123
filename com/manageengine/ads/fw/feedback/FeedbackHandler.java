package com.manageengine.ads.fw.feedback;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.iam.security.SecurityFilterProperties;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorAPIHandler;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.BonitasUpload;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.CompressLogFiles;
import java.io.File;
import java.util.Iterator;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class FeedbackHandler {
   public static Logger logger = Logger.getLogger("ADSlogger");
   public static final String EXTEND_TRIAL_FORM = "Extend_Trial";
   public static final String QUOTE_FORM = "Get_Quote";
   public static final String MASTER_FORM = "Master";
   public static final String FOOTER_FORMS_MODULE = "FOOTER_FORMS";

   public static JSONObject attachLogs(JSONObject params) {
      JSONObject status = new JSONObject();
      boolean isZipped = false;
      boolean isUploaded = false;

      try {
         String homeDir = System.getProperty("server.dir");
         String zipDir = homeDir + File.separator + "logs" + File.separator + "archive";
         String zipLogs = CompressLogFiles.compress(homeDir, zipDir);
         String fromAddress = params.optString("FROM_ADDRESS", null);
         String mailContent = params.optString("MAIL_CONTENT", null);
         String logsURL = "";
         if (zipLogs != null) {
            isZipped = true;

            try {
               logsURL = BonitasUpload.uploadFilesToBonitas(fromAddress, "", zipDir + File.separator + zipLogs, mailContent, false);
               isUploaded = true;
            } catch (Exception var11) {
               logger.log(Level.INFO, "Exception while uploading files to Bonitas: ", (Throwable)var11);
            }
         }

         if (!isZipped) {
            status.put("eSTATUS", "ads.feedback.logs_not_zipped");
         } else if (!isUploaded) {
            status.put("eSTATUS", "ads.feedback.logs_not_uploaded");
         } else {
            status.put("sSTATUS", "ads.feedback.logs_upload_success");
            status.put("logsURL", logsURL);
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception while processing attachLogs: ", (Throwable)var12);
      }

      return status;
   }

   public static JSONObject getFeedbackStatus(JSONObject params) {
      JSONObject status = new JSONObject();

      try {
         if (params.optBoolean("GET_PRODUCT_DETAILS")) {
            status.put("PRODUCT_SETTINGS", FeedbackUtil.getFeedbackProductDetails());
            if (!params.optBoolean("GET_BOTH")) {
               return status;
            }
         }

         status = FeedbackUtil.getFeedbackStatus();
         status.put("FEEDBACK_FORMS", FeedbackUtil.getFeedbackForms());
         status.put("CUSTOM_FIELDS", FeedbackUtil.getCustomFields());
         status.put("PRODUCT_SETTINGS", FeedbackUtil.getFeedbackProductDetails());
         boolean showFeedbackFormCompliance = false;
         if (!"R".equals(LicenseManager.getLicenseCode())) {
            JSONObject feedbackComplianceDetails = FeedbackUtil.getFeedbackFormComplianceDetails();
            showFeedbackFormCompliance = feedbackComplianceDetails.getJSONArray("COMPLIANCE_LIST").length() > 0;
            if (showFeedbackFormCompliance) {
               status.put("FEEDBACK_FORM_COMPLIANCE_DETAILS", feedbackComplianceDetails);
            }
         }

         status.put("SHOW_FEEDBACK_FORM_COMPLIANCE", showFeedbackFormCompliance);
         DataObject dO = CommonUtil.getCachedPersistence().get("ADSCountries", (Criteria)null);
         DataObject clonedDO = (DataObject)dO.clone();
         clonedDO.sortRows("ADSCountries", new SortColumn[]{new SortColumn(new Column("ADSCountries", "CO"), true)});
         Iterator iter = clonedDO.getRows("ADSCountries");
         JSONArray countryNames = new JSONArray();
         JSONObject countryCodes = new JSONObject();

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            String name = (String)row.get("CO");
            String countryCode = (String)row.get("C");
            JSONObject countryDetails = new JSONObject();
            countryDetails.put("CLIENT_VALUE", name);
            countryDetails.put("SERVER_VALUE", countryCode);
            countryCodes.put(((Long)row.get("COUNTRY_ID")).toString(), countryCode);
            countryNames.put(countryDetails);
         }

         status.put("COUNTRIES_LIST", countryNames);
         dO = CommonUtil.getCachedPersistence().get("ADSCountryStates", (Criteria)null);
         iter = dO.getRows("ADSCountryStates");
         JSONArray statesNames = new JSONArray();
         JSONObject countryStates = new JSONObject();

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            String name = (String)row.get("STATE_NAME");
            String stateCode = (String)row.get("STATE_CODE");
            String cCode = countryCodes.optString(((Long)row.get("COUNTRY_ID")).toString(), null);
            JSONObject stateDetails = new JSONObject();
            stateDetails.put("CLIENT_VALUE", name);
            stateDetails.put("SERVER_VALUE", stateCode);
            statesNames.put(stateDetails);
            if (countryStates.has(cCode)) {
               countryStates.getJSONArray(cCode).put(stateDetails);
            } else {
               countryStates.put(cCode, new JSONArray().put(stateDetails));
            }
         }

         status.put("STATES_LIST", countryStates);
      } catch (Exception var15) {
         logger.log(Level.INFO, "Exception while getting feedback status");
      }

      return status;
   }

   public static JSONObject updateFeedbackSettings(JSONObject feedbackParams) {
      JSONObject status = new JSONObject();

      try {
         JSONObject params = FeedbackUtil.getFeedbackParams();
         String alertName = feedbackParams.optString("ALERT_NAME");
         JSONObject alertDetails = FeedbackUtil.getAlertSettings(alertName);
         if (feedbackParams.optBoolean("UPDATE_REMINDER")) {
            if (feedbackParams.optInt("STATUS") == 0) {
               Long resetInterval = alertDetails.optLong("REMINDER_DURATION", Long.valueOf(params.optString("REMINDER_DAYS", "5")));
               resetInterval = TimeUnit.DAYS.toMillis(resetInterval);
               Long time = System.currentTimeMillis() + resetInterval;
               feedbackParams.put("REMINDER_TIME", time);
            }

            status.put("sSTATUS", "ads.feedback.update_reminder_success");
         } else if (feedbackParams.optBoolean("ASK_ME_LATER")) {
            Long resetInterval = alertDetails.optLong("REMINDER_DURATION", Long.valueOf(params.optString("RATING_INTERVAL", "10")));
            resetInterval = TimeUnit.DAYS.toMillis(resetInterval);
            Long time = System.currentTimeMillis() + resetInterval;
            feedbackParams.put("PRODUCT_RATING_LATER_TIME", time.toString());
            feedbackParams.remove("ASK_ME_LATER");
            status.put("sSTATUS", "ads.feedback.ask_later_success");
         } else if (feedbackParams.optBoolean("UPDATE_RATING")) {
            feedbackParams.put("IS_RATED", "true");
            feedbackParams.remove("UPDATE_RATING");
            status.put("sSTATUS", "ads.feedback.thank_you_for_rating");
         }

         FeedbackUtil.updateFeedbackParams(feedbackParams);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while updating feedback params: ", (Throwable)var7);
      }

      return status;
   }

   public static JSONObject submitForm(HttpServletRequest request) {
      JSONObject response = new JSONObject();

      try {
         String formName = request.getParameter("FORM_NAME");
         JSONObject formData = ServletRequestHandler.getRequestParameters(request);
         SecurityFilterProperties securityFilterConfig = SecurityFilterProperties.getInstance(request);
         String csrfParamName = securityFilterConfig.getSecurityProperties().getProperty("csrf.param.name") != null
            ? securityFilterConfig.getSecurityProperties().getProperty("csrf.param.name")
            : "adscsrf";
         if (formData.has(csrfParamName)) {
            formData.remove(csrfParamName);
         }

         if (formName.equals("Extend_Trial") || formName.equals("Get_Quote")) {
            String className = CommonUtil.getProductParamValue("FEEDBACK_CUSTOM_FIELDS_PROVIDER");
            ADSFeedbackProvider provider = className != null
               ? (ADSFeedbackProvider)new WhitelistedReflectionHandler().forName(className, ADSFeedbackProvider.class.getName()).newInstance()
               : new ADSFeedbackProvider();
            String licenseComponentString = provider.getLicenseComponentDetails(request);
            formData.put("LICENSE_COMPONENTS", licenseComponentString);
         }

         if (formData.optString("PRODUCT_NAME").equals("")) {
            formData.put("PRODUCT_NAME", CommonUtil.getProductName());
         }

         JSONObject creatorParams = new JSONObject();
         String customerID = CommonUtil.getCustomerId();
         creatorParams.put("CUSTOMER_ID", customerID == null ? "" : customerID);
         creatorParams.put("FORM_DATA", formData.toString());
         creatorParams.put("PRODUCT_NAME", CommonUtil.getProductName());
         creatorParams.put("FORM_NAME", formName);
         response = CreatorAPIHandler.addData("FOOTER_FORMS", "Master", creatorParams);
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception while submitting feedback form: ", (Throwable)var9);
      }

      return response;
   }

   public static JSONObject submitTalkback(HttpServletRequest request) {
      JSONObject status = new JSONObject();

      try {
         if (FeedbackUtil.checkConnection("https://creator.zoho.com")) {
            status = submitForm(request);
         } else {
            JSONObject params = FeedbackUtil.getFeedbackParams();
            JSONObject mailSettings = MailHandler.getMailSettings();
            if (!mailSettings.optString("ADMIN_MAIL_ID").equals("")) {
               JSONArray paramList = new JSONArray();
               paramList.put("CUSTOMER_EMAIL");
               paramList.put("COMMENTS");
               paramList.put("MAIL_SUBJECT");
               String mailContent = FeedbackUtil.constructMailTemplate(request, paramList, true);
               mailSettings.put("MESSAGE", mailContent);
               mailSettings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
               mailSettings.put("TO_ADDRESSES", params.optString("CC_ADDRESS", null));
               mailSettings.put("SUBJECT", request.getParameter("MAIL_SUBJECT"));
               mailSettings.put("IGNORE_SERVER_FORMAT", true);
               mailSettings.put("ENABLE_HTML_FORMAT", false);

               try {
                  MailAction.sendMail(mailSettings);
                  status.put("sSTATUS", "ads.talkback.mail.sent_successful");
               } catch (Exception var7) {
                  status.put("eSTATUS", "ads.talkback.mail.sent_failure");
               }
            } else {
               status.put("eSTATUS", "ads.talkback.mail.sent_failure");
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception while submitting talkback: ", (Throwable)var8);
      }

      return status;
   }
}
