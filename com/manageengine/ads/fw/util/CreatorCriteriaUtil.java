package com.manageengine.ads.fw.util;

import com.adventnet.tools.prevalent.LUtil;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.iamapps.util.CountryUtil;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.mail.MailHandler;
import java.io.File;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class CreatorCriteriaUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static String getRegisterUserCriteria(String registeredUsersKey, boolean useAdminMailId) {
      String cri = "";

      try {
         StringBuilder userCriteria = new StringBuilder("((")
            .append(registeredUsersKey)
            .append("==\"All\"")
            .append(" || ")
            .append(registeredUsersKey)
            .append("==\"ALL\"");
         String[] toAddress = getEmail(useAdminMailId);

         for (int i = 0; i < toAddress.length; i++) {
            String address = toAddress[i].trim();
            if (address.length() > 0) {
               userCriteria.append(" || ").append(registeredUsersKey).append(".contains(\"").append(address).append("\")");
            }
         }

         userCriteria.append(" || ").append(registeredUsersKey).append("==\"").append(getCustomerType()).append("\"");
         if (isLicensedUser()) {
            userCriteria.append(" || ").append(registeredUsersKey).append("==\"").append("Customers").append("\"");
         }

         cri = String.valueOf(userCriteria.append("))"));
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while getRegisterUserCriteria: ", (Throwable)var7);
      }

      return cri;
   }

   public static String getRegisterUserCriteria(String registeredUsersKey, boolean isLicensedUser, boolean useAdminMailId) {
      String usersCriteria = getRegisterUserCriteria(registeredUsersKey, useAdminMailId);
      String enabledFor = isLicensedUser ? "Customers" : "Leads";
      return usersCriteria.replace("))", " || (" + registeredUsersKey + "==\"" + enabledFor + "\") ))");
   }

   public static String getCountriesCriteria(String includedCountriesKey, String excludedCountriesKey) {
      String cri = "";

      try {
         JSONObject locationDetails = CountryUtil.getLocationDetails();
         String country = locationDetails.has("countryName") ? locationDetails.optString("countryName").toUpperCase() : null;
         String productLocale = I18NUtil.getProductLocale().toString().toUpperCase();
         String incudedCri = country != null ? " || " + includedCountriesKey + ".contains(\"" + country + "\")" : "";
         String excludedCri = country != null ? " && !" + excludedCountriesKey + ".contains(\"" + country + "\")" : "";
         String localeIncludedCriteria = "("
            + includedCountriesKey
            + "==\"ALL\" || "
            + includedCountriesKey
            + ".contains(\""
            + productLocale
            + "\")"
            + incudedCri
            + ")";
         String localeExcludedCriteria = "(!" + excludedCountriesKey + ".contains(\"" + productLocale + "\")" + excludedCri + ")";
         String localeCriteria = localeIncludedCriteria + " && " + localeExcludedCriteria;
         cri = "(" + localeCriteria + ")";
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception while getCountriesCriteria: ", (Throwable)var11);
      }

      return cri;
   }

   public static String getExcludeMailIdsCriteria(String[] givenMailIds) {
      String[] mailIDs = givenMailIds != null ? givenMailIds : getEmail(false);
      String excludedEmailCriteria = "(";

      for (String email : mailIDs) {
         excludedEmailCriteria = excludedEmailCriteria.equals("(")
            ? excludedEmailCriteria + "!EXCLUDED_MAIL_IDS.contains(\"" + email + "\")"
            : excludedEmailCriteria + "&& !EXCLUDED_MAIL_IDS.contains(\"" + email + "\")";
      }

      return excludedEmailCriteria + ")";
   }

   public static String getProductNameCriteria(String productName) {
      return "(PRODUCT_NAME==\"" + productName + "\")";
   }

   public static String getBuildNumberCriteria(String existingBuildNumber) {
      return "( FROM_BUILD_NO<="
         + existingBuildNumber
         + " &&  TO_BUILD_NO >="
         + existingBuildNumber
         + " && !EXCLUDED_BUILDS.contains(\""
         + existingBuildNumber
         + "\"))";
   }

   public static String getExcludeCustomerIdCriteria(String customerId) {
      return "(!EXCLUDED_CX_IDS.contains(\"" + customerId + "\"))";
   }

   public static String greaterThanIdCriteria(String greaterThanIdKey, Long givenId) {
      return "(" + greaterThanIdKey + ">" + givenId + ")";
   }

   public static String equalsIdCriteria(String equalsIdKey, Long givenId) {
      return "(" + equalsIdKey + "==" + givenId + ")";
   }

   public static String[] getAdminEmail() {
      String[] emailIds = new String[]{"unknown"};
      JSONObject mailSettings = MailHandler.getMailSettings();
      if (mailSettings != null && mailSettings.has("ADMIN_MAIL_ID")) {
         String temp = new String(mailSettings.optString("ADMIN_MAIL_ID", null)).trim();
         if (temp != null && !temp.equalsIgnoreCase("")) {
            String[] temp1 = mailSettings.optString("ADMIN_MAIL_ID").split(",");
            emailIds = temp1;
         }
      }

      return emailIds;
   }

   public static String[] getEmail(boolean useAdminMailId) {
      String[] emailIds = new String[]{"unknown"};

      try {
         if (useAdminMailId) {
            return getAdminEmail();
         }

         if (isLicensedUser()) {
            String homeDir = System.getProperty("server.home");
            File file = new File(LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + "AdventNetLicense.xml");
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            DocumentBuilder db = dbf.newDocumentBuilder();
            Document doc = db.parse(file);
            doc.getDocumentElement().normalize();
            NodeList userList = doc.getElementsByTagName("Users");
            Element userElem = (Element)userList.item(0);
            NodeList userInfoList = userElem.getElementsByTagName("UserInfo");
            Element userInfoElement = (Element)userInfoList.item(0);
            emailIds = userInfoElement.getAttribute("EmailID").split(",");
         } else {
            emailIds = getAdminEmail();
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, " ", (Throwable)var11);
         logger.log(Level.INFO, "Error while retrieving the email id from the AdventNetLicense.xml");
      }

      logger.log(Level.INFO, "Emaild id is " + emailIds.toString());
      return emailIds;
   }

   public static boolean isLicensedUser() {
      boolean isLicensedUser = "R".equals(LicenseManager.getLicenseCode());
      if (isLicensedUser) {
         try {
            isLicensedUser = isCustomLicensedUser();
         } catch (Exception var2) {
            logger.log(Level.INFO, "", var2.getMessage());
         }
      }

      return isLicensedUser;
   }

   public static String getCustomerType() {
      JSONObject licenseDetails = LicenseManager.getLicenseDetails();
      String licenseType = licenseDetails.optString("LICENSE_TYPE_CODE");
      switch (licenseType) {
         case "T":
            return "Leads";
         case "F":
            return "Free Users";
         case "R":
            if (!isCustomLicensedUser()) {
               return "Leads";
            } else {
               if (licenseDetails.optJSONObject("COMPONENT_DETAILS").has("AMS")) {
                  return "Customer - Perpetual";
               }

               return "Customer - Subscription";
            }
         default:
            return null;
      }
   }

   private static boolean isCustomLicensedUser() {
      String customizedLicense = LicenseManager.getPropertyValue("LicenseDetails", "CustomizedLicense");
      return customizedLicense == null || !customizedLicense.toLowerCase(Locale.ENGLISH).contains("free_license");
   }
}
