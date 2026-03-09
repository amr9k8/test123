package com.manageengine.ads.fw.onpremise.securityhardening;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.iamapps.util.CountryUtil;
import com.zoho.me.security.alert.bean.SecurityAlertDataHandler;
import com.zoho.me.security.alert.common.AlertCommonData;
import com.zoho.me.security.alert.common.CollectBuildNumber;
import com.zoho.me.security.alert.common.Config;
import com.zoho.me.security.alert.common.Constants;
import com.zoho.me.security.alert.common.SecurityAlertContact;
import java.net.URL;
import java.net.URLConnection;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.internet.InternetAddress;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class SecurityAdvisoryHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject getSecurityAdvisoryDetails() {
      JSONObject params = new JSONObject();

      try {
         Config config = Config.getInstance();
         params.put("ORG_NAME", config.getOrgName());
         params.put("PRIMARY_MAIL", config.getPrimaryContact());
         params.put("SECONDARY_MAILS", config.getCcs());
         params.put("TELEPHONE", config.getTelephone());
         params.put("VERIFICATION_MAX_INTERVAL", config.getMaxInterval());
         params.put("COUNTRY_LIST", CountryUtil.getCountriesListAsClientServerValues().getJSONArray("COUNTRIES"));
         params.put("STATE_LIST", CountryUtil.getCountriesListAsClientServerValues().getJSONObject("STATES"));
         if (config.getCountry() != null) {
            JSONObject countryDetails = CountryUtil.getCountryDetails("CO", config.getCountry());
            String selectedCountry = countryDetails != null ? countryDetails.getString("C") : config.getCountry();
            params.put("COUNTRY", selectedCountry);
         } else {
            JSONObject countryDetails = CountryUtil.getDefaultCountryDetails();
            if (countryDetails.has("countryCode")) {
               params.put("COUNTRY", countryDetails.getString("countryCode"));
               if (countryDetails.has("stateCode")) {
                  params.put("STATE", countryDetails.getString("stateCode"));
               }
            }
         }

         if (config.getState() != null) {
            JSONObject stateDetails = CountryUtil.getStateDetails("STATE_NAME", config.getState());
            String selectedState = stateDetails != null ? stateDetails.getString("STATE_CODE") : config.getState();
            params.put("STATE", selectedState);
         }

         if (!config.getPrimaryContact().isEmpty()) {
            JSONObject verificationStatus = getEmailVerificationStatus();
            params.put("MAIL_STATUS", verificationStatus.get("MAIL_STATUS"));
            params.put("IS_PENDING", verificationStatus.get("IS_PENDING"));
            if (verificationStatus.has("NO_CONNECTION")) {
               params.put("NO_CONNECTION", verificationStatus.get("NO_CONNECTION"));
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "", (Throwable)var4);
      }

      return params;
   }

   public static JSONObject getEmailVerificationStatus() {
      JSONObject verificationStatus = new JSONObject();

      try {
         Config config = Config.getInstance();
         if (!config.getPrimaryContact().isEmpty()) {
            if (testConnection(Constants.getAppUrl())) {
               Properties securityProperties = config.getConfig();
               securityProperties.setProperty("last_everified_time", Long.toString(System.currentTimeMillis() - 3600000L));
               config.storeProperties(securityProperties);
               config.getEmailVerficationStatus();
            } else {
               verificationStatus.put("NO_CONNECTION", true);
            }

            boolean isPending = false;
            boolean isAnyMailVerificationExpired = false;
            int verifiedMailCount = 0;
            JSONArray mailStatusArray = new JSONArray();
            String mailStatus = config.getEmailVerificationStatus(config.getPrimaryContact()).trim();
            String mailVerificationStatus = mailStatus.equals("Pending") ? "PENDING" : (mailStatus.equals("Expired") ? "EXPIRED" : "ACTIVE");
            String mailExpiry = config.getDoubleOptInExpiry(config.getPrimaryContact());
            SimpleDateFormat sdf = new SimpleDateFormat("dd-MMM-yyyy HH:mm:ss", Locale.ENGLISH);
            Date mailExpiryDate = sdf.parse(mailExpiry);
            long mailExpiryTime = mailExpiryDate.getTime();
            long currentTime = System.currentTimeMillis();
            long diff = TimeUnit.DAYS.convert(currentTime - mailExpiryTime, TimeUnit.MILLISECONDS);
            if (diff >= config.getMaxInterval() && mailVerificationStatus.equals("PENDING")) {
               mailVerificationStatus = "EXPIRED";
            }

            if (mailVerificationStatus.equals("EXPIRED")) {
               isAnyMailVerificationExpired = true;
            }

            if (!mailVerificationStatus.equals("ACTIVE")) {
               isPending = true;
            } else {
               verifiedMailCount++;
            }

            mailStatusArray.put(new JSONObject().put("MAIL_ID", config.getPrimaryContact()).put("IS_PRIMARY", true).put("STATUS", mailVerificationStatus));
            if (!config.getCcs().isEmpty()) {
               String[] secMails = config.getCcs().split(",");

               for (String secMail : secMails) {
                  mailStatus = config.getEmailVerificationStatus(secMail).trim();
                  String secMailVerificationStatus = mailStatus.equals("Pending") ? "PENDING" : (mailStatus.equals("Expired") ? "EXPIRED" : "ACTIVE");
                  mailExpiry = config.getDoubleOptInExpiry(secMail);
                  mailExpiryDate = sdf.parse(mailExpiry);
                  mailExpiryTime = mailExpiryDate.getTime();
                  diff = TimeUnit.DAYS.convert(currentTime - mailExpiryTime, TimeUnit.MILLISECONDS);
                  if (diff >= config.getMaxInterval() && secMailVerificationStatus.equals("PENDING")) {
                     secMailVerificationStatus = "EXPIRED";
                  }

                  if (secMailVerificationStatus.equals("EXPIRED")) {
                     isAnyMailVerificationExpired = true;
                  }

                  if (!secMailVerificationStatus.equals("ACTIVE")) {
                     isPending = true;
                  } else {
                     verifiedMailCount++;
                  }

                  mailStatusArray.put(new JSONObject().put("MAIL_ID", secMail).put("IS_PRIMARY", false).put("STATUS", secMailVerificationStatus));
               }
            }

            verificationStatus.put("TOTAL_MAIL_COUNT", mailStatusArray.length());
            verificationStatus.put("VERIFIED_MAIL_COUNT", verifiedMailCount);
            verificationStatus.put("MAIL_STATUS", mailStatusArray);
            verificationStatus.put("IS_PENDING", isPending);
            verificationStatus.put("IS_EXPIRED", isAnyMailVerificationExpired);
            verificationStatus.put("STATUS_CODE", 0);
         } else {
            verificationStatus.put("STATUS_CODE", 7426);
         }
      } catch (Exception var23) {
         verificationStatus.put("STATUS_CODE", -1);
         logger.log(Level.SEVERE, "", (Throwable)var23);
      }

      return verificationStatus;
   }

   public static JSONObject addOrUpdateSecurityAdvisoryData(HttpServletRequest request) throws Exception {
      JSONObject status = new JSONObject();

      try {
         Properties configProp = Config.getInstance().getConfigProp();
         SecurityAlertDataHandler securityAlertDataHandler = (SecurityAlertDataHandler)Class.forName(configProp.getProperty("data_handler")).newInstance();
         if (securityAlertDataHandler.allowUserToUpdate(request)) {
            try {
               InternetAddress primaryMail = new InternetAddress(request.getParameter("Primary_contact_email").trim());
               primaryMail.validate();
            } catch (Exception var10) {
               status.put("STATUS_CODE", -1);
               status.put("CUSTOM_MSG", "ads.admin.product_settings.securityhardening.security_advisory.status.invalid_mail");
               return status;
            }

            try {
               if (request.getParameter("cc") != null && !request.getParameter("cc").isEmpty()) {
                  String[] ccs = request.getParameter("cc").trim().split(",");

                  for (String cc : ccs) {
                     InternetAddress ccMail = new InternetAddress(cc);
                     ccMail.validate();
                  }
               }
            } catch (Exception var11) {
               status.put("STATUS_CODE", -1);
               status.put("CUSTOM_MSG", "ads.admin.product_settings.securityhardening.security_advisory.status.invalid_cc_mail");
               return status;
            }

            if (!testConnection(Constants.getAppUrl())) {
               Config config = Config.getInstance();
               if (config.getPrimaryContact().isEmpty()) {
                  status.put("SHOW_SECURITY_ADVISORY_LINK", true);
               }

               throw BaseStatusCode.getBaseStatusCode(60008);
            }

            AlertCommonData alertCommonData = securityAlertDataHandler.getCommanData();
            alertCommonData.setPrimaryContact(request.getParameter("Primary_contact_email").trim());
            if (request.getParameter("Telephone_number") != null) {
               alertCommonData.setTelephone(request.getParameter("Telephone_number").trim());
            }

            String country = request.getParameter("Country").trim();
            alertCommonData.setCountry(CountryUtil.getCountryDetails("C", country).getString("CO"));
            alertCommonData.setOrgName(request.getParameter("Organization_name").trim());
            if (request.getParameter("State") != null && !request.getParameter("State").isEmpty()) {
               String state = request.getParameter("State").trim();
               alertCommonData.setState(CountryUtil.getStateDetails("STATE_CODE", state).getString("STATE_NAME"));
            }

            if (request.getParameter("cc") != null && !request.getParameter("cc").isEmpty()) {
               alertCommonData.setCcs(request.getParameter("cc"));
            }

            SecurityAlertContact securityAlertContact = new SecurityAlertContact();
            securityAlertContact.init(false);
            JSONObject response = securityAlertContact.uploadContactInfo(alertCommonData);
            String msg = response.getString("msg");
            if ("success".equals(msg)) {
               status.put("STATUS_CODE", 0);
            } else {
               status.put("STATUS_CODE", -1);
            }
         } else {
            status.put("STATUS_CODE", 7426);
         }
      } catch (BaseStatusCode var12) {
         status.put("STATUS_CODE", var12.getOrgStatusCode());
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "", (Throwable)var13);
      }

      return status;
   }

   public static JSONObject resendSecurityAdvisorySubscriptionMail() throws Exception {
      JSONObject status = new JSONObject();

      try {
         Config config = Config.getInstance();
         SecurityAlertDataHandler securityAlertDataHandler = (SecurityAlertDataHandler)Class.forName(config.getConfigProp().getProperty("data_handler"))
            .newInstance();
         if (!config.getPrimaryContact().isEmpty() && securityAlertDataHandler.allowUserToUpdate(null)) {
            if (!testConnection(Constants.getAppUrl())) {
               throw BaseStatusCode.getBaseStatusCode(60008);
            }

            AlertCommonData alertCommonData = securityAlertDataHandler.getCommanData();
            alertCommonData.setPrimaryContact(config.getPrimaryContact());
            if (!config.getTelephone().isEmpty()) {
               alertCommonData.setTelephone(config.getTelephone());
            }

            alertCommonData.setCountry(config.getCountry());
            alertCommonData.setOrgName(config.getOrgName());
            if (config.getState() != null) {
               alertCommonData.setState(config.getState());
            }

            if (!config.getCcs().isEmpty()) {
               alertCommonData.setCcs(config.getCcs());
            }

            SecurityAlertContact securityAlertContact = new SecurityAlertContact();
            securityAlertContact.init(false);
            JSONObject response = securityAlertContact.uploadContactInfo(alertCommonData);
            String msg = response.getString("msg");
            if ("success".equals(msg)) {
               status.put("STATUS_CODE", 0);
            } else {
               status.put("STATUS_CODE", -1);
            }
         } else {
            status.put("STATUS_CODE", 7426);
         }
      } catch (BaseStatusCode var7) {
         status.put("STATUS_CODE", var7.getOrgStatusCode());
      } catch (Exception var8) {
         status.put("STATUS_CODE", -1);
         logger.log(Level.SEVERE, "", (Throwable)var8);
      }

      return status;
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
               logger.log(Level.INFO, "Going to update build number for security contact collection");
               SecurityAlertContact securityAlertContact = new SecurityAlertContact();
               securityAlertContact.updateBuilInfo(currentBuild, currentVersion);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "", (Throwable)var7);
      }
   }

   private static boolean testConnection(String url) {
      boolean connectivity;
      try {
         if (System.getProperty("DENY_INTERNET_ACCESS").equalsIgnoreCase("true")) {
            return false;
         }

         URLConnection conn = ADSURLConnection.openADSURLConnectionWithProxy(new URL(url), true);
         conn.connect();
         connectivity = true;
      } catch (Exception var3) {
         connectivity = false;
      }

      return connectivity;
   }
}
