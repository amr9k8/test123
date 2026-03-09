package com.manageengine.adssp.server.security;

import com.manageengine.adssp.server.admin.ConnectionHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.zoho.me.security.alert.bean.SecurityAlertDataHandler;
import com.zoho.me.security.alert.common.AlertCommonData;
import com.zoho.me.security.alert.common.CollectBuildNumber;
import com.zoho.me.security.alert.common.Config;
import com.zoho.me.security.alert.common.SecurityAlertContact;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class SecurityAlertDataHandlerImpl implements SecurityAlertDataHandler {
   private static final Logger LOGGER = Logger.getLogger(SecurityAlertDataHandlerImpl.class.getName());
   private static final HashMap<String, String> VERIFICATION_STATUS_VS_MESSAGE = new HashMap<>();

   public AlertCommonData getCommanData() {
      return new AlertCommonData("ADSelfService Plus");
   }

   public boolean allowUserToUpdate(HttpServletRequest request) {
      return true;
   }

   public Properties getProxy() {
      JSONObject proxyDetails = ConnectionHandler.getProxySettings();
      Properties proxyProperty = new Properties();
      if (proxyDetails.has("SERVER_NAME")) {
         proxyProperty.setProperty("host", proxyDetails.optString("SERVER_NAME"));
         proxyProperty.setProperty("port", proxyDetails.optString("PORT"));
         proxyProperty.setProperty("username", proxyDetails.optString("USER_NAME"));
         proxyProperty.setProperty("password", proxyDetails.optString("PASSWORD"));
      }

      return proxyProperty;
   }

   public void updateCustomerConfigDetails(JSONObject requestObject, JSONObject responseObject) throws Exception {
      try {
         validateCustomerContactCollection(requestObject);
         AlertCommonData alertCommonData = this.getCommanData();
         alertCommonData.setOrgName(requestObject.optString("ORGANIZATION"));
         alertCommonData.setPrimaryContact(requestObject.optString("PRIMARY_MAIL_ID"));
         alertCommonData.setCcs(requestObject.optString("SECONDARY_MAIL_IDS"));
         alertCommonData.setTelephone(requestObject.optString("TELEPHONE_NUMBER"));
         alertCommonData.setCountry(CommonUtil.getCountriesList().optJSONObject("COUNTRY_CODE_VS_NAME").optString(requestObject.optString("COUNTRY")));
         if (requestObject.optString("COUNTRY").equals("US")) {
            alertCommonData.setState(CommonUtil.getStateList().optJSONObject("STATE_CODE_VS_NAME").optString(requestObject.optString("STATE")));
         }

         SecurityAlertContact securityAlertContact = new SecurityAlertContact();
         securityAlertContact.init(false);
         JSONObject response = securityAlertContact.uploadContactInfo(alertCommonData);
         if (response.optString("msg").equals("success")) {
            responseObject.put("sSTATUS", "adssp.common.text.success_update");
         } else {
            responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
         }
      } catch (ADSSPException var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateCustomerContactCollection::" + var6.getMessage(), (Throwable)var6);
         throw new ADSSPException(var6.getMessage());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateCustomerContactCollection::" + var7.getMessage(), (Throwable)var7);
         throw new Exception(var7.getMessage());
      }
   }

   public static void validateCustomerContactCollection(JSONObject requestObject) throws ADSSPException {
      String[] secondaryMailsList = requestObject.optString("SECONDARY_MAIL_IDS").split(",");
      String primaryMail = requestObject.optString("PRIMARY_MAIL_ID");
      HashSet<String> secondaryMails = new HashSet<>();

      for (String secondaryMail : secondaryMailsList) {
         if (primaryMail.equals(secondaryMail)) {
            throw new ADSSPException("adssp.configuration.sc.product_security.customer_contact_collection.duplicate_primary_mail");
         }

         if (secondaryMail.length() > 250) {
            throw new ADSSPException("adssp.configuration.sc.product_security.customer_contact_collection.secondary_mail_length");
         }

         if (secondaryMails.contains(secondaryMail)) {
            throw new ADSSPException("adssp.configuration.sc.product_security.customer_contact_collection.duplicate_cc_mail");
         }

         secondaryMails.add(secondaryMail);
      }
   }

   public static JSONObject getCustomerContactCollection(JSONObject responseObject) throws Exception {
      try {
         Config config = Config.getInstance();
         String secondaryMails = config.getCcs();
         String primaryContact = config.getPrimaryContact();
         responseObject.put("ORGANIZATION", config.getOrgName());
         responseObject.put("PRIMARY_MAIL_ID", primaryContact);
         responseObject.put("SECONDARY_MAIL_IDS", secondaryMails);
         if (!StringUtil.isEmpty(config.getCountry())) {
            responseObject.put("COUNTRY", CommonUtil.getCountriesList().optJSONObject("COUNTRY_NAME_VS_CODE").optString(config.getCountry()));
         }

         if (responseObject.optString("COUNTRY").equalsIgnoreCase("US")) {
            responseObject.put("STATE", CommonUtil.getStateList().optJSONObject("STATE_NAME_VS_CODE").optString(config.getState()));
         }

         responseObject.put("TELEPHONE_NUMBER", config.getTelephone());
         responseObject.put("MAIL_VERIFICATION_STATUS", getCustomerMailVerificationStatus());
         responseObject.put("COUNTRIES_LIST", CommonUtil.getCountriesList().optJSONArray("COUNTIES_LIST"));
         responseObject.put("STATES_LIST", CommonUtil.getStateList().optJSONArray("STATES_LIST"));
         return responseObject;
      } catch (ADSSPException var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateCustomerContactCollection::" + var4.getMessage(), (Throwable)var4);
         throw new ADSSPException(var4.getMessage());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateCustomerContactCollection::" + var5.getMessage(), (Throwable)var5);
         throw new Exception(var5.getMessage());
      }
   }

   public static JSONObject getCustomerMailVerificationStatus() {
      return getCustomerMailVerificationStatus(false);
   }

   public static JSONObject getCustomerMailVerificationStatus(boolean fetchFromCache) {
      JSONObject mailVerificationStatus = new JSONObject();

      try {
         Config config = Config.getInstance();
         String primaryContact = config.getPrimaryContact();
         String secondaryMails = config.getCcs();
         JSONArray mailsVsStatus = new JSONArray();
         int totalMailCount = 0;
         int unVerifiedMailCount = 0;
         int expiredMailCount = 0;
         if (!StringUtil.isEmpty(primaryContact)) {
            if (fetchFromCache) {
               Properties securityProperties = config.getConfig();
               securityProperties.setProperty("last_everified_time", Long.toString(System.currentTimeMillis() - 3600000L));
               config.storeProperties(securityProperties);
               LOGGER.log(Level.INFO, "getCustomerMailVerificationStatus :: fetching the live data");
            }

            config.getEmailVerficationStatus();
            List<String> allMails = new ArrayList<>();
            allMails.add(primaryContact);
            if (!StringUtil.isEmpty(secondaryMails)) {
               for (String secondaryMail : secondaryMails.split(",")) {
                  if (!StringUtil.isEmpty(secondaryMail)) {
                     allMails.add(secondaryMail.trim());
                  }
               }
            }

            for (String mail : allMails) {
               JSONObject mailVsStatus = new JSONObject();
               mailVsStatus.put("MAIL_ID", mail);
               boolean isPrimary = mail.equals(primaryContact);
               mailVsStatus.put("IS_PRIMARY", isPrimary);
               String verificationStatus = config.getEmailVerificationStatus(mail);
               mailVsStatus.put("VERIFICATION_STATUS", VERIFICATION_STATUS_VS_MESSAGE.get(verificationStatus));
               totalMailCount++;
               if (!"Opt-in".equalsIgnoreCase(verificationStatus)) {
                  unVerifiedMailCount++;
                  if ("Expired".equalsIgnoreCase(verificationStatus)) {
                     expiredMailCount++;
                  }
               }

               mailsVsStatus.put(mailVsStatus);
            }
         }

         mailVerificationStatus.put("UNVERIFIED_MAIL_COUNT", unVerifiedMailCount);
         mailVerificationStatus.put("TOTAL_MAIL_COUNT", totalMailCount);
         mailVerificationStatus.put("SHOW_MAIL_VERIFICATION_STATUS", unVerifiedMailCount > 0);
         mailVerificationStatus.put("MAILS_VS_STATUS", mailsVsStatus);
         mailVerificationStatus.put("EXPIRED_MAIL_COUNT", expiredMailCount);
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, ":: Exception in getCustomerMailVerificationStatus :: " + var15.getMessage(), (Throwable)var15);
      }

      return mailVerificationStatus;
   }

   public void sendVerificationNotification(JSONObject responseObject) {
      try {
         Config config = Config.getInstance();
         AlertCommonData alertCommonData = this.getCommanData();
         alertCommonData.setOrgName(config.getOrgName());
         alertCommonData.setPrimaryContact(config.getPrimaryContact());
         alertCommonData.setCcs(config.getCcs());
         alertCommonData.setTelephone(config.getTelephone());
         alertCommonData.setCountry(config.getCountry());
         if (!StringUtil.isEmpty(config.getState())) {
            alertCommonData.setState(config.getState());
         }

         SecurityAlertContact securityAlertContact = new SecurityAlertContact();
         securityAlertContact.init(false);
         JSONObject creatorResponse = securityAlertContact.uploadContactInfo(alertCommonData);
         if (creatorResponse.optString("msg").equals("success")) {
            responseObject.put("sSTATUS", "adssp.configuration.sc.product_security.customer_contact_collection.verification_mail_success");
         } else {
            responseObject.put("eSTATUS", "adssp.configuration.sc.product_security.customer_contact_collection.verification_mail_failure");
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getCustomerMailVerificationStatus:: " + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", "adssp.configuration.sc.product_security.customer_contact_collection.verification_mail_failure");
      }
   }

   public static void updateBuildInfo() {
      try {
         Config config = Config.getInstance();
         if (config.getInstallationID() != null) {
            Properties securityProperties = Config.getInstance().getConfig();
            securityProperties.setProperty("update_required", "true");
            config.storeProperties(securityProperties);
            Properties configProp = config.getConfigProp();
            CollectBuildNumber collectBuildNumber = new CollectBuildNumber();
            String currentVersion = collectBuildNumber.getProductVersion();
            String currentBuild = collectBuildNumber.getBuildNumber();
            if (!configProp.getProperty("prd_build", "").equalsIgnoreCase(currentBuild)
               || !configProp.getProperty("prd_version", "").equalsIgnoreCase(currentVersion)) {
               LOGGER.log(Level.INFO, "Going to update build number for security contact collection");
               SecurityAlertContact securityAlertContact = new SecurityAlertContact();
               securityAlertContact.updateBuilInfo(currentBuild, currentVersion);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred while updating build info :: updateBuildInfo", (Throwable)var7);
      }
   }

   static {
      VERIFICATION_STATUS_VS_MESSAGE.put("Opt-in", "adssp.configuration.sc.product_security.customer_contact_collection.verification_status_success");
      VERIFICATION_STATUS_VS_MESSAGE.put("Pending", "adssp.configuration.sc.product_security.customer_contact_collection.verification_status_pending");
      VERIFICATION_STATUS_VS_MESSAGE.put("Opt-out", "adssp.configuration.sc.product_security.customer_contact_collection.verification_status_user_declined");
      VERIFICATION_STATUS_VS_MESSAGE.put("Expired", "adssp.configuration.sc.product_security.customer_contact_collection.verification_status_expired");
      VERIFICATION_STATUS_VS_MESSAGE.put("Other", "adssp.configuration.sc.product_security.customer_contact_collection.verification_status_other");
   }
}
